package derti.oculus.applications.npc;

import derti.oculus.config.NpcSettings;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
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
 * {@code tools/Npc.java} and {@code tools/Holo.java}.
 */
final class TalkText {

    /** Of the panel while it unfolds; the last one is open. */
    static final int OPEN = 2;
    /** Lines of a speech on the panel. */
    static final int ROWS = 2;
    static final int ROOM = 356;
    private static final int HALF = 192;
    private static final int NAME_X = -160;
    private static final int TEXT_X = -178;
    private static final int NEXT_X = 171;

    static final int PLATE_ROWS = 8;
    static final int PLATE_ROOM = 114;
    static final int TITLE_ROOM = 102;
    private static final int PLATE_X = -210;
    private static final int PLATE_WIDTH = 130;
    private static final int PLATE_LINE = 118;

    private static final Key FONT = Key.key("oculus", "talk");
    private static final Key NAME = Key.key("oculus", "talk/panel_0");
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

    private static Pen open(ThemeSpec theme, int step) {
        return new Pen().glyph(-HALF, 0xE000 + step * 2, HALF, theme.primary()).glyph(0, 0xE001 + step * 2, HALF, theme.primary());
    }

    /** Nothing is said. @param step up to {@link #OPEN} */
    static Component panel(ThemeSpec theme, int step) {
        return open(theme, step).done();
    }

    /**
     * What somebody says, for the line above the hotbar.
     *
     * @param text  at most {@link #ROWS} lines of {@link NpcSettings#LINE} letters
     * @param shown letters that are already said
     * @param next  a mark that the player may go on
     * @param pack  without it there is no panel and the usual font
     */
    static Component speech(ThemeSpec theme, String name, String text, int shown, boolean next, boolean pack) {
        if (!pack) {
            return Component.text(name, theme.primary()).append(Component.text(": " + text, NamedTextColor.WHITE));
        }
        Pen pen = open(theme, OPEN).text(NAME_X, NAME, name, theme.primary());
        int begin = 0;
        int row = 1;
        for (String line : Text.wrap(text, NpcSettings.LINE)) {
            pen.text(TEXT_X, panelRow(row++), line.substring(0, Math.clamp(shown - begin, 0, line.length())), NamedTextColor.WHITE);
            begin += line.length() + 1;
        }
        return (next ? pen.glyph(NEXT_X, 0xE006, 7, theme.primary()) : pen).done();
    }

    /** Which keys to use, while the player chooses. */
    static Component hint(ThemeSpec theme, String name, String text, boolean pack) {
        return pack ? open(theme, OPEN).text(NAME_X, NAME, name, theme.primary()).text(TEXT_X, panelRow(1), text, theme.secondary()).done()
                : Component.text(text, NamedTextColor.GRAY);
    }

    private static Key panelRow(int row) {
        return Key.key("oculus", "talk/panel_" + Math.min(row, ROWS));
    }

    // ── the plate on the left ────────────────────────────────────

    /**
     * @param rows    lines that fit, see {@link #rows}
     * @param visible how many of them have unfolded
     * @param left    part of its time that is left, from 0 to 1
     */
    static Component plate(ThemeSpec theme, int sign, String title, List<String> rows, int visible, double left) {
        TextColor color = theme.primary();
        Pen pen = new Pen().glyph(PLATE_X, 0xE010, PLATE_WIDTH, color);
        for (int i = 0; i < visible; i++) {
            pen.glyph(PLATE_X, 0xE011 + i, PLATE_WIDTH, color);
        }
        pen.glyph(PLATE_X, 0xE020 + visible, PLATE_WIDTH, color);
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
            pen.text(PLATE_X + 9, Key.key("oculus", "talk/plate_" + i), rows.get(i), NamedTextColor.WHITE);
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
