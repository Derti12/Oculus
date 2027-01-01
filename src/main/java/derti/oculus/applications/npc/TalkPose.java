package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;

import derti.oculus.applications.npc.Mimic.Beat;
import derti.oculus.applications.npc.Mimic.Eyes;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * How those with a {@link Bearing} of their own move their hands: every gesture has a beginning, a place where it stays
 * alive and an end, and goes with the phrases they say. How they get from one to the next is the matter of
 * {@link Motion}, how they stand that of their own poses. No game classes here.
 */
final class TalkPose {

    /** Gestures that begin with pulling the arms back; the others have a way of their own. */
    static final Set<Gesture> WINDS = Set.of(Gesture.TALK, Gesture.SHRUG, Gesture.CHEST, Gesture.THINK, Gesture.HUSH, Gesture.LAUGH, Gesture.WAVE);

    /** What changes from phrase to phrase: the foot he stands on, from -1 to 1, and roll, yaw and pitch of his head. */
    private static final double[] WEIGHT = {0.8, -0.5, 0.2, -1, 0.6, -0.2};
    private static final double[][] TILT = {{7, 3, -1}, {-5, -5, 1}, {2, 6, 4}, {-8, 2, -2}, {5, -6, 1}, {-3, 0, 5}};
    /** His hands in a usual conversation: x, in, out, bend, across of the right one and of the left one, see NpcPose. */
    private static final double[][] MECHANIC = {
            {-36, -4, 14, 62, -8, 2, 0, 9, 24, 4},
            {-24, 8, 7, 76, 24, -20, 8, 7, 72, 22},
            {3, 0, 8, 22, 4, -38, -8, 20, 54, -12},
            {-28, -10, 27, 50, -16, -24, -10, 25, 56, -14},
            {-46, -2, 17, 84, -2, 4, 0, 8, 18, 4},
            {4, 0, 7, 16, 4, -2, 0, 10, 30, 8}};
    /** "There you are"; a finger beside her cheek, the elbow in the other hand; clasped before her chest; thrown aside,
     * the other one on her hip; on her heart; she counts on her fingers. */
    private static final double[][] AMELIE = {
            {-24, -10, 20, 78, -24, -18, -8, 12, 74, -20},
            {-46, 6, 10, 112, -6, -20, 20, 2, 78, 54},
            {-40, 20, 2, 96, 30, -34, 18, 2, 92, 30},
            {-26, -14, 42, 62, -36, 18, 0, 22, 88, 56},
            {-36, 16, 6, 110, 44, 2, 0, 9, 24, 6},
            {-34, 14, 2, 84, 34, -28, 6, 4, 78, 18}};
    /** An open hand, low; rubs his fingers: that will cost; the hand falls, he has turned away; chops it off; draws the
     * shawl closer; both hands: that is how it is. */
    private static final double[][] BROKER = {
            {-34, -4, 18, 46, -14, 0, 0, 0, 0, 0},
            {-44, 10, 8, 92, 2, 0, 0, 0, 0, 0},
            {8, 0, 10, 18, 2, 0, 0, 0, 0, 0},
            {-58, 8, 4, 46, 8, 0, 0, 0, 0, 0},
            {-58, 26, 0, 98, 20, 0, 0, 0, 0, 0},
            {-26, -10, 28, 54, -20, -24, -8, 20, 56, -16}};
    /** What the trunk does with each of them: forward, to his left, aside. */
    private static final double[][] AMELIE_LEANS = {{5, 5, 0}, {-3, -9, 2}, {8, 0, 0}, {-4, 13, -2}, {3, -6, 2}, {7, 8, 0}};
    private static final double[][] BROKER_LEANS = {{8, 5, 0}, {3, -5, 1}, {-2, 24, 0}, {10, 0, 0}, {1, -15, 1}, {-3, -7, 0}};
    /** The phrase in which the second hand of the Broker comes out from under the shawl. */
    private static final int BOTH = 5;

    private TalkPose() {
    }

    /**
     * The same as {@link NpcPose#of}.
     *
     * @param ticks since the gesture began
     * @param beat  where he is in his words
     * @param alone nobody talks to him, so he may do something else meanwhile
     */
    static NpcPose of(Bearing who, Gesture gesture, int ticks, double time, float yaw, float pitch, Beat beat, boolean alone) {
        NpcPose pose = NpcPose.of(Blows.is(gesture) || gesture == Gesture.START ? Gesture.STAND : gesture, ticks, time, yaw, pitch);
        int phrase = Math.floorMod(beat.number(), TILT.length);
        boolean stands = gesture == Gesture.STAND || gesture == Gesture.NOD;
        double talks = beat.wordless() && !stands ? 1 : beat.talks();
        // Ticks since this gesture or this phrase began, whatever was later, as long as they are for him.
        int age = (int) (ticks / who.slow);
        int fresh = Math.min(age, (int) (beat.since() / who.slow));
        boolean first = age - fresh < 3; // the words begin together with the gesture, give or take a tick
        switch (gesture) {
            case STAND, NOD -> {
                rests(who, pose, time, talks, phrase);
                if (who == Bearing.AMELIE) {
                    AmeliePose.passes(pose, time, alone);
                } else if (who == Bearing.BROKER) {
                    BrokerPose.passes(pose, time, alone);
                }
                head(who, pose, time, phrase, fresh, gesture == Gesture.STAND ? 0.6 * talks : 0);
            }
            case TALK -> {
                rests(who, pose, time, talks, phrase);
                double[] hands = (who == Bearing.MECHANIC ? MECHANIC : who == Bearing.AMELIE ? AMELIE : BROKER)[phrase];
                double accent = 9 * pulse(fresh, 2, 9);
                arms(who, pose, talks, hands[0] - (hands[3] > 40 ? accent : 0), hands[1], hands[2], hands[3], hands[4],
                        hands[5] - (hands[8] > 40 ? accent : 0), hands[6], hands[7], hands[8], hands[9], phrase == BOTH);
                own(who, pose, time, talks, phrase, fresh);
                alive(who, pose, time, talks);
                head(who, pose, time, phrase, fresh, 0.4 + 0.6 * talks);
            }
            case OPEN -> {
                rests(who, pose, time, talks, phrase);
                double out = ramp(age, 5, 8); // first the hands meet before him
                double wide = phrase % 2 == 0 ? 1 : 0.55;
                double less = phrase % 3 == 2 ? 0.45 : 1; // sometimes one hand says it alone
                arms(who, pose, talks, -38 + 4 * out * wide, mix(18, -12, out), mix(2, 50 * wide, out), mix(74, 32, out), mix(34, -24, out),
                        -38 + 4 * out * wide, mix(18, -12, out), mix(2, 50 * wide * less, out), mix(74, 32 + 22 * (1 - less), out), mix(34, -24, out), true);
                pose.add(Part.BODY, 3 * (1 - out) * talks - 4 * out * talks, 0, 0);
                alive(who, pose, time, talks);
                head(who, pose, time, phrase, fresh, 0.4 + 0.6 * talks);
                pose.add(Part.HEAD, -3 * out * talks, 0, 0);
            }
            case SHRUG -> {
                rests(who, pose, time, talks, phrase);
                double up = ramp(fresh, 0, 3) * (1 - 0.55 * ramp(fresh, 13, 20)) * (first ? 1 : 0.6) * talks; // once is enough
                arms(who, pose, Math.max(up, 0.35 * talks), -20, -12, 26, 88, -50, -20, -12, 26, 88, -50, true);
                alive(who, pose, time, talks);
                pose.add(Part.BODY, -4 * up, 0, 0);
                head(who, pose, time, phrase, fresh, 0.3);
                pose.add(Part.HEAD, 7 * up * Math.min(1, who.tilt), 0, (phrase % 2 == 0 ? 13 : -13) * up * who.tilt);
            }
            case CROSSED -> {
                rests(who, pose, time, talks, phrase);
                double folds = ramp(age, 4, 7); // over the top: both hands come up before the face, and then down on each other
                pose.arms(1, -78, 2, 12, 84, 26, who == Bearing.AMELIE ? -44 : -92, 2, 12, 74, 22); // or the box would fly off her shoulder
                pose.crossed(folds, 2 * Math.sin(time * 0.07) + 7 * pulse(fresh, 1, 10) * talks);
                pose.add(Part.BODY, -4 * folds, 0, 0);
                head(who, pose, time, phrase, fresh, 0.8);
            }
            case POINT -> {
                rests(who, pose, time, talks, phrase);
                double out = ramp(age, 7, 9); // the hand goes back to the shoulder before it is thrown forward
                double jab = age < 24 ? 0 : pulse(fresh, 0, 8);
                double x = mix(26, -80 + 16 * jab, out);
                double in = mix(0, 8, out);
                double side = mix(14, 1, out);
                double bend = mix(112, 8 + 44 * jab, out);
                double across = mix(4, 0, out);
                // The camera sees the left hand of the mechanic; the others have something on that side.
                int left = who == Bearing.MECHANIC ? 1 : -1;
                if (left > 0) {
                    arms(who, pose, talks, 14, 0, 20, 80, 42, x, in, side, bend, across, false);
                } else {
                    arms(who, pose, talks, x, in, side, bend, across, 8, 0, 12, 58, 50, false);
                }
                alive(who, pose, time, talks);
                pose.add(Part.BODY, (9 * out - 3 * (1 - out)) * talks, left * (10 - 22 * out) * talks, 0);
                head(who, pose, time, phrase, fresh, 0.5);
                pose.add(Part.HEAD, -4 * out * talks, left * (22 * out - 10) * talks, left * -5 * talks);
            }
            case REFUSE -> {
                rests(who, pose, time, talks, phrase);
                int sweep = first || phrase % 2 == 0 ? fresh : age + 40; // again only with every other phrase
                double away = ramp(sweep, 5, 8); // from the other shoulder outwards, as one sweeps crumbs from a table
                double down = ramp(sweep, 18, 27);
                double x = mix(-62, mix(-46, -16, down), away);
                double in = mix(34, mix(-22, -4, down), away);
                double out = mix(0, mix(44, 18, down), away);
                double bend = mix(92, mix(18, 46, down), away);
                double across = mix(44, mix(-24, 0, down), away);
                arms(who, pose, talks, x, in, out, bend, across, 2, 0, 9, 26, 6, false);
                alive(who, pose, time, talks);
                double shakes = Math.sin(fresh * 0.62) * Math.exp(-fresh / 13.0) * talks;
                pose.add(Part.BODY, -4 * talks, -7 * (2 * away - 1) * (1 - down) * talks, 0);
                head(who, pose, time, phrase, fresh, 0.3);
                pose.add(Part.HEAD, 3 * talks, 21 * shakes, 0);
            }
            case PEER -> {
                rests(who, pose, time, talks, phrase);
                double in = ramp(age, 3, 7); // a little back, and then in
                double look = Math.sin(time * 0.045);
                pose.add(Part.BODY, mix(-5, 17, in), 5 * look, 0);
                switch (who) {
                    case MECHANIC -> pose.arms(1, 26, 0, 26, 92, 60, 20, 0, 9, 34, 16);
                    case AMELIE -> pose.arms(1, 32, 0, 13, 40, 62, 32, 0, 13, 40, 62); // both hands behind her back
                    case BROKER -> { } // he does not take a hand out for that
                }
                head(who, pose, time, phrase, fresh, 0.35);
                pose.add(Part.HEAD, mix(3, -10, in), 6 * look, (phrase % 2 == 0 ? 7 : -7) * in * who.tilt);
                pose.add(Part.LEFT_LEG, who == Bearing.MECHANIC ? 7 : 4, 0, 0);
            }
            case CONFIDE -> {
                rests(who, pose, time, talks, phrase);
                double in = ramp(age, 9, 14); // first a look whether anybody listens
                double glance = ramp(age, 1, 4) * (1 - ramp(age, 8, 12));
                pose.add(Part.BODY, mix(-2, 17, in), mix(6, -9, in), 0);
                double hand = ramp(age, 5, 10);
                arms(who, pose, 1 / who.size, mix(0, -72, hand), mix(0, -2, hand), mix(8, 15, hand), mix(24, 112, hand), mix(4, 26, hand), 10, 0, 7, 42, 22, false);
                alive(who, pose, time, 1);
                head(who, pose, time, phrase, fresh, 0.4);
                pose.add(Part.HEAD, mix(0, -10, in), 40 * glance + 9 * in, -8 * in);
                pose.add(Part.RIGHT_LEG, who == Bearing.MECHANIC ? 7 : 4, 0, 0);
            }
            case CHEST, THINK, LAUGH, HUSH, NERVOUS -> {
                feet(who, pose, WEIGHT[phrase]);
                alive(who, pose, time, 1);
                head(who, pose, time, phrase, fresh, 0.35);
            }
            case TURN -> {
                if (who != Bearing.MECHANIC) { // he keeps quite still then
                    alive(who, pose, time, 1);
                    head(who, pose, time, phrase, fresh, 0.35);
                }
            }
            case START, FLINCH, SCOLD, HUFF, GLARE -> {
                rests(who, pose, time, 0, phrase);
                Blows.act(pose, gesture, ticks);
            }
            default -> { }
        }
        return pose;
    }

    /** Small things the hands of Amélie and the Broker do in a phrase. */
    private static void own(Bearing who, NpcPose pose, double time, double talks, int phrase, int fresh) {
        if (who == Bearing.AMELIE) {
            double beats = pulse(fresh, 14, 8) + pulse(fresh, 25, 8);
            switch (phrase) {
                case 1 -> pose.add(Part.RIGHT_FOREARM, 9 * beats * talks, 0, 0); // the finger nods
                case 3 -> pose.add(Part.RIGHT_FOREARM, 0, 10 * Math.sin(time * 0.3) * talks, 0);
                case 5 -> pose.add(Part.RIGHT_ARM, -8 * beats * talks, 0, 0);
                default -> { }
            }
        } else if (who == Bearing.BROKER) {
            switch (phrase) {
                case 1 -> pose.add(Part.RIGHT_FOREARM, 7 * Math.sin(time * 0.75) * talks * (1 - ramp(fresh, 26, 40)), 5 * Math.sin(time * 0.75 + 1) * talks, 0);
                case 3 -> { // twice
                    double falls = ramp(fresh, 6, 10) * (1 - 0.7 * ramp(fresh, 15, 21)) + 0.7 * ramp(fresh, 23, 27);
                    pose.add(Part.RIGHT_ARM, 24 * falls * talks, 0, 0);
                }
                case 4 -> pose.add(Part.RIGHT_ARM, -8 * pulse(fresh, 8, 12) * talks, 0, 0);
                default -> { }
            }
        }
    }

    /**
     * What his eyes do meanwhile.
     *
     * @param ticks since the gesture began
     * @return {@code null}: what goes with his words
     */
    static @Nullable Eyes eyes(Bearing who, Gesture gesture, int ticks) {
        if (Blows.is(gesture)) {
            return Blows.eyes(gesture, ticks);
        }
        if (who == Bearing.MECHANIC) {
            return gesture == Gesture.START || gesture == Gesture.SHRUG ? Eyes.BROW : null;
        }
        boolean hers = who == Bearing.AMELIE;
        return switch (gesture) {
            case START -> hers && ticks < 16 ? Eyes.WIDE : Eyes.BROW;
            case SHRUG -> ticks < 44 ? Eyes.BROW : null;
            case LAUGH -> hers ? Eyes.SMILE : ticks % 46 < 26 ? Eyes.BLINK : null;
            case GOODBYE, WAVE -> hers ? Eyes.SMILE : null;
            case REFUSE, POINT -> ticks < (hers ? 26 : 50) ? Eyes.CROSS : null;
            case CROSSED -> ticks > 60 ? null : hers ? Eyes.WRY : Eyes.CROSS;
            case PEER -> ticks < 8 || ticks > 70 ? null : hers ? Eyes.WRY : Eyes.CROSS;
            case TURN -> hers ? Eyes.WRY : Eyes.RIGHT;
            // Where his head goes in these, his eyes are first.
            case CONFIDE -> ticks < 11 ? Eyes.LEFT : ticks < 34 ? hers ? Eyes.BROW : Eyes.CROSS : null;
            case HUSH -> Math.sin((ticks + 4) * 0.13) > 0 ? Eyes.LEFT : Eyes.RIGHT;
            case NERVOUS -> Math.sin((ticks + 4) * 0.15) > 0 ? Eyes.LEFT : Eyes.RIGHT;
            case THINK, PONDER -> ticks % 90 < 40 ? Eyes.LEFT : null;
            case TUNE -> Eyes.LEFT;
            case MUTE -> Eyes.CROSS;
            default -> null;
        };
    }

    /** What he does while he does nothing. @param talks then his weight goes with the phrases */
    private static void rests(Bearing who, NpcPose pose, double time, double talks, int phrase) {
        switch (who) {
            case MECHANIC -> MechanicPose.rests(pose, time, mix(MechanicPose.side(time), WEIGHT[phrase], talks));
            case AMELIE -> AmeliePose.rests(pose, time, mix(AmeliePose.side(time), WEIGHT[phrase], talks));
            case BROKER -> BrokerPose.rests(pose, time, mix(BrokerPose.side(time), WEIGHT[phrase], talks));
        }
        if (who != Bearing.MECHANIC) {
            double[] lean = (who == Bearing.AMELIE ? AMELIE_LEANS : BROKER_LEANS)[phrase];
            pose.add(Part.BODY, lean[0] * talks, lean[1] * talks, lean[2] * talks);
            pose.add(Part.HEAD, -0.6 * lean[0] * talks, -lean[1] * talks, -0.6 * lean[2] * talks); // he looks at the same place
        }
    }

    private static void feet(Bearing who, NpcPose pose, double side) {
        switch (who) {
            case MECHANIC -> MechanicPose.feet(pose, side);
            case AMELIE -> AmeliePose.feet(pose, side, 0);
            case BROKER -> BrokerPose.feet(pose, side);
        }
    }

    /** Both hands, as far as he uses them, see {@link NpcPose#arms}. @param both also the one the Broker has at his sash */
    private static void arms(Bearing who, NpcPose pose, double part, double rx, double rin, double rout, double rbend, double racross,
                             double lx, double lin, double lout, double lbend, double lacross, boolean both) {
        float[] arm = pose.of(Part.LEFT_ARM).clone();
        float[] forearm = pose.of(Part.LEFT_FOREARM).clone();
        pose.arms(part * who.size, rx, rin, rout, rbend, racross, lx, lin, lout, lbend, lacross);
        if (who == Bearing.BROKER && !both) {
            pose.mix(Part.LEFT_ARM, 1, arm[0], arm[1], arm[2]);
            pose.mix(Part.LEFT_FOREARM, 1, forearm[0], forearm[1], forearm[2]);
        }
    }

    /** A nod where a phrase begins, and a new way to hold the head for each of them. */
    private static void head(Bearing who, NpcPose pose, double time, int phrase, int fresh, double much) {
        double[] tilt = TILT[phrase];
        double goes = much * who.tilt;
        double up = who == Bearing.BROKER ? -7 * Math.min(1, 2 * much) : 0; // he holds his head high
        pose.add(Part.HEAD, up + goes * tilt[2] + 8 * much * Math.min(1, who.tilt + 0.2) * pulse(fresh, 0, 9) + wander(time, 4),
                goes * tilt[1] + 1.5 * wander(time, 5), goes * tilt[0]);
    }

    /** Nobody can keep his hands quite still in the air. */
    private static void alive(Bearing who, NpcPose pose, double time, double much) {
        double left = who == Bearing.BROKER ? much * 0.3 : much;
        pose.add(Part.RIGHT_ARM, 3.5 * much * wander(time, 6), 0, 2.5 * much * wander(time, 7));
        pose.add(Part.LEFT_ARM, 3.5 * left * wander(time, 8), 0, 2.5 * left * wander(time, 9));
        pose.add(Part.RIGHT_FOREARM, 5 * much * wander(time, 10), 3 * much * wander(time, 12), 0);
        pose.add(Part.LEFT_FOREARM, 5 * left * wander(time, 11), 3 * left * wander(time, 13), 0);
    }

    /** Between -1 and 1, slowly and never twice the same way. */
    static double wander(double time, int which) {
        return 0.6 * Math.sin(time * 0.083 + which * 1.7) + 0.4 * Math.sin(time * 0.151 + which * 4.1);
    }

    private static double mix(double from, double to, double part) {
        return from + (to - from) * part;
    }
}
