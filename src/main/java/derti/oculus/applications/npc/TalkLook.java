package derti.oculus.applications.npc;

import derti.oculus.config.ThemeSpec;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * A style with its colors.
 *
 * @param glyph  of panels and plates; only those of Oculus take a color, the others are drawn in their own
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

    private static final TextColor MOSS = TextColor.color(0xA8AE4E);
    private static final TextColor BONE = TextColor.color(0xC9BC94);
    private static final TextColor DUST = TextColor.color(0x8A8062);
    private static final TextColor OLD_BONE = TextColor.color(0xA89C78);
    private static final TextColor PALE = TextColor.color(0xF3E9B8);
    private static final TextColor DARK_MOSS = TextColor.color(0x76803A);

    static TalkLook of(TalkStyle style, ThemeSpec theme) {
        return switch (style) {
            case PAPER -> new TalkLook(style, NamedTextColor.WHITE, RED_INK, INK, PALE_INK, INK, RED_INK, SAND);
            case GRIM -> new TalkLook(style, NamedTextColor.WHITE, MOSS, BONE, DUST, OLD_BONE, PALE, DARK_MOSS);
            case OCULUS -> new TalkLook(style, theme.primary(), theme.primary(), NamedTextColor.WHITE, theme.secondary(),
                    TextColor.lerp(0.6f, theme.secondary(), TextColor.color(0xFFFFFF)), DARK, theme.primary());
        };
    }

    /** Whether it is a sheet with a tag for the name, not a hologram. */
    boolean sheet() {
        return style != TalkStyle.OCULUS;
    }
}
