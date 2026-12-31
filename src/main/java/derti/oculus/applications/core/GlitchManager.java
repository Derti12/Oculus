package derti.oculus.applications.core;

import derti.oculus.applications.lumy.LumyApp;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.CoreSettings;
import derti.oculus.config.Text;
import derti.oculus.gui.GuiManager;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.implant.AccessGuard;
import derti.oculus.storage.PlayerStorage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.ToDoubleFunction;
import net.kyori.adventure.key.Key;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jspecify.annotations.Nullable;

/**
 * Implant glitches: with low health, in the rain, under a thunderstorm or in the Nether the interface garbles
 * for a moment. Purely visual. Better firmware makes them rarer, and a player can switch them off.
 */
public final class GlitchManager implements Listener {

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final AccessGuard access;
    private final PlayerStorage storage;
    private final ResourcePackTracker packs;
    private final GuiManager gui;
    private final FirmwareManager firmware;
    private final LumyApp lumy;
    private final ActionBar actionBar;
    private final Map<UUID, Long> nextAllowed = new HashMap<>();
    /** Post effects on screen right now. */
    private final Map<UUID, Key> effects = new HashMap<>();
    private @Nullable BukkitTask task;
    /** Makes them more frequent for some. */
    private ToDoubleFunction<UUID> disturbed = id -> 1;

    public GlitchManager(JavaPlugin plugin, ConfigManager config, AccessGuard access, PlayerStorage storage,
                         ResourcePackTracker packs, GuiManager gui, FirmwareManager firmware, LumyApp lumy,
                         ActionBar actionBar) {
        this.actionBar = actionBar;
        this.plugin = plugin;
        this.config = config;
        this.access = access;
        this.storage = storage;
        this.packs = packs;
        this.gui = gui;
        this.firmware = firmware;
        this.lumy = lumy;
    }

    /** @param factor of the usual chance */
    public void disturbed(ToDoubleFunction<UUID> factor) {
        disturbed = factor;
    }

    /** Also used after a reload. */
    public void start() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (settings().enabled()) {
            int interval = settings().checkIntervalTicks();
            task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, interval, interval);
        }
    }

    public void shutdown() {
        for (UUID id : List.copyOf(effects.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null) {
                removeEffect(player);
            }
        }
    }

    private void tick() {
        CoreSettings.Glitch settings = settings();
        long now = System.currentTimeMillis();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            String cause = cause(player, settings);
            if (cause == null || now < nextAllowed.getOrDefault(id, 0L) || access.check(player) != null) {
                continue;
            }
            double chance = settings.chances().getOrDefault(cause, 0.0)
                    * config.settings().core().level(firmware.level(id)).glitchMultiplier() * disturbed.applyAsDouble(id);
            if (ThreadLocalRandom.current().nextDouble() < chance) {
                nextAllowed.put(id, now + settings.cooldownSeconds() * 1000L);
                burst(player, false);
            }
        }
    }

    private static @Nullable String cause(Player player, CoreSettings.Glitch settings) {
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
            return null;
        }
        if (player.getHealth() <= settings.lowHealth()) {
            return "low-health";
        }
        World world = player.getWorld();
        if (world.getEnvironment() == World.Environment.NETHER) {
            return "nether";
        }
        if (world.isThundering() && player.getEyeLocation().getBlock().getLightFromSky() == 15) {
            return "storm";
        }
        return player.isInRain() ? "rain" : null; // under a roof, in snow and in a desert it is dry
    }

    /**
     * One glitch.
     *
     * @param virus caused by the virus: happens even if the player or the config switched
     *              ordinary glitches off, but then without the flickering screen effect
     */
    public void burst(Player player, boolean virus) {
        CoreSettings.Glitch settings = settings();
        boolean off = !settings.enabled() || storage.profile(player.getUniqueId()).glitchesOff();
        if (off && !virus) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (!settings.phrases().isEmpty()) {
            actionBar.send(player, Text.parse(settings.phrases().get(random.nextInt(settings.phrases().size()))));
        }
        if (!settings.sounds().isEmpty()) {
            settings.sounds().get(random.nextInt(settings.sounds().size())).play(player);
        }
        gui.glitch(player, settings.durationTicks());
        if (!off && settings.postEffect() != null && packs.hasOculusPack(player) && !effects.containsKey(player.getUniqueId())) {
            effects.put(player.getUniqueId(), settings.postEffect());
            player.postEffects().add(settings.postEffect());
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> removeEffect(player), settings.durationTicks());
        }
        if (!virus) {
            lumy.react(player, "glitch");
        }
    }

    private void removeEffect(Player player) {
        Key effect = effects.remove(player.getUniqueId());
        if (effect != null) {
            player.postEffects().remove(effect);
        }
    }

    /**
     * An effect left by a crash would otherwise stay on the player. The pause after joining is there
     * because a glitch in the first seconds looks as if a cured virus had come back.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        nextAllowed.merge(event.getPlayer().getUniqueId(),
                System.currentTimeMillis() + settings().cooldownSeconds() * 1000L, Math::max);
        if (settings().postEffect() != null) {
            event.getPlayer().postEffects().remove(settings().postEffect());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        removeEffect(event.getPlayer());
        long now = System.currentTimeMillis();
        nextAllowed.values().removeIf(time -> time < now); // running cooldowns outlive a rejoin
    }

    private CoreSettings.Glitch settings() {
        return config.settings().core().glitch();
    }
}
