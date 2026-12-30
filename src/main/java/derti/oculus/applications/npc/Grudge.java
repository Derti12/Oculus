package derti.oculus.applications.npc;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * How the merchant takes blows: some he only answers with a look and a threat, all others he gives back, whoever hits him,
 * until nobody has touched him for a while. No game classes here.
 */
final class Grudge {

    enum Answer { SCORN, THREAT, STRIKE }

    /** Ticks after a blow in which the same player cannot hit him again, as with everybody else in the game. */
    private static final int UNHURT = 10;

    private final Map<UUID, Long> last = new HashMap<>();
    private long time;
    private int blows;
    private int left;
    private boolean angry;

    /**
     * @param endures blows that he does not give back
     * @param calm    ticks until he has forgotten it
     * @return {@code null} when it came too soon after the one before and does not count
     */
    @org.jspecify.annotations.Nullable Answer blow(UUID by, int endures, int calm) {
        Long before = last.get(by);
        if (before != null && time - before < UNHURT) {
            return null;
        }
        last.put(by, time);
        left = calm;
        blows++;
        if (angry || blows > endures) {
            angry = true;
            return Answer.STRIKE;
        }
        return blows == endures ? Answer.THREAT : Answer.SCORN;
    }

    /** @return whether his anger is over right now */
    boolean tick() {
        time++;
        if (left == 0 || --left > 0) {
            return false;
        }
        boolean was = angry;
        forget();
        return was;
    }

    void forget() {
        last.clear();
        blows = 0;
        left = 0;
        angry = false;
    }

    /** He gives every blow back now. */
    boolean angry() {
        return angry;
    }

    /** Somebody has hit him, and he has not forgotten it. */
    boolean sore() {
        return blows > 0;
    }
}
