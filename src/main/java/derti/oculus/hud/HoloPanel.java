package derti.oculus.hud;

import java.util.List;
import java.util.Locale;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Glyphs and measures of the {@code oculus:holo} font: the see-through panels that hang in the
 * world. All numbers are pixels of a panel, counted from its upper left corner, and come from
 * {@code tools/Holo.java}.
 */
public final class HoloPanel {

    /** The game draws a pixel of text this big, in blocks. */
    public static final float PIXEL = 0.025f;

    /** The dossier. */
    public static final int WIDTH = 220;
    public static final int HEIGHT = 116;
    /** Room around the panel that the glyph takes for the ornaments of the frame. */
    public static final int MARGIN = 10;
    /** Frames there are; firmware above it has the last one. */
    public static final int LEVELS = 4;
    /** Middle of the square for the portrait. */
    public static final float FACE_X = 32;
    public static final float FACE_Y = 46;
    public static final float FACE_SIZE = 40;
    public static final int TEXT_X = 63;
    public static final int NAME_Y = 22;
    public static final int ROWS_Y = 44;
    /** Where the scanning line starts and ends. */
    public static final int SCAN_TOP = 20;
    public static final int SCAN_BOTTOM = 104;
    /** Middles of the plates around the dossier. */
    public static final int RIBBON_Y = -14;
    public static final int RIBBON_ROOM = 156;
    public static final int BUTTON_X = 39;
    public static final int BUTTON_Y = HEIGHT + 16;
    /** The button for guards, below the other one. */
    public static final int INVENTORY_BUTTON_Y = BUTTON_Y + 19;
    public static final int BUTTON_WIDTH = 78;
    public static final int BUTTON_HEIGHT = 16;
    public static final int LUMI_X = 151;
    public static final int LUMI_Y = HEIGHT + 20;
    public static final int LUMI_ICON_X = LUMI_X - 58;
    public static final int LUMI_TEXT_X = LUMI_X - 43;
    public static final int LUMI_ROOM = 108;

    /** The notice about the player's own implant. */
    public static final int NOTICE_WIDTH = 170;
    public static final int NOTICE_HEIGHT = 84;
    public static final int NOTICE_EYE_Y = 23;
    public static final int NOTICE_TITLE_Y = 45;
    public static final int NOTICE_LINES_Y = 64;
    public static final int EYES = 3;

    /** The contract board. */
    public static final int BOARD_WIDTH = 176;
    public static final int BOARD_HEIGHT = 112;
    /** Middles of the two squares for items. */
    public static final int BOARD_ITEM_X = 27;
    public static final int BOARD_ITEM_Y = 38;
    public static final int BOARD_REWARD_Y = 75;
    /** Texts grow upwards from these lines. */
    public static final int BOARD_TEXT_X = 52;
    public static final int BOARD_TEXT_ROOM = 114;
    public static final int BOARD_ITEM_BOTTOM = 53;
    public static final int BOARD_REWARD_BOTTOM = 93;
    public static final int BOARD_FOOTER_Y = 103;

    /** The live inventory of somebody; places are middles of slots. */
    public static final int INVENTORY_WIDTH = 200;
    public static final int INVENTORY_HEIGHT = 158;
    public static final int SLOT = 18;
    public static final int SLOT_X = 20;
    public static final int SLOT_STEP = 20;
    /** Armor, second hand and crafting; three rows of the inventory; the hotbar. */
    public static final List<Integer> SLOT_ROWS = List.of(32, 56, 76, 96, 120);
    public static final int CURSOR_Y = 145;
    /** Middle of the line with the name of an item. */
    public static final int ITEM_NAME_X = 88;

    /** Plates of the answers in a conversation. */
    public static final List<Integer> OPTION_WIDTHS = List.of(90, 120, 150, 180, 215);
    public static final int OPTION_HEIGHT = 14;

    /** The warning before the eyes. */
    public static final int WARNING_WIDTH = 192;
    public static final int WARNING_HEIGHT = 34;
    /** What those without an implant have instead of it, and how many pictures the opening of its eye has. */
    public static final int FEELING_WIDTH = 208;
    public static final int FEELING_HEIGHT = 76;
    public static final int FEELINGS = 4;

    /** Every text block begins with a line of this width, so its left edge does not depend on the text. */
    public static final int BLOCK = 400;

    private static final Key FONT = Key.key("oculus", "holo");
    private static final String LETTERS = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ ";
    private static final int LETTER = 5 + 1;
    /** From the beginning of a label to the value. */
    private static final int VALUE = 54;

    private HoloPanel() {
    }

    /**
     * Where a part of a panel is, for a display that stands in the middle of the panel.
     *
     * @param x      pixels of the panel from its middle, as well as {@code y}
     * @param z      blocks towards the reader
     * @param size   of the part itself
     * @param scale  of the whole panel; 1 means that a pixel is {@link #PIXEL}
     * @param width  stretches the panel, as well as {@code height}
     */
    public static Transformation place(float x, float y, float z, float size, float scale, float width, float height) {
        float pixel = PIXEL * scale;
        return new Transformation(new Vector3f(x * width * pixel, y * height * pixel, z), new Quaternionf(),
                new Vector3f(size * scale * width, size * scale * height, scale), new Quaternionf());
    }

    /** @param level firmware of the implant, from 1 */
    public static Component panel(int level, TextColor color, boolean glitch) {
        return glyph(0xE000 + (glitch ? LEVELS : 0) + Math.clamp(level, 1, LEVELS) - 1, color);
    }

    public static Component scan(TextColor color) {
        return glyph(0xE008, color);
    }

    public static Component ribbon(TextColor color) {
        return glyph(0xE009, color);
    }

    /** @param hot the reader looks at it */
    public static Component button(TextColor color, boolean hot) {
        return glyph(hot ? 0xE00B : 0xE00A, color);
    }

    public static Component inventoryButton(TextColor color, boolean hot) {
        return glyph(hot ? 0xE01B : 0xE01A, color);
    }

    public static Component inventory(TextColor color) {
        return glyph(0xE019, color);
    }

    /** The frame around what the player holds. */
    public static Component heldSlot(TextColor color) {
        return glyph(0xE01C, color);
    }

    public static Component lumiPlate(TextColor color) {
        return glyph(0xE00C, color);
    }

    /** Lumi in her own colors. */
    public static Component lumi() {
        return glyph(0xE00D, NamedTextColor.WHITE);
    }

    public static Component notice(TextColor color) {
        return glyph(0xE00E, color);
    }

    /** @param step from 0, closed, to {@link #EYES} - 1, wide open */
    public static Component eye(TextColor color, int step) {
        return glyph(0xE010 + step, color);
    }

    public static Component board(TextColor color) {
        return glyph(0xE018, color);
    }

    /** @return number of the narrowest plate that is this wide, or of the widest one */
    public static int optionSize(int width) {
        int size = 0;
        while (size < OPTION_WIDTHS.size() - 1 && OPTION_WIDTHS.get(size) < width) {
            size++;
        }
        return size;
    }

    /** @param hot the player has chosen it @param set 0 takes the color, 1 is paper, 2 the dark slab, 3 the mycelium */
    public static Component option(TextColor color, int size, boolean hot, int set) {
        return glyph(0xE020 + set * 0x10 + (hot ? 8 : 0) + size, color);
    }

    /** In its own colors. @param hot it flashes */
    public static Component warning(boolean hot) {
        return glyph(hot ? 0xE061 : 0xE060, NamedTextColor.WHITE);
    }

    /** @param open from 0 to {@link #FEELINGS} - 1 */
    public static Component feeling(int open) {
        return glyph(0xE062 + Math.clamp(open, 0, FEELINGS - 1), NamedTextColor.WHITE);
    }

    private static Component glyph(int code, TextColor color) {
        return Component.text(Character.toString(code), color).font(FONT);
    }

    /** The invisible first line of a block. */
    public static Component block() {
        return block(BLOCK);
    }

    public static Component block(int width) {
        return Component.text(HudPlates.shift(width)).font(FONT);
    }

    /** Text in pixel letters: Cyrillic capitals and spaces. */
    public static Component letters(String text, TextColor color) {
        return Component.text(pixels(text, Integer.MAX_VALUE), color).font(FONT);
    }

    /** A label in pixel letters; the pen always ends where the values begin. */
    public static Component label(String label, TextColor color) {
        String text = pixels(label, VALUE / LETTER);
        return Component.text(text + HudPlates.shift(VALUE - text.length() * LETTER), color).font(FONT);
    }

    private static String pixels(String text, int length) {
        StringBuilder result = new StringBuilder();
        for (char letter : text.toUpperCase(Locale.ROOT).toCharArray()) {
            if (result.length() < length) {
                result.append(LETTERS.indexOf(letter) < 0 ? ' ' : letter);
            }
        }
        return result.toString();
    }
}
