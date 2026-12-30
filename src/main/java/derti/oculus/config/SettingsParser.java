package derti.oculus.config;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.potion.PotionEffectType;

/**
 * Converts the raw YAML into an {@link OculusSettings} snapshot. Core sections are parsed
 * here; application sections by their own settings classes, all through {@link ConfigReader}.
 */
final class SettingsParser {

    private final ConfigReader reader;
    private final FileConfiguration config;

    SettingsParser(FileConfiguration config, Logger logger) {
        this.reader = new ConfigReader(config, logger);
        this.config = config;
    }

    int warnings() {
        return reader.warnings();
    }

    OculusSettings parse() {
        boolean resourcePack = config.getBoolean("resource-pack.enabled", false)
                || config.getBoolean("resource-pack.host.enabled", false);
        Set<UUID> packIds = new HashSet<>();
        for (String raw : config.getStringList("resource-pack.pack-ids")) {
            try {
                packIds.add(UUID.fromString(raw.trim()));
            } catch (IllegalArgumentException e) {
                reader.warn("resource-pack.pack-ids", "'" + raw + "' is not a UUID, ignored");
            }
        }
        int autosave = Math.max(10, config.getInt("storage.autosave-interval-seconds", 300));

        OculusSettings.Gui gui = parseGui();
        Map<Character, IconSpec> decor = reader.decor("gui.decor");
        OculusSettings.MainMenu mainMenu = parseMainMenu();
        FrameSettings frame = FrameSettings.parse(reader);
        Map<String, OculusSettings.App> apps = parseApps(mainMenu);
        OculusSettings.Implant implant = parseImplant();

        Map<String, ButtonSpec> sideButtons = new LinkedHashMap<>();
        int fallbackSlot = 26;
        for (String id : List.of("home", "theme", "lumy")) {
            sideButtons.put(id, reader.button("gui.side-buttons." + id, fallbackSlot, FrameSettings.ROWS * ConfigReader.COLUMNS));
            fallbackSlot += ConfigReader.COLUMNS;
        }

        String prefix = config.getString("messages.prefix", "");
        Map<String, String> messages = new HashMap<>();
        for (String key : reader.keys("messages", true)) {
            String message = config.getString("messages." + key);
            if (message != null) {
                messages.put(key, message);
            }
        }
        return new OculusSettings(resourcePack, packIds, autosave, gui, decor, mainMenu, frame, apps, implant,
                BankSettings.parse(reader), LumySettings.parse(reader), NotesSettings.parse(reader),
                RoutesSettings.parse(reader), LocatorBarSettings.parse(reader),
                CoreSettings.parse(reader), ContractsSettings.parse(reader), UnreadSettings.parse(reader),
                BootSettings.parse(reader), PackHostSettings.parse(reader),
                VirusSettings.parse(reader), MyceliumSettings.parse(reader), NightmareSettings.parse(reader),
                DossierSettings.parse(reader), NoticeSettings.parse(reader),
                HeatSettings.parse(reader), GuardSettings.parse(reader), NpcSettings.parse(reader),
                BackupSettings.parse(reader), sideButtons,
                prefix, messages);
    }

    private OculusSettings.Gui parseGui() {
        long cooldown = Math.max(0L, config.getLong("gui.click-cooldown-ms", 250L));

        DateTimeFormatter format;
        String pattern = config.getString("gui.date-format", "dd.MM.yyyy HH:mm");
        try {
            format = DateTimeFormatter.ofPattern(pattern, Locale.ROOT);
        } catch (IllegalArgumentException e) {
            reader.warn("gui.date-format", "invalid pattern '" + pattern + "', using dd.MM.yyyy HH:mm");
            format = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT);
        }

        ZoneId zone = ZoneId.systemDefault();
        String zoneName = config.getString("gui.timezone", "system");
        if (!"system".equalsIgnoreCase(zoneName)) {
            try {
                zone = ZoneId.of(zoneName);
            } catch (DateTimeException e) {
                reader.warn("gui.timezone", "unknown zone '" + zoneName + "', using system zone");
            }
        }

        return new OculusSettings.Gui(
                cooldown, format, zone,
                reader.sound("gui.sounds.open"),
                reader.sound("gui.sounds.click"),
                reader.sound("gui.sounds.deny"));
    }

    private OculusSettings.MainMenu parseMainMenu() {
        String base = "gui.main-menu";
        int rows = reader.intIn(base + ".rows", 6, 1, 6);
        int size = rows * ConfigReader.COLUMNS;

        int statusSlot = reader.slot(base + ".status.slot", 4, size);
        IconSpec status = reader.requireIcon(base + ".status.icon", Material.ENDER_EYE);
        int closeSlot = reader.slot(base + ".close.slot", size - 5, size);
        IconSpec close = reader.requireIcon(base + ".close.icon", Material.BARRIER);
        if (closeSlot == statusSlot) {
            reader.warn(base + ".close.slot", "collides with status slot");
        }

        return new OculusSettings.MainMenu(
                rows,
                reader.string(base + ".title", "OCULUS"),
                reader.string(base + ".title-resource-pack", reader.string(base + ".title", "OCULUS")),
                reader.pattern(base + ".pattern", rows),
                statusSlot, status,
                closeSlot, close,
                reader.string(base + ".app-status.online", ""),
                reader.string(base + ".app-status.offline", ""),
                reader.string(base + ".app-status.disabled", ""),
                reader.string(base + ".badge", ""));
    }

    private Map<String, OculusSettings.App> parseApps(OculusSettings.MainMenu mainMenu) {
        Map<String, OculusSettings.App> apps = new LinkedHashMap<>();
        // Merged: applications added by an update must show up without editing the file.
        Set<String> ids = reader.keys("apps", true);
        ConfigurationSection section = config.getConfigurationSection("apps");
        if (section == null) {
            reader.warn("apps", "section is missing, main menu will have no applications");
            return apps;
        }
        int size = mainMenu.rows() * ConfigReader.COLUMNS;
        Set<Integer> usedSlots = new HashSet<>(List.of(mainMenu.statusSlot(), mainMenu.closeSlot()));
        int order = 0;
        for (String id : ids) {
            if (id.equals("lumy")) {
                continue; // lives on the side panel only; older configs still have her tile
            }
            String path = "apps." + id;
            ConfigurationSection app = section.getConfigurationSection(id);
            if (app == null) {
                reader.warn(path, "must be a section");
                continue;
            }
            int slot = app.getInt("slot", -1);
            if (slot < 0 || slot >= size) {
                reader.warn(path + ".slot", "slot " + slot + " is outside the menu (0.." + (size - 1) + "), application hidden");
                continue;
            }
            if (!usedSlots.add(slot)) {
                reader.warn(path + ".slot", "slot " + slot + " is already used, application hidden");
                continue;
            }
            IconSpec icon = reader.requireIcon(path + ".icon", Material.PAPER);
            apps.put(id, new OculusSettings.App(id, order++, app.getBoolean("enabled", true), slot, icon));
        }
        return apps;
    }

    private OculusSettings.Implant parseImplant() {
        String base = "implant.activation";
        int duration = reader.intIn(base + ".duration-ticks", 100, 20, 1200);
        int beepDelay = config.getInt(base + ".beep.delay-ticks", 60);
        if (beepDelay < 0 || beepDelay > duration) {
            reader.warn(base + ".beep.delay-ticks", "must be 0..duration-ticks, using " + (duration * 3 / 5));
            beepDelay = duration * 3 / 5;
        }
        int beepRepeat = Math.clamp(config.getInt(base + ".beep.repeat", 2), 1, 10);
        int beepInterval = Math.clamp(config.getInt(base + ".beep.interval-ticks", 3), 1, 40);
        int joinDelay = Math.clamp(config.getInt(base + ".join-delay-ticks", 40), 1, 400);

        Key postEffect = null;
        if (config.getBoolean(base + ".post-effect.enabled", true)) {
            postEffect = reader.key(reader.string(base + ".post-effect.id", "oculus:implant_blur"), base + ".post-effect.id");
        }

        OculusSettings.FallbackMode mode;
        String modeName = reader.string(base + ".fallback-effects.mode", "auto");
        try {
            mode = OculusSettings.FallbackMode.valueOf(modeName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            reader.warn(base + ".fallback-effects.mode", "must be auto, always or never; using auto");
            mode = OculusSettings.FallbackMode.AUTO;
        }
        List<OculusSettings.EffectSpec> effects = new ArrayList<>();
        for (Map<?, ?> raw : config.getMapList(base + ".fallback-effects.effects")) {
            Object typeName = raw.get("type");
            if (!(typeName instanceof String name)) {
                reader.warn(base + ".fallback-effects.effects", "entry without 'type'");
                continue;
            }
            Key key = reader.key(name, base + ".fallback-effects.effects");
            PotionEffectType type = key == null ? null : Registry.MOB_EFFECT.get(key);
            if (type == null) {
                reader.warn(base + ".fallback-effects.effects", "unknown effect '" + name + "'");
                continue;
            }
            int amplifier = raw.get("amplifier") instanceof Number number ? Math.clamp(number.intValue(), 0, 9) : 0;
            effects.add(new OculusSettings.EffectSpec(type, amplifier));
        }

        OculusSettings.TitleSpec title = null;
        if (config.getBoolean(base + ".title.enabled", true)) {
            title = new OculusSettings.TitleSpec(
                    reader.string(base + ".title.title", ""),
                    reader.string(base + ".title.subtitle", ""),
                    Math.max(0, config.getInt(base + ".title.fade-in-ticks", 10)),
                    Math.max(0, config.getInt(base + ".title.stay-ticks", 60)),
                    Math.max(0, config.getInt(base + ".title.fade-out-ticks", 20)));
        }

        return new OculusSettings.Implant(
                duration, beepDelay, beepRepeat, beepInterval, joinDelay,
                postEffect, mode, effects, title,
                reader.sound(base + ".sounds.start"),
                reader.sound(base + ".sounds.beep"),
                reader.sound(base + ".sounds.complete"));
    }
}
