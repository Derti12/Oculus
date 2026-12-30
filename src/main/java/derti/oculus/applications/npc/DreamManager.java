package derti.oculus.applications.npc;

import derti.oculus.applications.guard.GuardManager;
import derti.oculus.applications.mycelium.MyceliumManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.MyceliumSettings;
import derti.oculus.config.NightmareSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.config.Text;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.implant.ImplantManager;
import io.papermc.paper.event.player.PlayerDeepSleepEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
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
 * Who carries the mycelium dreams, the further it has grown, the more often; who has an implant has a nightmare now
 * and then. It begins when the player gets out of bed, so it does not hold up the night for the others, and afterwards
 * they have a thought about it.
 */
public final class DreamManager implements Listener {

    private enum Kind { MYCELIUM, IMPLANT }

    /** Ticks after waking up; the line above the hotbar fades after two seconds, so it is sent again. */
    private static final int[] THINKS = {16, 56};
    /** How long the squeal of the nightmare stays in the ears. */
    private static final int RINGS = 12;
    /** Ticks somebody who sleeps deeply still waits for the morning. */
    private static final long PATIENCE = 12L;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final MyceliumManager mycelium;
    private final ImplantManager implants;
    private final NpcManager npcs;
    private final ResourcePackTracker packs;
    private final SkinLibrary skins;
    private final ActionBar actionBar;
    private final GuardManager guards;
    private final @Nullable CameraPackets packets = CameraPackets.create();
    private final NamespacedKey seenKey;
    private final NamespacedKey nightmaresKey;
    private final NamespacedKey nightKey;
    private final Map<UUID, Vision> dreams = new HashMap<>();
    /** Those who will dream as soon as they wake up. */
    private final Map<UUID, Kind> asleep = new HashMap<>();
    /** Something has interrupted them; they end with the next tick. */
    private final Set<UUID> interrupted = new HashSet<>();
    private Consumer<Player> onOver = player -> { };

    public DreamManager(JavaPlugin plugin, ConfigManager config, MyceliumManager mycelium, ImplantManager implants, NpcManager npcs,
                        ResourcePackTracker packs, SkinLibrary skins, ActionBar actionBar, GuardManager guards) {
        this.plugin = plugin;
        this.config = config;
        this.mycelium = mycelium;
        this.implants = implants;
        this.npcs = npcs;
        this.packs = packs;
        this.skins = skins;
        this.actionBar = actionBar;
        this.guards = guards;
        seenKey = new NamespacedKey(plugin, "dreams");
        nightmaresKey = new NamespacedKey(plugin, "nightmares");
        nightKey = new NamespacedKey(plugin, "dream_night");
    }

    /** What happens after a dream of the mycelium that was not broken off by leaving the server. */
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
        List.copyOf(dreams.values()).forEach(dream -> end(dream, true, false));
    }

    private void tick() {
        for (Vision dream : List.copyOf(dreams.values())) {
            Player player = dream.player();
            if (interrupted.contains(player.getUniqueId()) || guards.isDetained(player) || guards.isStunned(player)) {
                end(dream, true, false);
            } else if (!dream.tick()) {
                end(dream, true, true);
            }
        }
    }

    /** @param peaceful nothing in the world has woken them up */
    private void end(Vision dream, boolean connected, boolean peaceful) {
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
        if (connected && dream instanceof Dream) {
            onOver.accept(player);
        }
        if (connected && peaceful) {
            think(player, dream instanceof Dream ? settings().dream().thoughts() : nightmare().thoughts());
            if (dream instanceof Nightmare before && before.rings()) {
                ring(player);
            }
        }
    }

    private void think(Player player, List<String> thoughts) {
        if (thoughts.isEmpty()) {
            return;
        }
        Component thought = Text.parse(thoughts.get(ThreadLocalRandom.current().nextInt(thoughts.size())));
        for (int ticks : THINKS) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && !player.isDead()) {
                    actionBar.send(player, thought);
                }
            }, ticks);
        }
    }

    private void ring(Player player) {
        SoundSpec squeal = nightmare().sound("squeal");
        if (squeal == null) {
            return;
        }
        for (int i = 0; i < RINGS; i += 2) {
            SoundSpec quieter = new SoundSpec(squeal.key(), squeal.source(), squeal.volume() * (1 - i / (float) RINGS), squeal.pitch());
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    quieter.play(player);
                }
            }, i + 1L);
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
        Kind kind = last != null && last == night ? null : choose(player);
        if (kind == null) {
            return;
        }
        player.getPersistentDataContainer().set(nightKey, PersistentDataType.LONG, night);
        skins.wear(Conversation.skin(player)); // it may have to be downloaded
        asleep.put(id, kind);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (asleep.containsKey(id) && player.isOnline() && player.isSleeping()) { // the others do not let the night end
                player.wakeup(false);
            }
        }, PATIENCE);
    }

    /** Both ask for this night on their own; when both get it, chance decides. */
    private @Nullable Kind choose(Player player) {
        UUID id = player.getUniqueId();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<Kind> kinds = new ArrayList<>();
        if (mycelium.dreams(id) && possible(player, Kind.MYCELIUM) && random.nextDouble(100) < settings().dream().chance(mycelium.percent(id))) {
            kinds.add(Kind.MYCELIUM);
        }
        if (implants.hasImplant(id) && !implants.isActivationPending(id) && possible(player, Kind.IMPLANT) && random.nextDouble(100) < nightmare().chance()) {
            kinds.add(Kind.IMPLANT);
        }
        return kinds.isEmpty() ? null : kinds.get(random.nextInt(kinds.size()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnterBed(PlayerBedEnterEvent event) {
        asleep.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLeaveBed(PlayerBedLeaveEvent event) {
        Player player = event.getPlayer();
        Kind kind = asleep.remove(player.getUniqueId());
        if (kind == null) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> { // now the player is still in it
            if (player.isOnline() && player.getNoDamageTicks() == 0) {
                begin(player, kind);
            }
        });
    }

    /** For an admin who wants to see it: at once, wherever the player is. @return false when that is not possible now */
    public boolean show(Player player) {
        return show(player, Kind.MYCELIUM);
    }

    /** The nightmare of those with an implant, also to somebody without one. */
    public boolean showNightmare(Player player) {
        return show(player, Kind.IMPLANT);
    }

    private boolean show(Player player, Kind kind) {
        return !player.isSleeping() && ((Entity) player).isOnGround() && begin(player, kind);
    }

    private boolean possible(Player player, Kind kind) {
        boolean wanted = kind == Kind.IMPLANT ? nightmare().enabled() : settings().dream().enabled() && !settings().dream().talks().isEmpty();
        return packets != null && wanted && packs.hasOculusPack(player)
                && player.getGameMode() != GameMode.SPECTATOR && !player.isDead() && !player.isInsideVehicle()
                && !guards.isDetained(player) && !guards.isStunned(player) && !npcs.talks(player) && !dreams.containsKey(player.getUniqueId());
    }

    private boolean begin(Player player, Kind kind) {
        if (!possible(player, kind) || packets == null) {
            return false;
        }
        double letters = config.settings().npc().lettersPerSecond();
        String hint = config.settings().npc().hint();
        if (kind == Kind.IMPLANT) {
            dreams.put(player.getUniqueId(), new Nightmare(plugin, player, nightmare(), turn(player, nightmaresKey, nightmare().talks()), letters, hint, skins, actionBar, packets));
        } else {
            dreams.put(player.getUniqueId(), new Dream(plugin, player, settings(), Objects.requireNonNull(turn(player, seenKey, settings().dream().talks())),
                    letters, hint, skins, actionBar, packets));
        }
        return true;
    }

    /** All of them in their order, and from the beginning again. */
    private static MyceliumSettings.@Nullable Talk turn(Player player, NamespacedKey key, List<MyceliumSettings.Talk> talks) {
        if (talks.isEmpty()) {
            return null;
        }
        int seen = player.getPersistentDataContainer().getOrDefault(key, PersistentDataType.INTEGER, 0);
        player.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, seen + 1);
        return talks.get(seen % talks.size());
    }

    private MyceliumSettings settings() {
        return config.settings().mycelium();
    }

    private NightmareSettings nightmare() {
        return config.settings().nightmare();
    }

    // ── input ────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEntityEvent event) {
        Vision dream = dreams.get(event.getPlayer().getUniqueId());
        if (dream != null) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) {
                dream.click();
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        Vision dream = dreams.get(event.getPlayer().getUniqueId());
        if (dream != null) {
            event.setCancelled(true);
            if (event.getAction().isRightClick() && event.getHand() == EquipmentSlot.HAND) {
                dream.click();
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWheel(PlayerItemHeldEvent event) {
        Vision dream = dreams.get(event.getPlayer().getUniqueId());
        if (dream != null) {
            event.setCancelled(true);
            dream.slot(event.getNewSlot());
        }
    }

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        Vision dream = dreams.get(event.getPlayer().getUniqueId());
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
        Vision dream = dreams.get(event.getPlayer().getUniqueId());
        if (dream != null) {
            end(dream, false, false);
        }
    }
}
