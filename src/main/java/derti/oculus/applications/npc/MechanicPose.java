package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;

import derti.oculus.applications.npc.MechanicFace.Beat;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import java.util.Set;

/**
 * How the mechanic moves his hands: every gesture has a beginning, a place where it stays alive and an end, and goes with
 * the phrases he says. How he gets from one to the next is the matter of {@link Motion}. No game classes here.
 */
final class MechanicPose {

    /** Gestures that begin with pulling the arms back; the others have a way of their own. */
    static final Set<Gesture> WINDS = Set.of(Gesture.TALK, Gesture.SHRUG, Gesture.CHEST, Gesture.THINK, Gesture.HUSH, Gesture.LAUGH, Gesture.WAVE);

    private static final double LEG = 12;
    /** From one foot to the other and back, while he says nothing. */
    private static final double SWAY = 380;

    /** What changes from phrase to phrase: the foot he stands on, from -1 to 1, and roll, yaw and pitch of his head. */
    private static final double[] WEIGHT = {0.8, -0.5, 0.2, -1, 0.6, -0.2};
    private static final double[][] TILT = {{7, 3, -1}, {-5, -5, 1}, {2, 6, 4}, {-8, 2, -2}, {5, -6, 1}, {-3, 0, 5}};
    /** His hands in a usual conversation: x, in, out, bend, across of the right one and of the left one, see NpcPose. */
    private static final double[][] WORDS = {
            {-36, -4, 14, 62, -8, 2, 0, 9, 24, 4},
            {-24, 8, 7, 76, 24, -20, 8, 7, 72, 22},
            {3, 0, 8, 22, 4, -38, -8, 20, 54, -12},
            {-28, -10, 27, 50, -16, -24, -10, 25, 56, -14},
            {-46, -2, 17, 84, -2, 4, 0, 8, 18, 4},
            {4, 0, 7, 16, 4, -2, 0, 10, 30, 8}};

    private MechanicPose() {
    }

    /** The same as {@link NpcPose#of}. @param beat where he is in his words */
    static NpcPose of(Gesture gesture, int age, double time, float yaw, float pitch, Beat beat) {
        NpcPose pose = NpcPose.of(gesture, age, time, yaw, pitch);
        int phrase = Math.floorMod(beat.number(), TILT.length);
        boolean stands = gesture == Gesture.STAND || gesture == Gesture.NOD;
        double talks = beat.wordless() && !stands ? 1 : beat.talks();
        // Ticks since this gesture or this phrase began, whatever was later.
        int fresh = Math.min(age, beat.since());
        boolean first = age - fresh < 3; // the words begin together with the gesture, give or take a tick
        switch (gesture) {
            case STAND, NOD -> {
                stands(pose, time, talks, phrase);
                head(pose, time, phrase, fresh, gesture == Gesture.STAND ? 0.6 * talks : 0);
            }
            case TALK -> {
                stands(pose, time, talks, phrase);
                double[] hands = WORDS[phrase];
                double accent = 9 * pulse(fresh, 2, 9);
                pose.arms(talks, hands[0] - (hands[3] > 40 ? accent : 0), hands[1], hands[2], hands[3], hands[4],
                        hands[5] - (hands[8] > 40 ? accent : 0), hands[6], hands[7], hands[8], hands[9]);
                alive(pose, time, talks);
                head(pose, time, phrase, fresh, 0.4 + 0.6 * talks);
            }
            case OPEN -> {
                stands(pose, time, talks, phrase);
                double out = ramp(age, 5, 8); // first the hands meet before him
                double wide = phrase % 2 == 0 ? 1 : 0.55;
                double less = phrase % 3 == 2 ? 0.45 : 1; // sometimes one hand says it alone
                pose.arms(talks, -38 + 4 * out * wide, mix(18, -12, out), mix(2, 50 * wide, out), mix(74, 32, out), mix(34, -24, out),
                        -38 + 4 * out * wide, mix(18, -12, out), mix(2, 50 * wide * less, out), mix(74, 32 + 22 * (1 - less), out), mix(34, -24, out));
                pose.add(Part.BODY, 3 * (1 - out) * talks - 4 * out * talks, 0, 0);
                alive(pose, time, talks);
                head(pose, time, phrase, fresh, 0.4 + 0.6 * talks);
                pose.add(Part.HEAD, -3 * out * talks, 0, 0);
            }
            case SHRUG -> {
                stands(pose, time, talks, phrase);
                double up = ramp(fresh, 0, 3) * (1 - 0.55 * ramp(fresh, 13, 20)) * (first ? 1 : 0.6) * talks; // once is enough
                pose.arms(Math.max(up, 0.35 * talks), -20, -12, 26, 88, -50, -20, -12, 26, 88, -50);
                alive(pose, time, talks);
                pose.add(Part.BODY, -4 * up, 0, 0);
                head(pose, time, phrase, fresh, 0.3);
                pose.add(Part.HEAD, 7 * up, 0, (phrase % 2 == 0 ? 13 : -13) * up);
            }
            case CROSSED -> {
                stands(pose, time, talks, phrase);
                double folds = ramp(age, 4, 7); // over the top: both hands come up before the face, and then down on each other
                pose.arms(1, -78, 2, 12, 84, 26, -92, 2, 12, 74, 22);
                pose.crossed(folds, 2 * Math.sin(time * 0.07) + 7 * pulse(fresh, 1, 10) * talks);
                pose.add(Part.BODY, -4 * folds, 0, 0);
                head(pose, time, phrase, fresh, 0.8);
            }
            case POINT -> {
                stands(pose, time, talks, phrase);
                double out = ramp(age, 7, 9); // the hand goes back to the shoulder before it is thrown forward
                double jab = age < 24 ? 0 : pulse(fresh, 0, 8);
                pose.arms(talks, 14, 0, 20, 80, 42,
                        mix(26, -80 + 16 * jab, out), mix(0, 8, out), mix(14, 1, out), mix(112, 8 + 44 * jab, out), mix(4, 0, out));
                alive(pose, time, talks);
                pose.add(Part.BODY, (9 * out - 3 * (1 - out)) * talks, (10 - 22 * out) * talks, 0);
                head(pose, time, phrase, fresh, 0.5);
                pose.add(Part.HEAD, -4 * out * talks, (22 * out - 10) * talks, -5 * talks);
            }
            case REFUSE -> {
                stands(pose, time, talks, phrase);
                int sweep = first || phrase % 2 == 0 ? fresh : age + 40; // again only with every other phrase
                double away = ramp(sweep, 5, 8); // from the other shoulder outwards, as one sweeps crumbs from a table
                double down = ramp(sweep, 18, 27);
                double x = mix(-62, mix(-46, -16, down), away);
                double in = mix(34, mix(-22, -4, down), away);
                double out = mix(0, mix(44, 18, down), away);
                double bend = mix(92, mix(18, 46, down), away);
                double across = mix(44, mix(-24, 0, down), away);
                pose.arms(talks, x, in, out, bend, across, 2, 0, 9, 26, 6);
                alive(pose, time, talks);
                double shakes = Math.sin(fresh * 0.62) * Math.exp(-fresh / 13.0) * talks;
                pose.add(Part.BODY, -4 * talks, -7 * (2 * away - 1) * (1 - down) * talks, 0);
                head(pose, time, phrase, fresh, 0.3);
                pose.add(Part.HEAD, 3 * talks, 21 * shakes, 0);
            }
            case PEER -> {
                stands(pose, time, talks, phrase);
                double in = ramp(age, 3, 7); // a little back, and then in
                double look = Math.sin(time * 0.045);
                pose.add(Part.BODY, mix(-5, 17, in), 5 * look, 0);
                pose.arms(1, 26, 0, 26, 92, 60, 20, 0, 9, 34, 16);
                head(pose, time, phrase, fresh, 0.35);
                pose.add(Part.HEAD, mix(3, -10, in), 6 * look, (phrase % 2 == 0 ? 7 : -7) * in);
                pose.add(Part.LEFT_LEG, 7, 0, 0);
            }
            case CONFIDE -> {
                stands(pose, time, talks, phrase);
                double in = ramp(age, 9, 14); // first a look whether anybody listens
                double glance = ramp(age, 1, 4) * (1 - ramp(age, 8, 12));
                pose.add(Part.BODY, mix(-2, 17, in), mix(6, -9, in), 0);
                double hand = ramp(age, 5, 10);
                pose.arms(1, mix(0, -72, hand), mix(0, -2, hand), mix(8, 15, hand), mix(24, 112, hand), mix(4, 26, hand), 10, 0, 7, 42, 22);
                alive(pose, time, 1);
                head(pose, time, phrase, fresh, 0.4);
                pose.add(Part.HEAD, mix(0, -10, in), 40 * glance + 9 * in, -8 * in);
                pose.add(Part.RIGHT_LEG, 7, 0, 0);
            }
            case CHEST, THINK, LAUGH, HUSH, NERVOUS -> {
                feet(pose, WEIGHT[phrase]);
                alive(pose, time, 1);
                head(pose, time, phrase, fresh, 0.35);
            }
            default -> { }
        }
        return pose;
    }


    /** On his own feet, the hands down, the weight on one of them. @param talks then the weight goes with the phrases */
    private static void stands(NpcPose pose, double time, double talks, int phrase) {
        double side = mix(Math.tanh(2.2 * Math.sin(time * Math.PI * 2 / SWAY)), WEIGHT[phrase], talks);
        double breath = Math.sin(time * 0.08);
        feet(pose, side);
        pose.mix(Part.BODY, 1, 1 + breath * 0.9, 4 * side + 1.5 * wander(time, 3), 2.2 * side);
        pose.arms(1, 4 + breath * 1.4 + 1.5 * side, 0, 6 + breath - side, 13 + 2 * wander(time, 1), 6,
                2 - breath * 1.4 + 1.5 * side, 0, 7 + breath + side, 20 + 2 * wander(time, 2), 8);
        pose.add(Part.HEAD, 0, -3 * side, -3.4 * side);
    }

    /** One hip out, and the soles stay where they are, a little apart. */
    private static void feet(NpcPose pose, double side) {
        double aside = 0.8 * side;
        double follow = Math.toDegrees(Math.asin(aside / LEG));
        pose.hips(aside, 0, 0);
        pose.mix(Part.RIGHT_LEG, 1, -3, -6, -follow - 3);
        pose.mix(Part.LEFT_LEG, 1, 3, 11, -follow + 3);
    }

    /** A nod where a phrase begins, and a new way to hold the head for each of them. */
    private static void head(NpcPose pose, double time, int phrase, int fresh, double much) {
        double[] tilt = TILT[phrase];
        pose.add(Part.HEAD, much * (tilt[2] + 8 * pulse(fresh, 0, 9)) + wander(time, 4), much * tilt[1] + 1.5 * wander(time, 5), much * tilt[0]);
    }

    /** Nobody can keep his hands quite still in the air. */
    private static void alive(NpcPose pose, double time, double much) {
        pose.add(Part.RIGHT_ARM, 3.5 * much * wander(time, 6), 0, 2.5 * much * wander(time, 7));
        pose.add(Part.LEFT_ARM, 3.5 * much * wander(time, 8), 0, 2.5 * much * wander(time, 9));
        pose.add(Part.RIGHT_FOREARM, 5 * much * wander(time, 10), 3 * much * wander(time, 12), 0);
        pose.add(Part.LEFT_FOREARM, 5 * much * wander(time, 11), 3 * much * wander(time, 13), 0);
    }

    /** Between -1 and 1, slowly and never twice the same way. */
    private static double wander(double time, int which) {
        return 0.6 * Math.sin(time * 0.083 + which * 1.7) + 0.4 * Math.sin(time * 0.151 + which * 4.1);
    }

    private static double mix(double from, double to, double part) {
        return from + (to - from) * part;
    }
}
