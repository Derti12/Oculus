package derti.oculus.applications.heat;

import derti.oculus.applications.dossier.NoticeManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.HeatSettings;
import derti.oculus.config.Messages;
import derti.oculus.config.SoundSpec;
import derti.oculus.config.Text;
import derti.oculus.gui.GuiManager;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.HeatHud;
import derti.oculus.implant.AccessGuard;
import derti.oculus.storage.HeatStorage;
import java.time.Duration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.TitlePart;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.MainHand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;
import org.jspecify.annotations.Nullable;

/**
 * Heat of the Nether. The longer a player stays there, the hotter they get; from
 * {@code burn.from-percent} they catch fire from time to time. Fire resistance and leaving the
 * Nether cool them off.
 * <p>
 * With a working implant the player sees a hologram and a gauge right of the hotbar, without one
 * their own thoughts and sweat.
 */
public final class HeatManager implements Listener {

    /** The client shows a loading screen after changing the world. */
    private static final long WARNING_DELAY = 30L;
    private static final long SWEAT_INTERVAL = 2L;
    /** Longer than the second until the next update, so constant flames do not blink. */
    private static final int CONSTANT_FIRE_TICKS = 40;
    /** The slot of the second hand is right of the hotbar for left-handed players. */
    private static final int SECOND_HAND = 30;
    /** One picture of the sweat outlives the next one by far, so a lag does not make it blink. */
    private static final Title.Times SWEAT_TIMES = Title.Times.times(Duration.ZERO, Duration.ofMillis(500), Duration.ZERO);

    private static final class Heat {

        private double exposure;
        private int percent;
        private int sinceBurn;
        private long nextThought;
        private long nextSweat;
        private boolean gaugeShown;
        private boolean flash;
    }

    /** Heat of a player who left the server; it cools off in the meantime. */
    private record Away(double exposure, long since) {
    }

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final AccessGuard access;
    private final GuiManager gui;
    private final NoticeManager notices;
    private final ActionBar actionBar;
    private final HeatStorage storage;
    private final Map<UUID, Heat> players = new HashMap<>();
    private final Map<UUID, Away> away = new HashMap<>();
    /** Next picture of the sweat on the screen. */
    private final Map<UUID, Integer> sweating = new HashMap<>();
    private boolean enabled;

    public HeatManager(JavaPlugin plugin, ConfigManager config, Messages messages, AccessGuard access, GuiManager gui,
                       NoticeManager notices, ActionBar actionBar, HeatStorage storage) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.access = access;
        this.gui = gui;
        this.notices = notices;
        this.actionBar = actionBar;
        this.storage = storage;
        this.enabled = storage.loadEnabled();
    }

    /** Plugin shutdown cancels the tasks. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::animateSweat, SWEAT_INTERVAL, SWEAT_INTERVAL);
    }

    // ── state ────────────────────────────────────────────────────

    public boolean enabled() {
        return enabled;
    }

    /** Switching off also forgets all heat. @return false when nothing changed */
    public boolean enable(boolean on) {
        if (enabled == on) {
            return false;
        }
        enabled = on;
        storage.saveEnabled(on);
        if (!on) {
            players.forEach((id, heat) -> {
                Player player = plugin.getServer().getPlayer(id);
                if (player != null) {
                    hideGauge(player, heat);
                }
            });
            players.clear();
            away.clear();
        }
        return true;
    }

    public int percent(UUID playerId) {
        Heat heat = players.get(playerId);
        return heat == null ? 0 : heat.percent;
    }

    /** Seconds until it gets hotter; 0 when it cannot. */
    public int untilNextStep(UUID playerId) {
        Heat heat = players.get(playerId);
        return settings().untilNextStep(heat == null ? 0 : heat.exposure);
    }

    /** Whether the player is getting hotter right now. */
    public boolean heats(Player player) {
        return enabled && inNether(player) && !player.isDead() && player.getGameMode() != GameMode.SPECTATOR && !resists(player);
    }

    public static boolean resists(Player player) {
        return player.hasPotionEffect(PotionEffectType.FIRE_RESISTANCE);
    }

    public static boolean inNether(Player player) {
        return player.getWorld().getEnvironment() == World.Environment.NETHER;
    }

    // ── heating ──────────────────────────────────────────────────

    private void tick() {
        if (!enabled) {
            return;
        }
        for (Player player : List.copyOf(plugin.getServer().getOnlinePlayers())) {
            if (inNether(player) || players.containsKey(player.getUniqueId())) {
                update(player);
            }
        }
    }

    private void update(Player player) {
        HeatSettings settings = settings();
        UUID id = player.getUniqueId();
        Heat heat = players.computeIfAbsent(id, key -> new Heat());
        boolean heats = heats(player);
        heat.exposure = heats ? Math.min(settings.maxExposure(), heat.exposure + 1) : settings.cooled(heat.exposure, 1);
        int before = heat.percent;
        heat.percent = settings.percent(heat.exposure);

        boolean implant = access.check(player) == null;
        if (player.getGameMode() != GameMode.SPECTATOR && !player.isDead()) {
            if (heat.percent > before) {
                hotter(player, heat, before, implant);
            }
            if (!implant) {
                feel(player, heat, before);
            }
            if (heats) {
                burn(player, heat);
            }
        }
        if (players.get(id) != heat) {
            return; // the fire was deadly
        }
        if (implant) {
            showGauge(player, heat);
        } else {
            hideGauge(player, heat);
        }
        if (heat.exposure <= 0 && !inNether(player)) {
            players.remove(id);
        }
    }

    private void hotter(Player player, Heat heat, int before, boolean implant) {
        int threshold = settings().burn().fromPercent();
        boolean alarm = before < threshold && heat.percent >= threshold;
        if (alarm) {
            heat.sinceBurn = settings().burn().everySeconds(); // the first flame comes at once
        }
        heat.nextThought = 0;
        if (implant) {
            play(player, alarm ? settings().alarmSound() : settings().stepSound());
            if (alarm) {
                notices.show(player, "overheat");
            }
        }
    }

    private void burn(Player player, Heat heat) {
        HeatSettings.Burn burn = settings().burn();
        if (heat.percent < burn.fromPercent() || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        if (heat.percent >= burn.constantPercent()) {
            player.setFireTicks(Math.max(player.getFireTicks(), CONSTANT_FIRE_TICKS));
        }
        if (++heat.sinceBurn <= burn.everySeconds()) {
            return;
        }
        heat.sinceBurn = 1;
        // The flame first: the damage may be deadly, and the respawned player must not burn.
        player.setFireTicks(Math.max(player.getFireTicks(), burn.fireSeconds() * 20));
        double damage = burn.damageAt(heat.percent);
        if (damage > 0) {
            player.damage(damage, DamageSource.builder(DamageType.ON_FIRE).build());
        }
    }

    // ── with an implant ──────────────────────────────────────────

    private void showGauge(Player player, Heat heat) {
        HeatSettings.Gauge gauge = settings().gauge();
        if (!gauge.enabled() || player.getGameMode() == GameMode.SPECTATOR || heat.percent == 0 && !inNether(player)) {
            hideGauge(player, heat);
            return;
        }
        heat.gaugeShown = true;
        heat.flash = !heat.flash && heat.percent >= settings().burn().fromPercent();
        if (gui.packs().hasOculusPack(player)) {
            boolean covered = player.getMainHand() == MainHand.LEFT && !player.getInventory().getItemInOffHand().isEmpty();
            actionBar.background(player, HeatHud.gauge(gui.theme(player), heat.percent,
                    gauge.offset() + (covered ? SECOND_HAND : 0), heat.flash));
            return;
        }
        int lit = heat.percent * HeatHud.CELLS / 100;
        var bar = Component.text();
        for (int i = 1; i <= HeatHud.CELLS; i++) {
            bar.append(Component.text("▮", i <= lit ? HeatHud.color(i) : gui.theme(player).muted()));
        }
        actionBar.background(player, Text.parse(gauge.plain(), Placeholder.component("bar", bar.build()),
                Placeholder.unparsed("heat", Integer.toString(heat.percent))));
    }

    private void hideGauge(Player player, Heat heat) {
        if (heat.gaugeShown) {
            heat.gaugeShown = false;
            actionBar.background(player, Component.empty());
        }
    }

    // ── without an implant ───────────────────────────────────────

    /** Thoughts and sweat. */
    private void feel(Player player, Heat heat, int before) {
        HeatSettings settings = settings();
        long now = System.currentTimeMillis();
        if (heat.percent == 0) {
            if (before > 0) {
                think(player, settings.thoughts().cooled());
            }
            return;
        }
        if (heats(player) && now >= heat.nextThought) {
            heat.nextThought = now + settings.thoughts().everySeconds() * 1000L;
            think(player, heat.percent >= settings.burn().fromPercent() ? settings.thoughts().burning() : settings.thoughts().warm());
        }
        if (!settings.sweat().enabled() || now < heat.nextSweat || sweating.containsKey(player.getUniqueId())) {
            return;
        }
        long run = HeatHud.FRAMES * SWEAT_INTERVAL * 50L;
        heat.nextSweat = now + run + settings.sweat().pauseMillis(heat.percent);
        boolean pack = gui.packs().hasOculusPack(player);
        if (pack) {
            player.sendTitlePart(TitlePart.TIMES, SWEAT_TIMES);
            player.sendTitlePart(TitlePart.SUBTITLE, Component.empty());
            sweating.put(player.getUniqueId(), 0);
        }
        drip(player, !pack);
    }

    private void think(Player player, List<String> thoughts) {
        if (!thoughts.isEmpty()) {
            actionBar.send(player, Text.parse(thoughts.get(ThreadLocalRandom.current().nextInt(thoughts.size()))));
        }
    }

    /** Real drops from the forehead, seen by everybody near. */
    private void drip(Player player, boolean self) {
        Location forehead = player.getEyeLocation();
        forehead.setPitch(0);
        forehead.add(forehead.getDirection().multiply(0.35)).add(0, 0.12, 0);
        if (self) {
            drip(player, forehead);
        }
        if (!player.isInvisible() && !player.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            player.getTrackedBy().forEach(viewer -> drip(viewer, forehead));
        }
    }

    private static void drip(Player viewer, Location at) {
        viewer.spawnParticle(Particle.FALLING_WATER, at, 3, 0.14, 0.03, 0.14, 0);
    }

    private void animateSweat() {
        for (Iterator<Map.Entry<UUID, Integer>> all = sweating.entrySet().iterator(); all.hasNext(); ) {
            Map.Entry<UUID, Integer> entry = all.next();
            Player player = plugin.getServer().getPlayer(entry.getKey());
            if (player == null) {
                all.remove();
                continue;
            }
            player.sendTitlePart(TitlePart.TITLE, HeatHud.sweat(entry.getValue()));
            entry.setValue(entry.getValue() + 1);
            if (entry.getValue() >= HeatHud.FRAMES) {
                // The last picture is empty; titles of others get the usual times back.
                player.sendTitlePart(TitlePart.TIMES, Title.DEFAULT_TIMES);
                all.remove();
            }
        }
    }

    // ── events ───────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        if (enabled && inNether(event.getPlayer())) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> warn(event.getPlayer()), WARNING_DELAY);
        }
    }

    private void warn(Player player) {
        if (!enabled || !player.isOnline() || !inNether(player) || player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        play(player, settings().warningSound());
        if (access.check(player) != null || !notices.show(player, "nether")) {
            messages.actionBar(player, "netherheat-warning");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Heat heat = players.remove(event.getEntity().getUniqueId());
        if (heat != null) {
            hideGauge(event.getEntity(), heat);
        }
    }

    /** Leaving the server is not a quicker way to cool off than leaving the Nether. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        sweating.remove(id);
        away.values().removeIf(left -> exposure(left) <= 0);
        Heat heat = players.remove(id);
        if (heat != null && heat.exposure > 0) {
            away.put(id, new Away(heat.exposure, System.currentTimeMillis()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Away left = away.remove(event.getPlayer().getUniqueId());
        if (left != null && exposure(left) > 0) {
            Heat heat = new Heat();
            heat.exposure = exposure(left);
            heat.percent = settings().percent(heat.exposure);
            players.put(event.getPlayer().getUniqueId(), heat);
        }
    }

    private double exposure(Away left) {
        return settings().cooled(left.exposure(), (System.currentTimeMillis() - left.since()) / 1000.0);
    }

    private HeatSettings settings() {
        return config.settings().heat();
    }

    private static void play(Player player, @Nullable SoundSpec sound) {
        if (sound != null) {
            sound.play(player);
        }
    }
}
