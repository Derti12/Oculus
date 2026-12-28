package derti.oculus.hud;

import derti.oculus.config.ThemeSpec;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * Text that looks like small terminal screens, drawn with the {@code oculus:hud} font of the
 * resource pack. Only for players who have it. The sizes come from {@code tools/Hud.java}.
 */
public final class HudPlates {

    /** What a plate shows left of its number. */
    public enum Icon { PLACE, POINTS, DONE, ERROR }

    /** Lumi's expressions. */
    public enum Face { CALM, HAPPY, SCARED, GLITCH }

    private static final Key FONT = Key.key("oculus", "hud");
    private static final TextColor ERROR = TextColor.color(0xFF5468);
    /** Every glyph is one pixel wider in text than on its picture. */
    private static final int PLATE = 74 + 1;
    private static final int TITLE = 232 / 4 + 1;
    private static final int ICON = 9 + 1;
    private static final int CHARACTER = 5 + 1;
    private static final int ICON_X = 6;
    private static final int TEXT_LEFT = 20;
    private static final int TEXT_RIGHT = 69;
    private static final int GAP = 4;

    private HudPlates() {
    }

    /** Distance to the next point and the number of points, side by side. */
    public static Component route(ThemeSpec theme, String distance, String points) {
        return Component.text().append(plate(theme, Icon.PLACE, distance))
                .append(glyphs(shift(GAP), NamedTextColor.WHITE))
                .append(plate(theme, Icon.POINTS, points)).build();
    }

    /** @param text only {@code 0-9 / м - ?} are in the font; at most 8 characters fit */
    public static Component plate(ThemeSpec theme, Icon icon, String text) {
        String shown = text.length() > 8 ? text.substring(0, 8) : text;
        int width = shown.length() * CHARACTER - 1;
        int start = TEXT_LEFT + Math.max(0, (TEXT_RIGHT - TEXT_LEFT - width) / 2);
        int end = start + shown.length() * CHARACTER;
        return Component.text()
                .append(glyphs("\uE000" + shift(-PLATE), NamedTextColor.WHITE))
                .append(glyphs("\uE001" + shift(-PLATE + ICON_X) + (char) (0xE010 + icon.ordinal())
                        + shift(start - ICON_X - ICON) + shown + shift(PLATE - end), theme.primary()))
                .build();
    }

    /** "Route completed", for a title; the subtitle lies on its lower half. */
    public static Component done(ThemeSpec theme) {
        return title('\uE003', theme.primary());
    }

    /** "System error", for a title. */
    public static Component error() {
        return title('\uE004', ERROR);
    }

    private static Component title(char screen, TextColor color) {
        return Component.text().append(glyphs("\uE002" + shift(-TITLE), NamedTextColor.WHITE))
                .append(glyphs(Character.toString(screen), color)).build();
    }

    public static Component face(Face face) {
        return Component.text().append(glyphs(Character.toString(0xE020 + face.ordinal()), NamedTextColor.WHITE))
                .append(Component.space()).build();
    }

    private static TextComponent glyphs(String text, TextColor color) {
        return Component.text(text, color).font(FONT).shadowColor(ShadowColor.none());
    }

    /** Characters that move the text by {@code pixels}: F800 + i is 2^i right, F810 + i left. */
    public static String shift(int pixels) {
        StringBuilder result = new StringBuilder();
        for (int bit = 0; bit < 9; bit++) {
            if ((Math.abs(pixels) >> bit & 1) == 1) {
                result.append((char) ((pixels > 0 ? 0xF800 : 0xF810) + bit));
            }
        }
        return result.toString();
    }
}
