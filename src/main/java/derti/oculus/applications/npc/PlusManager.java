package derti.oculus.applications.npc;

import derti.oculus.applications.guard.GuardManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.OculusMenu;
import derti.oculus.gui.Projector;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.implant.ImplantManager;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/** Oculus+: whoever opens Oculus or the window of the mycelium by the command does it with a hand at the temple and sees themselves beside the window. */
public final class PlusManager implements Listener, Projector {

    /** Ways to turn when there is no room ahead. */
    private static final float[] TURNS = {0, 30, -30, 60, -60, 90, -90, 135, -135, 180};

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final GuiManager gui;
    private final ImplantManager implants;
    private final NpcManager npcs;
    private final ResourcePackTracker packs;
    private final SkinLibrary skins;
    private final ActionBar actionBar;
    private final GuardManager guards;
    private final @Nullable CameraPackets packets = CameraPackets.create();
    private final @Nullable PosePackets poses = PosePackets.create();
    private final Map<UUID, PlusScene> scenes = new HashMap<>();
    /** Something has interrupted them; they end with the next tick. */
    private final Set<UUID> interrupted = new HashSet<>();

    /** A way to turn, and from how far the player can be seen then. */
    private record Room(float yaw, PlusPath.Shot shot) {
    }

    public PlusManager(JavaPlugin plugin, ConfigManager config, GuiManager gui, ImplantManager implants, NpcManager npcs,
                       ResourcePackTracker packs, SkinLibrary skins, ActionBar actionBar, GuardManager guards) {
        this.plugin = plugin;
        this.config = config;
        this.gui = gui;
        this.implants = implants;
        this.npcs = npcs;
        this.packs = packs;
        this.skins = skins;
        this.actionBar = actionBar;
        this.guards = guards;
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        npcs.busy(player -> scenes.containsKey(player.getUniqueId()));
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        plugin.getServer().getOnlinePlayers().forEach(this::prepare);
    }

    private void tick() {
        for (PlusScene scene : List.copyOf(scenes.values())) {
            Player player = scene.player();
            if (interrupted.contains(player.getUniqueId()) || guards.isDetained(player) || guards.isStunned(player) || !scene.tick()) {
                end(scene, true);
            }
        }
    }

    /** @param connected false when the player is leaving the server */
    private void end(PlusScene scene, boolean connected) {
        Player player = scene.player();
        scenes.remove(player.getUniqueId()); // first: the teleport below is ours
        interrupted.remove(player.getUniqueId());
        scene.close(connected);
        if (!connected) {
            return;
        }
        // The client thinks that the player looks where the mouse was moved before the window was there.
        if (!player.isDead() && player.getWorld().equals(scene.stood().getWorld()) && player.getLocation().distanceSquared(scene.stood()) < 1) {
            Location back = player.getLocation();
            back.setRotation(scene.stood().getYaw(), scene.stood().getPitch());
            player.teleport(back);
        }
        if (plugin.isEnabled()) {
            scene.afterwards().forEach(Runnable::run);
        }
    }

    // ── windows ──────────────────────────────────────────────────

    @Override
    public boolean possible(Player player) {
        return packets != null && config.settings().boot().plus().enabled() && packs.hasOculusPack(player)
                && player.getGameMode() != GameMode.SPECTATOR && !player.isDead() && !player.isSleeping() && !player.isInsideVehicle()
                && !player.isGliding() && !player.isSwimming() && !player.isInWater() && ((Entity) player).isOnGround()
                && player.getNoDamageTicks() <= player.getMaximumNoDamageTicks() / 2
                && !guards.isDetained(player) && !guards.isStunned(player) && !npcs.talks(player) && room(player) != null;
    }

    private static @Nullable Room room(Player player) {
        Location place = player.getLocation();
        for (PlusPath.Shot shot : PlusPath.Shot.values()) {
            for (float turn : TURNS) {
                Location turned = place.clone();
                turned.setRotation(Location.normalizeYaw(place.getYaw() + turn), 0);
                if (PlusScene.fits(turned, shot)) {
                    return new Room(turned.getYaw(), shot);
                }
            }
        }
        return null;
    }

    @Override
    public void begin(Player player, OculusMenu menu) {
        Room room = room(player);
        if (room != null && packets != null) {
            scenes.put(player.getUniqueId(), new PlusScene(plugin, player, menu, room.yaw(), room.shot(), gui, skins, actionBar, packets, packs, poses));
        }
    }

    @Override
    public boolean playing(Player player) {
        return scenes.containsKey(player.getUniqueId());
    }

    @Override
    public void hide(Player player, Runnable after) {
        PlusScene scene = scenes.get(player.getUniqueId());
        if (scene == null) {
            after.run();
        } else {
            scene.leave(after);
        }
    }

    @Override
    public void clear() {
        List.copyOf(scenes.values()).forEach(scene -> end(scene, true));
    }

    // ── input ────────────────────────────────────────────────────

    /** The picture of the skin may have to be downloaded, and nobody wants to wait for that later. */
    private void prepare(Player player) {
        if (config.settings().boot().plus().enabled() && (implants.hasImplant(player.getUniqueId()) || gui.hasMycelium(player))) {
            skins.wear(Conversation.skin(player));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        prepare(event.getPlayer());
    }

    private void deny(Cancellable event, Entity entity) {
        if (scenes.containsKey(entity.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEntityEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWheel(PlayerItemHeldEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        deny(event, event.getPlayer());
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
        deny(event, event.getWhoClicked()); // windows of Oculus answer all the same
        PlusScene scene = scenes.get(event.getWhoClicked().getUniqueId());
        if (scene != null && GuiManager.menuOf(event.getView()) != null && event.getClickedInventory() == event.getView().getTopInventory()) {
            scene.clicked(event.getSlot());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        deny(event, event.getWhoClicked());
    }

    // ── interruptions ────────────────────────────────────────────

    private void interrupt(Player player) {
        if (scenes.containsKey(player.getUniqueId())) {
            interrupted.add(player.getUniqueId());
        }
    }

    /** Somebody else has opened something: the player must see it. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player && GuiManager.menuOf(event.getView()) == null) {
            interrupt(player);
        }
    }

    /** Nobody is protected by it, and whoever is hit must see it. */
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
        interrupt(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        interrupt(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        PlusScene scene = scenes.get(event.getPlayer().getUniqueId());
        if (scene != null) {
            end(scene, false);
        }
    }
}
