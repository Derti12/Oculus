package derti.oculus.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import derti.oculus.gui.Themes;
import derti.oculus.hud.BankPanel;
import derti.oculus.hud.HoloPanel;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** The bundled config and the resource pack must agree: a missing model is a purple cube in game. */
class ResourcePackTest {

    private static final Path ASSETS = Path.of("resourcepack/assets/oculus");

    private static YamlConfiguration config() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(new InputStreamReader(ResourcePackTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        return yaml;
    }

    @Test
    void everyItemModelInTheConfigExists() throws Exception {
        YamlConfiguration yaml = config();
        List<String> missing = new ArrayList<>();
        int checked = 0;
        for (String path : yaml.getKeys(true)) {
            if (path.endsWith(".item-model") && !yaml.getString(path).startsWith("minecraft:")) {
                String name = yaml.getString(path).replace("oculus:", "");
                checked++;
                for (String file : List.of("items/" + name + ".json", "models/item/" + name + ".json",
                        "textures/item/" + name + ".png", "textures/item/" + name + "_detail.png")) {
                    if (!Files.isRegularFile(ASSETS.resolve(file))) {
                        missing.add(path + " -> " + file);
                    }
                }
            }
        }
        assertTrue(checked > 40, "only " + checked + " models found");
        assertEquals(List.of(), missing);
    }

    @Test
    void everyJsonParses() throws Exception {
        try (Stream<Path> files = Files.walk(Path.of("resourcepack"))) {
            for (Path file : files.filter(f -> f.toString().matches(".*\\.(json|mcmeta)")).toList()) {
                JsonParser.parseString(Files.readString(file));
            }
        }
    }

    @Test
    void everyThemeHasBothBackgrounds() throws Exception {
        String font = Files.readString(ASSETS.resolve("font/gui.json"));
        ConfigurationSection themes = config().getConfigurationSection("themes.list");
        assertNotNull(themes);
        for (String theme : themes.getKeys(false)) {
            int background = themes.getInt(theme + ".background");
            for (Themes.Screen screen : Themes.Screen.values()) {
                if (screen == Themes.Screen.OFFICE || screen == Themes.Screen.MYCELIUM || screen == Themes.Screen.CATALOG) {
                    continue; // they have no themes
                }
                assertTrue(font.contains("\\u" + "%04X".formatted(0xE000 + 0x100 * screen.ordinal() + background)), theme + " " + screen);
            }
        }
        for (BankPanel.Kind kind : BankPanel.Kind.values()) {
            assertTrue(font.contains("\\u" + "%04X".formatted(0xE000 + 0x100 * Themes.Screen.OFFICE.ordinal() + kind.ordinal())), kind.name());
        }
        for (int i = 0; i < 2; i++) {
            assertTrue(font.contains("\\u" + "%04X".formatted(0xE000 + 0x100 * Themes.Screen.MYCELIUM.ordinal() + i)), "mycelium " + i);
        }
        Matcher files = Pattern.compile("oculus:(gui/(?!arrow|small|chip|catalog)\\w+\\.png)").matcher(font);
        while (files.find()) {
            var image = ImageIO.read(ASSETS.resolve("textures/" + files.group(1)).toFile());
            boolean bank = files.group(1).matches("gui/(growth_)?(bank|office)_.*"); // the only windows with the bigger casing
            boolean soft = files.group(1).matches("gui/(main|app|core)_1[0-2]\\.png"); // these have a shape of their own
            assertEquals(bank ? 224 : soft ? 244 : 206, image.getWidth(), files.group(1));
            assertEquals(bank ? 246 : soft ? 254 : 234, image.getHeight(), files.group(1));
        }
    }

    /**
     * Only these windows work without an implant: the bank office, a note shown by an admin, the
     * mechanic's repair and those of the mycelium. The buttons of the terminal must not appear in any of them.
     */
    @Test
    void nothingElseOpensWithoutAnImplant() throws Exception {
        Set<String> open = new java.util.TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/derti/oculus/gui/applications"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                if (Files.readString(file).contains("boolean requiresAccess()")) {
                    open.add(file.getFileName().toString());
                }
            }
        }
        assertEquals(Set.of("BankScreen.java", "MyceliumScreen.java", "NoteViewMenu.java", "RepairMenu.java"), open);
        String menu = Files.readString(Path.of("src/main/java/derti/oculus/gui/OculusMenu.java"));
        assertTrue(menu.contains("hasSideButtons() && rows() == 6 && gui.access().check(viewer) == null"));
        for (String entry : List.of("applications/radar/RadarApp", "commands/RadarCommand")) {
            assertTrue(Files.readString(Path.of("src/main/java/derti/oculus/" + entry + ".java")).contains(".ensure(player)"), entry);
        }
    }

    @Test
    void postEffectsUsedByTheConfigExist() throws Exception {
        for (String path : List.of("implant.activation.post-effect.id", "core.glitches.post-effect", "mycelium.post-effect")) {
            String name = config().getString(path).replace("oculus:", "");
            assertTrue(Files.isRegularFile(ASSETS.resolve("post_effect/" + name + ".json")), path);
        }
    }

    /** Buttons are as big as everywhere else: one slot, apart from each other, on the panel below the number. */
    @Test
    void bankButtonsFitThePanel() {
        assertFalse(Files.exists(ASSETS.resolve("items/big")));
        List<Integer> slots = BankPanel.SOCKETS;
        for (int slot : slots) {
            assertTrue(slot / 9 >= 2 && slot / 9 <= 4 && slot % 9 <= 6, "slot " + slot);
            assertFalse(slots.contains(slot + 1), "next to " + slot);
        }
        assertEquals(slots.size(), slots.stream().distinct().count());
        assertTrue(BankPanel.FINE_SLOT / 9 == 5 && BankPanel.OFFICER_SLOT / 9 == 5);
    }

    /** Labels are drawn in the letters of the pack, values must end before the edge of the panel. */
    @Test
    void dossierFitsTheHologram() throws Exception {
        YamlConfiguration yaml = config();
        List<Map<?, ?>> rows = yaml.getMapList("dossier.rows");
        assertTrue(rows.size() >= 4 && rows.size() <= DossierSettings.MAX_ROWS, rows.size() + " rows");
        List<String> firmware = new ArrayList<>();
        for (String level : yaml.getConfigurationSection("core.firmware.levels").getKeys(false)) {
            firmware.add(yaml.getString("core.firmware.levels." + level + ".name"));
        }
        Map<String, List<String>> values = Map.of(
                "state", List.copyOf(yaml.getConfigurationSection("dossier.states").getValues(false).values().stream().map(String::valueOf).toList()),
                "role", List.copyOf(yaml.getConfigurationSection("dossier.roles").getValues(false).values().stream().map(String::valueOf).toList()),
                "firmware", firmware, "serial", List.of("OC-1A2B-3C4D"), "level", List.of("4"),
                "age", List.of("365 дн 23 ч", "23 ч 59 мин", yaml.getString("dossier.age.now"), yaml.getString("dossier.age.unknown")),
                "place", List.of("128"), "total", List.of("256"));
        int room = HoloPanel.WIDTH - HoloPanel.TEXT_X - 54 - 4;
        for (Map<?, ?> row : rows) {
            assertTrue(((String) row.get("label")).matches("[А-ЯЁ ]{1," + DossierSettings.LABEL_LENGTH + "}"), row.toString());
            List<String> texts = List.of((String) row.get("value"));
            for (var value : values.entrySet()) {
                texts = texts.stream().flatMap(text -> value.getValue().stream().map(v -> text.replace("<" + value.getKey() + ">", v)))
                        .distinct().toList();
            }
            for (String text : texts) {
                String visible = text.replaceAll("<[^<>]*>", "");
                int width = visible.chars().map(c -> c == ' ' ? 4 : 6).sum() - 1; // six pixels is a wide letter
                assertTrue(width <= room, visible + " is " + width + " of " + room);
            }
        }
    }

    @Test
    void ageOfAnImplantIsReadable() {
        var age = new DossierSettings.Age("дн", "ч", "мин", "только что", "нет данных");
        long minute = 60_000L;
        long now = 5_000_000L * minute;
        assertEquals("нет данных", age.format(0, now));
        assertEquals("только что", age.format(now - 30_000, now));
        assertEquals("только что", age.format(now + minute, now)); // the clock was turned back
        assertEquals("7 мин", age.format(now - 7 * minute, now));
        assertEquals("2 ч", age.format(now - 120 * minute, now));
        assertEquals("2 ч 5 мин", age.format(now - 125 * minute, now));
        assertEquals("3 дн 4 ч", age.format(now - (3 * 24 + 4) * 60 * minute, now));
        assertEquals("10 дн", age.format(now - 10 * 24 * 60 * minute, now));
        assertEquals("150 дн", age.format(now - (150 * 24 + 4) * 60 * minute, now));
    }

    /** What the player hides must not be given away by another row or by the look of the panel. */
    @Test
    void hiddenRowsKeepTheirSecrets() throws Exception {
        List<DossierSettings.Row> rows = config().getMapList("dossier.rows").stream()
                .map(row -> new DossierSettings.Row((String) row.get("label"), (String) row.get("value"))).toList();
        assertEquals(List.of("state", "serial", "age", "firmware", "place", "role"), rows.stream().map(DossierSettings.Row::id).toList());
        DossierSettings settings = dossier(rows, true, Set.of("state"));
        Set<String> hidden = settings.hidden(Set.of("state", "firmware", "gone"));
        assertEquals(Set.of("firmware"), hidden); // the state is always shown, "gone" is no row
        assertTrue(settings.hides(hidden, "firmware") && settings.hides(hidden, "level"));
        assertFalse(settings.hides(hidden, "state"));
        assertEquals(Set.of(), dossier(rows, false, Set.of()).hidden(Set.of("firmware")));
        assertEquals(Set.of(), dossier(rows, true, Set.of("level")).hidden(Set.of("firmware"))); // the same row
        assertEquals("особое", new DossierSettings.Row("ОСОБОЕ", "<white>да</white>").id());
    }

    private static DossierSettings dossier(List<DossierSettings.Row> rows, boolean privacy, Set<String> alwaysShown) {
        return new DossierSettings(true, true, 7, 1, null, null, null, "", rows, null, null, null,
                new DossierSettings.Privacy(privacy, "?", alwaysShown), null, true, "", true, "", "", "", Map.of(), 42, null);
    }

    @Test
    void mottoWithABlockedWordIsRefused() {
        var motto = new DossierSettings.Motto(true, 32, List.of("Плохо", " "));
        assertTrue(motto.refuses("всё ПЛОХО"));
        assertFalse(motto.refuses("всё хорошо"));
    }

    /** Texts drawn in the letters of the pack or on small plates. */
    @Test
    void hologramTextsFit() throws Exception {
        YamlConfiguration yaml = config();
        for (String notice : NoticeSettings.IDS) {
            String title = yaml.getString("implant-notices." + notice + ".title");
            assertTrue(title.matches("[А-ЯЁ ]+"), title);
            assertTrue(title.length() * 6 * 1.2 <= HoloPanel.NOTICE_WIDTH - 12, title);
            List<String> lines = yaml.getStringList("implant-notices." + notice + ".lines");
            assertTrue(!lines.isEmpty() && lines.size() <= NoticeSettings.MAX_LINES);
            for (String line : lines) {
                assertTrue(line.replaceAll("<[^<>]*>", "").length() * 6 * 0.85 <= HoloPanel.NOTICE_WIDTH - 8, line);
            }
        }
        for (String occasion : DossierSettings.LUMI_OCCASIONS) {
            List<String> phrases = yaml.getStringList("dossier.lumi.phrases." + occasion);
            assertFalse(phrases.isEmpty(), occasion);
            for (String phrase : phrases) {
                assertFalse(phrase.contains("<"), phrase);
                assertTrue(Text.wrap(phrase, DossierSettings.LUMI_LINE).size() <= 2, phrase);
            }
        }
        assertTrue(yaml.contains("themes.list." + yaml.getString("contracts.board.theme")));
    }

    /** One place for every row of the dossier, none of them on another button. */
    @Test
    void dossierScreenHasRoomForEveryRow() throws Exception {
        YamlConfiguration yaml = config();
        List<Integer> slots = new ArrayList<>(yaml.getIntegerList("dossier.gui.row-slots"));
        assertEquals(DossierSettings.MAX_ROWS, slots.size());
        slots.add(yaml.getInt("dossier.gui.motto.slot"));
        slots.add(yaml.getInt("dossier.gui.preview.slot"));
        slots.add(yaml.getInt("gui.app-frame.navigation.back.slot"));
        assertEquals(slots.size(), slots.stream().distinct().count(), slots.toString());
    }

    /** Neither Lumi nor the mechanic has a recorded voice any more. */
    @Test
    void thePackHasNoSounds() {
        assertFalse(Files.exists(ASSETS.resolve("sounds.json")));
        assertFalse(Files.exists(ASSETS.resolve("sounds")));
    }

    /** Everything the bank screens look up by id. */
    @Test
    void bankScreensAreComplete() throws Exception {
        YamlConfiguration yaml = config();
        List<String> missing = new ArrayList<>();
        Pattern icon = Pattern.compile("(?:button|lockable|item)\\((?:[^\"()]|\\([^()]*\\))*\"([a-z-]+)\"");
        for (String menu : List.of("BankScreen", "BankMenu", "BankAmountMenu", "BankListMenu", "TreasuryMenu")) {
            Matcher matcher = icon.matcher(Files.readString(Path.of("src/main/java/derti/oculus/gui/applications/" + menu + ".java")));
            while (matcher.find()) {
                if (!yaml.isConfigurationSection("bank.gui.icons." + matcher.group(1))) {
                    missing.add(menu + ": " + matcher.group(1));
                }
            }
        }
        for (String id : List.of("balance", "treasury-balance", "entry-in", "entry-out", "invoice-in", "invoice-out", "fine")) {
            if (!yaml.isConfigurationSection("bank.gui.icons." + id)) {
                missing.add(id);
            }
        }
        for (String caption : List.of("bank", "withdraw", "transfer", "donate", "invoice", "issue", "grant", "history",
                "treasury-history", "invoices", "donors", "treasury", "fines")) {
            String text = yaml.getString("bank.gui.captions." + caption, "");
            if (!text.toUpperCase(java.util.Locale.ROOT).matches("[А-ЯЁ ]{1,12}")) {
                missing.add("caption " + caption + ": " + text);
            }
        }
        for (String kind : List.of("deposit", "withdraw", "transfer-out", "transfer-in", "donate", "donation", "fine", "fine-income",
                "invoice-out", "invoice-in", "issue", "grant-out", "grant-in", "import", "mechanic", "mechanic-income")) {
            if (!yaml.isString("bank.gui.history." + kind)) {
                missing.add("history " + kind);
            }
        }
        for (String operation : List.of("transfer", "invoice", "grant")) {
            if (!yaml.isString("messages.bank-ask-" + operation)) {
                missing.add("question " + operation);
            }
        }
        assertEquals(List.of(), missing);
    }

    /** Models named in the code rather than in the config. */
    @Test
    void modelsUsedByTheCodeExist() {
        List<String> names = new ArrayList<>(List.of("core/glitch", "tool/repair", "mycel/mushroom", "dream/void", "dream/lid", "dream/spark",
                "dream/seat", "dream/spotlight", "dream/implant", "dream/wires", "dream/hole", "dream/mote"));
        for (int i = 0; i < 6; i++) {
            names.add("repair/node_" + i);
        }
        for (int i = 0; i <= 3; i++) {
            names.add("gui/bar_" + i);
        }
        for (String name : names) {
            assertTrue(Files.isRegularFile(ASSETS.resolve("items/" + name + ".json")), name);
        }
    }

    /** A blaze rod and a lead look like tools of a guard only with the mark, and like themselves without it. */
    @Test
    void guardToolsKeepTheirVanillaLook() throws Exception {
        String marks = Files.readString(Path.of("src/main/java/derti/oculus/applications/guard/GuardItems.java"));
        for (var tool : Map.of("blaze_rod", "baton", "lead", "handcuffs").entrySet()) {
            var model = JsonParser.parseString(Files.readString(Path.of("resourcepack/assets/minecraft/items/" + tool.getKey() + ".json")))
                    .getAsJsonObject().getAsJsonObject("model");
            var held = model.getAsJsonArray("cases").get(0).getAsJsonObject();
            assertTrue(marks.contains("\"" + held.get("when").getAsString() + "\""), tool.getKey());
            assertEquals("oculus:item/guard/" + tool.getValue(), held.getAsJsonObject("model").get("model").getAsString());
            assertEquals("minecraft:item/" + tool.getKey(), model.getAsJsonObject("fallback").get("model").getAsString());
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/guard/" + tool.getValue() + ".json")));
            var picture = ImageIO.read(ASSETS.resolve("textures/item/guard/" + tool.getValue() + ".png").toFile());
            assertTrue(picture.getWidth() == 16 && picture.getHeight() == 16);
        }
    }

    /** The mushroom and the tincture look like themselves only with their mark; without it the vanilla items stay as they are. */
    @Test
    void myceliumItemsKeepTheVanillaLook() throws Exception {
        for (String item : List.of("mushroom", "tincture")) {
            String base = "mycelium." + item + ".icon.";
            String vanilla = config().getString(base + "item-model").replace("minecraft:", "");
            var model = JsonParser.parseString(Files.readString(Path.of("resourcepack/assets/minecraft/items/" + vanilla + ".json")))
                    .getAsJsonObject().getAsJsonObject("model");
            var marked = model.getAsJsonArray("cases").get(0).getAsJsonObject();
            assertEquals(config().getStringList(base + "custom-model-data"), List.of(marked.get("when").getAsString()));
            var shown = marked.getAsJsonObject("model");
            assertEquals("oculus:item/mycel/" + item, shown.get("model").getAsString());
            assertEquals("minecraft:item/" + vanilla, model.getAsJsonObject("fallback").get("model").getAsString());
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/mycel/" + item + ".json")));
        }
    }

    @Test
    void theShadowIsComplete() throws Exception {
        for (int shade = 1; shade <= 4; shade++) {
            var skin = ImageIO.read(ASSETS.resolve("textures/item/npc/shadow_" + shade + ".png").toFile());
            int body = skin.getRGB(22, 24) >>> 24;
            assertTrue(body > 25 && body < 240, "one looks through it: " + shade + " " + body);
            for (String part : List.of("body", "head", "left_arm", "left_forearm", "left_leg", "left_shin", "right_arm", "right_forearm", "right_leg", "right_shin")) {
                assertTrue(Files.isRegularFile(ASSETS.resolve("items/npc/shadow_" + shade + "/" + part + ".json")), part);
                assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/npc/shadow_" + shade + "/" + part + ".json")), part);
            }
        }
        var scenes = config().getMapList("mycelium.shadow.scenes");
        assertTrue(scenes.size() >= 10);
        for (var scene : scenes) {
            for (Object condition : scene.get("when") instanceof List<?> list ? list : List.of()) {
                assertTrue(MyceliumSettings.CONDITIONS.contains(condition.toString().replaceFirst("^!", "")), scene.get("id") + ": " + condition);
            }
        }
    }

    /** Every dream has questions that can be asked with the keys, and answers to them. */
    @Test
    void dreamsAreComplete() throws Exception {
        List<Map<?, ?>> talks = new ArrayList<>();
        for (String dream : List.of("mycelium.dream.talks", "implant-dream.talks")) {
            assertTrue(config().getMapList(dream).size() >= 2, dream);
            talks.addAll(config().getMapList(dream));
        }
        for (Map<?, ?> talk : talks) {
            assertFalse(((List<?>) talk.get("greeting")).isEmpty());
            assertFalse(((List<?>) talk.get("farewell")).isEmpty());
            List<?> questions = (List<?>) talk.get("questions");
            assertTrue(!questions.isEmpty() && questions.size() <= 5);
            for (Object question : questions) {
                assertFalse(((Map<?, ?>) question).get("ask").toString().isBlank());
                assertFalse(((List<?>) ((Map<?, ?>) question).get("reply")).isEmpty());
            }
        }
    }

    @Test
    void dreamsAreRareUntilHalfAndCertainInTheEnd() {
        var dream = new MyceliumSettings.Dream(true, 10, 50, "", List.of(), List.of());
        assertEquals(10, dream.chance(0), 0.001);
        assertEquals(10, dream.chance(50), 0.001);
        assertEquals(55, dream.chance(75), 0.001);
        assertEquals(100, dream.chance(100), 0.001);
    }

    /** Everything the windows of the mycelium look up by id. */
    @Test
    void myceliumIsComplete() throws Exception {
        YamlConfiguration yaml = config();
        MyceliumSettings.ICONS.forEach(id -> assertTrue(yaml.isConfigurationSection("mycelium.gui.icons." + id), id));
        MyceliumSettings.TITLES.forEach(id -> assertTrue(yaml.isString("mycelium.gui.titles." + id), id));
        MyceliumSettings.SOUNDS.forEach(id -> assertTrue(yaml.isString("mycelium.sounds." + id + ".key"), id));
        NightmareSettings.SOUNDS.forEach(id -> assertTrue(yaml.isString("implant-dream.sounds." + id + ".key"), id));
        for (String thoughts : List.of("mycelium.dream.thoughts", "implant-dream.thoughts")) {
            assertFalse(yaml.getStringList(thoughts).isEmpty(), thoughts);
        }
        assertFalse(yaml.getStringList("mycelium.tincture.recipe").isEmpty());
        assertFalse(yaml.getStringList("mycelium.symptoms.whispers").isEmpty());
    }

    /** Buttons must not cover the gauges (columns 0-7 of rows 0-4) or each other. */
    @Test
    void terminalButtonsDoNotOverlap() throws Exception {
        YamlConfiguration yaml = config();
        List<Integer> slots = new ArrayList<>(List.of(yaml.getInt("gui.app-frame.navigation.back.slot")));
        for (String button : List.of("core.gui.keys.themes", "core.gui.keys.boot", "core.gui.keys.dossier",
                "core.gui.keys.journal", "core.gui.keys.lumy",
                "core.gui.keys.glitches",
                "gui.side-buttons.home", "gui.side-buttons.theme", "gui.side-buttons.lumy")) {
            slots.add(yaml.getInt(button + ".slot"));
        }
        assertEquals(slots.size(), slots.stream().distinct().count(), "overlapping slots: " + slots);
        assertTrue(slots.stream().allMatch(slot -> slot >= 45 && slot < 54 || slot % 9 == 8), slots.toString());
        for (String row : CoreSettings.ROWS) {
            assertTrue(yaml.isConfigurationSection("core.gui.rows." + row + ".icon"), row);
        }
    }

    @Test
    void everyMessageUsedInTheCodeExists() throws Exception {
        YamlConfiguration yaml = config();
        Pattern key = Pattern.compile("\"((?:core|virus|mechanic|repair|contract|firmware|notes|route|radar|implant|app|bank|dossier|board|backup|doctor|netherheat|guard|npc|mycelium)-[a-z-]+[a-z])\"");
        Pattern verdict = Pattern.compile("tell\\(sender, [^\"]*\"([a-z-]+)\"(?: : \"([a-z-]+)\")?");
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java") && !f.toString().contains("config")).toList()) {
                Matcher matcher = key.matcher(Files.readString(file));
                while (matcher.find()) {
                    if (!yaml.isString("messages." + matcher.group(1)) && !yaml.isString("messages.doctor-" + matcher.group(1))) {
                        missing.add(file.getFileName() + ": " + matcher.group(1));
                    }
                }
                matcher = verdict.matcher(Files.readString(file)); // the doctor builds its keys
                while (matcher.find()) {
                    for (String text : new String[] {matcher.group(1), matcher.group(2)}) {
                        if (text != null && !yaml.isString("messages.doctor-" + text)) {
                            missing.add("doctor-" + text);
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), missing);
    }
}
