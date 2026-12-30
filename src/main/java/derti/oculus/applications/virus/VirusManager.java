package derti.oculus.applications.virus;

import derti.oculus.applications.core.GlitchManager;
import derti.oculus.applications.lumy.LumyApp;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.Text;
import derti.oculus.config.VirusSettings;
import derti.oculus.gui.GuiManager;
import derti.oculus.hud.HudPlates;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.implant.AccessGuard;
import derti.oculus.implant.ImplantManager;
import derti.oculus.storage.PlayerProfile;
import derti.oculus.storage.PlayerStorage;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.util.TriState;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * The implant virus. It only touches the interface: glitches, false errors, applications that
 * fail to start, a garbled navigator. Caught from spoiled food, from staying in fire too long, or
 * given by an admin; removed by a mechanic ({@link MechanicManager}) or an admin.
 */
public final class VirusManager implements Listener {

    /** Integrity right after catching the virus and the lowest it falls to, in percent. */
    private static final int START_INTEGRITY = 75;
    private static final int MIN_INTEGRITY = 7;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final AccessGuard access;
    private final ImplantManager implants;
    private final PlayerStorage storage;
    private final ResourcePackTracker packs;
    private final GuiManager gui;
    private final GlitchManager glitches;
    private final LumyApp lumy;
    /** Seconds in fire not yet cooled off. */
    private final Map<UUID, Double> heat = new HashMap<>();
    private final Map<UUID, Long> nextSymptom = new HashMap<>();
    private Consumer<Player> cured = player -> { };
    private Consumer<UUID> cleaned = id -> { };

    public VirusManager(JavaPlugin plugin, ConfigManager config, Messages messages, AccessGuard access,
                        ImplantManager implants, PlayerStorage storage, ResourcePackTracker packs, GuiManager gui,
                        GlitchManager glitches, LumyApp lumy) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.access = access;
        this.implants = implants;
        this.storage = storage;
        this.packs = packs;
        this.gui = gui;
        this.glitches = glitches;
        this.lumy = lumy;
    }

    /** @param action runs when an online player's implant was cured */
    public void onCured(Consumer<Player> action) {
        cured = action;
    }

    /** @param action runs when an implant was cured, also for a player who is not here */
    public void onCleaned(Consumer<UUID> action) {
        cleaned = action;
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    // ── state ────────────────────────────────────────────────────

    public boolean infected(UUID playerId) {
        return storage.profile(playerId).infectedAt() > 0L;
    }

    /** Percent; 100 when healthy, falling with time while infected. */
    public int integrity(UUID playerId) {
        long since = storage.profile(playerId).infectedAt();
        if (since <= 0L) {
            return 100;
        }
        double part = Math.clamp((System.currentTimeMillis() - since) / (settings().worsenMinutes() * 60_000.0), 0.0, 1.0);
        return (int) Math.round(START_INTEGRITY - (START_INTEGRITY - MIN_INTEGRITY) * part);
    }

    /** 0..1: how close the implant is to overheating. */
    public double heat(UUID playerId) {
        return Math.min(1.0, heat.getOrDefault(playerId, 0.0) / settings().fireSeconds());
    }

    /** @return false when there is no implant or it is infected already */
    public boolean infect(UUID playerId) {
        if (implants.implant(playerId).isEmpty() || infected(playerId)) {
            return false;
        }
        storage.updateProfile(playerId, profile -> profile.infectedAt(System.currentTimeMillis()));
        Player player = plugin.getServer().getPlayer(playerId);
        if (player != null) {
            scheduleSymptom(player);
            showError(player);
            glitches.burst(player, true);
            messages.send(player, "virus-infected");
            lumy.react(player, "infected");
        }
        return true;
    }

    /** @return false when there was nothing to cure */
    public boolean cure(UUID playerId) {
        if (!infected(playerId)) {
            return false;
        }
        long immuneUntil = System.currentTimeMillis() + settings().immunityMinutes() * 60_000L;
        storage.updateProfile(playerId, profile -> {
            profile.infectedAt(0L);
            profile.immuneUntil(immuneUntil);
        });
        nextSymptom.remove(playerId);
        heat.remove(playerId);
        Player player = plugin.getServer().getPlayer(playerId);
        if (player != null) {
            messages.send(player, "virus-cured");
            lumy.react(player, "cured");
            cured.accept(player);
        }
        cleaned.accept(playerId);
        return true;
    }

    // ── catching it ──────────────────────────────────────────────

    private void tick() {
        long now = System.currentTimeMillis();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            warm(player);
            if (settings().enabled() && infected(id) && access.check(player) == null && !player.isDead()) {
                Long next = nextSymptom.get(id);
                if (next == null) {
                    scheduleSymptom(player);
                } else if (now >= next) {
                    scheduleSymptom(player);
                    symptom(player);
                }
            }
        }
    }

    private void warm(Player player) {
        UUID id = player.getUniqueId();
        double before = heat.getOrDefault(id, 0.0);
        boolean burning = !player.isDead() && player.getGameMode() != GameMode.CREATIVE
                && player.getGameMode() != GameMode.SPECTATOR
                && (player.getFireTicks() > 0 || player.isInLava() || player.getVisualFire() == TriState.TRUE);
        double after = Math.clamp(burning ? before + 1 : before - settings().coolPerSecond(), 0.0, settings().fireSeconds());
        if (after <= 0) {
            heat.remove(id);
            return;
        }
        heat.put(id, after);
        if (burning && after >= settings().fireSeconds()) {
            catchNaturally(player, "virus-from-fire");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent event) {
        double chance = settings().food().getOrDefault(event.getItem().getType(), 0.0);
        if (chance > 0 && ThreadLocalRandom.current().nextDouble() < chance) {
            catchNaturally(event.getPlayer(), "virus-from-food");
        }
    }

    private void catchNaturally(Player player, String message) {
        UUID id = player.getUniqueId();
        if (settings().enabled() && storage.profile(id).immuneUntil() <= System.currentTimeMillis()
                && access.check(player) == null && infect(id)) {
            messages.send(player, message);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        heat.remove(event.getEntity().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        heat.remove(event.getPlayer().getUniqueId());
        nextSymptom.remove(event.getPlayer().getUniqueId());
    }

    // ── symptoms ─────────────────────────────────────────────────

    /** The worse the implant, the sooner the next symptom. */
    private void scheduleSymptom(Player player) {
        double health = Math.clamp((integrity(player.getUniqueId()) - MIN_INTEGRITY)
                / (double) (START_INTEGRITY - MIN_INTEGRITY), 0.0, 1.0);
        double seconds = settings().minInterval() + (settings().maxInterval() - settings().minInterval()) * health;
        seconds *= ThreadLocalRandom.current().nextDouble(0.7, 1.3);
        nextSymptom.put(player.getUniqueId(), System.currentTimeMillis() + (long) (seconds * 1000));
    }

    private void symptom(Player player) {
        glitches.burst(player, true);
        if (ThreadLocalRandom.current().nextInt(3) == 0) {
            showError(player);
        }
        lumy.react(player, "virus");
    }

    /** A false error in the middle of the screen. */
    private void showError(Player player) {
        List<String> errors = settings().errors();
        Component text = errors.isEmpty() ? Component.empty()
                : Text.parse(errors.get(ThreadLocalRandom.current().nextInt(errors.size())));
        Component title = packs.hasOculusPack(player) ? HudPlates.error() : Text.parse(messages.raw("virus-error-title"));
        player.showTitle(Title.title(title, text,
                Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(1600), Duration.ofMillis(200))));
        if (!settings().errorSounds().isEmpty()) {
            settings().errorSounds().get(ThreadLocalRandom.current().nextInt(settings().errorSounds().size())).play(player);
        }
    }

    /** Called when an application is opened. @return true if the virus stopped it; trying again may work */
    public boolean blocksLaunch(Player player) {
        if (!active(player) || ThreadLocalRandom.current().nextDouble() >= settings().appErrorChance()) {
            return false;
        }
        gui.glitch(player, 12);
        gui.play(player, gui.settings().gui().denySound());
        messages.send(player, "virus-app-error", Placeholder.unparsed("code",
                "0x" + Integer.toHexString(ThreadLocalRandom.current().nextInt(0x1000, 0x10000)).toUpperCase()));
        return true;
    }

    /** Whether the navigator should show nonsense right now. */
    public boolean garbles(Player player) {
        return active(player) && ThreadLocalRandom.current().nextInt(100) < 25;
    }

    private boolean active(Player player) {
        return settings().enabled() && infected(player.getUniqueId());
    }

    /** Forgets everything about the implant's health, e.g. when the implant is taken out. */
    public void clear(UUID playerId) {
        PlayerProfile profile = storage.profile(playerId);
        if (profile.infectedAt() > 0L || profile.immuneUntil() > 0L) {
            storage.updateProfile(playerId, changed -> {
                changed.infectedAt(0L);
                changed.immuneUntil(0L);
            });
        }
        nextSymptom.remove(playerId);
        heat.remove(playerId);
    }

    private VirusSettings settings() {
        return config.settings().virus();
    }
}
