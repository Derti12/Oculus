package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.Text;
import derti.oculus.gui.applications.CatalogMenu;
import derti.oculus.config.ThemeSpec;
import derti.oculus.hud.HoloPanel;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The mechanic's body, his texts and the font they are drawn with. */
class NpcTest {

    private static final Path ASSETS = Path.of("resourcepack/assets/oculus");

    private static YamlConfiguration config() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(new InputStreamReader(NpcTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        return yaml;
    }

    /** From the feet to the end of an arm in this pose, in blocks. */
    private static Vector3f hand(NpcPose pose, Part arm, float yaw) {
        NpcPose.Placed placed = pose.place(arm == Part.LEFT_ARM ? Part.LEFT_FOREARM : Part.RIGHT_FOREARM, yaw);
        return placed.turn().transform(new Vector3f(0, -6 * NpcPose.SCALE / 16, 0)).add(placed.at());
    }

    private static NpcPose middle(Gesture gesture) {
        return NpcPose.of(gesture, gesture.ticks / 2, 0, 0, 0);
    }

    @Test
    void jointsAreWhereAPlayerHasThem() {
        NpcPose pose = new NpcPose();
        assertEquals(24 * NpcPose.SCALE / 16, pose.place(Part.HEAD, 0).at().y, 1e-4);
        assertTrue(pose.place(Part.RIGHT_ARM, 0).at().x < 0, "looking south, the right hand is in the west");
        assertTrue(pose.place(Part.RIGHT_ARM, 90).at().z < 0, "looking west, the right hand is in the north");
        assertTrue(NpcPose.of(Gesture.WORK, 40, 0, 0, 0).place(Part.LEFT_ARM, 0).turn().transform(new Vector3f(0, -1, 0)).z > 0.5,
                "the tool is held forward");
    }

    @Test
    void idleGesturesLookLikeTheirNames() {
        NpcPose stretch = middle(Gesture.STRETCH);
        assertTrue(hand(stretch, Part.LEFT_ARM, 0).y > 1.7 && hand(stretch, Part.RIGHT_ARM, 0).y > 1.7, "both hands are up");
        Vector3f head = middle(Gesture.SCRATCH).place(Part.HEAD, 0).at().add(0, 0.23f, 0);
        Vector3f scratching = hand(middle(Gesture.SCRATCH), Part.LEFT_ARM, 0);
        assertTrue(scratching.z < head.z - 0.1 && scratching.distance(head) < 0.55, "the hand is behind the head: " + scratching);
        assertTrue(hand(middle(Gesture.SCRATCH), Part.RIGHT_ARM, 0).y < 1, "the other hand stays down");
        assertTrue(Math.abs(NpcPose.of(Gesture.LOOK_AROUND, Gesture.LOOK_AROUND.ticks / 4, 0, 0, 0).of(Part.HEAD)[1]) > 40);
        for (Gesture gesture : List.of(Gesture.STRETCH, Gesture.SCRATCH, Gesture.LOOK_AROUND, Gesture.STOW, Gesture.PONDER, Gesture.HANDS)) {
            for (Part part : Part.values()) { // ends where standing begins
                for (int axis = 0; axis < 3; axis++) {
                    assertEquals(NpcPose.of(Gesture.STAND, 0, 0, 0, 0).of(part)[axis],
                            NpcPose.of(gesture, gesture.ticks, 0, 0, 0).of(part)[axis], 0.01, gesture + " " + part);
                }
            }
        }
    }

    @Test
    void toolComesOutOfThePocket() {
        assertEquals(0, NpcPose.toolOut(Gesture.STAND, 40));
        assertEquals(0, NpcPose.toolOut(Gesture.WORK, 7));
        assertEquals(1, NpcPose.toolOut(Gesture.WORK, NpcPose.TOOL_READY));
        assertEquals(0, NpcPose.toolOut(Gesture.STOW, Gesture.STOW.ticks));
        Vector3f appears = hand(NpcPose.of(Gesture.WORK, 9, 0, 0, 0), Part.LEFT_ARM, 0);
        assertTrue(appears.y < 0.9 && appears.z < 0 && appears.x > 0.2, "at the left hip: " + appears);
    }

    @Test
    void everyPartHasAModel() throws Exception {
        for (Part part : Part.STUMP) {
            assertTrue(Files.isRegularFile(ASSETS.resolve("items/" + SkinLibrary.STUMP + part.model() + ".json")), part.model());
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/" + SkinLibrary.STUMP + part.model() + ".json")), part.model());
        }
        for (String part : List.of("head", "body", "right_arm", "left_arm", "left_arm_live", "right_forearm", "left_forearm", "right_leg", "left_leg", "right_shin", "left_shin")) {
            assertTrue(Files.isRegularFile(ASSETS.resolve("items/" + SkinLibrary.AMELIE + part + ".json")), part);
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/" + SkinLibrary.AMELIE + part + ".json")), part);
        }
        for (Part part : Part.MERCHANT) {
            assertTrue(Files.isRegularFile(ASSETS.resolve("items/" + SkinLibrary.MERCHANT + part.model() + ".json")), part.model());
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/" + SkinLibrary.MERCHANT + part.model() + ".json")), part.model());
        }
        for (Part part : Part.USUAL) {
            for (String folder : List.of(SkinLibrary.MECHANIC, SkinLibrary.USUAL)) {
                assertTrue(Files.isRegularFile(ASSETS.resolve("items/" + folder + part.model() + ".json")), folder + part.model());
                assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/" + folder + part.model() + ".json")), folder + part.model());
            }
            if (part.name().endsWith("ARM")) {
                assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/npc/wide/" + part.model() + ".json")), part.model());
            }
        }
        assertEquals(64, ImageIO.read(ASSETS.resolve("textures/item/npc/mechanic.png").toFile()).getHeight());
    }

    @Test
    void elbowsBendForward() {
        for (Part[] arm : new Part[][] {{Part.RIGHT_ARM, Part.RIGHT_FOREARM}, {Part.LEFT_ARM, Part.LEFT_FOREARM}}) {
            NpcPose straight = new NpcPose();
            assertEquals(18 * NpcPose.SCALE / 16, straight.place(arm[1], 0).at().y, 1e-4, "elbow four pixels below the shoulder");
            straight.of(arm[1])[0] = -90;
            assertTrue(hand(straight, arm[0], 0).z > 0.3, "the hand is before him");
        }
        NpcPose hush = NpcPose.of(Gesture.HUSH, 40, 0, 0, 0);
        Vector3f head = hush.place(Part.HEAD, 0).at().add(0, 0.12f, 0.24f);
        assertTrue(hand(hush, Part.RIGHT_ARM, 0).distance(head) < 0.32, "a finger at the lips: " + hand(hush, Part.RIGHT_ARM, 0) + " " + head);
    }

    @Test
    void lookedAtFromManySides() throws Exception {
        YamlConfiguration yaml = config();
        Set<TalkCamera.Shot> shots = new HashSet<>();
        for (String id : NpcSettings.SPEECH) {
            for (int line = 0; line < yaml.getStringList("npc.speech." + id).size(); line++) {
                shots.add(Acting.of(id, line, true).shot());
                TalkCamera.Shot still = Acting.of(id, line, false).shot();
                assertTrue(still == TalkCamera.Shot.WIDE || still == TalkCamera.Shot.FACE, id);
            }
        }
        assertEquals(Set.of(TalkCamera.Shot.WIDE, TalkCamera.Shot.FACE, TalkCamera.Shot.NPC, TalkCamera.Shot.CLOSE, TalkCamera.Shot.SHOULDER), shots);
        for (String id : List.of("install", "cure-work", "upgrade-work", "purge-work")) { // the end of the work waits for his hands
            for (int line = 0; line < 4; line++) {
                assertEquals(Gesture.WORK, Acting.of(id, line, true).gesture(), id);
            }
        }
        assertEquals(Gesture.NERVOUS, Acting.of("harm-9", 0, true).gesture());
    }

    /** A letter the font does not have is an empty box on the screen. */
    @Test
    void everythingHeSaysCanBeDrawnAndFits() throws Exception {
        YamlConfiguration yaml = config();
        Set<Integer> letters = new HashSet<>(Set.of((int) ' '));
        JsonObject font = JsonParser.parseString(Files.readString(ASSETS.resolve("font/talk/panel_1.json"))).getAsJsonObject();
        for (JsonElement provider : font.getAsJsonArray("providers")) {
            if (provider.getAsJsonObject().has("chars")) {
                provider.getAsJsonObject().getAsJsonArray("chars").forEach(row -> row.getAsString().chars().forEach(letters::add));
            }
        }
        String name = yaml.getString("npc.name");
        List<String> texts = new ArrayList<>(List.of(name, yaml.getString("npc.hint"), "Player_0123456789"));
        Set<String> ids = yaml.getConfigurationSection("npc.speech").getKeys(false);
        assertTrue(ids.containsAll(NpcSettings.SPEECH), ids.toString());
        for (String id : ids) {
            assertFalse(yaml.getStringList("npc.speech." + id).isEmpty(), id);
            for (String line : yaml.getStringList("npc.speech." + id)) {
                for (TalkStyle style : TalkStyle.values()) {
                    List<String> pieces = NpcSettings.pieces(filled(line), style.rows, style.letters);
                    assertEquals(filled(line), String.join(" ", pieces));
                    assertTrue(pieces.size() == 1 || pieces.stream().allMatch(piece -> piece.length() > 12), pieces.toString());
                    for (String piece : pieces) {
                        List<String> lines = Text.wrap(piece, style.letters);
                        assertTrue(lines.size() <= style.rows, piece);
                        assertTrue(lines.stream().allMatch(row -> TalkText.width(row) <= style.room), piece);
                        texts.addAll(lines);
                    }
                }
            }
        }
        for (String text : texts) {
            assertTrue(text.chars().allMatch(letters::contains), text);
            assertTrue(TalkText.width(text) <= TalkStyle.OCULUS.room, text);
        }
        for (String option : NpcSettings.OPTIONS) {
            assertTrue(TalkText.width(filled(yaml.getString("npc.options." + option))) <= 190, option);
        }
        for (String id : NpcSettings.TOASTS) {
            assertPlateFits(yaml.getStringList("npc.toasts." + id + ".lines").stream().map(NpcTest::filled).toList());
        }
    }

    private static String filled(String text) {
        String filled = text.replace("<player>", "Player_012345678").replace("<firmware>", "СИНГУЛЯРНОСТЬ").replace("<price>", "1 000 АР").replace("<left>", "11 ч 59 мин").replace("<find>", "раковины наутилуса – 3")
                .replace("<finds>", "осколки эха – 2, сердце моря, обломки пластинки – 3, раковины наутилуса – 3").replace("<cut>", "1 000 АР").replace("<dose>", "1 000 АР")
                .replaceAll("<(visits|cures|days|integrity|percent)>", "100");
        assertFalse(filled.contains("<"), filled);
        return filled;
    }

    private static void assertPlateFits(List<String> lines) {
        List<String> plate = TalkText.rows(lines);
        assertFalse(plate.stream().anyMatch(line -> line.endsWith("…")), plate.toString());
        assertTrue(plate.stream().allMatch(line -> TalkText.width(line) <= TalkText.PLATE_ROOM), plate.toString());
    }

    /** What is written in the catalogue must fit on its pages, see CatalogMenu. */
    @Test
    void catalogueHasRoomForEverything() throws Exception {
        YamlConfiguration yaml = config();
        List<List<String>> about = new ArrayList<>();
        for (String level : List.of("v2", "v3", "v4")) {
            assertTrue(yaml.getInt("core.firmware.levels." + level + ".price") > 0, level);
            about.add(yaml.getStringList("core.firmware.levels." + level + ".features").stream().map(line -> line.replaceAll("<[^>]+>", "")).toList());
        }
        for (String theme : yaml.getConfigurationSection("themes.list").getKeys(false)) {
            if (yaml.getInt("themes.list." + theme + ".price") > 0) {
                about.add(yaml.getStringList("themes.list." + theme + ".about"));
                String model = yaml.getString("themes.list." + theme + ".item-model").replace("oculus:", "");
                assertTrue(Files.isRegularFile(ASSETS.resolve("items/" + model + ".json")), model);
            }
        }
        assertEquals(6, about.size());
        for (List<String> lines : about) {
            List<String> rows = CatalogMenu.about(lines);
            assertTrue(rows.size() <= CatalogMenu.ABOUT_LINES && !rows.isEmpty(), rows.toString());
            assertTrue(rows.stream().allMatch(row -> Text.width(row) <= CatalogMenu.ABOUT_WIDTH), rows.toString());
        }
        for (String button : List.of("buy", "wear", "worn", "installed", "later")) {
            assertTrue(Text.width(yaml.getString("npc.catalog." + button).replace("<level>", "3")) <= 78, button);
        }
        assertTrue(Text.width(yaml.getString("npc.catalog.title") + yaml.getString("npc.catalog.balance").replace("<price>", "100 000 АР")) <= 170);
        assertTrue(Text.width(yaml.getString("npc.catalog.owned")) <= 78);
        assertTrue(Text.width(yaml.getString("npc.catalog.hint")) <= CatalogMenu.ABOUT_WIDTH);
    }

    @Test
    void greetingDependsOnWhatHeRemembers() {
        assertEquals("greeting", Workshop.greeting(false, false, false, 0, 0, false));
        assertEquals("greeting-undecided", Workshop.greeting(false, false, false, 1, 30, false));
        assertEquals("greeting-known", Workshop.greeting(true, false, false, 0, 0, false));
        assertEquals("greeting-again", Workshop.greeting(true, false, false, 3, 6, false));
        assertEquals("greeting-long", Workshop.greeting(true, false, false, 3, 7, true));
        assertEquals("greeting-patient", Workshop.greeting(true, false, false, 3, 1, true));
        assertEquals("greeting-back", Workshop.greeting(true, false, true, 3, 0, true));
        assertEquals("greeting-infected", Workshop.greeting(true, true, true, 0, 0, false));
    }

    @Test
    void newGesturesEndWhereStandingBegins() {
        for (Gesture gesture : List.of(Gesture.NOD, Gesture.GOODBYE, Gesture.START)) {
            for (Part part : Part.values()) {
                for (int axis = 0; axis < 3; axis++) {
                    assertEquals(NpcPose.of(Gesture.STAND, 0, 0, 0, 0).of(part)[axis],
                            NpcPose.of(gesture, gesture.ticks, 0, 0, 0).of(part)[axis], 0.01, gesture + " " + part);
                }
            }
        }
        assertTrue(NpcPose.of(Gesture.SLEEP, 160, 0, 0, 0).of(Part.HEAD)[0] > 35, "the head hangs");
        assertTrue(hand(NpcPose.of(Gesture.START, 6, 0, 0, 0), Part.LEFT_ARM, 0).z > 0.3, "hands before him");
    }

    private static final ThemeSpec THEME = new ThemeSpec("t", "t", Material.STONE, TextColor.color(0xD8CC90), TextColor.color(0xA79E6E),
            TextColor.color(0x7A7250), Material.STONE, Material.STONE, 0, 1);

    /** Widths of everything in a font that is no letter of the game. */
    private static Map<Integer, Integer> widths(String name) throws Exception {
        Map<Integer, Integer> widths = new HashMap<>();
        JsonObject font = JsonParser.parseString(Files.readString(ASSETS.resolve("font/" + name + ".json"))).getAsJsonObject();
        for (JsonElement element : font.getAsJsonArray("providers")) {
            JsonObject provider = element.getAsJsonObject();
            if (provider.has("advances")) {
                provider.getAsJsonObject("advances").entrySet()
                        .forEach(space -> widths.put(space.getKey().codePointAt(0), space.getValue().getAsInt()));
            } else if (provider.get("file").getAsString().startsWith("oculus:")) {
                var image = ImageIO.read(ASSETS.resolve("textures/" + provider.get("file").getAsString().substring(7)).toFile());
                assertTrue(image.getWidth() <= 256 && image.getHeight() <= 256);
                assertEquals(image.getHeight(), provider.get("height").getAsInt());
                widths.put(provider.getAsJsonArray("chars").get(0).getAsString().codePointAt(0), image.getWidth() + 1);
            }
        }
        return widths;
    }

    /** A text whose width is not zero would be moved from the middle, and everything on it with it. */
    @Test
    void panelsStayInTheMiddle() throws Exception {
        List<String> rows = TalkText.rows(List.of("Новая прошивка уже установлена, <player>. Загляни в CORE и посмотри, что изменилось."));
        List<Component> all = new ArrayList<>();
        for (TalkStyle style : TalkStyle.values()) {
            TalkLook look = TalkLook.of(style, THEME);
            for (String name : List.of("Я", "Борис", "Player_0123456789", "Щ".repeat(NpcCard.NAME_LENGTH))) {
                all.add(TalkText.hint(look, name, "Колесо", true));
            }
            all.add(TalkText.speech(look, "Борис", "слово ".repeat(17).strip(), 60, true, true));
            all.add(TalkText.speech(look, "Борис", "Да.", 0, false, true));
            for (int step = 0; step <= TalkText.OPEN; step++) {
                all.add(TalkText.panel(look, step));
            }
            for (int visible = 0; visible <= rows.size(); visible++) {
                all.add(TalkText.plate(look, visible % Catalog.SIGNS.size(), "ПРОШИВКА", rows, visible, visible / 7.0));
            }
        }
        Map<Integer, Integer> glyphs = widths("talk");
        for (Component text : all) {
            int width = 0;
            for (Component part : text.children()) {
                String content = ((TextComponent) part).content();
                String font = part.font().value();
                assertTrue(Files.isRegularFile(ASSETS.resolve("font/" + font + ".json")), font);
                width += font.equals("talk") ? content.codePoints().map(glyphs::get).sum() : TalkText.width(content);
            }
            assertEquals(0, width, text.toString());
        }
        assertTrue(glyphs.keySet().containsAll(List.of(0xE011 + TalkText.PLATE_ROWS - 1, 0xE020 + TalkText.PLATE_ROWS,
                0xE111 + TalkText.PLATE_ROWS - 1, 0xE120 + TalkText.PLATE_ROWS, 0xE108 + TalkText.TAGS.size() - 1,
                0xE211 + TalkText.PLATE_ROWS - 1, 0xE220 + TalkText.PLATE_ROWS, 0xE208 + TalkText.TAGS.size() - 1,
                0xE311 + TalkText.PLATE_ROWS - 1, 0xE320 + TalkText.PLATE_ROWS, 0xE308 + TalkText.TAGS.size() - 1,
                0xE411 + TalkText.PLATE_ROWS - 1, 0xE420 + TalkText.PLATE_ROWS, 0xE408 + TalkText.TAGS.size() - 1, 0xE040 + Catalog.SIGNS.size() - 1)));
    }

    @Test
    void platesOfAnswersAreAsWideAsTheCodeThinks() throws Exception {
        for (int i = 0; i < HoloPanel.OPTION_WIDTHS.size(); i++) {
            for (String kind : List.of("", "_hot")) {
                for (String style : List.of("paper_", "grim_", "mycel_", "cloak_")) {
                    var strip = ImageIO.read(ASSETS.resolve("textures/holo/option_" + style + i + kind + ".png").toFile());
                    assertEquals(HoloPanel.OPTION_WIDTHS.get(i), strip.getWidth());
                }
                var image = ImageIO.read(ASSETS.resolve("textures/holo/option_" + i + kind + ".png").toFile());
                assertEquals(HoloPanel.OPTION_WIDTHS.get(i), image.getWidth());
                assertEquals(HoloPanel.OPTION_HEIGHT, image.getHeight());
            }
        }
        assertEquals(0, HoloPanel.optionSize(10));
        assertEquals(1, HoloPanel.optionSize(91));
        assertEquals(4, HoloPanel.optionSize(999));
    }

    /** The game refuses a whole font when a letter would be higher than itself. */
    @Test
    void noGlyphIsHigherThanItself() throws Exception {
        List<Path> fonts = new ArrayList<>(List.of(ASSETS.resolve("font/talk.json"), ASSETS.resolve("font/holo.json"), ASSETS.resolve("font/map.json")));
        try (var files = Files.list(ASSETS.resolve("font/talk"))) {
            files.forEach(fonts::add);
        }
        for (Path font : fonts) {
            for (JsonElement element : JsonParser.parseString(Files.readString(font)).getAsJsonObject().getAsJsonArray("providers")) {
                JsonObject provider = element.getAsJsonObject();
                assertTrue(!provider.has("ascent") || provider.get("ascent").getAsInt() <= provider.get("height").getAsInt(), font + " " + provider.get("file"));
            }
        }
    }

    @Test
    void anyTextFitsOnAPlate() {
        assertEquals(List.of("Раз", "Два три"), TalkText.rows(List.of("Раз", "", "Два   три ")));
        assertEquals(List.of(), TalkText.rows(List.of()));
        for (String text : List.of("щ".repeat(150), "Ж ".repeat(300), "Длинный текст, который никак не помещается. ".repeat(9))) {
            List<String> rows = TalkText.rows(List.of(text));
            assertTrue(rows.size() <= TalkText.PLATE_ROWS && rows.stream().allMatch(row -> TalkText.width(row) <= TalkText.PLATE_ROOM), rows.toString());
        }
        assertTrue(TalkText.rows(List.of("слово ".repeat(80))).getLast().endsWith("…"));
        assertTrue(TalkText.width(TalkText.cut("ОЧЕНЬ ДЛИННЫЙ ЗАГОЛОВОК", TalkText.TITLE_ROOM)) <= TalkText.TITLE_ROOM);
    }
}
