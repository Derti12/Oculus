package derti.oculus.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.ParsingException;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** Validates the bundled config.yml without a running server. */
class BundledConfigTest {

    private static YamlConfiguration load() throws Exception {
        try (InputStream in = BundledConfigTest.class.getResourceAsStream("/config.yml")) {
            assertNotNull(in, "config.yml must be on the classpath");
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return yaml;
        }
    }

    /**
     * YAML 1.1 reads unquoted on/off/yes/no keys as booleans, so a section named "on" is stored
     * as "true" and lookups by the intended name silently fail (found on the first server start).
     */
    @Test
    void noKeyWasTurnedIntoABoolean() throws Exception {
        List<String> broken = new ArrayList<>();
        for (String path : load().getKeys(true)) {
            String last = path.substring(path.lastIndexOf('.') + 1);
            if (last.equals("true") || last.equals("false")) {
                broken.add(path);
            }
        }
        assertTrue(broken.isEmpty(), "keys parsed as booleans (rename on/off/yes/no keys): " + broken);
    }

    /** A config written by an older version gets new keys, but keeps its own values and lists. */
    @Test
    void oldConfigIsCompletedFromTheBundledOne() throws Exception {
        YamlConfiguration old = new YamlConfiguration();
        old.loadFromString("""
                apps: { bank: { slot: 11 } }
                locator-bar: { colors: { mine: { name: "Mine", color: "#010203" } } }
                """);
        old.setDefaults(load());
        ConfigManager.fillMissing(old);
        assertEquals(11, old.getInt("apps.bank.slot", -1));
        assertEquals(42, old.getInt("apps.core.slot", -1));
        assertFalse(old.getList("contracts.gui.entry-slots", List.of()).isEmpty());
        assertEquals(java.util.Set.of("mine"), old.getConfigurationSection("locator-bar.colors").getKeys(false));
        assertEquals(13, old.getConfigurationSection("themes.list").getKeys(false).size());
    }

    /** Whoever has a list of themes of their own gets those of the mechanic too, but only once. */
    @Test
    void designsOfTheMechanicAreAddedToOldLists() throws Exception {
        for (int version : new int[] {1, 5, 6}) {
            YamlConfiguration old = new YamlConfiguration();
            old.loadFromString("config-version: " + version + "\nthemes: { list: { mine: { name: Mine }, plush: { name: Bear } } }\n"
                    + "npc: { options: { upgrade: \"Обнови прошивку\" }, speech: { upgrade-poor: [\"Моё\"] } }\n");
            old.setDefaults(load());
            ConfigManager.fillMissing(old);
            ConfigManager.upgrade(old);
            assertEquals(version < 6 ? java.util.Set.of("mine", "plush", "mimimi", "stationery") : java.util.Set.of("mine", "plush"),
                    old.getConfigurationSection("themes.list").getKeys(false));
            assertEquals("Bear", old.getString("themes.list.plush.name"));
            assertEquals(version < 6, old.contains("themes.list.mimimi.price", true));
            assertEquals(version < 6 ? load().getString("npc.options.upgrade") : "Обнови прошивку", old.getString("npc.options.upgrade"));
            assertEquals(List.of("Моё"), old.getStringList("npc.speech.upgrade-poor"));
        }
    }

    /** What the mechanic says about himself is new for servers that have a file already, but nobody loses own words. */
    @Test
    void theMechanicGetsHisNameUnlessHisWordsWereChanged() throws Exception {
        for (int version : new int[] {6, 7}) {
            YamlConfiguration old = new YamlConfiguration();
            old.loadFromString("config-version: " + version + "\nnpc: { speech: { who: [\"Я помощник из компании «Спарк Индастрис».\","
                    + " \"Звучит громко, а на деле я просто механик.\"], harm-5: [\"Моё\"] }, sounds: { removal: { tear: { pitch: 1.5 } } } }\n");
            old.setDefaults(load());
            ConfigManager.fillMissing(old);
            ConfigManager.upgrade(old);
            assertEquals(version < 7, String.join(" ", old.getStringList("npc.speech.who")).contains("Джошуа Бирт"));
            assertEquals(version < 7 ? 0.6 : 1.5, old.getDouble("npc.sounds.removal.tear.pitch"));
            assertEquals(List.of("Моё"), old.getStringList("npc.speech.harm-5"));
        }
        assertEquals(9, load().getInt("config-version"));
    }

    /** It was the default until 1.37.0, so only whoever writes it into a new file wants it. */
    @Test
    void anAnswerIsNotRepeatedAnyMore() throws Exception {
        for (int version : new int[] {8, 9}) {
            YamlConfiguration old = new YamlConfiguration();
            old.loadFromString("config-version: " + version + "\nnpc: { player-speaks: true, options: { who: \"Моё\" } }\n");
            old.setDefaults(load());
            ConfigManager.fillMissing(old);
            ConfigManager.upgrade(old);
            assertEquals(version == 9, old.getBoolean("npc.player-speaks"));
            assertEquals("Моё", old.getString("npc.options.who"));
            assertEquals("Другое…", old.getString("npc.options.more"));
        }
    }

    /** Tiles of the previous layout move to the wires; tiles arranged by the admin stay. */
    @Test
    void oldLayoutIsMovedUnlessItWasChanged() throws Exception {
        String old = "config-version: 1\napps: { bank: { slot: 20 }, notes: { slot: 22 }, map: { slot: 32 },"
                + " contracts: { slot: 28 }, radar: { slot: 30 }, core: { slot: %d } }\n";
        for (int core : new int[] {34, 43}) {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(old.formatted(core));
            yaml.setDefaults(load());
            ConfigManager.fillMissing(yaml);
            ConfigManager.upgrade(yaml);
            assertEquals(core == 34 ? 42 : 43, yaml.getInt("apps.core.slot"));
            assertEquals(core == 34 ? 24 : 32, yaml.getInt("apps.map.slot"));
        }
    }

    /** Slots written for the big tiles fit no picture of the pack; other files keep their own slots. */
    @Test
    void slotsOfTheBigTilesAreReplaced() throws Exception {
        String old = """
                config-version: %d
                gui: { app-frame: { navigation: { back: { slot: 53 } } }, side-buttons: { home: { slot: 26 } } }
                apps: { bank: { slot: 10 } }
                notes: { gui: { entry-slots: ["9-16"], view: { header: { slot: 18, name: "Mine" } } } }
                bank: { gui: { icons: { fine-player: { item-model: "oculus:bank/fine" }, empty: { item-model: "oculus:gui/empty" } } } }
                """;
        List<String> bundledSlots = load().getStringList("notes.gui.entry-slots");
        for (int version : new int[] {2, 3, 4}) {
            boolean bigTiles = version == 3;
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(old.formatted(version));
            yaml.setDefaults(load());
            ConfigManager.fillMissing(yaml);
            assertEquals(bigTiles, ConfigManager.upgrade(yaml));
            assertEquals(bigTiles ? 49 : 53, yaml.getInt("gui.app-frame.navigation.back.slot"));
            assertEquals(bigTiles ? bundledSlots : List.of("9-16"), yaml.getStringList("notes.gui.entry-slots"));
            assertEquals(bigTiles ? load().getInt("notes.gui.view.header.slot") : 18, yaml.getInt("notes.gui.view.header.slot"));
            assertEquals("Mine", yaml.getString("notes.gui.view.header.name"));
            assertEquals(10, yaml.getInt("apps.bank.slot"));
            assertEquals(version < 4 ? "oculus:bank/gavel" : "oculus:bank/fine",
                    yaml.getString("bank.gui.icons.fine-player.item-model"));
            assertEquals(version < 4 ? "oculus:bank/empty" : "oculus:gui/empty",
                    yaml.getString("bank.gui.icons.empty.item-model"));
            assertEquals(6, yaml.getMapList("dossier.rows").size());
        }
    }

    /** Texts that called a note by its number are replaced in older files, texts of the admin stay. */
    @Test
    void unchangedOldTextsAreReplaced() throws Exception {
        String old = """
                config-version: %d
                messages:
                  notes-deleted: "<prefix><gray>Запись</gray> <white>#<id> «<title>»</white> <gray>удалена.</gray>"
                  notes-saved: "Моё сообщение <id>"
                core: { firmware: { levels: { v2: { name: "S", features: ["<gray>• тема «Индиго» в синем корпусе</gray>", "<gray>• помех меньше</gray>"] } } } }
                """;
        for (int version : new int[] {4, 5}) {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(old.formatted(version));
            yaml.setDefaults(load());
            ConfigManager.fillMissing(yaml);
            ConfigManager.upgrade(yaml);
            assertEquals(version == 5, yaml.getString("messages.notes-deleted").contains("#<id>"));
            assertEquals("Моё сообщение <id>", yaml.getString("messages.notes-saved"));
            assertEquals(version == 5 ? 2 : 3, yaml.getStringList("core.firmware.levels.v2.features").size());
        }
        YamlConfiguration bundled = load();
        for (String key : bundled.getConfigurationSection("messages").getKeys(false)) {
            assertFalse(key.startsWith("notes-") && bundled.getString("messages." + key).contains("#<id>"), key);
        }
    }

    /** Lumi has a button on the side of the terminal and no tile. */
    @Test
    void lumiIsOnTheSidePanelOnly() throws Exception {
        assertFalse(load().contains("apps.lumy"));
        assertTrue(load().isConfigurationSection("gui.side-buttons.lumy.icon"));
    }

    /** Every icon the radar parser asks for exists under the exact path it reads. */
    @Test
    void radarIconsAreWhereTheParserLooks() throws Exception {
        YamlConfiguration yaml = load();
        for (String path : List.of("locator-bar.gui.status.icon", "locator-bar.gui.toggle.shown",
                "locator-bar.gui.toggle.hidden", "locator-bar.gui.mode.everyone", "locator-bar.gui.mode.friends",
                "locator-bar.gui.friends.icon", "locator-bar.gui.color.icon", "locator-bar.gui.invisible.inactive",
                "locator-bar.gui.invisible.active", "locator-bar.gui.invisible.cooldown",
                "locator-bar.gui.color-menu.entry", "locator-bar.gui.color-menu.auto.icon",
                "locator-bar.gui.friends-menu.friend", "locator-bar.gui.friends-menu.candidate",
                "locator-bar.gui.friends-menu.empty.icon")) {
            assertNotNull(yaml.getConfigurationSection(path), path);
        }
    }

    @Test
    void everyMiniMessageStringParsesStrictly() throws Exception {
        YamlConfiguration yaml = load();
        MiniMessage strict = MiniMessage.builder().strict(true).build();
        List<String> failures = new ArrayList<>();
        for (String path : yaml.getKeys(true)) {
            List<String> values = yaml.isList(path)
                    ? yaml.getList(path).stream().filter(String.class::isInstance).map(String.class::cast).toList()
                    : yaml.isString(path) ? List.of(yaml.getString(path)) : List.of();
            for (String value : values) {
                try {
                    strict.deserialize(value);
                } catch (ParsingException e) {
                    failures.add(path + ": " + e.getMessage());
                }
            }
        }
        assertTrue(failures.isEmpty(), () -> String.join("\n", failures));
    }

    /**
     * MiniMessage does not resolve placeholders inside tag arguments, so
     * {@code <click:run_command:'/x <id>'>} would run a literal "<id>". Such buttons must be
     * built in code and inserted as component placeholders instead.
     */
    @Test
    void noPlaceholdersInsideClickArguments() throws Exception {
        YamlConfiguration yaml = load();
        Pattern click = Pattern.compile("<click:[a-z_]+:'([^']*)'>");
        List<String> failures = new ArrayList<>();
        for (String path : yaml.getKeys(true)) {
            if (!yaml.isString(path)) {
                continue;
            }
            Matcher matcher = click.matcher(yaml.getString(path));
            while (matcher.find()) {
                if (matcher.group(1).contains("<")) {
                    failures.add(path + ": " + matcher.group());
                }
            }
        }
        assertTrue(failures.isEmpty(), () -> String.join("\n", failures));
    }

    @Test
    void routeErrorMessagesExistForEveryResult() throws Exception {
        YamlConfiguration yaml = load();
        for (String result : List.of("invalid-id", "already-exists", "not-found", "published", "not-published",
                "wrong-world", "too-many-points", "too-few-points", "point-out-of-range")) {
            assertTrue(yaml.isString("messages.route-error-" + result), "missing messages.route-error-" + result);
        }
    }

    @Test
    void patternsAreNineColumnsWide() throws Exception {
        YamlConfiguration yaml = load();
        for (String path : List.of("gui.main-menu.pattern", "gui.app-frame.pattern")) {
            List<String> rows = yaml.getStringList(path);
            assertEquals(6, rows.size(), path);
            rows.forEach(row -> assertEquals(9, row.length(), path + " row '" + row + "'"));
        }
    }

    @Test
    void everyNoteCategoryHasConfig() throws Exception {
        ConfigurationSection categories = load().getConfigurationSection("notes.categories");
        assertNotNull(categories);
        for (String name : List.of("EVENTS", "LORE", "ANNOUNCEMENTS", "ARCHIVE")) {
            assertTrue(categories.isConfigurationSection(name), "missing notes.categories." + name);
        }
    }

    @Test
    void lumyHasThreeKindsOfReaction() throws Exception {
        YamlConfiguration yaml = load();
        assertFalse(yaml.getStringList("lumy.reactions.motivation.phrases").isEmpty());
        assertFalse(yaml.getMapList("lumy.reactions.laugh.sounds").isEmpty());
        assertFalse(yaml.getStringList("lumy.reactions.joke.phrases").isEmpty());
    }
}
