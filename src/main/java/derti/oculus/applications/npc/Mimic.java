package derti.oculus.applications.npc;

import java.util.Locale;
import java.util.random.RandomGenerator;
import org.jspecify.annotations.Nullable;

/**
 * The face of somebody who talks: a few dots of his skin that become a mouth, eyes and brows, as far as they can be seen,
 * see {@link Bearing}. It also tells where a phrase begins, so that his hands and his head know it. No game classes here.
 * <p>
 * The names of the looks are those of the models, see tools/Npc.java.
 */
final class Mimic {

    enum Mouth { SHUT, SMALL, HALF, WIDE, OPEN }

    /**
     * Brows up; only one of them; a fright; shut because she is glad; brows that meet over narrow eyes; a look aside, to
     * his own left or right, while the head stays where it is.
     */
    enum Eyes { LOOK, BLINK, BROW, WRY, WIDE, SMILE, CROSS, LEFT, RIGHT }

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
    /** Ticks until he looks somewhere else though he says nothing, ticks of it, and whether to his left. */
    private int nextGlance = 90;
    private int glance;
    private boolean left;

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
        glance = Math.max(0, glance - 1);
        if (bearing != null && bearing.eyes.contains(Eyes.LEFT) && --nextGlance <= 0) {
            glance = random.nextInt(8, 26);
            left = random.nextBoolean();
            nextGlance = glance + random.nextInt(50, 170);
        }
    }

    /** What his eyes do by themselves: in every phrase something else, and between them they wander. */
    private Eyes plays() {
        if (bearing == null || bearing == Bearing.MECHANIC) {
            return Eyes.LOOK;
        }
        if (silent > HOLDS) {
            return glance <= 0 ? Eyes.LOOK : left ? Eyes.LEFT : Eyes.RIGHT;
        }
        return bearing == Bearing.AMELIE ? switch (number % 6) {
            case 1 -> since > 1 && since < 14 ? Eyes.BROW : Eyes.LOOK;
            case 2 -> since > 5 && since < 15 ? Eyes.RIGHT : Eyes.LOOK; // for a word
            case 3 -> since > 3 && since < 26 ? Eyes.WRY : Eyes.LOOK;
            case 5 -> since < 9 || since > 16 && since < 26 ? Eyes.BROW : Eyes.LOOK;
            default -> Eyes.LOOK;
        } : switch (number % 6) {
            case 0 -> since > 2 && since < 15 ? Eyes.BROW : Eyes.LOOK;
            case 1 -> since > 3 && since < 30 ? Eyes.CROSS : Eyes.LOOK;
            case 2 -> since > 4 && since < 24 ? Eyes.RIGHT : Eyes.LOOK; // his shoulder is turned away, see TalkPose
            case 3 -> since < 22 ? Eyes.CROSS : Eyes.LOOK;
            case 4 -> since > 2 && since < 10 ? Eyes.LEFT : since > 9 && since < 18 ? Eyes.RIGHT : Eyes.LOOK;
            default -> since > 1 && since < 18 ? Eyes.BROW : Eyes.LOOK;
        };
    }

    Beat beat() {
        return new Beat(number, since, 1 - Math.clamp((silent - HOLDS) / (double) LOWERS, 0, 1), unheard > NOBODY);
    }

    Mouth mouth() {
        return mouth;
    }

    /** Model of his head now. @param wanted what his eyes do, whatever he says; {@code null}: what goes with his words */
    String model(@Nullable Eyes wanted) {
        if (bearing == null) {
            return model(Eyes.LOOK, Mouth.SHUT);
        }
        Eyes eyes = wanted != null ? wanted : asks ? Eyes.BROW : plays();
        if (blink > 0 && eyes != Eyes.SMILE) {
            eyes = Eyes.BLINK;
        }
        return model(bearing.eyes.contains(eyes) ? eyes : Eyes.LOOK, mouth);
    }

    static String model(Eyes eyes, Mouth mouth) {
        return eyes == Eyes.LOOK && mouth == Mouth.SHUT ? "head" : ("face_" + eyes + "_" + mouth).toLowerCase(Locale.ROOT);
    }
}
