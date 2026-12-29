package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.TalkCamera.Shot;
import java.util.EnumMap;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.jspecify.annotations.Nullable;

/** Chooses from where every line of a dialogue is seen that somebody has written without thinking of a camera. */
final class Director {

    /** Letters that are gone too quickly to look at them from another place. */
    private static final int SHORT = 24;
    /** Lines in a row that may be seen from the same place. */
    private static final int LONGEST = 2;

    private final RandomGenerator random;
    private @Nullable Shot last;
    private int held;

    Director(RandomGenerator random) {
        this.random = random;
    }

    /** The first line shows both, so the player sees where they are. */
    Shot next(Gesture gesture, String text) {
        Shot shot = last == null ? Shot.WIDE : pick(gesture, text);
        held = shot == last ? held + 1 : 1;
        last = shot;
        return shot;
    }

    /** The player was shown: the next line is always a new picture. */
    void away() {
        held = 0;
    }

    private Shot pick(Gesture gesture, String text) {
        Map<Shot, Double> weights = new EnumMap<>(Shot.class);
        switch (gesture) {
            case HUSH, CONFIDE, PEER, NERVOUS, THINK, SLEEP, TILT, BOB -> put(weights, 0, 3, 5, 1); // it is in his face and near it
            case STAND, TALK, NOD -> put(weights, 2, 3, 2, 2);
            default -> put(weights, 3, 4, 0, 2); // hands that a closer picture would cut off
        }
        if (text.endsWith("?")) {
            weights.merge(Shot.SHOULDER, 1.5, Double::sum); // he asks the player, so the player is in the picture
        }
        if (last != null && held > 0) {
            Shot before = last;
            weights.computeIfPresent(before, (shot, weight) -> held >= LONGEST ? 0 : weight * (text.length() <= SHORT ? 2 : 0.4));
        }
        double rest = random.nextDouble() * weights.values().stream().mapToDouble(Double::doubleValue).sum();
        Shot picked = Shot.NPC;
        for (Map.Entry<Shot, Double> entry : weights.entrySet()) {
            if (entry.getValue() > 0) {
                picked = entry.getKey();
                rest -= entry.getValue();
                if (rest < 0) {
                    break;
                }
            }
        }
        return picked;
    }

    private static void put(Map<Shot, Double> weights, double wide, double npc, double close, double shoulder) {
        weights.put(Shot.WIDE, wide);
        weights.put(Shot.NPC, npc);
        weights.put(Shot.CLOSE, close);
        weights.put(Shot.SHOULDER, shoulder);
    }
}
