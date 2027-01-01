package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.TalkPose.wander;

import derti.oculus.applications.npc.NpcPose.Part;
import org.jspecify.annotations.Nullable;

/**
 * How the mechanic stands when he does nothing: calmly, his hands hang, his weight goes from one foot to the other. And how
 * he goes through his pockets, see {@link Pockets}. No game classes here.
 */
final class MechanicPose {

    private static final double LEG = 12;
    /** From one foot to the other and back. */
    private static final double SWAY = 380;
    /** Ticks in which a hand is there. */
    private static final int REACH = 9;

    private MechanicPose() {
    }

    /** The foot he stands on, from -1 to 1: his left one. */
    static double side(double time) {
        return Math.tanh(2.2 * Math.sin(time * Math.PI * 2 / SWAY));
    }

    /** On his own feet, the hands down, the weight on one of them. */
    static void rests(NpcPose pose, double time, double side) {
        double breath = Math.sin(time * 0.08);
        feet(pose, side);
        pose.mix(Part.BODY, 1, 1 + breath * 0.9, 4 * side + 1.5 * wander(time, 3), 2.2 * side);
        pose.arms(1, 4 + breath * 1.4 + 1.5 * side, 0, 6 + breath - side, 13 + 2 * wander(time, 1), 6,
                2 - breath * 1.4 + 1.5 * side, 0, 7 + breath + side, 20 + 2 * wander(time, 2), 8);
        pose.add(Part.HEAD, 0, -3 * side, -3.4 * side);
    }

    /** One hip out, and the soles stay where they are, a little apart. */
    static void feet(NpcPose pose, double side) {
        double aside = 0.8 * side;
        double follow = Math.toDegrees(Math.asin(aside / LEG));
        pose.hips(aside, 0, 0);
        pose.mix(Part.RIGHT_LEG, 1, -3, -6, -follow - 3);
        pose.mix(Part.LEFT_LEG, 1, 3, 11, -follow + 3);
    }

    /**
     * @param pose  as anybody would stand, with the head already turned to whom he looks at; it is changed
     * @param age   ticks since he began to search
     * @param find  {@code null}: there is nothing
     */
    static NpcPose searches(NpcPose pose, double time, int age, Pockets.@Nullable Find find, boolean throwsIt) {
        double left = during(age, Pockets.LEFT);
        double right = during(age, Pockets.RIGHT);
        // The weight goes to the other foot, so that the pocket is open.
        rests(pose, time, 0.3 * (1 - left - right) - 0.95 * left + 0.95 * right);
        double digs = Math.sin(age * 0.72);

        pocket(pose, Part.LEFT_ARM, Part.LEFT_FOREARM, 1, left, digs);
        pocket(pose, Part.RIGHT_ARM, Part.RIGHT_FOREARM, -1, right, digs);
        pose.add(Part.BODY, 4 * (left + right), 7 * left - 7 * right, 0);
        // First he looks at the pocket, then into the air: his fingers have to see it alone.
        double muses = during(age, new int[] {Pockets.LEFT[0] + 17, Pockets.LEFT[1] - 3}) + during(age, new int[] {Pockets.RIGHT[0] + 15, Pockets.RIGHT[1] - 2});
        pose.mix(Part.HEAD, left, 27, 24, 4);
        pose.mix(Part.HEAD, right, 27, -24, -4);
        pose.mix(Part.HEAD, 0.9 * muses, -7 + 1.5 * digs, 16 * right - 16 * left, 7 * left - 7 * right);

        if (find == null) {
            nothing(pose, age);
        } else {
            finds(pose, age, find, throwsIt);
        }
        return pose;
    }

    /** @param side 1 is his left one */
    private static void pocket(NpcPose pose, Part arm, Part forearm, int side, double part, double digs) {
        pose.mix(arm, part, 15 + 4 * digs, 0, side * (21 + 3 * digs)); // the elbow goes out, the hand in at the front of the hip
        pose.mix(forearm, part, -50 - 11 * digs, side * -44, 0);
    }

    /** Twice on the chest, where there is a pocket too, and then both hands are empty. */
    private static void nothing(NpcPose pose, int age) {
        double chest = during(age, Pockets.PATS);
        double pats = pulse(age, Pockets.PATS[0] + 8, 8) + pulse(age, Pockets.PATS[0] + 16, 8);
        pose.mix(Part.RIGHT_ARM, chest, -34 - 12 * pats, 18, -8 - 6 * pats);
        pose.mix(Part.RIGHT_FOREARM, chest, -104 + 36 * pats, 40, 0);
        pose.mix(Part.HEAD, chest, 24, -6, -4);

        double empty = during(age, Pockets.EMPTY);
        pose.arms(empty, -22, -10, 20, 66, -34, -18, -10, 18, 62, -34);
        pose.mix(Part.HEAD, empty * ramp(age, Pockets.EMPTY[0], Pockets.EMPTY[0] + 8), 9, 3, 11);
        pose.add(Part.BODY, -3 * empty, 0, 0);
    }

    private static void finds(NpcPose pose, int age, Pockets.Find find, boolean throwsIt) {
        int gone = throwsIt ? Pockets.THROWN + 4 : Pockets.KNOWS + 4;
        double shows = ramp(age, Pockets.SHOWS - 2, Pockets.SHOWS + 8) * (1 - ramp(age, gone, gone + 8));
        double closer = ramp(age, Pockets.LOOKS + 6, Pockets.LOOKS + 14) * (1 - ramp(age, Pockets.KNOWS - 6, Pockets.KNOWS + 2)) * (find.awful ? 0 : 1);
        double turns = Math.sin((age - Pockets.LOOKS) * 0.17) * ramp(age, Pockets.LOOKS, Pockets.LOOKS + 6);
        pose.mix(Part.RIGHT_ARM, shows, -33 - 13 * closer, 10 + 5 * turns, -5);
        pose.mix(Part.RIGHT_FOREARM, shows, -76 - 14 * closer, 22 + 22 * turns, 0);
        pose.mix(Part.HEAD, shows, 25 - 7 * closer, -13, 6 + 8 * turns);
        // Too late: it has already been in his hand.
        double shrinks = find.awful ? ramp(age, Pockets.LOOKS + 2, Pockets.LOOKS + 5) * (1 - ramp(age, Pockets.KNOWS - 8, Pockets.KNOWS)) : 0;
        pose.add(Part.HEAD, -20 * shrinks, 24 * shrinks, 0);
        pose.add(Part.BODY, -6 * shrinks, 7 * shrinks, 0);
        pose.add(Part.RIGHT_ARM, -12 * shrinks, -14 * shrinks, 0);
        pose.add(Part.RIGHT_FOREARM, 30 * shrinks, 0, 0);

        if (throwsIt) { // over the shoulder, and he does not look after it
            double swings = ramp(age, Pockets.KNOWS, Pockets.KNOWS + 5) * (1 - ramp(age, Pockets.THROWN + 3, Pockets.THROWN + 16));
            double back = ramp(age, Pockets.KNOWS + 4, Pockets.KNOWS + 9);
            pose.mix(Part.RIGHT_ARM, swings, -62 - 76 * back, 6, -6);
            pose.mix(Part.RIGHT_FOREARM, swings, -70 - 42 * back, 6, 0);
            pose.mix(Part.HEAD, swings, 2, 10, -7);
            pose.add(Part.BODY, -3 * swings, -7 * swings, 0);
        } else {
            double puts = during(age, new int[] {Pockets.KNOWS + 4, Pockets.PUT + 8});
            pocket(pose, Part.RIGHT_ARM, Part.RIGHT_FOREARM, -1, puts, 0);
            pose.mix(Part.HEAD, 0.7 * puts, 22, -18, -3);
            pose.add(Part.HEAD, 9 * pulse(age, Pockets.PUT + 2, 10), 0, 0); // it may still be good for something
        }
    }

    /** From 0 to 1 and back again. */
    private static double during(double now, int[] when) {
        return NpcPose.smooth(Math.clamp(Math.min(now - when[0], when[1] - now) / REACH, 0, 1));
    }
}
