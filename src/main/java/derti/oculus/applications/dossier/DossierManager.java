package derti.oculus.applications.dossier;

import derti.oculus.Permissions;
import derti.oculus.applications.bank.BankApp;
import derti.oculus.applications.bank.ChatPrompt;
import derti.oculus.applications.core.FirmwareManager;
import derti.oculus.applications.virus.MechanicManager;
import derti.oculus.applications.virus.VirusManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.DossierSettings;
import derti.oculus.config.Messages;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.Themes;
import derti.oculus.implant.AccessGuard;
import derti.oculus.implant.ImplantManager;
import derti.oculus.implant.ImplantManager.ImplantInfo;
import derti.oculus.storage.PlayerProfile;
import derti.oculus.storage.PlayerStorage;
import derti.oculus.storage.ScanStorage;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.GameMode;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;
import org.jspecify.annotations.Nullable;

/**
 * Reading another player's implant: a sneaking player right-clicks the owner and gets a
 * {@link Hologram} with what the registry (players.yml) knows about the implant. The owner notices
 * nothing: no message, no sound, no entity in their client. What others may see, the player's own
 * words and the list of readers are in CORE.
 */
public final class DossierManager implements Listener {

    /** One click must not both open and close. */
    private static final long CLICK_COOLDOWN_MS = 400L;
    private static final int REFRESH_TICKS = 20;
    /** When Lumi calls somebody a pioneer, a newcomer or a veteran. */
    private static final int PIONEERS = 3;
    private static final long FRESH_MILLIS = 86_400_000L;
    private static final long VETERAN_MILLIS = 30 * 86_400_000L;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final PlayerStorage storage;
    private final ScanStorage scans;
    private final ImplantManager implants;
    private final AccessGuard access;
    private final FirmwareManager firmware;
    private final VirusManager virus;
    private final MechanicManager mechanics;
    private final GuiManager gui;
    private final BankApp bank;
    private final ChatPrompt prompt;
    /** By reader. */
    private final Map<UUID, Hologram> open = new HashMap<>();
    private final Map<UUID, Long> clickedAt = new HashMap<>();
    private final Map<UUID, Long> pressedAt = new HashMap<>();
    private int ticks;

    public DossierManager(JavaPlugin plugin, ConfigManager config, Messages messages, PlayerStorage storage,
                          ScanStorage scans, ImplantManager implants, AccessGuard access, FirmwareManager firmware,
                          VirusManager virus, MechanicManager mechanics, GuiManager gui, BankApp bank, ChatPrompt prompt) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.storage = storage;
        this.scans = scans;
        this.implants = implants;
        this.access = access;
        this.firmware = firmware;
        this.virus = virus;
        this.mechanics = mechanics;
        this.gui = gui;
        this.bank = bank;
        this.prompt = prompt;
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (!open.isEmpty()) {
                open.values().removeIf(hologram -> !hologram.tick());
                if (++ticks % REFRESH_TICKS == 0) {
                    open.forEach(this::refresh);
                }
            }
        }, 1L, 1L);
    }

    public void shutdown() {
        open.values().forEach(Hologram::remove);
        open.clear();
    }

    // ── reading ──────────────────────────────────────────────────

    /** After the mechanic's tool, which cancels its own clicks. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onUseOnPlayer(PlayerInteractEntityEvent event) {
        Player viewer = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !viewer.isSneaking() || !settings().enabled()
                || !(event.getRightClicked() instanceof Player target) || target.hasMetadata("NPC")) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - clickedAt.getOrDefault(viewer.getUniqueId(), 0L) < CLICK_COOLDOWN_MS) {
            return;
        }
        clickedAt.put(viewer.getUniqueId(), now);

        Hologram current = open.get(viewer.getUniqueId());
        if (current != null && !current.closing() && current.target().equals(target)) {
            current.close();
            return;
        }
        if (settings().requireImplant() && access.check(viewer) != null) {
            messages.actionBar(viewer, "dossier-needs-implant");
            return;
        }
        if (implants.implant(target.getUniqueId()).isEmpty() || hides(target, viewer)) {
            messages.actionBar(viewer, "dossier-no-signal");
            return;
        }
        show(viewer, target);
        if (settings().journalSize() > 0 && !hides(viewer, target)) {
            scans.add(target.getUniqueId(), viewer.getUniqueId(), viewer.getName(), now, settings().journalSize());
        }
    }

    /** Whether {@code player} hides from {@code other}: neither a hologram nor the journal may give them away. */
    private static boolean hides(Player player, Player other) {
        return player.hasPotionEffect(PotionEffectType.INVISIBILITY) || player.getGameMode() == GameMode.SPECTATOR
                || !other.canSee(player);
    }

    /** Shows the player their own dossier the way others see it. */
    public void preview(Player player) {
        gui.closeThen(player, () -> {
            if (implants.hasImplant(player.getUniqueId())) {
                show(player, player);
            }
        });
    }

    /** The target has an implant. */
    private void show(Player viewer, Player target) {
        ThemeSpec theme = gui.theme(viewer);
        Hologram.Content content = content(viewer, target, implants.implant(target.getUniqueId()).orElseThrow(), theme);
        Hologram old = open.put(viewer.getUniqueId(), new Hologram(plugin, viewer, target, content, settings(), theme,
                gui.packs().hasOculusPack(viewer), content.infected() || virus.infected(viewer.getUniqueId())));
        if (old != null) {
            old.remove();
        }
    }

    /** A dossier may stay open for long: it shows what is true now. */
    private void refresh(UUID viewerId, Hologram hologram) {
        Player viewer = plugin.getServer().getPlayer(viewerId);
        Player target = hologram.target();
        if (viewer == null || hologram.closing() || !target.isOnline()) {
            return;
        }
        Optional<ImplantInfo> implant = implants.implant(target.getUniqueId());
        if (implant.isEmpty() || settings().requireImplant() && !viewer.equals(target) && access.check(viewer) != null) {
            hologram.close();
            return;
        }
        hologram.refresh(values(target, implant.get(), gui.theme(viewer)), inspects(viewer, target));
    }

    /** Only guards look into the inventory of others. */
    private boolean inspects(Player viewer, Player target) {
        return settings().inventory() && !viewer.equals(target) && viewer.hasPermission(Permissions.GUARD);
    }

    // ── the buttons ───────────────────────────────────────────────

    @EventHandler(priority = EventPriority.LOW)
    public void onUseButton(PlayerInteractEntityEvent event) {
        if (press(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onHitButton(PrePlayerAttackEntityEvent event) {
        if (press(event.getPlayer(), event.getAttacked())) {
            event.setCancelled(true);
        }
    }

    /** @return whether the click was on the button of the player's hologram */
    private boolean press(Player viewer, Entity entity) {
        Hologram hologram = open.get(viewer.getUniqueId());
        if (hologram == null || !hologram.isButton(entity)) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - pressedAt.getOrDefault(viewer.getUniqueId(), 0L) < CLICK_COOLDOWN_MS) {
            return true;
        }
        pressedAt.put(viewer.getUniqueId(), now);
        switch (hologram.pressed()) {
            case TRANSFER -> {
                hologram.close();
                bank.openTransfer(viewer, hologram.target());
            }
            case INVENTORY -> {
                if (inspects(viewer, hologram.target())) {
                    hologram.toggleInventory();
                }
            }
            case null -> {
                if (viewer.isSneaking()) {
                    hologram.close(); // the player behind the button was meant
                }
            }
        }
        return true;
    }

    // ── what is written ──────────────────────────────────────────

    private List<Component> values(Player target, ImplantInfo implant, ThemeSpec theme) {
        DossierSettings settings = settings();
        UUID id = target.getUniqueId();
        PlayerProfile profile = storage.profile(id);
        Set<String> hidden = settings.hidden(profile.hiddenRows());
        boolean infected = virus.infected(id);
        int level = firmware.level(id);
        PlayerStorage.Registered registered = storage.registered(id);
        String state = implant.activationPending() ? settings.states().starting()
                : infected ? settings.states().infected() : settings.states().active();
        var guiSettings = gui.settings().gui();
        TagResolver tags = TagResolver.resolver(
                Placeholder.unparsed("player", target.getName()),
                Placeholder.parsed("state", state),
                Placeholder.unparsed("serial", implant.serial()),
                Placeholder.unparsed("age", settings.age().format(implant.installedAt(), System.currentTimeMillis())),
                Placeholder.unparsed("date", implant.installedAt() <= 0 ? settings.age().unknown()
                        : guiSettings.dateFormat().format(Instant.ofEpochMilli(implant.installedAt()).atZone(guiSettings.zone()))),
                Placeholder.unparsed("level", Integer.toString(level)),
                Placeholder.parsed("firmware", gui.settings().core().level(level).name()),
                Placeholder.unparsed("place", Integer.toString(registered.place())),
                Placeholder.unparsed("total", Integer.toString(registered.total())),
                Placeholder.parsed("role", mechanics.isMechanic(target) ? settings.roles().mechanic() : settings.roles().user()));
        return settings.rows().stream().map(row -> Themes.recolor(
                Text.parse(hidden.contains(row.id()) ? settings.privacy().hidden() : row.value(), tags), theme)).toList();
    }

    private Hologram.Content content(Player viewer, Player target, ImplantInfo implant, ThemeSpec theme) {
        DossierSettings settings = settings();
        PlayerProfile profile = storage.profile(target.getUniqueId());
        Set<String> hidden = settings.hidden(profile.hiddenRows());
        int level = firmware.level(target.getUniqueId());
        boolean levelHidden = settings.hides(hidden, "level") || settings.hides(hidden, "firmware");
        return new Hologram.Content(
                Component.text(target.getName(), theme.primary()),
                profile.motto() == null || !settings.motto().enabled() ? null
                        : Component.text("«" + profile.motto() + "»", theme.primary()),
                values(target, implant, theme),
                virus.infected(target.getUniqueId()) && !settings.hides(hidden, "state"),
                levelHidden ? 1 : level,
                comment(viewer, target, implant, storage.registered(target.getUniqueId()).place(), hidden),
                settings.transfer() && !viewer.equals(target) && bank.available(viewer), inspects(viewer, target));
    }

    /** What Lumi says about the target; she never tells what the target hides. */
    private @Nullable String comment(Player viewer, Player target, ImplantInfo implant, int place, Set<String> hidden) {
        if (storage.profile(viewer.getUniqueId()).lumyOff()) {
            return null;
        }
        DossierSettings settings = settings();
        List<String> occasions = new ArrayList<>();
        boolean stateHidden = settings.hides(hidden, "state");
        if (viewer.equals(target)) {
            occasions.add("self");
        } else if (!stateHidden && implant.activationPending()) {
            occasions.add("starting");
        } else if (!stateHidden && virus.infected(target.getUniqueId())) {
            occasions.add("infected");
        } else {
            occasions.add("common");
            if (!hidden.isEmpty()) {
                occasions.add("secret");
            }
            if (!settings.hides(hidden, "role") && mechanics.isMechanic(target)) {
                occasions.add("mechanic");
            }
            if (!settings.hides(hidden, "place") && place <= PIONEERS) {
                occasions.add("pioneer");
            }
            long age = System.currentTimeMillis() - implant.installedAt();
            if (implant.installedAt() > 0 && !settings.hides(hidden, "age") && !settings.hides(hidden, "date")) {
                if (age < FRESH_MILLIS) {
                    occasions.add("fresh");
                } else if (age > VETERAN_MILLIS) {
                    occasions.add("veteran");
                }
            }
        }
        List<String> phrases = occasions.stream()
                .flatMap(occasion -> settings.lumi().getOrDefault(occasion, List.of()).stream()).toList();
        return phrases.isEmpty() ? null : phrases.get(ThreadLocalRandom.current().nextInt(phrases.size()))
                .replace("<player>", target.getName());
    }

    // ── the player's own choices ─────────────────────────────────

    /** Who has read the player's implant, the newest first. */
    public List<ScanStorage.Scan> journal(Player player) {
        return scans.scans(player.getUniqueId());
    }

    public void toggleRow(Player player, String rowId) {
        storage.updateProfile(player.getUniqueId(), profile -> {
            if (!profile.hiddenRows().remove(rowId)) {
                profile.hiddenRows().add(rowId);
            }
        });
    }

    /** Asks for the player's own words in the chat. */
    public void askMotto(Player player) {
        DossierSettings.Motto motto = settings().motto();
        TagResolver max = Placeholder.unparsed("max", Integer.toString(motto.length()));
        gui.closeThen(player, () -> prompt.ask(player, "dossier-ask-motto", answer -> {
            String text = answer.replaceAll("[\\p{C}§]", "").strip();
            if (text.isEmpty() || text.length() > motto.length()) {
                messages.send(player, "dossier-motto-long", max);
                return false;
            }
            if (motto.refuses(text)) {
                messages.send(player, "dossier-motto-refused");
                return false;
            }
            storage.updateProfile(player.getUniqueId(), profile -> profile.motto(text));
            messages.send(player, "dossier-motto-set", Placeholder.unparsed("motto", text));
            return true;
        }, max));
    }

    /** @return false when there was nothing to clear */
    public boolean clearMotto(UUID player) {
        if (storage.profile(player).motto() == null) {
            return false;
        }
        storage.updateProfile(player, profile -> profile.motto(null));
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        clickedAt.remove(event.getPlayer().getUniqueId());
        pressedAt.remove(event.getPlayer().getUniqueId());
        Hologram hologram = open.remove(event.getPlayer().getUniqueId());
        if (hologram != null) {
            hologram.remove();
        }
    }

    private DossierSettings settings() {
        return config.settings().dossier();
    }
}
