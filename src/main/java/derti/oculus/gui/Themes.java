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

    /** Puts the window background of the theme under the content; only for clients with the pack. */
    public static Component title(Component content, ThemeSpec theme, Screen screen) {
        boolean bank = screen == Screen.BANK || screen == Screen.OFFICE;
        char background = (char) (BACKGROUNDS + 0x100 * screen.ordinal() + theme.background());
        return Component.text()
                .append(Component.text("" + (bank ? TO_BANK_EDGE : TO_EDGE) + background + (bank ? BANK_TO_TEXT : TO_TEXT), NamedTextColor.WHITE).font(FONT))
                .append(content)
                .build();
    }
}
