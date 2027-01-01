package derti.oculus.applications.npc;

import java.util.Locale;
import java.util.random.RandomGenerator;
import org.jspecify.annotations.Nullable;

/**
 * The face of somebody who talks: a few dots of his skin that become a mouth, eyes that blink and a brow, as far as they
 * can be seen, see {@link Bearing}. It also tells where a phrase begins, so that his hands and his head know it. No game
 * classes here.
 * <p>
 * The names of the looks are those of the models, see tools/Npc.java.
 */
final class Mimic {

    enum Mouth { SHUT, SMALL, HALF, WIDE, OPEN }

    /**
     * What his hands have to know about his words.
     *
     * @param number of the phrase, it only grows
     * @param since  ticks since it began
     * @param talks  1 while he speaks, 0 when he has been silent for a while
     * @param wordless there is no text at all, somebody only looks at a gesture
     */
    record Beat(int number, int since, double talks, boolean wordless) {

        /** Of somebody who says nothing. */
        static final Beat SILENT = new Beat(0, 1000, 0, false);
    }

    /** Ticks a shape stays at least: ten of them in a second are as quick as talking looks. */
    static final int SHAPE = 2;
    /** Ticks until the mouth may be wide open again; otherwise he would be shouting. */
    static final int CALM = 9;
    /** Letters a phrase has at least, and after which one without a comma ends at the next gap. */
    static final int PHRASE = 24;
    private static final int LONG = 64;
    /** More letters than this at once were not spoken: the player did not want to wait. */
    private static final int SKIPPED = 12;
    /** Ticks his hands stay up after the last word, and how long they take to forget it. */
    private static final int HOLDS = 14;
    private static final int LOWERS = 10;
    /** Ticks between two phrases when there are no words, for somebody who only looks at a gesture. */
    private static final int WORDLESS = 38;
    /** Ticks after his last line from which that is so; the camera needs some of them between two lines. */
    private static final int NOBODY = 60;
    private static final int BLINK = 3;
    private static final String STOPS = ".!?…";
    private static final String BREAKS = STOPS + ",;:—–";

    private final @Nullable Bearing bearing;
    private final RandomGenerator random;
    private final int phrase;
    private Mouth mouth = Mouth.SHUT;
    private int shaped;
    private int calm;
    private boolean asks;

    private int number;
    private int since;
    private int letters;
    private boolean broken = true;
    /** Ticks since the last letter, and since anybody told him that there are words. */
    private int silent = 1000;
    private int unheard = 1000;

    private int nextBlink = 60;
    private int blink;
    private boolean again;

    Mimic(Bearing bearing, RandomGenerator random) {
        this(bearing, random, PHRASE);
    }

    /** @param bearing {@code null}: he has a face of his own, only his phrases are counted @param phrase letters one has at least */
    Mimic(@Nullable Bearing bearing, RandomGenerator random, int phrase) {
        this.bearing = bearing;
        this.random = random;
        this.phrase = phrase;
        letters = phrase;
    }

    /** One tick of his words, also when none of them comes. @param from,to letters of it that were said now */
    void utter(String text, int from, int to) {
        unheard = 0;
        if (from == 0 && to > 0) {
            broken = true; // a new line
            letters = phrase;
        }
        if (to <= from) {
            return;
        }
        if (to - from > SKIPPED) {
            shape(Mouth.SHUT, true);
            asks = false;
            broken = true;
            letters = phrase;
            return;
        }
        silent = 0;
        String now = text.substring(from, Math.min(to, text.length())).toLowerCase(Locale.ROOT);
        for (int i = 0; i < now.length(); i++) {
            char letter = now.charAt(i);
            if (Character.isLetterOrDigit(letter)) {
                if (broken && letters >= phrase) {
                    number++;
                    since = 0;
                    letters = 0;
                    asks = asks(text, from + i);
                }
                broken = false;
                letters++;
            } else if (BREAKS.indexOf(letter) >= 0 || letters > LONG) {
                broken = true;
            }
        }
        shape(shape(now), false);
    }

    /** Whether the sentence that goes on here is a question. */
    private static boolean asks(String text, int at) {
        for (int i = at; i < text.length(); i++) {
            if (STOPS.indexOf(text.charAt(i)) >= 0) {
                return text.charAt(i) == '?';
            }
        }
        return false;
    }

    /** The last vowel counts; without one it is the lips or something in between. */
    static Mouth shape(String letters) {
        Mouth shape = null;
        for (int i = letters.length() - 1; i >= 0 && shape == null; i--) {
            shape = switch (letters.charAt(i)) {
                case 'а', 'я', 'a' -> Mouth.OPEN;
                case 'о', 'ё', 'o' -> Mouth.HALF;
                case 'э', 'е', 'и', 'ы', 'e', 'i', 'y' -> Mouth.WIDE;
                case 'у', 'ю', 'u' -> Mouth.SMALL;
                default -> null;
            };
        }
        if (shape != null) {
            return shape;
        }
        boolean speaks = letters.chars().anyMatch(Character::isLetterOrDigit);
        boolean lips = letters.chars().anyMatch(letter -> "мбпmbp".indexOf(letter) >= 0);
        return speaks && !lips ? Mouth.SMALL : Mouth.SHUT;
    }

    private void shape(Mouth wanted, boolean now) {
        if (!now && shaped < SHAPE) {
            return;
        }
        Mouth next = wanted == Mouth.OPEN && calm > 0 ? Mouth.HALF : wanted;
        calm = next == Mouth.OPEN ? CALM : calm;
        if (next != mouth) {
            mouth = next;
            shaped = 0;
        }
    }

    /** Once a tick, before his words. */
    void tick() {
        shaped++;
        since++;
        silent++;
        unheard++;
        calm--;
        if (silent > SHAPE) {
            shape(Mouth.SHUT, true);
        }
        if (silent > HOLDS) {
            asks = false;
        }
        if (unheard > NOBODY && since >= WORDLESS) {
            number++;
            since = 0;
        }
        blink = Math.max(0, blink - 1);
        if (--nextBlink <= 0) {
            blink = BLINK;
            again = !again && random.nextInt(6) == 0;
            nextBlink = again ? BLINK + 4 : random.nextInt(50, 130);
        }
    }

    Beat beat() {
        return new Beat(number, since, 1 - Math.clamp((silent - HOLDS) / (double) LOWERS, 0, 1), unheard > NOBODY);
    }

    Mouth mouth() {
        return mouth;
    }

    /** Model of his head now. @param asleep his eye is shut, @param raised the brow is up, whatever he says */
    String model(boolean asleep, boolean raised) {
        String eyes = asleep || blink > 0 ? "blink" : bearing != null && bearing.brow && (raised || asks) ? "brow" : "look";
        return model(eyes, bearing != null && bearing.mouth ? mouth : Mouth.SHUT);
    }

    static String model(String eyes, Mouth mouth) {
        return eyes.equals("look") && mouth == Mouth.SHUT ? "head" : "face_" + eyes + "_" + mouth.name().toLowerCase(Locale.ROOT);
    }
}
