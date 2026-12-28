package derti.oculus.applications.npc;

import derti.oculus.hud.HudPlates;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * Black bars of a conversation and the words on the lower one, drawn with the {@code oculus:talk}
 * font. The sizes come from {@code tools/Npc.java}.
 */
final class TalkText {

    private static final Key FONT = Key.key("oculus", "talk");
    /** Widths of the letters of the game that are not five pixels wide, without the pixel after them. */
    private static final String[] WIDTHS = {"", "!',.:;i|", "`l", "\"()*I[]t{}", "<>fkгк", "", "@~«»ДЦЪдщъы–", "ЖФШЫЮю…", "Щ—", "№"};

    private TalkText() {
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

    /** Title of a blue boss bar: the upper black bar. */
    static Component upper() {
        return glyphs("\uF100\uE000\uF810\uE000\uF101", NamedTextColor.WHITE);
    }

    /** The lower black bar; takes no width, so the text after it stays in the middle. */
    static Component lower() {
        return glyphs("\uF102\uE001\uF810\uE001\uF103", NamedTextColor.WHITE);
    }

    /**
     * What the mechanic says, for the line above the hotbar.
     *
     * @param shown letters that are already said; the line does not move while it grows
     * @param pack  without it there is no bar and the usual font
     */
    static Component speech(String name, TextColor nameColor, String text, int shown, boolean pack) {
        if (!pack) {
            return Component.text(name, nameColor).append(Component.text(": " + text, NamedTextColor.WHITE));
        }
        String said = text.substring(0, Math.min(shown, text.length()));
        return Component.text().append(lower())
                .append(glyphs(name, nameColor))
                .append(glyphs(": " + said + HudPlates.shift(width(text) - width(said)), NamedTextColor.WHITE))
                .build();
    }

    /** A grey line on the lower bar. */
    static Component hint(String text, boolean pack) {
        return pack ? Component.text().append(lower()).append(glyphs(text, NamedTextColor.DARK_GRAY)).build()
                : Component.text(text, NamedTextColor.GRAY);
    }

    private static TextComponent glyphs(String text, TextColor color) {
        return Component.text(text, color).font(FONT).shadowColor(ShadowColor.none());
    }
}
