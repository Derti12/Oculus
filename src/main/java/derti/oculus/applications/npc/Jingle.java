package derti.oculus.applications.npc;

import java.util.random.RandomGenerator;

/**
 * From time to time the box of Amélie begins to play by itself: notes and little signals fly out of it. After a while she
 * notices, is startled and at once turns its knob or switches it off; sometimes turning makes it only worse. No game classes.
 */
final class Jingle {

    /** What she does just now. */
    enum Act {
        NONE, NOTICE, TUNE, MUTE
    }

    private static final int SECOND = 20;
    /** Ticks until she notices it. */
    static final int NOTICES = 34;
    static final int NOTICES_MORE = 46;
    /** From then on: her hand goes to the box before she has calmed down; the slap has reached it; the knob has helped. */
    static final int STARTLED = 20;
    private static final int SLAPPED = 14;
    private static final int TUNED = 50;
    /** Or it has not: everything flies out at once, and then she has had enough. */
    private static final int WORSE = 34;
    private static final int ENOUGH = 56;
    /** Ticks after the silence until the last note comes out after all. */
    private static final int LAST = 34;
    /** Ticks between two of them. */
    private static final int OFTEN = 7;
    private static final int WILD = 2;

    private final RandomGenerator random;
    /** Below zero: it is quiet. */
    private int age = -1;
    private int silence = 20 * SECOND;
    private int notices;
    private boolean knob;
    private boolean worse;

    Jingle(RandomGenerator random) {
        this.random = random;
    }

    /** Whether all of it is going on, also the silence before the last note. */
    boolean busy() {
        return age >= 0;
    }

    /** Somebody talks to her: it is over at once. */
    void hush() {
        age = -1;
        silence = Math.max(silence, 10 * SECOND);
    }

    /**
     * @param seconds between two times, about; 0: never
     * @param free    she stands there, has her hands free and somebody is near
     */
    Act tick(int seconds, boolean free) {
        if (seconds <= 0 || !free) {
            if (busy()) {
                hush();
            }
            return Act.NONE;
        }
        if (!busy()) {
            if (--silence > 0) {
                return Act.NONE;
            }
            silence = (int) (seconds * SECOND * random.nextDouble(0.6, 1.6));
            notices = NOTICES + random.nextInt(NOTICES_MORE);
            knob = random.nextBoolean();
            worse = knob && random.nextBoolean();
        }
        age++;
        int since = age - notices - STARTLED;
        if (age > quiet() + LAST) {
            age = -1;
            return Act.NONE;
        }
        return age == notices ? Act.NOTICE : since == 0 ? knob ? Act.TUNE : Act.MUTE : worse && since == ENOUGH ? Act.MUTE : Act.NONE;
    }

    /** When nothing comes out any more. */
    private int quiet() {
        return notices + STARTLED + (!knob ? SLAPPED : worse ? ENOUGH + SLAPPED : TUNED);
    }

    boolean plays() {
        return busy() && age < quiet();
    }

    boolean wild() {
        return plays() && worse && age >= notices + STARTLED + WORSE;
    }

    /** Whether something flies out of it in this tick. */
    boolean sends() {
        return plays() ? age % (wild() ? WILD : OFTEN) == 0 : busy() && age == quiet() + LAST - 2;
    }
}
