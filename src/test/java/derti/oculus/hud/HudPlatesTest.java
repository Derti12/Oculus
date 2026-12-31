package derti.oculus.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.Themes;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

/** Measures plates the way the game does, so a change in the pack cannot silently shift the text. */
class HudPlatesTest {

    private static final Path ASSETS = Path.of("resourcepack/assets/oculus");
    private static final ThemeSpec PLUSH = new ThemeSpec("p", "p", Material.WHITE_DYE, NamedTextColor.WHITE,
            NamedTextColor.GRAY, NamedTextColor.DARK_GRAY, Material.STONE, Material.STONE, 10, 1);
    private static final ThemeSpec THEME = new ThemeSpec("t", "t", Material.WHITE_DYE, NamedTextColor.WHITE,
            NamedTextColor.GRAY, NamedTextColor.DARK_GRAY, Material.STONE, Material.STONE, 0, 1);

    /** Advance of every character of a font: its last non-empty column, scaled, plus one. */
    static Map<Integer, Integer> advances(String font) throws Exception {
        Map<Integer, Integer> result = new HashMap<>();
        JsonArray providers = JsonParser.parseString(Files.readString(ASSETS.resolve("font/" + font + ".json")))
                .getAsJsonObject().getAsJsonArray("providers");
        for (JsonElement element : providers) {
            JsonObject provider = element.getAsJsonObject();
            if (provider.get("type").getAsString().equals("space")) {
                provider.getAsJsonObject("advances").entrySet()
                        .forEach(entry -> result.put(entry.getKey().codePointAt(0), entry.getValue().getAsInt()));
                continue;
            }
            BufferedImage image = ImageIO.read(ASSETS.resolve("textures/"
                    + provider.get("file").getAsString().replace("oculus:", "")).toFile());
            assertTrue(image.getWidth() <= 256 * 2 && image.getHeight() <= 256, provider.toString());
            int height = provider.get("height").getAsInt();
            assertTrue(provider.get("ascent").getAsInt() <= height, "the game rejects ascent > height");
            int[] chars = provider.getAsJsonArray("chars").get(0).getAsString().codePoints().toArray();
            int cell = image.getWidth() / chars.length;
            for (int i = 0; i < chars.length; i++) {
                int width = 0;
                for (int x = 0; x < cell; x++) {
                    for (int y = 0; y < image.getHeight(); y++) {
                        if (image.getRGB(i * cell + x, y) >>> 24 != 0) {
                            width = x + 1;
                        }
                    }
                }
                result.put(chars[i], (int) (0.5 + width * (double) height / image.getHeight()) + 1);
            }
        }
        return result;
    }

    private static int width(Component component, Map<Integer, Integer> advances) {
        int width = component instanceof TextComponent text
                ? text.content().codePoints().map(c -> {
                    assertTrue(advances.containsKey(c), "not in the font: " + Integer.toHexString(c));
                    return advances.get(c);
                }).sum() : 0;
        return width + component.children().stream().mapToInt(child -> width(child, advances)).sum();
    }

    @Test
    void textNeverMovesThePlate() throws Exception {
        Map<Integer, Integer> advances = advances("hud");
        for (String text : new String[] {"5м", "124м", "99999м", "0/2", "100/200", "---", "?7?м", "123456789"}) {
            assertEquals(75, width(HudPlates.plate(THEME, HudPlates.Icon.PLACE, text), advances), text);
        }
        assertEquals(75 + 4 + 75, width(HudPlates.route(THEME, "12м", "3/8"), advances));
        assertEquals(59, width(HudPlates.done(THEME), advances));
        assertEquals(59, width(HudPlates.error(), advances));
    }

    /** The gauge has no width, so its place does not depend on the heat; the sweat covers the middle of the screen. */
    @Test
    void heatGaugeStaysWhereItIs() throws Exception {
        Map<Integer, Integer> advances = advances("heat");
        for (int percent : new int[] {-5, 0, 20, 50, 100, 130}) {
            for (int offset : new int[] {98, 128, 0, -170}) {
                assertEquals(0, width(HeatHud.gauge(THEME, percent, offset, percent >= 50), advances), percent + " " + offset);
            }
        }
        for (int frame = 0; frame < HeatHud.FRAMES; frame++) {
            assertEquals(121, width(HeatHud.sweat(frame), advances), "frame " + frame);
        }
        assertTrue(!advances.containsKey(0xE100 + HeatHud.FRAMES));
        BufferedImage last = ImageIO.read(ASSETS.resolve("textures/hud/sweat_" + (HeatHud.FRAMES - 1) + ".png").toFile());
        for (int pixel : last.getRGB(0, 0, last.getWidth(), last.getHeight(), null, 0, last.getWidth())) {
            assertTrue(pixel >>> 24 < 25, "the last picture stays on the screen and must be invisible");
        }
    }

    @Test
    void shiftsAddUp() throws Exception {
        Map<Integer, Integer> advances = advances("hud");
        for (int pixels : new int[] {0, 1, -1, 75, -75, 300, -511}) {
            assertEquals(pixels, width(Component.text(HudPlates.shift(pixels)), advances));
        }
    }

    /** Whatever is written on the bank panel, the pen comes back to where the title starts. */
    @Test
    void bankPanelNeverMovesTheTitle() throws Exception {
        Map<Integer, Integer> advances = advances("bank");
        for (BankPanel.Kind kind : BankPanel.Kind.values()) {
            for (long amount : new long[] {-5, 0, 7, 64, 999, 1000, 12_480, 1_234_567, Long.MAX_VALUE}) {
                for (String caption : new String[] {"Банк", "Новый счёт", "Очень длинное название", "Bank 1"}) {
                    for (int i = 0; i < 4; i++) {
                        List<Integer> sockets = List.of(List.<Integer>of(), List.of(0, 7), List.of(0, 1, 2, 3, 4, 5, 6, 7), List.of(5)).get(i);
                        var extras = new BankPanel.Extras(i % 2 == 1, i >= 2);
                        for (boolean office : new boolean[] {false, true}) {
                            assertEquals(0, width(BankPanel.title(office, kind, sockets, extras, caption, amount, NamedTextColor.GOLD),
                                    advances), office + " " + kind + " " + caption + " " + amount);
                        }
                    }
                }
            }
        }
        for (char letter : "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ ".toCharArray()) {
            assertEquals(6, advances.get((int) letter), Character.toString(letter));
        }
    }

    /** Texts of the hologram start at the same place whatever is written on it. */
    @Test
    void hologramIsMeasuredCorrectly() throws Exception {
        Map<Integer, Integer> advances = advances("holo");
        var color = NamedTextColor.GOLD;
        for (int level = 0; level <= HoloPanel.LEVELS + 1; level++) { // levels outside the drawn ones, too
            assertEquals(HoloPanel.WIDTH + 2 * HoloPanel.MARGIN + 1, width(HoloPanel.panel(level, color, false), advances));
            assertEquals(HoloPanel.WIDTH + 2 * HoloPanel.MARGIN + 1, width(HoloPanel.panel(level, color, true), advances));
        }
        assertEquals(1, width(HoloPanel.scan(color), advances) % 2);
        assertEquals(HoloPanel.BLOCK, width(HoloPanel.block(), advances));
        for (String label : new String[] {"Статус", "ПРОШИВКА", "", "Очень длинная", "ID 7", "Ёж"}) {
            assertEquals(54, width(HoloPanel.label(label, color), advances), label);
        }
        for (int level = 1; level <= HoloPanel.LEVELS; level++) {
            BufferedImage panel = ImageIO.read(ASSETS.resolve("textures/holo/panel_" + level + ".png").toFile());
            assertEquals(HoloPanel.WIDTH + 2 * HoloPanel.MARGIN, panel.getWidth());
            assertEquals(HoloPanel.HEIGHT + 2 * HoloPanel.MARGIN, panel.getHeight());
            // See-through, but above the 10% of opacity below which the game draws nothing.
            int glass = panel.getRGB(HoloPanel.MARGIN + HoloPanel.WIDTH - 20, HoloPanel.MARGIN + HoloPanel.ROWS_Y + 3) >>> 24;
            assertTrue(glass > 60 && glass < 220, "opacity " + glass);
        }
        // Every plate must be measured by its whole picture, otherwise the game shifts it aside.
        Map<Component, Integer> plates = Map.of(HoloPanel.ribbon(color), 176, HoloPanel.button(color, false), HoloPanel.BUTTON_WIDTH,
                HoloPanel.button(color, true), HoloPanel.BUTTON_WIDTH, HoloPanel.lumiPlate(color), 138, HoloPanel.lumi(), 16,
                HoloPanel.notice(color), HoloPanel.NOTICE_WIDTH, HoloPanel.eye(color, 0), 60, HoloPanel.eye(color, 2), 60,
                HoloPanel.board(color), HoloPanel.BOARD_WIDTH);
        for (var plate : plates.entrySet()) {
            assertEquals(plate.getValue() + 1, width(plate.getKey(), advances), plate.toString());
        }
        Map<Component, Integer> guards = Map.of(HoloPanel.inventory(color), HoloPanel.INVENTORY_WIDTH,
                HoloPanel.inventoryButton(color, false), HoloPanel.BUTTON_WIDTH, HoloPanel.inventoryButton(color, true), HoloPanel.BUTTON_WIDTH,
                HoloPanel.heldSlot(color), HoloPanel.SLOT + 4);
        for (var plate : guards.entrySet()) {
            assertEquals(plate.getValue() + 1, width(plate.getKey(), advances), plate.toString());
        }
        assertEquals(HoloPanel.BOARD_TEXT_ROOM, width(HoloPanel.block(HoloPanel.BOARD_TEXT_ROOM), advances));
        assertEquals(6 * 15, width(HoloPanel.letters("Имплант активен", color), advances));
    }

    /** Slots are drawn by the pack, items are put there by the code: the frame of every slot must be where the code thinks. */
    @Test
    void inventorySlotsAreWhereItemsAre() throws Exception {
        BufferedImage panel = ImageIO.read(ASSETS.resolve("textures/holo/inventory.png").toFile());
        assertEquals(HoloPanel.INVENTORY_WIDTH, panel.getWidth());
        assertEquals(HoloPanel.INVENTORY_HEIGHT, panel.getHeight());
        for (int slot = 0; slot < 46; slot++) {
            int x = HoloPanel.SLOT_X + (slot == 45 ? 8 : slot % 9) * HoloPanel.SLOT_STEP;
            int y = slot == 45 ? HoloPanel.CURSOR_Y : HoloPanel.SLOT_ROWS.get(slot / 9);
            int half = HoloPanel.SLOT / 2;
            for (int[] corner : new int[][] {{x - half, y - half}, {x + half - 1, y - half}, {x - half, y + half - 1}, {x + half - 1, y + half - 1}}) {
                assertEquals(255, panel.getRGB(corner[0], corner[1]) & 255, "slot " + slot);
            }
            assertTrue((panel.getRGB(x - half + 1, y - half + 1) & 255) < 40, "slot " + slot);
        }
    }

    /** The casing is drawn from the left of the title and must not move the title itself. */
    @Test
    void windowBackgroundsReturnToTheTitle() throws Exception {
        Map<Integer, Integer> advances = advances("gui");
        for (Themes.Screen screen : Themes.Screen.values()) {
            if (screen == Themes.Screen.CATALOG) {
                continue; // it only hangs in the world
            }
            boolean office = screen == Themes.Screen.OFFICE; // one background for every kind of panel, no themes
            boolean mycelium = screen == Themes.Screen.MYCELIUM; // a main window and a list
            for (int theme = 0; theme < (office ? BankPanel.Kind.values().length : mycelium ? 2 : 13); theme++) {
                int moves = screen == Themes.Screen.BANK || office ? 0xF003 : theme > 9 && !mycelium ? 0xF005 : 0xF001;
                assertEquals(0, advances.get(moves) + advances.get(0xE000 + 0x100 * screen.ordinal() + theme) + advances.get(moves + 1));
            }
            for (int growth = 0; growth <= 3; growth++) { // what grows on a window must not move its title
                assertEquals(0, width(Themes.title(Component.empty(), THEME, screen, growth), advances));
                if (!office && !mycelium) {
                    assertEquals(0, width(Themes.title(Component.empty(), PLUSH, screen, growth), advances));
                }
            }
        }
    }
}
