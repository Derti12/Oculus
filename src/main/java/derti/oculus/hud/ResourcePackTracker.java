package derti.oculus.hud;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.OculusSettings;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;

/**
 * Knows, per player, whether the Oculus resource pack is actually loaded on their client.
 * <p>
 * The client reports a status for every pack the server sends (by pack UUID). Oculus does not
 * send a pack itself; it listens to {@link PlayerResourcePackStatusEvent}, whoever sent the pack
 * (server.properties or another plugin). With {@code resource-pack.pack-ids} empty, any pack
 * that loaded successfully counts; otherwise only the listed UUIDs do.
 * <p>
 * Resource pack responses may arrive during the configuration phase, before the join event and
 * possibly off the main thread, so the handler only updates a concurrent map and calls no other
 * Bukkit API. Entries of players who disconnected before joining are purged by age.
 */
public final class ResourcePackTracker implements Listener {

    /** Entries without an online player are dropped after this long. */
    private static final long STALE_MILLIS = 10 * 60 * 1000L;

    private final ConfigManager config;
    private final Map<UUID, PlayerPacks> players = new ConcurrentHashMap<>();

    public ResourcePackTracker(ConfigManager config) {
        this.config = config;
    }

    /**
     * Whether features drawn by the Oculus pack can be shown to this player: the pack is enabled
     * in config and the client confirmed it loaded.
     */
    public boolean hasOculusPack(Player player) {
        OculusSettings settings = config.settings();
        if (!settings.resourcePackEnabled()) {
            return false;
        }
        PlayerPacks packs = players.get(player.getUniqueId());
        if (packs != null && !packs.statuses.isEmpty()) {
            return loaded(packs.statuses, settings.resourcePackIds());
        }
        // No response seen (e.g. the plugin was enabled after the player joined): fall back to the
        // last status the server stored. It carries no pack id, so it only counts without an id filter.
        return settings.resourcePackIds().isEmpty() && player.hasResourcePack();
    }

    /** Pure decision, package-private for tests. */
    static boolean loaded(Map<UUID, Status> statuses, Set<UUID> acceptedIds) {
        for (Map.Entry<UUID, Status> entry : statuses.entrySet()) {
            if (entry.getValue() == Status.SUCCESSFULLY_LOADED
                    && (acceptedIds.isEmpty() || acceptedIds.contains(entry.getKey()))) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onStatus(PlayerResourcePackStatusEvent event) {
        PlayerPacks packs = players.computeIfAbsent(event.getPlayer().getUniqueId(), id -> new PlayerPacks());
        packs.touched = System.currentTimeMillis();
        if (event.getStatus() == Status.DISCARDED) {
            packs.statuses.remove(event.getID());
        } else {
            // ACCEPTED/DOWNLOADED are intermediate and failures are final: only SUCCESSFULLY_LOADED counts.
            // A new version of a pack has the same id: the client keeps the old one until it has the new.
            boolean intermediate = event.getStatus() == Status.ACCEPTED || event.getStatus() == Status.DOWNLOADED;
            packs.statuses.merge(event.getID(), event.getStatus(),
                    (before, now) -> intermediate && before == Status.SUCCESSFULLY_LOADED ? before : now);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        long now = System.currentTimeMillis();
        players.entrySet().removeIf(entry -> now - entry.getValue().touched > STALE_MILLIS
                && event.getPlayer().getServer().getPlayer(entry.getKey()) == null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        players.remove(event.getPlayer().getUniqueId());
    }

    private static final class PlayerPacks {

        private final Map<UUID, Status> statuses = new ConcurrentHashMap<>();
        private volatile long touched = System.currentTimeMillis();
    }
}
