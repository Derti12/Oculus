package derti.oculus.config;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/** MiniMessage helpers shared by messages and GUI items. */
public final class Text {

    /** Letters of the game that are not five pixels wide, by their width without the pixel after them. */
    private static final String[] WIDTHS = {"", "!',.:;i|", "`l", "\"()*I[]t{}", "<>fkгк", "", "@~«»ДЦЪдщъы–", "ЖФШЫЮю…", "Щ—", "№"};

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private Text() {
    }

    public static Component parse(String input, TagResolver... resolvers) {
        return MINI_MESSAGE.deserialize(input, resolvers);
    }

    /** Breaks plain text between words into lines of at most {@code width} characters. */
    public static List<String> wrap(String line, int width) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : line.split(" ")) {
            if (!current.isEmpty() && current.length() + 1 + word.length() > width) {
                result.add(current.toString());
                current.setLength(0);
            }
            if (!current.isEmpty()) {
                current.append(' ');
            }
            current.append(word);
        }
        if (!current.isEmpty()) {
            result.add(current.toString());
        }
        return result;
    }

    /** Cuts plain text that has to fit in one line. */
    public static String shorten(String text, int length) {
        return text.length() <= length ? text : text.substring(0, length - 1).stripTrailing() + "…";
    }

    /** Cuts a text that is wider than this many pixels in the font of the client; six is a usual letter. */
    public static String fit(String text, int pixels) {
        String result = text;
        for (int end = text.length() - 1; end > 0 && roughly(result) > pixels; end--) {
            result = text.substring(0, end).stripTrailing() + "…";
        }
        return result;
    }

    /** Pixels a text takes in the font of the game, with the empty one after the last letter. */
    public static int width(String text) {
        return text.chars().map(letter -> width((char) letter)).sum();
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

    private static int roughly(String text) {
        return text.chars().map(letter -> letter == ' ' ? 4 : letter == '…' ? 8 : 6).sum();
    }

    /** Parses text for item names and lore, removing the client's default italic style. */
    public static Component item(String input, TagResolver... resolvers) {
        return parse(input, resolvers).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
