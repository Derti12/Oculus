package derti.oculus.applications.npc;

import derti.oculus.applications.guard.GuardManager;
import derti.oculus.applications.mycelium.Infection.Stage;
import derti.oculus.applications.mycelium.MyceliumManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.MyceliumSettings;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.implant.ImplantManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/** Decides when {@link Shadow} comes to whom and what it says; the scenes are written in the config. */
public final class ShadowManager implements Listener {

    /** After a dream or a death it has something to say about it, for so long. */
    private static final long FRESH = 10 * 60_000L;
    /** After a blow the player has other things to do. */
    private static final long PEACE = 15_000L;
    private static final double COMPANY = 32;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final MyceliumManager mycelium;
    private final ImplantManager implants;
    private final NpcManager npcs;
    private final DreamManager dreams;
    private final ResourcePackTracker packs;
    private final GuardManager guards;
    private final BiPredicate<Player, String> lumi;
    private final NamespacedKey seenKey;
    private final Map<UUID, Shadow> shadows = new HashMap<>();
    private final Map<UUID, Long> next = new HashMap<>();
    private final Map<UUID, Long> hits = new HashMap<>();
    private final Map<UUID, Long> dreamt = new HashMap<>();
    private final Map<UUID, Long> died = new HashMap<>();
    private final Map<UUID, String> last = new HashMap<>();

    /** @param lumi says something; false when she cannot */
    public ShadowManager(JavaPlugin plugin, ConfigManager config, MyceliumManager mycelium, ImplantManager implants, NpcManager npcs,
                         DreamManager dreams, ResourcePackTracker packs, GuardManager guards, BiPredicate<Player, String> lumi) {
        this.plugin = plugin;
        this.config = config;
        this.mycelium = mycelium;
        this.implants = implants;
        this.npcs = npcs;
        this.dreams = dreams;
        this.packs = packs;
        this.guards = guards;
        this.lumi = lumi;
        seenKey = new NamespacedKey(plugin, "shadow_seen");
        dreams.onOver(player -> soon(player, dreamt));
    }

    /** Plugin shutdown cancels the tasks. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::visit, 100L, 20L);
    }

    public void shutdown() {
        List.copyOf(shadows.values()).forEach(Shadow::remove);
        shadows.clear();
    }

    private MyceliumSettings settings() {
        return config.settings().mycelium();
    }

    // ── time ─────────────────────────────────────────────────────

    private void tick() {
        for (Shadow shadow : List.copyOf(shadows.values())) {
            Player player = shadow.player();
            if (player.isDead() || busy(player)) {
                shadow.leave();
            }
            Shadow.End end = shadow.tick();
            if (end != Shadow.End.GOING) {
                shadow.remove();
                shadows.remove(player.getUniqueId());
                if (end == Shadow.End.SEEN) {
                    remember(player, shadow.scene().id());
                }
                later(player, end == Shadow.End.SEEN ? 1 : 0.25);
            }
        }
    }

    private void visit() {
        MyceliumSettings.Shadow shadow = settings().shadow();
        if (!shadow.enabled() || shadow.scenes().isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            if (!ready(player)) {
                next.remove(id);
            } else if (!next.containsKey(id)) {
                later(player, 0.5);
            } else if (now >= next.get(id) && !shadows.containsKey(id) && idle(player)) {
                MyceliumSettings.Scene scene = choose(player);
                if (scene == null || !appear(player, scene)) {
                    next.put(id, now + 20_000L); // somewhere else, perhaps
                }
            }
        }
    }

    /** @param part of the usual time */
    private void later(Player player, double part) {
        MyceliumSettings.Shadow shadow = settings().shadow();
        double minutes = shadow.minMinutes() + ThreadLocalRandom.current().nextDouble() * (shadow.maxMinutes() - shadow.minMinutes());
        next.put(player.getUniqueId(), System.currentTimeMillis() + (long) (minutes * part * 60_000));
    }

    /** It comes within a few minutes to talk about it. */
    private void soon(Player player, Map<UUID, Long> what) {
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        what.put(id, now);
        next.computeIfPresent(id, (key, at) -> Math.min(at, now + ThreadLocalRandom.current().nextLong(60_000, 180_000)));
    }

    // ── whether it may come ──────────────────────────────────────

    /** The mycelium is awake in them and they can see it. */
    private boolean ready(Player player) {
        UUID id = player.getUniqueId();
        return mycelium.dreams(id) && mycelium.stage(id).atLeast(Stage.SIGNS) && packs.hasOculusPack(player);
    }

    private boolean busy(Player player) {
        return player.getGameMode() == GameMode.SPECTATOR || guards.isDetained(player) || guards.isStunned(player) || npcs.talks(player)
                || dreams.dreaming(player) || player.isSleeping();
    }

    private boolean idle(Player player) {
        return !busy(player) && !player.isDead() && player.getGameMode() != GameMode.CREATIVE && !player.isInsideVehicle() && !player.isGliding()
                && !player.isInWater() && ((Entity) player).isOnGround() && player.getOpenInventory().getTopInventory().getType() == InventoryType.CRAFTING
                && System.currentTimeMillis() - hits.getOrDefault(player.getUniqueId(), 0L) > PEACE;
    }

    /** For an admin. @param id of a scene, null: whichever fits @return false when that is not possible now */
    public boolean show(Player player, @Nullable String id) {
        List<MyceliumSettings.Scene> scenes = settings().shadow().scenes();
        MyceliumSettings.Scene scene = id == null ? choose(player) : scenes.stream().filter(each -> each.id().equalsIgnoreCase(id)).findFirst().orElse(null);
        if (scene == null && id == null && !scenes.isEmpty()) {
            scene = scenes.getFirst();
        }
        return scene != null && settings().enabled() && packs.hasOculusPack(player) && !busy(player) && !player.isDead()
                && !shadows.containsKey(player.getUniqueId()) && appear(player, scene);
    }

    public List<String> scenes() {
        return settings().shadow().scenes().stream().map(MyceliumSettings.Scene::id).toList();
    }

    private boolean appear(Player player, MyceliumSettings.Scene scene) {
        Location place = Shadow.place(player);
        if (place == null) {
            return false;
        }
        shadows.put(player.getUniqueId(), new Shadow(plugin, player, place, settings(), scene, config.settings().npc().lettersPerSecond(), lumi));
        return true;
    }

    // ── which scene ──────────────────────────────────────────────

    private MyceliumSettings.@Nullable Scene choose(Player player) {
        List<MyceliumSettings.Scene> fit = settings().shadow().scenes().stream()
                .filter(scene -> fits(scene.when(), condition -> holds(player, condition))).toList();
        return choose(fit, seen(player), last.get(player.getUniqueId()), ThreadLocalRandom.current().nextInt(1 << 20));
    }

    /**
     * First those the player has not seen, in the order of the config, but what has just happened comes before all; then
     * any of those that may be repeated.
     */
    static MyceliumSettings.@Nullable Scene choose(List<MyceliumSettings.Scene> fit, Set<String> seen, @Nullable String last, int random) {
        List<MyceliumSettings.Scene> unseen = fit.stream().filter(scene -> !seen.contains(scene.id())).toList();
        if (!unseen.isEmpty()) {
            return unseen.stream().filter(scene -> scene.when().contains("death") || scene.when().contains("dream")).findFirst().orElse(unseen.getFirst());
        }
        List<MyceliumSettings.Scene> again = new ArrayList<>(fit.stream().filter(scene -> !scene.once()).toList());
        if (again.size() > 1) {
            again.removeIf(scene -> scene.id().equals(last));
        }
        return again.isEmpty() ? null : again.get(Math.floorMod(random, again.size()));
    }

    static boolean fits(List<String> when, Predicate<String> holds) {
        return when.stream().allMatch(word -> word.startsWith("!") ? !holds.test(word.substring(1)) : holds.test(word));
    }

    private boolean holds(Player player, String condition) {
        UUID id = player.getUniqueId();
        World world = player.getWorld();
        Location at = player.getLocation();
        boolean overworld = world.getEnvironment() == World.Environment.NORMAL;
        long now = System.currentTimeMillis();
        return switch (condition) {
            case "signs" -> mycelium.stage(id).atLeast(Stage.SIGNS);
            case "bloom" -> mycelium.stage(id).atLeast(Stage.BLOOM);
            case "deep" -> mycelium.stage(id).atLeast(Stage.DEEP);
            case "implant" -> implants.hasImplant(id);
            case "night" -> overworld && world.getTime() >= 13_000 && world.getTime() < 23_000;
            case "rain" -> overworld && world.hasStorm() && at.getBlock().getLightFromSky() > 7;
            case "sun" -> mycelium.sunlit(player);
            case "cave" -> overworld && at.getY() < world.getSeaLevel() && at.getBlock().getLightFromSky() == 0;
            case "forest" -> Arrays.stream(new String[] {"forest", "taiga", "grove", "jungle", "mushroom"})
                    .anyMatch(at.getBlock().getBiome().getKey().getKey()::contains) && overworld;
            case "nether" -> world.getEnvironment() == World.Environment.NETHER;
            case "hurt" -> player.getHealth() < 8;
            case "death" -> now - died.getOrDefault(id, 0L) < FRESH;
            case "dream" -> now - dreamt.getOrDefault(id, 0L) < FRESH;
            case "alone" -> !company(player);
            case "others" -> company(player);
            default -> false;
        };
    }

    private static boolean company(Player player) {
        return player.getLocation().getNearbyPlayers(COMPANY).stream().anyMatch(other -> !other.equals(player) && player.canSee(other));
    }

    private Set<String> seen(Player player) {
        String seen = player.getPersistentDataContainer().getOrDefault(seenKey, PersistentDataType.STRING, "");
        return new LinkedHashSet<>(List.of(seen.split(" ")));
    }

    private void remember(Player player, String id) {
        last.put(player.getUniqueId(), id);
        Set<String> seen = seen(player);
        seen.add(id);
        seen.removeIf(old -> old.isEmpty() || !scenes().contains(old));
        player.getPersistentDataContainer().set(seenKey, PersistentDataType.STRING, String.join(" ", seen));
    }

    // ── interruptions ────────────────────────────────────────────

    private void leave(Player player) {
        Shadow shadow = shadows.get(player.getUniqueId());
        if (shadow != null) {
            shadow.leave();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            hits.put(player.getUniqueId(), System.currentTimeMillis());
            leave(player);
        }
        if (event instanceof EntityDamageByEntityEvent by && by.getDamager() instanceof Player player) {
            hits.put(player.getUniqueId(), System.currentTimeMillis());
            leave(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        soon(event.getEntity(), died);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        leave(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Shadow shadow = shadows.remove(id);
        if (shadow != null) {
            shadow.remove();
        }
        List.of(next, hits, dreamt, died).forEach(times -> times.remove(id));
        last.remove(id);
    }
}
