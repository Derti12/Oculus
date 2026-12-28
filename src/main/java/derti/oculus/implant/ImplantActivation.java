package derti.oculus.implant;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.OculusSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.config.Text;
import derti.oculus.hud.ResourcePackTracker;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;
import org.jspecify.annotations.Nullable;

/**
 * Plays the implant activation sequence:
 * <ol>
 *     <li>vision changes: the resource-pack post effect is added (and/or vanilla stand-in effects),
 *         a title is shown and a start sound plays;</li>
 *     <li>after {@code beep.delay-ticks} a short electronic beep plays;</li>
 *     <li>after {@code duration-ticks} only Oculus' own post effect is removed, activation is
 *         marked complete in players.yml and the player is told {@code /oculus} is available.</li>
 * </ol>
 * A sequence is a handful of one-shot delayed tasks, kept per player only while it runs, so
 * there is no permanent per-player task. Starting again cancels the previous run; quitting,
 * removing the implant or disabling the plugin cancels it and removes the post effect. An
 * unfinished activation stays pending in players.yml and is replayed on the next join.
 */
public final class ImplantActivation {

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final ImplantManager implants;
    private final ResourcePackTracker packs;
    private final Map<UUID, Running> running = new HashMap<>();
    private Consumer<Player> finished = player -> { };

    public ImplantActivation(JavaPlugin plugin, ConfigManager config, Messages messages, ImplantManager implants,
                             ResourcePackTracker packs) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.implants = implants;
        this.packs = packs;
    }

    /** @param action runs when the implant of a player has started */
    public void onFinished(Consumer<Player> action) {
        finished = action;
    }

    /** Starts (or restarts) the sequence after {@code delayTicks}. */
    public void start(Player player, long delayTicks) {
        cancel(player);
        OculusSettings.Implant settings = config.settings().implant();
        Running run = new Running();
        running.put(player.getUniqueId(), run);

        // Whether the pack is loaded is decided when the sequence begins: by then a pack sent on
        // join has usually finished loading.
        run.schedule(delayTicks, () -> begin(player, settings, run));
        for (int i = 0; i < settings.beepRepeat(); i++) {
            run.schedule(delayTicks + settings.beepDelayTicks() + (long) i * settings.beepIntervalTicks(),
                    () -> play(player, settings.beepSound()));
        }
        run.schedule(delayTicks + settings.durationTicks(), () -> finish(player, settings));
    }

    /** Stops a running sequence for this player and removes Oculus' post effect. */
    public void cancel(Player player) {
        Running run = running.remove(player.getUniqueId());
        if (run != null) {
            run.cancelTasks();
            removePostEffect(player, run.postEffect);
        }
    }

    /** Cancels every sequence; used on plugin disable. Pending activations replay on next join. */
    public void cancelAll() {
        for (UUID id : List.copyOf(running.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            Running run = running.remove(id);
            run.cancelTasks();
            if (player != null) {
                removePostEffect(player, run.postEffect);
            }
        }
    }

    /**
     * Removes a stale Oculus post effect left on a player (for example after a crash during
     * activation). Touches only the configured Oculus id.
     */
    public void cleanupStaleEffect(Player player) {
        if (!running.containsKey(player.getUniqueId())) {
            removePostEffect(player, config.settings().implant().postEffect());
        }
    }

    private void begin(Player player, OculusSettings.Implant settings, Running run) {
        boolean hasPack = packs.hasOculusPack(player);
        if (hasPack && settings.postEffect() != null) {
            // Remembered per run, so a reload mid-sequence still removes exactly what was added.
            run.postEffect = settings.postEffect();
            player.postEffects().add(run.postEffect);
        }
        boolean fallback = switch (settings.fallbackMode()) {
            case ALWAYS -> true;
            case NEVER -> false;
            case AUTO -> !hasPack;
        };
        if (fallback) {
            for (OculusSettings.EffectSpec effect : settings.fallbackEffects()) {
                // ambient, no particles, no HUD icon: a pure visual filter that expires on its own.
                player.addPotionEffect(new PotionEffect(effect.type(), settings.durationTicks(), effect.amplifier(),
                        true, false, false));
            }
        }
        OculusSettings.TitleSpec title = settings.title();
        if (title != null) {
            player.showTitle(Title.title(
                    Text.parse(title.title()),
                    Text.parse(title.subtitle()),
                    Title.Times.times(ticks(title.fadeIn()), ticks(title.stay()), ticks(title.fadeOut()))));
        }
        play(player, settings.startSound());
    }

    private void finish(Player player, OculusSettings.Implant settings) {
        Running run = running.remove(player.getUniqueId());
        if (run == null) {
            return;
        }
        run.cancelTasks(); // drops beeps that were configured to run past the end
        removePostEffect(player, run.postEffect);
        implants.completeActivation(player.getUniqueId());
        play(player, settings.completeSound());
        messages.send(player, "implant-activated");
        finished.accept(player);
    }

    private static void removePostEffect(Player player, @Nullable Key postEffect) {
        if (postEffect != null) {
            player.postEffects().remove(postEffect);
        }
    }

    private static void play(Player player, @Nullable SoundSpec sound) {
        if (sound != null) {
            sound.play(player);
        }
    }

    private static Duration ticks(int ticks) {
        return Duration.ofMillis(ticks * 50L);
    }

    /** Tasks of one running sequence. */
    private final class Running {

        private @Nullable Key postEffect;
        private final List<BukkitTask> tasks = new ArrayList<>();

        private void schedule(long delayTicks, Runnable action) {
            tasks.add(plugin.getServer().getScheduler().runTaskLater(plugin, action, Math.max(1L, delayTicks)));
        }

        private void cancelTasks() {
            tasks.forEach(BukkitTask::cancel);
            tasks.clear();
        }
    }
}
