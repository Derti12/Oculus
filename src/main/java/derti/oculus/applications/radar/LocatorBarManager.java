package derti.oculus.applications.radar;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import derti.oculus.Permissions;
import derti.oculus.applications.map.RouteTracker;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.LocatorBarSettings;
import derti.oculus.config.Messages;
import derti.oculus.implant.AccessGuard;
import derti.oculus.storage.PlayerData;
import derti.oculus.storage.PlayerStorage;
import derti.oculus.storage.RadarPrefs;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.jspecify.annotations.Nullable;

/**
 * Per-player control of the vanilla locator bar (the multiplayer player radar).
 * <ul>
 *     <li><b>Off / friends only</b>: the server's own markers are switched off through a
 *         transient modifier on {@code waypoint_receive_range}. In friends-only mode Oculus then
 *         sends markers of the player's contacts itself.</li>
 *     <li><b>Route point</b>: the next VECTOR point is sent as one more marker.</li>
 *     <li><b>Invisibility</b>: a transient modifier sets {@code waypoint_transmit_range} to zero,
 *         which takes the player off everyone's bar.</li>
 *     <li><b>Color</b>: the vanilla waypoint color, reset when the player leaves.</li>
 * </ul>
 * When the receive range becomes zero, the server drops all markers at once but also stops
 * transmitting the player's own waypoint, which would hide them from everyone else. So once the
 * change has gone through ({@value #SETTLE_TICKS} ticks), {@link #retransmit} registers it again.
 * A tiny non-zero range is no alternative: it lets through a player at the very same position,
 * e.g. right after teleporting to them.
 * <p>
 * All of this belongs to the implant: without a working one the saved choices wait and the bar is the
 * plain vanilla one. {@link #tick} notices when an implant starts to work or is gone.
 * <p>
 * Modifiers are never saved with the player: without Oculus the bar is back to normal.
 */
public final class LocatorBarManager implements Listener {

    public enum InvisibleResult { ON, OFF, COOLDOWN, NO_PERMISSION }

    public enum FriendResult { ADDED, ALREADY, SELF, FULL }

    /** Multiplies a range to zero. */
    private static final double ZERO = -1.0;
    /** Attributes are applied once per player tick; two ticks guarantee zero was seen in between. */
    private static final long SETTLE_TICKS = 2L;
    private static final UUID ROUTE_MARKER =
            UUID.nameUUIDFromBytes("oculus:route-point".getBytes(StandardCharsets.UTF_8));

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final PlayerStorage storage;
    private final Messages messages;
    private final RouteTracker routes;
    private final NamespacedKey receiveKey;
    private final NamespacedKey transmitKey;
    private final @Nullable PacketMarkerSender sender;
    /** Markers currently on each viewer's client that Oculus put there. */
    private final Map<UUID, Map<UUID, Marker>> shown = new HashMap<>();
    /** Viewers whose receive range is passing through zero; the server may still remove markers. */
    private final Set<UUID> settling = new HashSet<>();
    /** Online players whose choices are in effect, i.e. those with a working implant. */
    private final Set<UUID> active = new HashSet<>();
    private final AccessGuard access;
    private @Nullable BukkitTask task;

    public LocatorBarManager(JavaPlugin plugin, ConfigManager config, PlayerStorage storage, Messages messages,
                             RouteTracker routes, AccessGuard access) {
        this.access = access;
        this.plugin = plugin;
        this.config = config;
        this.storage = storage;
        this.messages = messages;
        this.routes = routes;
        this.receiveKey = new NamespacedKey(plugin, "locator_bar_hidden");
        this.transmitKey = new NamespacedKey(plugin, "locator_bar_invisible");
        this.sender = PacketMarkerSender.create();
        if (sender == null) {
            plugin.getLogger().warning("Unsupported server internals: the radar cannot show route points "
                    + "or filter players. Everything else works.");
        }
    }

    // ── choices ──────────────────────────────────────────────────

    public RadarPrefs prefs(UUID playerId) {
        return storage.find(playerId).map(PlayerData::radar).orElse(RadarPrefs.DEFAULT);
    }

    /** Whether this server supports friends-only mode and route points. */
    public boolean supportsMarkers() {
        return sender != null;
    }

    /** Whether the player's world has the bar at all ({@code locator_bar} game rule). */
    public boolean isEnabledInWorld(Player player) {
        return !Boolean.FALSE.equals(player.getWorld().getGameRuleValue(GameRules.LOCATOR_BAR));
    }

    public void setHidden(Player player, boolean hidden) {
        storage.setRadar(player.getUniqueId(), prefs(player.getUniqueId()).withHidden(hidden));
        refresh(player);
    }

    /** @return false if this server does not support it */
    public boolean setFriendsOnly(Player player, boolean friendsOnly) {
        if (sender == null) {
            return false;
        }
        storage.setRadar(player.getUniqueId(), prefs(player.getUniqueId()).withFriendsOnly(friendsOnly));
        refresh(player);
        return true;
    }

    public FriendResult addFriend(Player player, UUID friend, String name) {
        RadarPrefs prefs = prefs(player.getUniqueId());
        if (friend.equals(player.getUniqueId())) {
            return FriendResult.SELF;
        }
        if (prefs.friends().containsKey(friend)) {
            return FriendResult.ALREADY;
        }
        if (prefs.friends().size() >= settings().maxFriends()) {
            return FriendResult.FULL;
        }
        storage.setRadar(player.getUniqueId(), prefs.withFriend(friend, name));
        return FriendResult.ADDED;
    }

    public int maxFriends() {
        return settings().maxFriends();
    }

    public void removeFriend(Player player, UUID friend) {
        storage.setRadar(player.getUniqueId(), prefs(player.getUniqueId()).withoutFriend(friend));
    }

    /** @param rgb the marker color, or {@code null} for the vanilla one */
    public void setColor(Player player, @Nullable Integer rgb) {
        storage.setRadar(player.getUniqueId(), prefs(player.getUniqueId()).withColor(rgb));
        player.setWaypointColor(rgb == null ? null : Color.fromRGB(rgb));
    }

    public boolean isInvisible(UUID playerId) {
        return prefs(playerId).invisibleUntil() > System.currentTimeMillis();
    }

    /** Milliseconds until invisibility may be used again, 0 when it is ready. */
    public long cooldownLeft(UUID playerId) {
        return Math.max(0L, prefs(playerId).invisibleReadyAt() - System.currentTimeMillis());
    }

    public InvisibleResult toggleInvisible(Player player) {
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        long cooldown = settings().invisibleCooldownSeconds() * 1000L;
        if (isInvisible(id)) {
            storage.setRadar(id, prefs(id).withInvisible(0L, now + cooldown));
            syncInvisible(player);
            return InvisibleResult.OFF;
        }
        if (!player.hasPermission(Permissions.RADAR_INVISIBLE)) {
            return InvisibleResult.NO_PERMISSION;
        }
        if (cooldownLeft(id) > 0L) {
            return InvisibleResult.COOLDOWN;
        }
        int seconds = settings().invisibleSeconds();
        storage.setRadar(id, seconds == 0
                ? prefs(id).withInvisible(Long.MAX_VALUE, 0L)
                : prefs(id).withInvisible(now + seconds * 1000L, now + seconds * 1000L + cooldown));
        syncInvisible(player);
        return InvisibleResult.ON;
    }

    // ── lifecycle ────────────────────────────────────────────────

    /** Starts the update task and applies saved choices to everyone online. Also used after a reload. */
    public void start() {
        if (task != null) {
            task.cancel();
        }
        int interval = settings().updateIntervalTicks();
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, interval);
        plugin.getServer().getOnlinePlayers().forEach(this::applyAll);
    }

    /** Gives everyone the vanilla bar back. */
    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            removeMarkers(player);
            removeModifier(player, Attribute.WAYPOINT_RECEIVE_RANGE, receiveKey);
            removeModifier(player, Attribute.WAYPOINT_TRANSMIT_RANGE, transmitKey);
            resetColor(player);
        }
        shown.clear();
        settling.clear();
        active.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        applyAll(event.getPlayer());
    }

    /** The color is saved with the player by the server, so it must not outlive the session. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        resetColor(event.getPlayer());
        shown.remove(event.getPlayer().getUniqueId());
        settling.remove(event.getPlayer().getUniqueId());
        active.remove(event.getPlayer().getUniqueId());
    }

    /** Transient modifiers and the color do not survive death. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerPostRespawnEvent event) {
        removeMarkers(event.getPlayer());
        applyAll(event.getPlayer());
    }

    /** Entering a world registers the player with that world's waypoints anew. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        removeMarkers(event.getPlayer());
        if (isServerBarOff(event.getPlayer().getUniqueId())) {
            applyRange(event.getPlayer());
        }
    }

    private void applyAll(Player player) {
        boolean works = access.check(player) == null;
        if (works) {
            active.add(player.getUniqueId());
        } else {
            active.remove(player.getUniqueId());
        }
        refresh(player);
        syncInvisible(player);
        Integer color = prefs(player.getUniqueId()).color();
        if (!works) {
            resetColor(player);
        } else if (color != null) {
            player.setWaypointColor(Color.fromRGB(color));
        }
    }

    private void resetColor(Player player) {
        if (prefs(player.getUniqueId()).color() != null) {
            player.setWaypointColor(null);
        }
    }

    // ── the server's own markers ─────────────────────────────────

    private boolean isServerBarOff(UUID playerId) {
        RadarPrefs prefs = prefs(playerId);
        return active.contains(playerId) && (prefs.hidden() || (prefs.friendsOnly() && sender != null));
    }

    /** Brings the player's bar in line with their saved choice, if it is not already. */
    private void refresh(Player player) {
        AttributeInstance range = player.getAttribute(Attribute.WAYPOINT_RECEIVE_RANGE);
        if (range != null && (range.getModifier(receiveKey) != null) != isServerBarOff(player.getUniqueId())) {
            applyRange(player);
        }
    }

    private void applyRange(Player player) {
        UUID id = player.getUniqueId();
        // The server is about to add or remove markers under the same ids: ours must be gone first.
        removeMarkers(player);
        settling.add(id);
        setModifier(player, Attribute.WAYPOINT_RECEIVE_RANGE, receiveKey, ZERO);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            settling.remove(id);
            Player current = plugin.getServer().getPlayer(id);
            if (current != null) {
                settle(current);
            }
        }, SETTLE_TICKS);
    }

    /** Reads the choice again, so overlapping changes all end in the latest state. */
    private void settle(Player player) {
        if (isServerBarOff(player.getUniqueId())) {
            retransmit(player);
        } else {
            removeModifier(player, Attribute.WAYPOINT_RECEIVE_RANGE, receiveKey);
        }
    }

    /**
     * Registers the player's own waypoint with the server again. Paper does that whenever the
     * waypoint color changes, so the color is changed and put back.
     */
    private static void retransmit(Player player) {
        Color color = player.getWaypointColor();
        player.setWaypointColor(Color.WHITE.equals(color) ? Color.BLACK : Color.WHITE);
        player.setWaypointColor(color);
    }

    private void syncInvisible(Player player) {
        if (active.contains(player.getUniqueId()) && isInvisible(player.getUniqueId())) {
            setModifier(player, Attribute.WAYPOINT_TRANSMIT_RANGE, transmitKey, ZERO);
        } else {
            removeModifier(player, Attribute.WAYPOINT_TRANSMIT_RANGE, transmitKey);
        }
    }

    private static void setModifier(Player player, Attribute attribute, NamespacedKey key, double amount) {
        AttributeInstance range = player.getAttribute(attribute);
        if (range != null) {
            range.removeModifier(key);
            range.addTransientModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
    }

    private static void removeModifier(Player player, Attribute attribute, NamespacedKey key) {
        AttributeInstance range = player.getAttribute(attribute);
        if (range != null) {
            range.removeModifier(key);
        }
    }

    // ── our own markers ──────────────────────────────────────────

    private void tick() {
        LocatorBarSettings settings = settings();
        for (Player player : List.copyOf(plugin.getServer().getOnlinePlayers())) {
            if (active.contains(player.getUniqueId()) != (access.check(player) == null)) {
                applyAll(player);
            }
            endInvisibility(player);
            if (sender != null && !settling.contains(player.getUniqueId())) {
                updateMarkers(player, settings, sender);
            }
        }
    }

    /** Ends invisibility when its time is up, or the permission or the implant is gone. */
    private void endInvisibility(Player player) {
        RadarPrefs prefs = prefs(player.getUniqueId());
        if (prefs.invisibleUntil() == 0L) {
            return;
        }
        if (prefs.invisibleUntil() <= System.currentTimeMillis() || !active.contains(player.getUniqueId())
                || !player.hasPermission(Permissions.RADAR_INVISIBLE)) {
            storage.setRadar(player.getUniqueId(), prefs.withInvisible(0L, prefs.invisibleReadyAt()));
            syncInvisible(player);
            messages.send(player, "radar-invisible-ended");
        }
    }

    private void updateMarkers(Player viewer, LocatorBarSettings settings, PacketMarkerSender sender) {
        UUID viewerId = viewer.getUniqueId();
        Map<UUID, Marker> wanted = wantedMarkers(viewer, settings, sender);
        Map<UUID, Marker> current = shown.getOrDefault(viewerId, Map.of());
        if (wanted.equals(current)) {
            return;
        }
        for (UUID id : current.keySet()) {
            if (!wanted.containsKey(id)) {
                sender.remove(viewer, id);
            }
        }
        for (Marker marker : wanted.values()) {
            if (!marker.equals(current.get(marker.id()))) {
                sender.show(viewer, marker);
            }
        }
        if (wanted.isEmpty()) {
            shown.remove(viewerId);
        } else {
            shown.put(viewerId, wanted);
        }
    }

    private Map<UUID, Marker> wantedMarkers(Player viewer, LocatorBarSettings settings, PacketMarkerSender sender) {
        Map<UUID, Marker> markers = new HashMap<>();
        RadarPrefs prefs = prefs(viewer.getUniqueId());
        if (!active.contains(viewer.getUniqueId()) || prefs.hidden() || !isEnabledInWorld(viewer)) {
            return markers;
        }
        if (settings.routePointColor() != null) {
            routes.target(viewer).ifPresent(point -> markers.put(ROUTE_MARKER,
                    Marker.block(ROUTE_MARKER, point.x(), point.y(), point.z(), settings.routePointColor(), true)));
        }
        if (prefs.friendsOnly()) {
            Team team = settings.includeTeam() ? teamOf(viewer) : null;
            for (Player target : viewer.getWorld().getPlayers()) {
                boolean friend = prefs.friends().containsKey(target.getUniqueId())
                        || (team != null && team.equals(teamOf(target)));
                if (friend && isTransmittingTo(target, viewer)) {
                    markers.put(target.getUniqueId(), markerOf(target, viewer, sender));
                }
            }
        }
        return markers;
    }

    /** The vanilla rules for who appears on whose bar, apart from the viewer's receive range. */
    private static boolean isTransmittingTo(Player target, Player viewer) {
        if (target.equals(viewer) || !viewer.canSee(target)) {
            return false;
        }
        if (viewer.getGameMode() == GameMode.SPECTATOR) {
            return true;
        }
        AttributeInstance range = target.getAttribute(Attribute.WAYPOINT_TRANSMIT_RANGE);
        double value = range == null ? 0.0 : range.getValue();
        return target.getGameMode() != GameMode.SPECTATOR
                && target.getLocation().distanceSquared(viewer.getLocation()) < value * value;
    }

    private static Marker markerOf(Player target, Player viewer, PacketMarkerSender sender) {
        Location to = target.getLocation();
        Location from = viewer.getLocation();
        return Marker.player(target.getUniqueId(), to.getX(), to.getY(), to.getZ(),
                from.getX() - to.getX(), from.getY() - to.getY(), from.getZ() - to.getZ(),
                viewer.isChunkSent(Chunk.getChunkKey(to)), sender.color(target));
    }

    private @Nullable Team teamOf(Player player) {
        Scoreboard scoreboard = plugin.getServer().getScoreboardManager().getMainScoreboard();
        return scoreboard.getEntityTeam(player);
    }

    private void removeMarkers(Player viewer) {
        Map<UUID, Marker> markers = shown.remove(viewer.getUniqueId());
        if (markers != null && sender != null) {
            markers.keySet().forEach(id -> sender.remove(viewer, id));
        }
    }

    private LocatorBarSettings settings() {
        return config.settings().locatorBar();
    }
}
