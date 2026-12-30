package derti.oculus.gui;

import derti.oculus.config.ThemeSpec;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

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
    /** What the mycelium lets grow on a casing: three pictures for the terminal, three for the bank. */
    private static final int GROWTH = 0xE600;
    private static final int BANK_GROWTH = 0xE610;

    /**
     * Kinds of window backgrounds, in the order of the font. {@code OFFICE} is the bank for players
     * without an implant: it has no themes, its number is the kind of the panel. {@code MYCELIUM} has none either: 0 is its
     * main window, 1 a list.
     */
    public enum Screen { MAIN, APP, CORE, BANK, OFFICE, MYCELIUM }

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
     * @param growth how much of the mycelium is on it, from 0 to 3
     */
    public static Component title(Component content, ThemeSpec theme, Screen screen, int growth) {
        boolean bank = screen == Screen.BANK || screen == Screen.OFFICE;
        String window = layer(bank, BACKGROUNDS + 0x100 * screen.ordinal() + theme.background());
        if (growth > 0 && screen != Screen.OFFICE && screen != Screen.MYCELIUM) {
            window += layer(bank, (bank ? BANK_GROWTH : GROWTH) + Math.min(growth, 3) - 1);
        }
        return Component.text().append(Component.text(window, NamedTextColor.WHITE).font(FONT)).append(content).build();
    }

    /** A picture as big as the window, and back to where the text begins. */
    private static String layer(boolean bank, int glyph) {
        return "" + (bank ? TO_BANK_EDGE : TO_EDGE) + (char) glyph + (bank ? BANK_TO_TEXT : TO_TEXT);
    }
}
