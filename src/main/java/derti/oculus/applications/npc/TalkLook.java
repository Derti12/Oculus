package derti.oculus.applications.npc;

import derti.oculus.config.ThemeSpec;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * A style with its colors.
 *
 * @param glyph  of panels and plates; paper is drawn in its own colors
 * @param accent names, titles, numbers and signs
 * @param text   what is said and what a plate tells
 * @param hint   which keys to use
 * @param answer an answer that is not chosen
 * @param chosen the chosen one, on its bright plate
 * @param plain  names and titles for those without the pack, on whatever is behind them
 */
record TalkLook(TalkStyle style, TextColor glyph, TextColor accent, TextColor text, TextColor hint, TextColor answer, TextColor chosen, TextColor plain) {

    private static final TextColor DARK = TextColor.color(0x14161C);
    private static final TextColor INK = TextColor.color(0x35230F);
    private static final TextColor RED_INK = TextColor.color(0x7E2614);
    private static final TextColor PALE_INK = TextColor.color(0x6B4E2A);
    private static final TextColor SAND = TextColor.color(0xE0C583);

    static TalkLook of(TalkStyle style, ThemeSpec theme) {
        return style == TalkStyle.PAPER
                ? new TalkLook(style, NamedTextColor.WHITE, RED_INK, INK, PALE_INK, INK, RED_INK, SAND)
                : new TalkLook(style, theme.primary(), theme.primary(), NamedTextColor.WHITE, theme.secondary(),
                        TextColor.lerp(0.6f, theme.secondary(), TextColor.color(0xFFFFFF)), DARK, theme.primary());
    }

    boolean paper() {
        return style == TalkStyle.PAPER;
    }
}
