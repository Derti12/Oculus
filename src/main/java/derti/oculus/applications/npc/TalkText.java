package derti.oculus.applications.npc;

import derti.oculus.config.Text;
import derti.oculus.hud.HudPlates;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * The see-through panels of a conversation that are a part of the interface: the one with the words at the bottom
 * (the text above the hotbar) and the plate on the left (the title of a boss bar). Drawn with the {@code oculus:talk}
 * font; the letters of every line have a font of their own, which is only lower. The sizes come from
 * {@code tools/Npc.java}, {@code tools/Holo.java}, {@code tools/Paper.java}, {@code tools/Grim.java} and {@code tools/Mycel.java}. The codes of
 * every other style are {@link #SET} higher.
 */
final class TalkText {

    /** Of the panel while it unfolds; the last one is open. */
    static final int OPEN = 2;
    private static final int SET = 0x100;
    /** What grows out of the dark window takes this much on both sides of it. */
    private static final int GROWTH = 32;
    /** Widths of the tags for a name. */
    static final List<Integer> TAGS = List.of(64, 100, 150, 212);
    /** Of a tag that is no paper for letters: the arrow, the clip, and the edge before the name. */
    private static final int TAG_MARGIN = 26;

    static final int PLATE_ROWS = 8;
    static final int PLATE_ROOM = 114;
    static final int TITLE_ROOM = 102;
    private static final int PLATE_X = -210;
    private static final int PLATE_WIDTH = 130;
    private static final int PLATE_LINE = 118;

    private static final Key FONT = Key.key("oculus", "talk");
    private static final Key TITLE = Key.key("oculus", "talk/title");
    /** Widths of the letters of the game that are not five pixels wide, without the pixel after them. */
    private static final String[] WIDTHS = {"", "!',.:;i|", "`l", "\"()*I[]t{}", "<>fkгк", "", "@~«»ДЦЪдщъы–", "ЖФШЫЮю…", "Щ—", "№"};

    /** Puts things at places counted from the middle of the screen; in the end the text has no width, so it stays there. */
    private static final class Pen {

        private final TextComponent.Builder result = Component.text();
        private int x;

        private Pen put(int at, Key font, String text, int width, TextColor color) {
            if (at != x) {
                result.append(glyphs(FONT, HudPlates.shift(at - x), NamedTextColor.WHITE));
            }
            result.append(glyphs(font, text, color));
            x = at + width;
            return this;
        }

        private Pen glyph(int at, int code, int width, TextColor color) {
            return put(at, FONT, Character.toString(code), width + 1, color);
        }

        private Pen text(int at, Key font, String text, TextColor color) {
            return text.isEmpty() ? this : put(at, font, text, width(text), color);
        }

        private Component done() {
            return x == 0 ? result.build() : result.append(glyphs(FONT, HudPlates.shift(-x), NamedTextColor.WHITE)).build();
        }
    }

    private TalkText() {
    }

    private static TextComponent glyphs(Key font, String text, TextColor color) {
        return Component.text(text, color).font(font).shadowColor(ShadowColor.none());
    }

    /** Pixels a text takes in the font of the game, with the empty one after the last letter. */
    static int width(String text) {
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            width += width(text.charAt(i));
        }
        return width;
    }

    private static int width(char letter) {
        if (letter == ' ') {
            return 4;
        }
        for (int width = 0; width < WIDTHS.length; width++) {
            if (WIDTHS[width].indexOf(letter) >= 0) {
                return width + 1;
            }
        }
        return 6;
    }

    // ── the panel with the words ─────────────────────────────────

    private static int code(TalkLook look, int code) {
        return code + look.style().set * SET;
    }

    private static Pen open(TalkLook look, int step) {
        int half = look.style().half + (look.style() == TalkStyle.GRIM || look.style() == TalkStyle.MYCEL ? GROWTH : 0);
        return new Pen().glyph(-half, code(look, 0xE000) + step * 2, half, look.glyph()).glyph(0, code(look, 0xE001) + step * 2, half, look.glyph());
    }

    /** Open, with the name of somebody. */
    private static Pen named(TalkLook look, String name) {
        Pen pen = open(look, OPEN);
        String shown = name;
        if (look.sheet()) {
            shown = cut(name, TAGS.getLast() - TAG_MARGIN);
            int size = 0;
            while (size < TAGS.size() - 1 && TAGS.get(size) - TAG_MARGIN < width(shown)) {
                size++;
            }
            int left = -look.style().half;
            pen.glyph(left, code(look, 0xE008) + size, TAGS.get(size), look.glyph())
                    .glyph(left + TAGS.get(size) - 16, code(look, 0xE00C), 7, look.glyph());
        }
        return pen.text(look.style().nameX, row(look, 0), shown, look.accent());
    }

    /** Nothing is said. @param step up to {@link #OPEN} */
    static Component panel(TalkLook look, int step) {
        return open(look, step).done();
    }

    /**
     * What somebody says, for the line above the hotbar.
     *
     * @param text  at most as many rows as the style has
     * @param shown letters that are already said
     * @param next  a mark that the player may go on
     * @param pack  without it there is no panel and the usual font
     */
    static Component speech(TalkLook look, String name, String text, int shown, boolean next, boolean pack) {
        if (!pack) {
            return Component.text(name, look.plain()).append(Component.text(": " + text, NamedTextColor.WHITE));
        }
        Pen pen = named(look, name);
        int begin = 0;
        int row = 1;
        for (String line : Text.wrap(text, look.style().letters)) {
            pen.text(look.style().textX, row(look, row++), line.substring(0, Math.clamp(shown - begin, 0, line.length())), look.text());
            begin += line.length() + 1;
        }
        return (next ? pen.glyph(look.style().nextX, code(look, 0xE006), 7, look.accent()) : pen).done();
    }

    /** Which keys to use, while the player chooses. */
    static Component hint(TalkLook look, String name, String text, boolean pack) {
        if (!pack) {
            return Component.text(text, NamedTextColor.GRAY);
        }
        Pen pen = named(look, name);
        int row = 1;
        for (String line : Text.wrap(text, look.style().letters)) {
            pen.text(look.style().textX, row(look, row++), line, look.hint());
        }
        return pen.done();
    }

    /** Letters of the name (0) and of a row of the speech. */
    private static Key row(TalkLook look, int row) {
        return Key.key("oculus", (look.sheet() ? "talk/paper_" : "talk/panel_") + Math.min(row, look.style().rows));
    }

    // ── the plate on the left ────────────────────────────────────

    /**
     * @param rows    lines that fit, see {@link #rows}
     * @param visible how many of them have unfolded
     * @param left    part of its time that is left, from 0 to 1
     */
    static Component plate(TalkLook look, int sign, String title, List<String> rows, int visible, double left) {
        TextColor color = look.accent();
        Pen pen = new Pen().glyph(PLATE_X, code(look, 0xE010), PLATE_WIDTH, look.glyph());
        for (int i = 0; i < visible; i++) {
            pen.glyph(PLATE_X, code(look, 0xE011) + i, PLATE_WIDTH, look.glyph());
        }
        pen.glyph(PLATE_X, code(look, 0xE020) + visible, PLATE_WIDTH, look.glyph());
        int line = (int) Math.round(PLATE_LINE * Math.clamp(left, 0, 1));
        int at = PLATE_X + 6;
        for (int bit = 6; bit >= 0; bit--) {
            if ((line >> bit & 1) == 1) {
                pen.glyph(at, 0xE030 + bit, 1 << bit, color);
                at += 1 << bit;
            }
        }
        pen.glyph(PLATE_X + 8, 0xE040 + sign, 9, color).text(PLATE_X + 21, TITLE, title, color);
        for (int i = 0; i < visible; i++) {
            pen.text(PLATE_X + 9, Key.key("oculus", "talk/plate_" + i), rows.get(i), look.text());
        }
        return pen.done();
    }

    /** The lines of a plate: divided between words, where the text itself is divided, and inside of a word that is too long. */
    static List<String> rows(List<String> lines) {
        List<String> rows = new ArrayList<>();
        for (String line : lines) {
            StringBuilder row = new StringBuilder();
            for (String word : line.strip().split("\\s+")) {
                if (!row.isEmpty() && width(row + " " + word) > PLATE_ROOM) {
                    rows.add(row.toString());
                    row.setLength(0);
                }
                row.append(row.isEmpty() ? "" : " ").append(word);
                while (width(row.toString()) > PLATE_ROOM) {
                    int end = row.length() - 1;
                    while (width(row.substring(0, end)) > PLATE_ROOM) {
                        end--;
                    }
                    rows.add(row.substring(0, end));
                    row.delete(0, end);
                }
            }
            if (!row.isEmpty()) {
                rows.add(row.toString());
            }
        }
        if (rows.size() <= PLATE_ROWS) {
            return List.copyOf(rows);
        }
        String last = rows.get(PLATE_ROWS - 1);
        rows.set(PLATE_ROWS - 1, cut(last + " " + rows.get(PLATE_ROWS), PLATE_ROOM));
        return List.copyOf(rows.subList(0, PLATE_ROWS));
    }

    static String cut(String text, int room) {
        String result = text;
        for (int end = text.length() - 1; end > 0 && width(result) > room; end--) {
            result = text.substring(0, end).stripTrailing() + "…";
        }
        return result;
    }
}
