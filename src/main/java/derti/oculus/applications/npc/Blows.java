package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import org.jspecify.annotations.Nullable;

/**
 * What people do after somebody has hit them, each in his own way: the mechanic rubs his arm and shakes a finger, Amélie
 * puts her glasses right, her hands on her hips and turns up her nose, the Broker takes his time, brushes the blow off
 * his shoulder and comes closer. Anybody else holds his side and shakes his head. What the blow itself does is the
 * matter of {@link Jolt}; the Merchant and Gerbi have ways of their own. No game classes.
 */
final class Blows {

    private Blows() {
    }

    /** @param walks there is no time for more on the way */
    static Gesture of(@Nullable Bearing who, boolean walks) {
        return who == null || walks ? Gesture.FLINCH : switch (who) {
            case MECHANIC -> Gesture.SCOLD;
            case AMELIE -> Gesture.HUFF;
            case BROKER -> Gesture.GLARE;
        };
    }

    static boolean is(Gesture gesture) {
        return gesture == Gesture.FLINCH || gesture == Gesture.SCOLD || gesture == Gesture.HUFF || gesture == Gesture.GLARE;
    }

    /** Where he goes on when he is hit once more: nobody rubs his arm twice, he is angry at once. */
    static int again(Gesture gesture) {
        return switch (gesture) {
            case SCOLD -> 30;
            case HUFF -> 26;
            case GLARE -> 66;
            default -> 0;
        };
    }

    /** Ticks until his whole body turns to whoever it was; the head is earlier. */
    static int turns(Gesture gesture) {
        return gesture == Gesture.GLARE ? 16 : 5;
    }

    /**
     * Also what a noise does to him.
     *
     * @param pose as he stands, with the head turned to whoever it was; it is changed
     */
    static void act(NpcPose pose, Gesture gesture, int age) {
        switch (gesture) {
            case START -> start(pose, age);
            case FLINCH -> flinch(pose, age);
            case SCOLD -> scold(pose, age);
            case HUFF -> huff(pose, age);
            case GLARE -> glare(pose, age);
            default -> { }
        }
    }

    /** He makes himself small: the fists before his chest, the head in and half away. */
    private static void start(NpcPose pose, int age) {
        double fright = ramp(age, 0, 3) * (1 - ramp(age, 13, Gesture.START.ticks));
        right(pose, fright, -24, 20, 2, 74, 34);
        left(pose, fright, -16, 20, 2, 72, 34);
        pose.add(Part.HEAD, 5 * fright, 16 * fright, 7 * fright);
        pose.add(Part.BODY, -11 * fright, 7 * fright, 0);
    }

    /** One hand at his side, the other one for the balance. */
    private static void flinch(NpcPose pose, int age) {
        double holds = during(age, 0, 34, 5);
        right(pose, holds, -24, 30, 0, 92, 46);
        left(pose, holds * (1 - ramp(age, 12, 26)), 12, 0, 26, 34, 0);
        pose.add(Part.BODY, 9 * holds, -11 * holds, 3 * holds);
        pose.add(Part.HEAD, 3 * holds, 11 * holds, 5 * holds);
        pose.add(Part.HEAD, 0, 15 * Math.sin((age - 28) * 0.62) * during(age, 26, 50, 5), 0);
    }

    private static void scold(NpcPose pose, int age) {
        double shrinks = during(age, 0, 10, 3);
        both(pose, shrinks, -14, 6, 4, 58, 22);
        pose.add(Part.HEAD, 9 * shrinks, 0, 0);

        // The right hand on the left arm; he looks at it, and then at whoever it was.
        double rubs = during(age, 4, 36, 6);
        double there = Math.sin(age * 0.85) * rubs;
        right(pose, rubs, -56 - 7 * there, 44, 0, 66 + 9 * there, 30);
        left(pose, rubs, 4, 4, 2, 24, 14);
        pose.add(Part.BODY, 4 * rubs, -13 * rubs, 2 * rubs);
        pose.add(Part.HEAD, 0, 13 * rubs, 0);
        pose.mix(Part.HEAD, during(age, 5, 24, 5), 24, 34, -6);

        // The finger, and his whole head goes with it.
        double wags = during(age, 32, 82, 7);
        double swings = Math.sin((age - 34) * 0.6) * wags * (1 - 0.6 * ramp(age, 62, 72));
        left(pose, wags, -62 - 5 * Math.abs(swings), 2, 8 - 9 * swings, 84, 2 + 32 * swings);
        right(pose, wags, 24, 0, 26, 92, 60);
        pose.add(Part.BODY, 9 * wags, 9 * wags, 0);
        pose.add(Part.HEAD, -4 * wags, -9 * wags - 6 * swings, 7 * swings);
    }

    private static void huff(NpcPose pose, int age) {
        double shock = during(age, 0, 9, 3);
        both(pose, shock, -6, 0, 30, 44, 0);

        double fixes = during(age, 6, 29, 6);
        double push = pulse(age, 13, 10);
        right(pose, fixes, -86 - 4 * push, 9, -2, 70, 10);
        left(pose, fixes, -8, 10, 8, 62, 30);
        pose.add(Part.HEAD, 9 * fixes - 11 * push, 0, 0);

        double hips = during(age, 25, 68, 7);
        right(pose, hips, 24, 0, 28, 92, 60);
        left(pose, hips, 18, 0, 24, 90, 58);
        // What she would say now: it is all in the head.
        double says = 10 * pulse(age, 33, 8) + 7 * pulse(age, 42, 8) + 10 * pulse(age, 54, 9);
        pose.add(Part.BODY, 9 * hips, 0, 0);
        pose.add(Part.HEAD, (says - 8) * hips, 6 * Math.sin((age - 30) * 0.4) * hips, 11 * hips);
        pose.add(Part.RIGHT_LEG, -6 * hips * Math.max(0, Math.sin(age * 0.8)), 0, 0);

        double turned = during(age, 65, 100, 7);
        pose.crossed(turned, 0);
        pose.add(Part.BODY, -4 * turned, 12 * turned, 0);
        pose.mix(Part.HEAD, turned, -15, 34, 5);
    }

    private static void glare(NpcPose pose, int age) {
        double sinks = during(age, 0, 26, 7);
        pose.add(Part.HEAD, 15 * sinks, 0, 0);
        pose.add(Part.BODY, 3 * sinks, 0, 0);

        // Two strokes over his shoulder, as if something had settled there; his eyes stay where they are.
        double brushes = during(age, 28, 70, 9);
        double strokes = pulse(age, 40, 11) + pulse(age, 53, 11);
        right(pose, brushes, -84 + 30 * strokes, 60 - 34 * strokes, 0, 40 + 16 * strokes, 24);
        pose.add(Part.BODY, 0, -12 * brushes, 0);
        pose.add(Part.HEAD, -3 * brushes, 12 * brushes, 0);

        double near = during(age, 68, 112, 10);
        right(pose, near, 10, 0, 10, 26, 4);
        pose.add(Part.BODY, 15 * near, 0, 0);
        pose.add(Part.HEAD, -13 * near, 0, -6 * near);
    }

    /** What is seen of their faces meanwhile. */
    static Mimic.@Nullable Eyes eyes(Gesture gesture, int age) {
        return switch (gesture) {
            case SCOLD -> age < 6 ? Mimic.Eyes.BLINK : age < 24 ? null : age < 36 ? Mimic.Eyes.BROW : age < 80 ? Mimic.Eyes.CROSS : null;
            case HUFF -> age < 9 ? Mimic.Eyes.WIDE : age < 24 ? Mimic.Eyes.BLINK : age < 30 ? Mimic.Eyes.BROW : age < 62 ? Mimic.Eyes.CROSS
                    : age < 90 ? Mimic.Eyes.BLINK : Mimic.Eyes.WRY;
            case GLARE -> age < 16 ? Mimic.Eyes.BLINK : age < 104 ? Mimic.Eyes.CROSS : null;
            case FLINCH -> age < 8 ? Mimic.Eyes.BLINK : age < 26 ? Mimic.Eyes.CROSS : null;
            default -> null;
        };
    }

    private static void right(NpcPose pose, double part, double x, double in, double out, double bend, double across) {
        pose.mix(Part.RIGHT_ARM, part, x, in, -out);
        pose.mix(Part.RIGHT_FOREARM, part, -bend, across, 0);
    }

    private static void left(NpcPose pose, double part, double x, double in, double out, double bend, double across) {
        pose.mix(Part.LEFT_ARM, part, x, -in, out);
        pose.mix(Part.LEFT_FOREARM, part, -bend, -across, 0);
    }

    private static void both(NpcPose pose, double part, double x, double in, double out, double bend, double across) {
        right(pose, part, x, in, out, bend, across);
        left(pose, part, x, in, out, bend, across);
    }

    /** From 0 to 1 and back again. */
    private static double during(int age, int from, int to, int reach) {
        return NpcPose.smooth(Math.clamp(Math.min(age - from, to - age) / (double) reach, 0, 1));
    }
}
