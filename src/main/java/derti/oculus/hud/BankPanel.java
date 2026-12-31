package derti.oculus.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

/**
 * The screen of the bank, drawn from inside a window title with the {@code oculus:bank} font. Only for
 * players with the pack. With an implant it is a carved panel over the whole glass of the terminal;
 * without one it is the counter of a bank office, whose panel is part of the window background. The
 * sizes and code points come from {@code tools/Bank.java} and {@code tools/Office.java}.
 */
public final class BankPanel {

    /** In the order of the font. */
    public enum Kind {
        ACCOUNT(false), LIST(false), TREASURY(true), TREASURY_LIST(true);

        private final boolean treasury;

        Kind(boolean treasury) {
            this.treasury = treasury;
        }

        /** Malachite instead of copper. */
        public boolean treasury() {
            return treasury;
        }

        private TextColor ink(boolean office) {
            return TextColor.color(office ? treasury ? 0x14304F : 0x6B2410 : treasury ? 0x15302A : 0x431F1B);
        }
    }

    /**
     * Buttons in the last row.
     *
     * @param fine    the viewer has a fine to pay
     * @param officer the viewer may fine others
     */
    public record Extras(boolean fine, boolean officer) {

        public static final Extras NONE = new Extras(false, false);
    }

    /** Slots of the eight buttons. */
    public static final List<Integer> SOCKETS = List.of(18, 20, 22, 24, 36, 38, 40, 42);
    /** Slots of {@link Extras}. */
    public static final int FINE_SLOT = 46;
    public static final int OFFICER_SLOT = 50;
    /** Longest caption that fits on the tab. */
    public static final int CAPTION_LENGTH = 12;

    private static final Key FONT = Key.key("oculus", "bank");
    private static final String LETTERS = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ ";
    private static final char FINE = '\uE008';
    private static final char OFFICER = '\uE009';
    /** Copper and malachite, each for the upper and the lower row of buttons. */
    private static final int SOCKET = 0xE010;
    /** Wires to the four upper buttons, copper and malachite. */
    private static final int WIRE = 0xE014;
    /** Buttons of the office: two rows of the account, two of the treasury, then the fine and the officer. */
    private static final int OFFICE = 0xE020;
    /** The outer wires pass under the inner ones. */
    private static final List<Integer> WIRES = List.of(0, 3, 1, 2);
    private static final int DIGITS = 0xE100;
    private static final char CURRENCY = '\uE10A';
    private static final long LARGEST = 999_999_999L;
    /** The title starts 8 pixels right of the window edge, the panel 10 pixels left of it. */
    private static final int TITLE_X = 18;
    private static final int PANEL = 160 + 1;
    /** Where the first slot is on the panel. */
    private static final int SLOTS_X = 17;
    private static final int SLOT = 18;
    private static final int CENTER = 80;
    /** More digits leave no room for the currency. */
    private static final int CURRENCY_DIGITS = 7;
    private static final int LETTER = 5 + 1;
    private static final int DIGIT = 11 + 1;
    private static final int CURRENCY_WIDTH = 16;
    private static final int SPACE = 4;
    private static final int CURRENCY_SPACE = 5;

    private BankPanel() {
    }

    /**
     * @param office  the window of a player without an implant
     * @param sockets indexes in {@link #SOCKETS} of the buttons that are really there
     */
    public static Component title(boolean office, Kind kind, List<Integer> sockets, Extras extras, String caption, long amount,
                                  TextColor digits) {
        List<String> parts = new ArrayList<>();
        if (!office) {
            parts.add((char) (0xE000 + kind.ordinal()) + HudPlates.shift(-PANEL));
            for (int button : WIRES) {
                if (sockets.contains(button)) {
                    parts.add(place(SLOTS_X, 7 * SLOT, (char) (WIRE + (kind.treasury() ? 4 : 0) + button)));
                }
            }
        }
        for (int index : sockets) {
            parts.add(socket(SOCKETS.get(index), (char) ((office ? OFFICE : SOCKET) + (kind.treasury() ? 2 : 0) + index / 4)));
        }
        if (extras.fine()) {
            parts.add(socket(FINE_SLOT, office ? (char) (OFFICE + 4) : FINE));
        }
        if (extras.officer()) {
            parts.add(socket(OFFICER_SLOT, office ? (char) (OFFICE + 5) : OFFICER));
        }
        // Every part begins and ends where the title does: a window in the world lays them on each other one by one.
        TextComponent.Builder title = Component.text();
        parts.forEach(part -> title.append(lying(part, NamedTextColor.WHITE)));
        String text = letters(caption);
        return title.append(lying(centered(text, text.length() * LETTER - 1), kind.ink(office)))
                .append(lying(amount(Math.clamp(amount, 0, LARGEST)), digits))
                .build();
    }

    private static TextComponent lying(String part, TextColor color) {
        return glyphs(HudPlates.shift(-TITLE_X) + part + HudPlates.shift(TITLE_X), color);
    }

    private static String socket(int slot, char glyph) {
        return place(SLOTS_X + slot % 9 * SLOT, SLOT, glyph);
    }

    /** Draws a glyph {@code x} pixels from the left edge of the panel and returns there. */
    private static String place(int x, int width, char glyph) {
        return HudPlates.shift(x) + glyph + HudPlates.shift(-x - width - 1);
    }

    private static String amount(long amount) {
        String number = Long.toString(amount);
        StringBuilder text = new StringBuilder();
        int width = 0;
        for (int i = 0; i < number.length(); i++) {
            if (i > 0 && (number.length() - i) % 3 == 0) {
                text.append(HudPlates.shift(SPACE));
                width += SPACE;
            }
            text.append((char) (DIGITS + number.charAt(i) - '0'));
            width += DIGIT;
        }
        if (number.length() <= CURRENCY_DIGITS) {
            text.append(HudPlates.shift(CURRENCY_SPACE)).append(CURRENCY);
            width += CURRENCY_SPACE + CURRENCY_WIDTH;
        } else {
            width--; // the space after the last digit
        }
        return centered(text.toString(), width);
    }

    /** Text around the middle of the panel; the pen starts and ends at its left edge. */
    private static String centered(String text, int width) {
        int x = CENTER - width / 2;
        return HudPlates.shift(x) + text + HudPlates.shift(-x - width - 1);
    }

    private static String letters(String caption) {
        StringBuilder result = new StringBuilder();
        for (char letter : caption.toUpperCase(Locale.ROOT).toCharArray()) {
            result.append(LETTERS.indexOf(letter) < 0 ? ' ' : letter);
        }
        return result.substring(0, Math.min(result.length(), CAPTION_LENGTH));
    }

    private static TextComponent glyphs(String text, TextColor color) {
        return Component.text(text, color).font(FONT);
    }
}
