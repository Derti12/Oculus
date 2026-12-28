package derti.oculus.applications.npc;

import derti.oculus.api.NpcInfo;
import derti.oculus.api.NpcSession;
import derti.oculus.api.OculusNpcInteractEvent;
import derti.oculus.applications.guard.GuardManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.NpcSettings;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.implant.ImplantActivation;
import derti.oculus.storage.NpcStorage;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/** The mechanics who give implants ({@code /oculus npc}) and everybody who talks to them. */
public final class NpcManager implements Listener {

    private static final int CHECK_TICKS = 20;
    /** From the end of the conversation to the moment the implant starts. */
    private static final long ACTIVATION_DELAY = 40L;

    private static final long AFTER_TALK = 20L;
    /** Blocks from which another plugin may begin a conversation. */
    private static final double REACH = 6;
    /** From here he hears an explosion. */
    private static final double EARSHOT = 16;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final NpcStorage storage;
    private final Workshop workshop;
    private final ImplantActivation activation;
    private final ResourcePackTracker packs;
    private final ActionBar actionBar;
    private final GuardManager guards;
    private final @Nullable CameraPackets packets = CameraPackets.create();
    private final Map<Npc, NpcFigure> npcs = new LinkedHashMap<>();
    private final Map<UUID, Conversation> conversations = new HashMap<>();
    /** Conversations that something interrupted; they end with the next tick. */
    private final Set<UUID> interrupted = new HashSet<>();
    /** What waits for the end of a conversation. */
    private final Map<UUID, Runnable> later = new HashMap<>();
    private int ticks;

    public NpcManager(JavaPlugin plugin, ConfigManager config, Messages messages, NpcStorage storage, Workshop workshop,
                      ImplantActivation activation, ResourcePackTracker packs, ActionBar actionBar, GuardManager guards) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.storage = storage;
        this.workshop = workshop;
        this.activation = activation;
        this.packs = packs;
        this.actionBar = actionBar;
        this.guards = guards;
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        if (packets == null) {
            plugin.getLogger().warning("The camera does not work on this server version: mechanics (/oculus npc) will not talk.");
        }
        storage.load().forEach(npc -> npcs.put(npc, new NpcFigure(plugin, npc, settings())));
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void shutdown() {
        clear();
    }

    /** Ends all conversations and removes the bodies; with the next check they are back, with the new settings. */
    public void clear() {
        List.copyOf(conversations.values()).forEach(talk -> end(talk, true));
        npcs.values().forEach(NpcFigure::remove);
    }

    private void tick() {
        ticks++;
        for (Conversation talk : List.copyOf(conversations.values())) {
            Player player = talk.player();
            if (interrupted.contains(player.getUniqueId()) || guards.isDetained(player) || guards.isStunned(player) || !talk.tick()) {
                end(talk, true);
            }
        }
        if (ticks % CHECK_TICKS == 0) {
            npcs.values().forEach(this::check);
        }
        npcs.values().forEach(figure -> figure.tick(settings()));
    }

    private void check(NpcFigure figure) {
        Npc npc = figure.npc();
        World world = plugin.getServer().getWorld(npc.world());
        Collection<Player> near = !settings().enabled() || world == null
                || !world.isChunkLoaded((int) Math.floor(npc.x()) >> 4, (int) Math.floor(npc.z()) >> 4)
                ? List.of() : world.getNearbyPlayers(npc.feet(world), settings().range());
        if (near.isEmpty()) {
            figure.remove();
            return;
        }
        figure.appear(npc.feet(world), settings());
        figure.showTo(near, packs);
    }

    // ── admin ────────────────────────────────────────────────────

    public Collection<Npc> npcs() {
        return List.copyOf(npcs.keySet());
    }

    /** @return false when one stands exactly there */
    public boolean add(Npc npc) {
        if (npcs.keySet().stream().anyMatch(npc::samePlace)) {
            return false;
        }
        npcs.put(npc, new NpcFigure(plugin, npc, settings()));
        storage.save(npcs.keySet());
        check(npcs.get(npc));
        return true;
    }

    /** @return false when there is none */
    public boolean remove(Npc npc) {
        NpcFigure figure = npcs.remove(npc);
        if (figure == null) {
            return false;
        }
        conversations.values().stream().filter(talk -> talk.figure() == figure).toList().forEach(talk -> end(talk, true));
        figure.remove();
        storage.save(npcs.keySet());
        return true;
    }

    // ── conversations ────────────────────────────────────────────

    /** Clicks are not ignored when another plugin has cancelled them: nothing is changed in the world. */
    @EventHandler(priority = EventPriority.LOW)
    public void onClick(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        Conversation talk = conversations.get(player.getUniqueId());
        if (talk != null) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) {
                talk.click();
            }
            return;
        }
        NpcFigure figure = figure(event.getRightClicked());
        if (figure != null) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) {
                meet(player, figure);
            }
        }
    }

    private @Nullable NpcFigure figure(Entity entity) {
        for (NpcFigure figure : npcs.values()) {
            if (figure.owns(entity)) {
                return figure;
            }
        }
        return null;
    }

    /** Another plugin may want to lead the conversation. */
    private void meet(Player player, NpcFigure figure) {
        boolean free = new OculusNpcInteractEvent(player, figure.npc().id()).callEvent();
        if (free && !conversations.containsKey(player.getUniqueId()) && npcs.containsValue(figure)) {
            Conversation talk = begin(player, figure);
            if (talk != null) {
                talk.greet();
            }
        }
    }

    private @Nullable Conversation begin(Player player, NpcFigure figure) {
        if (packets == null || player.getGameMode() == GameMode.SPECTATOR || player.isDead() || player.isSleeping()
                || guards.isDetained(player) || guards.isStunned(player)) {
            return null;
        }
        // Meanwhile the client does not move, so the player must not be in the middle of a movement.
        if (player.isInsideVehicle() || player.isGliding() || !((Entity) player).isOnGround()) {
            messages.actionBar(player, "npc-stand");
            return null;
        }
        Conversation talk = new Conversation(plugin, player, figure, figure.npc().feet(player.getWorld()),
                settings(), workshop, actionBar, packets, packs.hasOculusPack(player));
        conversations.put(player.getUniqueId(), talk);
        return talk;
    }

    // ── for other plugins ────────────────────────────────────────

    List<NpcInfo> infos() {
        return npcs.keySet().stream().map(npc -> {
            World world = plugin.getServer().getWorld(npc.world());
            return new NpcInfo(npc.id(), settings().name(), world == null ? null : npc.feet(world));
        }).toList();
    }

    private @Nullable NpcFigure figure(String id) {
        return npcs.values().stream().filter(figure -> figure.npc().id().equals(id)).findFirst().orElse(null);
    }

    boolean preview(Player player, String id, NpcPose.Gesture gesture) {
        NpcFigure figure = figure(id);
        return figure != null && figure.preview(player, gesture);
    }

    @Nullable NpcSession open(Plugin owner, Player player, String id) {
        NpcFigure figure = figure(id);
        if (!owner.isEnabled() || !player.isOnline() || figure == null || !figure.present()
                || conversations.containsKey(player.getUniqueId())
                || !figure.npc().world().equals(player.getWorld().getName())
                || figure.npc().feet(player.getWorld()).distance(player.getLocation()) > REACH) {
            return null;
        }
        Conversation talk = begin(player, figure);
        return talk == null ? null : new TalkSession(owner, talk, id);
    }

    /** Nobody would answer the player any more. */
    @EventHandler
    public void onDisable(PluginDisableEvent event) {
        for (Conversation talk : List.copyOf(conversations.values())) {
            if (talk.guide() != null && talk.guide().owner() == event.getPlugin()) {
                end(talk, true);
            }
        }
    }

    /** @param connected false when the player is leaving the server */
    private void end(Conversation talk, boolean connected) {
        Player player = talk.player();
        conversations.remove(player.getUniqueId()); // first: the teleport below is ours
        interrupted.remove(player.getUniqueId());
        talk.close(connected);
        Runnable waiting = later.remove(player.getUniqueId());
        if (connected) {
            giveBack(talk, player, waiting);
        }
        if (talk.guide() != null) { // last: it may begin another conversation
            talk.guide().closed(talk.reason(connected));
        }
    }

    private void giveBack(Conversation talk, Player player, @Nullable Runnable waiting) {
        if (!player.isDead() && player.getWorld().equals(talk.stood().getWorld()) && player.getLocation().distanceSquared(talk.stood()) < 1) {
            Location back = player.getLocation();
            back.setRotation(talk.stood().getYaw(), talk.stood().getPitch());
            player.teleport(back);
        }
        if (talk.installed() && plugin.isEnabled()) {
            activation.start(player, ACTIVATION_DELAY);
        }
        if (waiting != null && plugin.isEnabled()) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    waiting.run();
                }
            }, AFTER_TALK);
        }
    }

    /** Runs it now or, when the player looks through the camera of a conversation, soon after that. */
    public void afterTalk(Player player, Runnable action) {
        if (conversations.containsKey(player.getUniqueId())) {
            later.put(player.getUniqueId(), action);
        } else {
            action.run();
        }
    }

    private void interrupt(Player player) {
        if (conversations.containsKey(player.getUniqueId())) {
            interrupted.add(player.getUniqueId());
        }
    }

    // ── input ────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWheel(PlayerItemHeldEvent event) {
        Conversation talk = conversations.get(event.getPlayer().getUniqueId());
        if (talk != null) {
            event.setCancelled(true);
            talk.slot(event.getNewSlot());
        }
    }

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        Conversation talk = conversations.get(event.getPlayer().getUniqueId());
        if (talk != null) {
            talk.input(event.getInput());
        }
    }

    /** A click that hit no entity still is a click. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        Conversation talk = conversations.get(event.getPlayer().getUniqueId());
        if (talk != null) {
            event.setCancelled(true);
            if (event.getAction().isRightClick() && event.getHand() == EquipmentSlot.HAND) {
                talk.click();
            }
        }
    }

    private void deny(Cancellable event, Entity entity) {
        if (conversations.containsKey(entity.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        deny(event, event.getPlayer());
        NpcFigure hit = event.isCancelled() ? null : figure(event.getAttacked());
        if (hit != null) {
            hit.startle(event.getPlayer(), settings());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplosion(EntityExplodeEvent event) {
        bang(event.getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplosion(BlockExplodeEvent event) {
        bang(event.getBlock().getLocation());
    }

    private void bang(Location place) {
        npcs.forEach((npc, figure) -> {
            if (npc.world().equals(place.getWorld().getName()) && npc.feet(place.getWorld()).distance(place) <= EARSHOT) {
                figure.startle(null, settings());
            }
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventory(InventoryClickEvent event) {
        deny(event, event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        deny(event, event.getWhoClicked());
    }

    // ── interruptions ────────────────────────────────────────────

    /** Nobody is protected by a conversation, and whoever is hit must see it. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            interrupt(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        interrupt(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Conversation talk = conversations.get(event.getPlayer().getUniqueId());
        if (talk != null && talk.stepping()) {
            return;
        }
        interrupt(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        interrupt(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Conversation talk = conversations.get(event.getPlayer().getUniqueId());
        if (talk != null) {
            end(talk, false);
        }
    }

    private NpcSettings settings() {
        return config.settings().npc();
    }
}
