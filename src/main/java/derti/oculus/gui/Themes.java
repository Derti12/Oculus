package derti.oculus.gui;

import derti.oculus.config.ThemeSpec;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import org.jspecify.annotations.Nullable;

/** Applies a color theme to text, and builds window titles with the resource pack background. */
public final class Themes {

    private static final Key FONT = Key.key("oculus", "gui");
    /** Glyphs of the pack font: move left to the window edge, and back after the background. */
    private static final char TO_EDGE = '\uF001';
    private static final char TO_TEXT = '\uF002';
    /** The same for the bank, whose casing is bigger. */
    private static final char TO_BANK_EDGE = '\uF003';
    private static final char BANK_TO_TEXT = '\uF004';
    /** The first theme of the first screen; every kind of screen has 256 code points. */
    private static final int BACKGROUNDS = 0xE000;
    /** What the mycelium lets grow on a casing: a picture for every level for the terminal, and the same for the bank. */
    private static final int GROWTH = 0xE600;
    static final int GROWTH_LEVELS = 5;
    private static final int BANK_GROWTH = 0xE610;
    /** The same shifts for the casings that stick out further on both sides. */
    private static final char TO_WIDE_EDGE = '\uF005';
    private static final char WIDE_TO_TEXT = '\uF006';
    private static final int CHOSEN = 0xE710;
    public static final int CHOSEN_WIDTH = 22;
    /** Themes from this background on have a casing of their own shape. */
    private static final int WIDE = 10;
    private static final int CATALOG = 0xE700;

    /** The left edge of the terminal in pixels of the window, see tools/Terminal.java. */
    static final int TERMINAL_LEFT = -15;
    static final int TERMINAL_WIDTH = 206;

    /**
     * Kinds of window backgrounds, in the order of the font. {@code OFFICE} is the bank for players
     * without an implant: it has no themes, its number is the kind of the panel. {@code MYCELIUM} has none either.
     */
    public enum Screen { MAIN, APP, CORE, BANK, OFFICE, MYCELIUM,
        /** What the mechanic sells: a hologram that has no themes and is as wide as the terminal. */
        CATALOG }

    private Themes() {
    }

    /**
     * Replaces the three neutral colors every Oculus text is written in. Other colors (hex,
     * yellow, ...) are deliberate and stay.
     */
    public static Component recolor(Component text, ThemeSpec theme) {
        TextColor color = text.color();
        TextColor replaced = NamedTextColor.WHITE.equals(color) ? theme.primary()
                : NamedTextColor.GRAY.equals(color) ? theme.secondary()
                : NamedTextColor.DARK_GRAY.equals(color) ? theme.muted()
                : color;
        return text.color(replaced)
                .children(text.children().stream().map(child -> recolor(child, theme)).toList());
    }

    /**
     * Puts the window background of the theme under the content; only for clients with the pack.
     *
     * @param growth how much of the mycelium is on it, from 0 to 5
     */
    public static Component title(Component content, ThemeSpec theme, Screen screen, int growth) {
        boolean bank = bank(screen);
        char window = (char) (screen == Screen.CATALOG ? CATALOG : BACKGROUNDS + 0x100 * screen.ordinal() + theme.background());
        String casing = wide(theme, screen) ? "" + TO_WIDE_EDGE + window + WIDE_TO_TEXT : layer(bank, window);
        if (grows(screen, growth)) {
            casing += layer(bank, growthCode(screen, growth));
        }
        return Component.text().append(Component.text(casing, NamedTextColor.WHITE).font(FONT)).append(content).build();
    }

    private static boolean bank(Screen screen) {
        return screen == Screen.BANK || screen == Screen.OFFICE;
    }

    private static boolean wide(ThemeSpec theme, Screen screen) {
        return theme.background() >= WIDE && (screen == Screen.MAIN || screen == Screen.APP || screen == Screen.CORE);
    }

    private static boolean grows(Screen screen, int growth) {
        return growth > 0 && screen != Screen.OFFICE && screen != Screen.MYCELIUM && screen != Screen.CATALOG;
    }

    private static int growthCode(Screen screen, int growth) {
        return (bank(screen) ? BANK_GROWTH : GROWTH) + Math.min(growth, GROWTH_LEVELS) - 1;
    }

    /** The frame around a cell of the catalogue. @param row of the window */
    public static Component chosen(int row) {
        return glyph(CHOSEN + row);
    }

    /** The terminal with this background, small. */
    public static Component miniature(int background) {
        return glyph(0xE900 + background);
    }

    /** Pixels {@link #miniature} is wide; all are 64 high. */
    public static int miniatureWidth(int background) {
        return background >= WIDE ? 61 : 56;
    }

    /** The cartridge of a firmware, 56 by 64 pixels. */
    public static Component cartridge(int level) {
        return glyph(0xE920 + Math.clamp(level, 1, 9));
    }

    private static Component glyph(int code) {
        return Component.text(Character.toString(code), NamedTextColor.WHITE).font(FONT).shadowColor(ShadowColor.none());
    }

    /** A picture as big as the window, and back to where the text begins. */
    private static String layer(boolean bank, int glyph) {
        return "" + (bank ? TO_BANK_EDGE : TO_EDGE) + (char) glyph + (bank ? BANK_TO_TEXT : TO_TEXT);
    }
}
