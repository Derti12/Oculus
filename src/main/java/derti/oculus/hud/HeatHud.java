package derti.oculus.hud;

import derti.oculus.config.ThemeSpec;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * Glyphs of the {@code oculus:heat} font: the gauge right of the hotbar and the sweat on the screen.
 * Only for players who have the pack. The sizes come from {@code tools/Heat.java}.
 */
public final class HeatHud {

    /** Pictures of running sweat; the last one is empty. */
    public static final int FRAMES = 24;
    public static final int CELLS = 10;

    private static final Key FONT = Key.key("oculus", "heat");
    private static final TextColor WARM = TextColor.color(0xFFD35A);
    private static final TextColor HOT = TextColor.color(0xFF3B30);
    private static final TextColor DARK = TextColor.color(0x141414);
    /** Every glyph is one pixel wider in text than on its picture. */
    private static final int PLATE = 74 + 1;
    private static final int ICON = 9 + 1;
    private static final int CELL = 4 + 1;
    private static final int ICON_X = 6;
    private static final int CELLS_X = 20;

    private HeatHud() {
    }

    /**
     * The gauge, for the text above the hotbar. Its width is zero, so it always starts at the middle
     * of the screen.
     *
     * @param offset pixels from the middle of the screen to the gauge
     * @param alarm  the thermometer flashes
     */
    public static Component gauge(ThemeSpec theme, int percent, int offset, boolean alarm) {
        int lit = Math.clamp(percent / (100 / CELLS), 0, CELLS);
        var result = Component.text()
                .append(glyphs(HudPlates.shift(offset) + "\uE000" + HudPlates.shift(-PLATE), NamedTextColor.WHITE))
                .append(glyphs("\uE001" + HudPlates.shift(ICON_X - PLATE), theme.primary()))
                .append(glyphs("\uE002" + HudPlates.shift(CELLS_X - ICON_X - ICON),
                        alarm ? NamedTextColor.WHITE : lit == 0 ? theme.primary() : color(lit)));
        for (int i = 1; i <= CELLS; i++) {
            result.append(glyphs("\uE003", i <= lit ? color(i) : TextColor.lerp(0.82f, theme.primary(), DARK)));
        }
        return result.append(glyphs(HudPlates.shift(-offset - CELLS_X - CELLS * CELL), NamedTextColor.WHITE)).build();
    }

    /** From yellow in the first cell to red in the last one. */
    public static TextColor color(int cell) {
        return TextColor.lerp((cell - 1) / (float) (CELLS - 1), WARM, HOT);
    }

    /** @param frame from 0 to {@link #FRAMES} - 1, for a title */
    public static Component sweat(int frame) {
        return glyphs(Character.toString(0xE100 + frame), NamedTextColor.WHITE);
    }

    private static Component glyphs(String text, TextColor color) {
        return Component.text(text, color).font(FONT).shadowColor(ShadowColor.none());
    }
}
