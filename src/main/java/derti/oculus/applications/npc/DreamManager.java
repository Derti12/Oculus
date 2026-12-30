package derti.oculus.applications.npc;

import derti.oculus.applications.guard.GuardManager;
import derti.oculus.applications.mycelium.MyceliumManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.MyceliumSettings;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.ResourcePackTracker;
import io.papermc.paper.event.player.PlayerDeepSleepEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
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
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerBedLeaveEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Who carries the mycelium dreams: the further it has grown, the more often. The dream begins when the player wakes
 * up, so it does not hold up the night for the others.
 */
public final class DreamManager implements Listener {

    /** Ticks somebody who sleeps deeply still waits for the morning. */
    private static final long PATIENCE = 12L;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final MyceliumManager mycelium;
    private final NpcManager npcs;
    private final ResourcePackTracker packs;
    private final SkinLibrary skins;
    private final ActionBar actionBar;
    private final GuardManager guards;
    private final @Nullable CameraPackets packets = CameraPackets.create();
    private final NamespacedKey seenKey;
    private final NamespacedKey nightKey;
    private final Map<UUID, Dream> dreams = new HashMap<>();
    /** Beds of those who will dream as soon as they wake up. */
    private final Map<UUID, Location> asleep = new HashMap<>();
    /** Something has interrupted them; they end with the next tick. */
    private final Set<UUID> interrupted = new HashSet<>();
    private Consumer<Player> onOver = player -> { };

    public DreamManager(JavaPlugin plugin, ConfigManager config, MyceliumManager mycelium, NpcManager npcs, ResourcePackTracker packs,
                        SkinLibrary skins, ActionBar actionBar, GuardManager guards) {
        this.plugin = plugin;
        this.config = config;
        this.mycelium = mycelium;
        this.npcs = npcs;
        this.packs = packs;
        this.skins = skins;
        this.actionBar = actionBar;
        this.guards = guards;
        seenKey = new NamespacedKey(plugin, "dreams");
        nightKey = new NamespacedKey(plugin, "dream_night");
    }

    /** What happens after a dream that was not broken off by leaving the server. */
    public void onOver(Consumer<Player> listener) {
        onOver = listener;
    }

    boolean dreaming(Player player) {
        return dreams.containsKey(player.getUniqueId());
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void shutdown() {
        List.copyOf(dreams.values()).forEach(dream -> end(dream, true));
    }

    private void tick() {
        for (Dream dream : List.copyOf(dreams.values())) {
            Player player = dream.player();
            if (interrupted.contains(player.getUniqueId()) || guards.isDetained(player) || guards.isStunned(player) || !dream.tick()) {
                end(dream, true);
            }
        }
    }

    private void end(Dream dream, boolean connected) {
        Player player = dream.player();
        dreams.remove(player.getUniqueId()); // first: the teleport below is ours
        interrupted.remove(player.getUniqueId());
        dream.close(connected);
        // The mouse has turned the player all the time.
        if (connected && !player.isDead() && player.getWorld().equals(dream.stood().getWorld()) && player.getLocation().distanceSquared(dream.stood()) < 1) {
            Location back = player.getLocation();
            back.setRotation(dream.stood().getYaw(), dream.stood().getPitch());
            player.teleport(back);
        }
        if (connected) {
            onOver.accept(player);
        }
    }

    // ── falling asleep ───────────────────────────────────────────

    /** One dream in a night is enough, or whoever cannot sleep through it would dream again and again. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeepSleep(PlayerDeepSleepEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        long night = player.getWorld().getFullTime() / 24_000;
        Long last = player.getPersistentDataContainer().get(nightKey, PersistentDataType.LONG);
        if (last != null && last == night || !possible(player) || !mycelium.dreams(id)
                || ThreadLocalRandom.current().nextDouble(100) >= settings().dream().chance(mycelium.percent(id))) {
            return;
        }
        player.getPersistentDataContainer().set(nightKey, PersistentDataType.LONG, night);
        skins.wear(Conversation.skin(player)); // it may have to be downloaded
        asleep.put(id, player.getLocation());
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (asleep.containsKey(id) && player.isOnline() && player.isSleeping()) { // the others do not let the night end
                player.wakeup(false);
            }
        }, PATIENCE);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnterBed(PlayerBedEnterEvent event) {
        asleep.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLeaveBed(PlayerBedLeaveEvent event) {
        Player player = event.getPlayer();
        if (asleep.remove(player.getUniqueId()) == null) {
            return;
        }
        Location bed = event.getBed().getLocation();
        plugin.getServer().getScheduler().runTask(plugin, () -> { // now the player is still in it
            if (player.isOnline() && player.getNoDamageTicks() == 0) {
                begin(player, bed);
            }
        });
    }

    /** For an admin who wants to see it: at once, wherever the player is. @return false when that is not possible now */
    public boolean show(Player player) {
        return possible(player) && !player.isSleeping() && ((Entity) player).isOnGround() && begin(player, null);
    }

    private boolean possible(Player player) {
        return packets != null && settings().dream().enabled() && !settings().dream().talks().isEmpty() && packs.hasOculusPack(player)
                && player.getGameMode() != GameMode.SPECTATOR && !player.isDead() && !player.isInsideVehicle()
                && !guards.isDetained(player) && !guards.isStunned(player) && !npcs.talks(player) && !dreams.containsKey(player.getUniqueId());
    }

    private boolean begin(Player player, @Nullable Location bed) {
        if (!possible(player) || packets == null) {
            return false;
        }
        List<MyceliumSettings.Talk> talks = settings().dream().talks();
        int seen = player.getPersistentDataContainer().getOrDefault(seenKey, PersistentDataType.INTEGER, 0);
        player.getPersistentDataContainer().set(seenKey, PersistentDataType.INTEGER, seen + 1);
        // All of them in their order, and from the beginning again.
        dreams.put(player.getUniqueId(), new Dream(plugin, player, bed, settings(), talks.get(seen % talks.size()),
                config.settings().npc().lettersPerSecond(), config.settings().npc().hint(), skins, actionBar, packets));
        return true;
    }

    private MyceliumSettings settings() {
        return config.settings().mycelium();
    }

    // ── input ────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEntityEvent event) {
        Dream dream = dreams.get(event.getPlayer().getUniqueId());
        if (dream != null) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) {
                dream.click();
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        Dream dream = dreams.get(event.getPlayer().getUniqueId());
        if (dream != null) {
            event.setCancelled(true);
            if (event.getAction().isRightClick() && event.getHand() == EquipmentSlot.HAND) {
                dream.click();
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWheel(PlayerItemHeldEvent event) {
        Dream dream = dreams.get(event.getPlayer().getUniqueId());
        if (dream != null) {
            event.setCancelled(true);
            dream.slot(event.getNewSlot());
        }
    }

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        Dream dream = dreams.get(event.getPlayer().getUniqueId());
        if (dream != null) {
            dream.input(event.getInput());
        }
    }

    private void deny(Cancellable event, Entity entity) {
        if (dreams.containsKey(entity.getUniqueId())) {
            event.setCancelled(true);
        }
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
        deny(event, event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        deny(event, event.getWhoClicked());
    }

    // ── interruptions ────────────────────────────────────────────

    private void interrupt(Player player) {
        if (dreams.containsKey(player.getUniqueId())) {
            interrupted.add(player.getUniqueId());
        }
    }

    /** Nobody is protected by a dream, and whoever is hit must see it. */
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
        asleep.remove(event.getPlayer().getUniqueId());
        Dream dream = dreams.get(event.getPlayer().getUniqueId());
        if (dream != null) {
            end(dream, false);
        }
    }
}
