package derti.oculus.applications.npc;

import derti.oculus.applications.npc.Mimic.Beat;
import derti.oculus.applications.npc.NpcPose.Build;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How the merchant moves, who is half a man and half an owl. Unlike others he is not a set of angles: his claws and his
 * crook stand on the ground, his fists hold the crook, and knees and elbows find their place between them, whatever
 * the body does. Everything is on springs, so it has weight and swings on. Like an owl he keeps his head still while
 * the body moves, turns it all at once and very far, and sees with a head that goes to and fro.
 * <p>
 * No game classes here. Pixels of his model and degrees; axes are those of {@link NpcPose}. The joints are repeated in
 * tools/Merchant.java.
 */
final class MerchantPose {

    /** Something that can be heard. */
    enum Cue { GROAN, BREATH, HOOT, RUFFLE, KNOCK, STEP, LAUGH, MUTTER, SNAP, HISS, SWING, BLOW, TOSS,
        /** Not from him, but from the scene in which he sells something, see {@link GiftScene}. */
        CATCH, SHINE, HEART, WARNING, THOUGHT }

    /** What is on a spring. */
    private enum Axis {
        HIP_X(0.05, 0.36), HIP_Y(0.06, 0.4), HIP_Z(0.06, 0.4), PITCH(0.07, 0.4), YAW(0.07, 0.42), ROLL(0.07, 0.36),
        SHOULDERS(0.1, 0.45),
        HEAD_YAW(0.34, 0.88), HEAD_PITCH(0.3, 0.85), HEAD_ROLL(0.3, 0.8),
        /** Of the head from the end of the neck: up, to the front, to his left. */
        NECK(0.2, 0.7), REACH(0.16, 0.65), SIDE(0.25, 0.8), LIDS(0.9, 1),
        STAFF_X(0.12, 0.6), STAFF_Y(0.45, 0.95), STAFF_Z(0.12, 0.6), STAFF_SIDE(0.1, 0.5), STAFF_LEAN(0.1, 0.5), STAFF_TWIST(0.1, 0.55),
        /** Heights of the fists on the crook, and whether the left one is there (1) or where HAND is from the shoulder. */
        GRIP(0.12, 0.6), LEFT_GRIP(0.12, 0.6), HOLD(0.14, 0.68),
        /** Up and down it is a little behind, so the hand goes in a bow and not along a ruler. */
        HAND_X(0.2, 0.7), HAND_Y(0.155, 0.6), HAND_Z(0.2, 0.7),
        RIGHT_WING(0.11, 0.38), LEFT_WING(0.11, 0.38), CLOAK(0.08, 0.3);

        private final double pull;
        private final double brake;

        Axis(double pull, double brake) {
            this.pull = pull;
            this.brake = brake;
        }
    }

    private static final Axis[] AXES = Axis.values();
    private static final float PIXEL = Build.MERCHANT.scale / 16;
    private static final float SHOULDER = 16;
    private static final float APART = 5.4f;
    private static final float NECK = 18;
    private static final float ELBOW = 9;
    /** From the elbow to the middle of the fist. */
    private static final float FIST = 10;
    private static final float THIGH = 12;
    private static final float SHANK = 11;
    /** Part of the way that an empty fist turns in a tick. */
    private static final double WRIST = 0.34;
    /** Of the ankle above the ground. */
    private static final float ANKLE = 1.3f;
    /** Of the hips: here he sits on his heels. */
    private static final double LOWEST = 11.7;
    /** The lids wait this much above the eyes. */
    private static final float LID = 2.6f;
    private static final double FASTEST_TURN = 46;
    /** Tick of {@link Gesture#STRIKE} in which the crook comes down. */
    static final int LANDS = 10;
    /** Ticks of {@link Gesture#TOSS} in which his hand comes out from under the wing with something, and lets go of it. */
    static final int TAKES = 46;
    static final int THROWS = 112;
    /** Tick of {@link Gesture#OFFER} in which his hand comes out from behind his back, and of {@link Gesture#WITHDRAW} in which it is there again. */
    static final int DRAWS = 46;
    static final int HIDES = 50;
    /** What is quick when he strikes; feathers and cloak come after it. */
    private static final Set<Axis> QUICK = EnumSet.of(Axis.HIP_Y, Axis.HIP_Z, Axis.PITCH, Axis.YAW, Axis.STAFF_X, Axis.STAFF_Y, Axis.STAFF_Z,
            Axis.STAFF_SIDE, Axis.STAFF_LEAN, Axis.STAFF_TWIST, Axis.GRIP, Axis.HOLD, Axis.HAND_X, Axis.HAND_Y, Axis.HAND_Z);
    /** What an owl does at once; everything else begins softly. */
    private static final Set<Axis> AT_ONCE = EnumSet.of(Axis.HEAD_YAW, Axis.HEAD_PITCH, Axis.HEAD_ROLL, Axis.LIDS, Axis.STAFF_Y, Axis.NECK, Axis.SIDE, Axis.REACH);
    /** Degrees to go below which even his head does not jump. */
    private static final double NEAR = 22;
    /** Part of the way to a new goal that the goal itself goes in a tick, and the same for what has to be somewhere in time. */
    private static final double SOFT = 0.34;
    private static final double TIMED = 0.7;
    /** For the left hand: it has long ways. */
    private static final Set<Axis> FAR = EnumSet.of(Axis.HOLD, Axis.HAND_X, Axis.HAND_Y, Axis.HAND_Z);
    private static final double LETS_GO = 0.2;
    private static final Set<Gesture> SCRIPTED = EnumSet.of(Gesture.TOSS, Gesture.OFFER, Gesture.WITHDRAW, Gesture.GLAD, Gesture.STRIKE, Gesture.THREAT,
            Gesture.SCORN, Gesture.START, Gesture.KNOCK);

    /** What changes from phrase to phrase: the foot he stands on, how he turns and leans, and roll, yaw and pitch of his head. */
    private static final double[] WEIGHT = {0.9, -0.7, 0.2, -1, 0.7, -0.3};
    private static final double[] TURNS = {-0.6, 0.8, 0.1, 1, -1, 0.4};
    private static final double[] LEANS = {3, -4, 1, 4, -2, -5};
    private static final double[][] TILTS = {{13, 4, -2}, {-9, -6, 2}, {3, 8, 5}, {-17, 3, -3}, {9, -8, 2}, {-5, 0, 6}};
    /** His left hand in a usual conversation: whether it leaves the crook at all, and where it is from the shoulder. */
    private static final double[][] WORDS = {{1, 4, -6, 13}, {0, 3, -12, 6}, {1, 10.5, -5, 8}, {1, -4, -4, 9.5}, {0, 3, -12, 6}, {1, 7, 2, 10}};
    /** Ticks of a step: first his weight goes to the other foot. */
    private static final int STEPS = 17;
    private static final int LIFTS = 5;
    private static final Vector3f TIP = new Vector3f(0, 40.2f, 11);
    private static final Vector3f RING = new Vector3f(0, 42.8f, 5.2f);

    private final double[] at = new double[AXES.length];
    private final double[] speed = new double[AXES.length];
    private final double[] goal = new double[AXES.length];
    /** Where the springs pull to: it comes after the goal, so nothing begins with a jerk. */
    private final double[] pulls = new double[AXES.length];
    private final Random random;
    private final List<Cue> cues = new ArrayList<>();
    /** How his left fist is turned: it comes after the arm. */
    private final Quaternionf wrist = new Quaternionf();
    private double wristSpeed;
    private final Pendulum tip = new Pendulum();
    private final Pendulum ring = new Pendulum();

    private long time;
    private double kneel;
    private boolean knelt;
    /** From 0 to 1, and how it wants to be. */
    private double anger;
    private boolean angry;
    /** From 0 to 1: how much quicker than usual those of QUICK are in this tick. */
    private double haste;
    /** Whether something is so quick just now that it must not be smoothed on its way to the client. */
    private boolean sharp;
    // where he looks; positive yaw is to his right
    private double gazeYaw;
    private double gazePitch;
    private int gazeHeld;
    private double tilt;
    // ticks until something happens by itself, and ticks since it began
    private int nextGlance = 30;
    private int nextTilt = 70;
    private int nextBlink = 40;
    private int blink = 99;
    private int nextStep = 120;
    private int step = 99;
    private int nextRuffle = 260;
    private int ruffle = 99;
    private int nextBreath = 150;
    private int bob = 99;
    private boolean rightSteps;
    private final double[] stepFrom = new double[2];
    private final double[] stepTo = new double[2];
    /** Feet, right one first: out of their usual place to the side and to the front, and above the ground. */
    private final double[][] feet = new double[2][3];
    private double walkPhase;
    private double walkMuch;
    private double walkSpeed;
    /** Of what he says: how much of it there is just now, the phrase, ticks since it or the gesture began, and the stress on it. */
    private double talks;
    private int phrase;
    private int fresh;
    private double accent;

    MerchantPose(long seed) {
        random = new Random(seed);
        for (int i = 0; i < 90; i++) {
            tick(Gesture.STAND, 0, false, 0, 0, 0);
        }
        cues.clear();
    }

    /** What was to be heard since the last call. */
    List<Cue> heard() {
        List<Cue> heard = List.copyOf(cues);
        cues.clear();
        return heard;
    }

    /** Whether somebody has made him angry: he bristles and does not let anybody out of his sight. */
    void angry(boolean now) {
        angry = now;
    }

    /** @param much 0 stands, 1 walks; the others as in {@link NpcPose#walking} */
    void walk(double phase, double much, double speed) {
        walkPhase = phase;
        walkMuch = much;
        walkSpeed = speed;
    }

    boolean sharp() {
        return sharp;
    }

    // ── a tick ───────────────────────────────────────────────────

    /**
     * @param age   ticks since the gesture began
     * @param sees  whether yaw and pitch are those of somebody; otherwise he looks wherever he likes
     * @param yaw   from the way his feet stand, positive is to his right
     * @param pitch positive is down
     * @param down  0 stands, 1 kneels
     */
    void tick(Gesture gesture, int age, boolean sees, double yaw, double pitch, double down) {
        tick(gesture, age, sees, yaw, pitch, down, Beat.SILENT);
    }

    /** @param beat where he is in his words */
    void tick(Gesture gesture, int age, boolean sees, double yaw, double pitch, double down, Beat beat) {
        time++;
        kneel = down;
        anger += ((angry ? 1 : 0) - anger) * 0.08;
        haste = 0;
        if (down > 0.3 != knelt) { // old bones
            knelt = !knelt;
            cues.add(Cue.GROAN);
        }
        stand();
        glance(sees, yaw, pitch);
        speak(gesture, age, beat);
        habits(gesture);
        act(gesture, age);
        shake(ruffle);
        if (haste == 0) { // the head goes first, the shoulders come after it
            add(Axis.YAW, 0.11 * Math.clamp(goal[Axis.HEAD_YAW.ordinal()], -90, 90));
            add(Axis.HIP_X, 0.012 * Math.clamp(goal[Axis.HEAD_YAW.ordinal()], -90, 90));
        }
        double yawBefore = at(Axis.HEAD_YAW);
        for (Axis axis : AXES) {
            int i = axis.ordinal();
            double quick = QUICK.contains(axis) ? haste : 0;
            double soft = AT_ONCE.contains(axis) ? 1 : SCRIPTED.contains(gesture) ? TIMED : FAR.contains(axis) ? LETS_GO : SOFT;
            pulls[i] += (goal[i] - pulls[i]) * mix(soft, 1, quick);
            double pull = axis.pull;
            double brake = axis.brake;
            if (axis == Axis.HEAD_YAW || axis == Axis.HEAD_PITCH || axis == Axis.HEAD_ROLL) { // far ways at once, short ones with ease
                double far = Math.clamp(Math.abs(goal[i] - at[i]) / NEAR, 0, 1);
                pull = mix(0.12, pull, far);
                brake = mix(0.56, brake, far);
            }
            speed[i] += (pulls[i] - at[i]) * mix(pull, 0.5, quick) - speed[i] * mix(brake, 0.8, quick);
            if (axis == Axis.HEAD_YAW) {
                speed[i] = Math.clamp(speed[i], -FASTEST_TURN, FASTEST_TURN);
            }
            at[i] += speed[i];
        }
        at[Axis.HIP_Y.ordinal()] = Math.max(LOWEST, at(Axis.HIP_Y));
        if (Math.abs(at(Axis.HEAD_YAW) - yawBefore) > 14 && blink > 12) {
            blink = 0; // birds close their eyes while the head turns
        }
        if (at(Axis.STAFF_Y) < 0) { // on the ground
            if (speed[Axis.STAFF_Y.ordinal()] < -0.9) {
                cues.add(Cue.KNOCK);
                speed[Axis.PITCH.ordinal()] -= 1.2;
                speed[Axis.HIP_Y.ordinal()] += 0.35;
            }
            at[Axis.STAFF_Y.ordinal()] = 0;
            speed[Axis.STAFF_Y.ordinal()] = 0;
        }
        Map<Part, Placed> arm = new EnumMap<>(Part.class);
        arm(arm, body(), hip(), false);
        double holds = Math.pow(Math.clamp(at(Axis.HOLD), 0, 1), 4);
        Quaternionf fist = arm.get(Part.LEFT_FIST).turn();
        double turns = 2 * Math.acos(Math.min(1, Math.abs(wrist.dot(fist))));
        wristSpeed = Math.min(WRIST * turns, wristSpeed + 0.05);
        wrist.slerp(fist, (float) mix(turns < 0.001 ? 1 : mix(wristSpeed / turns, 1, haste), 1, holds));
        sharp = haste > 0.3 || Math.abs(speed[Axis.HEAD_YAW.ordinal()]) > 12 || Math.abs(speed[Axis.HEAD_ROLL.ordinal()]) > 9
                || speed[Axis.STAFF_Y.ordinal()] < -1.5;
        tip.swing(crook(TIP), time);
        ring.swing(crook(RING), time + 40);
    }

    private double at(Axis axis) {
        return at[axis.ordinal()];
    }

    private void set(Axis axis, double value) {
        goal[axis.ordinal()] = value;
    }

    private void add(Axis axis, double value) {
        goal[axis.ordinal()] += value;
    }

    /** Hunched over the crook that both fists hold; he breathes and never stands quite still. */
    private void stand() {
        double breath = Math.sin(time * 0.075);
        set(Axis.HIP_X, 1.1 * drift(0.021, 1));
        set(Axis.HIP_Y, mix(21, 12, kneel) + 0.35 * breath);
        set(Axis.HIP_Z, mix(-2, -3, kneel) + 0.6 * drift(0.017, 2));
        set(Axis.PITCH, mix(17, 23, kneel) - 1.8 * breath + 1.5 * drift(0.013, 3));
        set(Axis.YAW, -11 + 3 * drift(0.015, 4));
        set(Axis.ROLL, 2 * drift(0.019, 5));
        set(Axis.SHOULDERS, 0.6 * breath);
        set(Axis.NECK, 0.3 * breath);
        set(Axis.REACH, 0.6);
        set(Axis.SIDE, 0);
        set(Axis.LIDS, 0);
        set(Axis.STAFF_X, mix(-2.5, -4.5, kneel));
        set(Axis.STAFF_Y, 0);
        set(Axis.STAFF_Z, mix(11.5, 12.5, kneel));
        set(Axis.STAFF_SIDE, mix(9, 11, kneel) + drift(0.023, 6));
        set(Axis.STAFF_LEAN, -3 + drift(0.018, 7));
        set(Axis.STAFF_TWIST, -40);
        set(Axis.GRIP, mix(28.5, 20.5, kneel));
        set(Axis.LEFT_GRIP, mix(24, 16, kneel));
        set(Axis.HOLD, 1);
        set(Axis.HAND_X, 3);
        set(Axis.HAND_Y, -12);
        set(Axis.HAND_Z, 6);
        set(Axis.RIGHT_WING, 3 - 2 * breath);
        set(Axis.LEFT_WING, 3 - 2 * breath);
        set(Axis.CLOAK, 2 + 2 * drift(0.03, 8) + 5 * kneel);
        if (anger > 0.01) {
            add(Axis.HIP_Y, -1.5 * anger);
            add(Axis.PITCH, 6 * anger);
            add(Axis.SHOULDERS, (1.6 + 0.5 * Math.sin(time * 0.22)) * anger);
            add(Axis.RIGHT_WING, (17 + 3 * Math.sin(time * 0.22)) * anger);
            add(Axis.LEFT_WING, (17 + 3 * Math.sin(time * 0.22)) * anger);
            add(Axis.CLOAK, 6 * anger);
            add(Axis.REACH, 2.5 * anger);
            set(Axis.LIDS, 0.35 * anger);
        }
        if (walkMuch > 0.02) {
            add(Axis.HIP_Y, -1.2 * walkMuch + 0.8 * walkMuch * Math.cos(walkPhase * Math.PI * 4));
            add(Axis.HIP_X, 1.2 * walkMuch * Math.sin(walkPhase * Math.PI * 2));
            add(Axis.PITCH, 6 * walkMuch);
            add(Axis.CLOAK, 9 * walkMuch);
            set(Axis.STAFF_Y, 4 * walkMuch * Math.max(0, Math.sin(walkPhase * Math.PI * 2)));
        }
    }

    /**
     * With every phrase his weight goes to another foot, the head to another side, and there is a small bow on the word
     * that matters. What he says also brings his left hand to life, see {@link #words}.
     */
    private void speak(Gesture gesture, int age, Beat beat) {
        boolean rests = gesture == Gesture.STAND || gesture == Gesture.SLEEP;
        talks = (beat.wordless() && !rests ? 1 : beat.talks()) * (1 - anger);
        phrase = Math.floorMod(beat.number(), TILTS.length);
        fresh = Math.min(age, beat.since());
        accent = pulse(fresh, 1, 12) * talks;
        if (talks < 0.01 || SCRIPTED.contains(gesture)) {
            return;
        }
        add(Axis.HIP_X, 1.8 * WEIGHT[phrase] * talks);
        add(Axis.ROLL, -2.6 * WEIGHT[phrase] * talks);
        add(Axis.YAW, 6 * TURNS[phrase] * talks);
        add(Axis.PITCH, LEANS[phrase] * talks + 4 * accent);
        add(Axis.HIP_Y, -0.5 * accent);
        add(Axis.SHOULDERS, 0.8 * accent);
        add(Axis.NECK, -0.7 * accent);
        add(Axis.REACH, 1.2 * accent);
        add(Axis.RIGHT_WING, 6 * accent);
        add(Axis.LEFT_WING, 6 * accent);
        add(Axis.STAFF_TWIST, 9 * TURNS[phrase] * talks);
        set(Axis.STAFF_Y, phrase % 3 == 1 ? 1.5 * accent : 0); // the wood agrees with him, hardly to be heard
        set(Axis.HEAD_ROLL, mix(goal[Axis.HEAD_ROLL.ordinal()], TILTS[phrase][0], talks));
        add(Axis.HEAD_YAW, TILTS[phrase][1] * talks);
        add(Axis.HEAD_PITCH, TILTS[phrase][2] * talks + 7 * accent);
    }

    /** The left hand leaves the crook. @param much from 0 to 1 */
    private void free(double much, double x, double y, double z) {
        set(Axis.HOLD, 1 - much);
        hand(x + 0.5 * drift(0.06, 11), y + 0.6 * drift(0.05, 12), z + 0.5 * drift(0.07, 13));
        add(Axis.LEFT_WING, Math.max(0, 14 + 1.5 * y + 2.5 * Math.max(0, x)) * much); // the wing lies on the arm
    }

    /** What his left hand does while he speaks; the right one never lets go of the crook. */
    private void words(Gesture gesture, int age) {
        double out = ramp(age, 4, 13);
        switch (gesture) {
            case OPEN -> { // from the chest to the side, and the wings open a little with it
                double wide = phrase % 2 == 0 ? 1 : 0.5;
                free(talks, mix(-2, 6 + 8 * wide, out), mix(-5, -5 + wide, out) + 1.5 * accent, mix(10, 9, out));
                add(Axis.RIGHT_WING, 12 * out * wide * talks);
                add(Axis.PITCH, -5 * out * talks);
            }
            case SHRUG -> {
                double up = ramp(fresh, 0, 5) * (1 - 0.6 * ramp(fresh, 16, 28)) * (age - fresh < 3 ? 1 : 0.55) * talks;
                free(Math.max(up, 0.4 * talks), 8, -6 + 2 * up, 9);
                add(Axis.SHOULDERS, 2.4 * up);
                add(Axis.NECK, -1.6 * up);
                add(Axis.RIGHT_WING, 24 * up);
                add(Axis.LEFT_WING, 12 * up);
                set(Axis.HEAD_ROLL, (phrase % 2 == 0 ? 20 : -20) * Math.max(up, 0.4 * talks));
                set(Axis.LIDS, blink < 5 ? 1 : 0.45 * up);
            }
            case CHEST -> { // on the feathers, and it stays there
                free(talks, -5, -4 + 0.8 * accent, 6.5 + 1.4 * accent);
                add(Axis.PITCH, 4 * talks);
                add(Axis.HEAD_PITCH, 5 * talks);
                set(Axis.LIDS, blink < 5 ? 1 : 0.3 * talks);
            }
            case THINK -> { // the fist under the beak
                free(Math.max(talks, 0.8), -4.4, 1.2 + 0.6 * accent, 9.5);
                set(Axis.HEAD_ROLL, 15);
                add(Axis.HEAD_PITCH, -4);
                set(Axis.LIDS, blink < 5 ? 1 : 0.35);
            }
            case HUSH -> {
                free(Math.max(talks, 0.5), -5, 2.6, mix(6, 11, out) + accent);
                add(Axis.PITCH, 7 * out);
                add(Axis.REACH, 1.5 * out);
                add(Axis.SHOULDERS, 0.8 * out);
            }
            case CONFIDE -> { // a wing before the beak, after a look to the side whether anybody listens
                double looks = ramp(age, 2, 4) * (1 - ramp(age, 15, 17));
                free(Math.max(talks, 0.5), -1, 3.4, mix(5, 11, out));
                add(Axis.LEFT_WING, 26 * out);
                add(Axis.PITCH, 10 * out);
                add(Axis.REACH, 2.5 * out);
                add(Axis.HEAD_YAW, 62 * looks);
            }
            case POINT -> { // back to the shoulder first
                double thrust = ramp(age, 6, 14);
                double jab = age < 26 ? 0 : pulse(fresh, 0, 10);
                free(talks, mix(5, 0.5, thrust), mix(-1, -1.5, thrust) + 1.4 * jab, mix(2, 18, thrust) - 5 * jab);
                add(Axis.YAW, (9 - 17 * thrust) * talks);
                add(Axis.PITCH, (8 * thrust - 2) * talks);
            }
            case REFUSE -> { // as one sweeps crumbs from a table
                int sweep = age - fresh < 3 || phrase % 2 == 0 ? fresh : age + 40;
                double away = ramp(sweep, 5, 15);
                double down = ramp(sweep, 20, 32);
                free(talks * (1 - 0.7 * down), mix(-5, 14, away), mix(-3, mix(-5, -10, down), away), mix(11, 8, away));
                add(Axis.YAW, -8 * (2 * away - 1) * (1 - down) * talks);
                add(Axis.HEAD_YAW, 24 * Math.sin(fresh * 0.45) * Math.exp(-fresh / 15.0) * talks);
                set(Axis.LIDS, blink < 5 ? 1 : 0.45 * talks);
            }
            default -> {
                double[] hand = WORDS[phrase];
                free(hand[0] * talks, hand[1], hand[2] + 2.4 * accent, hand[3] + 1.6 * accent);
            }
        }
    }

    /** From -1 to 1, slowly and never the same. */
    private double drift(double pace, int which) {
        return 0.6 * Math.sin(time * pace + which * 1.7) + 0.4 * Math.sin(time * pace * 2.63 + which * 4.1);
    }

    /** The eyes of an owl cannot turn, so the whole head jumps from one thing to the next. */
    private void glance(boolean sees, double yaw, double pitch) {
        if (sees) {
            gazeHeld++;
            gazeYaw += (yaw - gazeYaw) * 0.07; // small ways slowly, big ones at once
            gazePitch += (pitch - gazePitch) * 0.07;
            if (Math.abs(yaw - gazeYaw) > 8 || Math.abs(pitch - gazePitch) > 6 || gazeHeld > 30) {
                gazeYaw = yaw;
                gazePitch = pitch;
                gazeHeld = 0;
            }
        } else if (--nextGlance <= 0) {
            nextGlance = 22 + random.nextInt(60);
            boolean far = random.nextInt(6) == 0;
            gazeYaw = (random.nextBoolean() ? 1 : -1) * (far ? 105 + random.nextInt(50) : random.nextInt(70));
            gazePitch = random.nextInt(22) - 7;
        }
        if (--nextTilt <= 0) {
            nextTilt = 45 + random.nextInt(120);
            tilt = random.nextInt(5) < 2 ? 0 : (random.nextBoolean() ? 1 : -1) * (12 + random.nextInt(20));
            bob = random.nextInt(3) == 0 ? 0 : bob;
        }
        set(Axis.HEAD_YAW, -gazeYaw);
        set(Axis.HEAD_PITCH, gazePitch);
        set(Axis.HEAD_ROLL, tilt * (1 - anger)); // while he speaks it goes with the phrases
    }

    /** What he does all the time besides. */
    private void habits(Gesture gesture) {
        if (--nextBlink <= 0) {
            blink = 0;
            nextBlink = random.nextInt(5) == 0 ? 9 : 45 + random.nextInt(90); // now and then twice
        }
        if (blink++ < 4) {
            set(Axis.LIDS, 1);
        }
        if (bob < 28) {
            circle(bob++, 28, 1.3);
        }
        if (--nextBreath <= 0) {
            nextBreath = 200 + random.nextInt(260);
            cues.add(Cue.BREATH);
        }
        ruffle++;
        if (gesture == Gesture.STAND && --nextRuffle <= 0) {
            ruffle = 0;
            nextRuffle = 300 + random.nextInt(400);
        }
        if (--nextStep <= 0 && kneel < 0.05 && walkMuch < 0.02) {
            nextStep = 90 + random.nextInt(190);
            step = 0;
            rightSteps = !rightSteps;
            double[] foot = feet[rightSteps ? 0 : 1];
            stepFrom[0] = foot[0];
            stepFrom[1] = foot[1];
            stepTo[0] = random.nextDouble() * 1.8 - 0.9;
            stepTo[1] = random.nextDouble() * 3.4 - 1.7;
        }
        if (step <= STEPS) {
            double[] foot = feet[rightSteps ? 0 : 1];
            double gone = Math.clamp((step - LIFTS) / (double) (STEPS - LIFTS), 0, 1);
            double part = NpcPose.smooth(gone);
            foot[0] = mix(stepFrom[0], stepTo[0], part);
            foot[1] = mix(stepFrom[1], stepTo[1], part);
            foot[2] = 3.4 * Math.pow(Math.sin(Math.PI * Math.pow(gone, 0.85)), 1.3); // off the ground softly and down again softly
            double leans = ramp(step, 0, LIFTS + 2) * (1 - ramp(step, STEPS - 4, STEPS));
            add(Axis.HIP_X, (rightSteps ? 2.4 : -2.4) * leans);
            add(Axis.ROLL, (rightSteps ? -3.4 : 3.4) * leans);
            add(Axis.HIP_Y, -0.6 * leans);
            if (step++ == STEPS) {
                cues.add(Cue.STEP);
            }
        }
    }

    /** The head goes round in a circle and the face stays where it was: so an owl finds out how far something is. */
    private void circle(int age, int whole, double wide) {
        double much = Math.sin(Math.PI * age / whole);
        double turn = age * 0.46;
        add(Axis.SIDE, 2.4 * wide * much * Math.sin(turn));
        add(Axis.NECK, 1.6 * wide * much * Math.cos(turn));
    }

    /** All feathers stand up and are shaken. */
    private void shake(int age) {
        if (age == 3) {
            cues.add(Cue.RUFFLE);
        }
        if (age < 26) {
            double much = Math.sin(Math.PI * age / 26);
            double wave = Math.sin(age * 1.2);
            add(Axis.RIGHT_WING, much * (20 + 30 * wave));
            add(Axis.LEFT_WING, much * (20 - 30 * wave));
            add(Axis.CLOAK, much * (9 + 10 * wave));
            add(Axis.YAW, 9 * much * wave);
            add(Axis.ROLL, 6 * much * wave);
            add(Axis.SHOULDERS, 1.6 * much);
            add(Axis.NECK, -0.8 * much);
            add(Axis.HEAD_ROLL, 17 * much * Math.sin(age * 1.2 - 0.9));
            set(Axis.LIDS, 1);
        }
    }

    // ── gestures ─────────────────────────────────────────────────

    private void act(Gesture gesture, int age) {
        double progress = gesture.ticks == 0 ? 1 : Math.clamp(age / (double) gesture.ticks, 0, 1);
        double hold = NpcPose.smooth(Math.min(1, Math.min(progress, 1 - progress) * 4));
        switch (gesture) {
            case STAND, SLEEP -> {
                if (gesture == Gesture.SLEEP) {
                    set(Axis.LIDS, 1);
                    add(Axis.HEAD_PITCH, 26);
                    add(Axis.PITCH, 8);
                    add(Axis.NECK, -2);
                }
            }
            case NOD -> {
                add(Axis.HEAD_PITCH, 24 * Math.pow(Math.sin(progress * Math.PI * 2), 2));
                add(Axis.NECK, -1.2 * hold);
            }
            case LOOK_AROUND -> {
                double[] places = {-70, 40, 125, -20, -140, 0};
                double part = age * places.length / (double) gesture.ticks;
                int which = Math.min(places.length - 1, (int) part);
                double creeps = 7 * (part - which); // he looks along something before the head jumps on
                set(Axis.HEAD_YAW, (places[which] + creeps) * hold);
                add(Axis.HEAD_PITCH, 5 * Math.sin(which * 2.4) * hold);
                add(Axis.NECK, (which % 2 == 0 ? 2.4 : 1.2) * hold);
            }
            case START -> {
                double fright = ramp(age, 0, 2) * (1 - ramp(age, 14, gesture.ticks));
                add(Axis.PITCH, -22 * fright);
                add(Axis.HIP_Y, -3.5 * fright);
                add(Axis.NECK, 3 * fright);
                add(Axis.RIGHT_WING, 46 * fright);
                add(Axis.LEFT_WING, 46 * fright);
                if (age == 1) {
                    cues.add(Cue.HOOT);
                }
            }
            case STRETCH -> { // one wing and as tall as he can, like a bird after a long sleep
                add(Axis.HIP_Y, 2.2 * hold);
                add(Axis.PITCH, -14 * hold);
                add(Axis.NECK, 3 * hold);
                add(Axis.LEFT_WING, 82 * hold);
                add(Axis.ROLL, 7 * hold);
                set(Axis.HOLD, 1 - hold);
                hand(14, 3, -2);
                groan(age, 12);
            }
            case SCRATCH -> { // the head comes to the fist
                double rub = Math.sin(age * 0.95) * hold;
                set(Axis.HOLD, 1 - hold);
                hand(1.5, 6 + 1.3 * rub, 4);
                set(Axis.HEAD_ROLL, -20 * hold - 4 * rub);
                add(Axis.HEAD_PITCH, 10 * hold);
                add(Axis.LEFT_WING, 22 * hold);
                set(Axis.LIDS, 0.8 * hold);
            }
            case WAVE, GOODBYE -> {
                double wave = Math.sin(age * 0.5);
                double up = gesture == Gesture.WAVE ? 1 : hold;
                set(Axis.HOLD, 1 - up);
                hand(9 + 3 * wave, 9, 5);
                add(Axis.LEFT_WING, (58 + 12 * wave) * up);
                add(Axis.PITCH, -5 * up);
            }
            case CROSSED, PONDER -> {
                double drum = gesture == Gesture.PONDER ? Math.pow(Math.max(0, Math.sin(age * 0.33)), 8) : 0;
                add(Axis.PITCH, -9);
                add(Axis.HIP_Y, 0.8);
                add(Axis.LEFT_GRIP, 1);
                set(Axis.HEAD_ROLL, 16);
                add(Axis.HEAD_PITCH, 6);
                set(Axis.LIDS, 0.45);
                set(Axis.STAFF_Y, 2.4 * drum);
            }
            case HANDS -> { // strokes the wood
                set(Axis.LEFT_GRIP, mix(21, 15, kneel) + 5 * hold * Math.sin(age * 0.24));
                add(Axis.HEAD_PITCH, 18 * hold);
                set(Axis.HEAD_ROLL, 18 * hold);
                add(Axis.PITCH, 5 * hold);
            }
            case NERVOUS -> {
                add(Axis.HEAD_YAW, 30 * Math.tanh(4 * Math.sin(age * 0.2)));
                add(Axis.LEFT_GRIP, 1.2 * Math.sin(age * 0.9));
                add(Axis.HIP_Y, -1.5);
                add(Axis.SHOULDERS, 1.4);
            }
            case PEER -> {
                add(Axis.REACH, 5);
                add(Axis.PITCH, 7);
                add(Axis.HEAD_PITCH, -4);
                circle(talks > 0.5 ? Math.min(40, fresh) : age % 90, 40, 1.1);
                set(Axis.LIDS, blink < 5 ? 1 : 0.35);
            }
            case TURN -> {
                set(Axis.YAW, 34);
                add(Axis.PITCH, -5);
                set(Axis.LEFT_GRIP, mix(24, 17, kneel));
                set(Axis.HOLD, 0);
                hand(2, -11, 5);
                add(Axis.LEFT_WING, 9);
                set(Axis.LIDS, blink < 5 ? 1 : 0.4);
            }
            case LAUGH -> {
                double much = ramp(age, 0, 6) * (1 - 0.72 * ramp(age, 26, 48)); // it shakes him, and then only its rest does
                double shudder = Math.sin(age * 0.85) * much;
                add(Axis.PITCH, -9 * much + 7 * shudder);
                add(Axis.SHOULDERS, 1.2 * much + 2.2 * shudder);
                add(Axis.HEAD_PITCH, -13 * much + 6 * much * Math.sin(age * 0.85 - 0.8));
                add(Axis.RIGHT_WING, 8 * much + 9 * shudder);
                add(Axis.LEFT_WING, 8 * much - 9 * shudder);
                free(0.8 * much * talks, -4, -5 + shudder, 7.5);
                set(Axis.LIDS, 0.45);
                if (age == 1) {
                    cues.add(Cue.LAUGH);
                }
            }
            case LOOM -> {
                double jerk = talks > 0.3 ? (phrase % 2 == 0 ? 1 : -1) * (phrase % 3 == 2 ? 0.35 : 1) : Math.tanh(5 * Math.sin(age * 0.07));
                add(Axis.HIP_Y, mix(1.5, 5, kneel));
                add(Axis.HIP_Z, 2);
                add(Axis.PITCH, 13);
                add(Axis.REACH, 4);
                add(Axis.RIGHT_WING, 30 + 3 * Math.sin(age * 0.1));
                add(Axis.LEFT_WING, 30 - 3 * Math.sin(age * 0.1));
                set(Axis.HEAD_ROLL, 30 * jerk);
                set(Axis.GRIP, mix(29, 25, kneel));
                set(Axis.LEFT_GRIP, mix(24.5, 20, kneel));
            }
            case BOW -> {
                set(Axis.HOLD, 1 - hold);
                double sweep = ramp(age, 14, 34);
                hand(mix(13, -5, sweep), mix(-3, -8, sweep), mix(3, 9, sweep));
                add(Axis.PITCH, mix(24, 11, kneel) * hold);
                add(Axis.HIP_Z, -3 * hold);
                add(Axis.HIP_Y, -2 * hold);
                add(Axis.LEFT_WING, 34 * hold * (1 - 0.6 * sweep));
                add(Axis.HEAD_PITCH, (20 - 26 * ramp(age, 34, 42)) * hold);
                set(Axis.HEAD_ROLL, 20 * hold * ramp(age, 34, 38));
            }
            case TILT -> {
                double side = ramp(age, 5, 6) - 2 * ramp(age, 32, 33) + ramp(age, 64, 65);
                set(Axis.HEAD_ROLL, 46 * side);
                add(Axis.SIDE, -2 * side);
                add(Axis.REACH, 2 * hold);
                if (age > 40 && age < 62) {
                    circle(age - 40, 22, 1);
                }
            }
            case VIAL -> { // draws the crook to himself and looks through the glass
                add(Axis.STAFF_SIDE, -13 * hold);
                add(Axis.STAFF_LEAN, -9 * hold);
                add(Axis.STAFF_TWIST, 34 * hold);
                set(Axis.HOLD, 1 - hold);
                hand(-3, 0, 12);
                add(Axis.PITCH, -4 * hold);
                add(Axis.HEAD_PITCH, -8 * hold);
                add(Axis.HEAD_YAW, -18 * hold);
                set(Axis.HEAD_ROLL, 24 * hold * Math.tanh(3 * Math.sin(age * 0.11)));
                add(Axis.REACH, 2.5 * hold);
                set(Axis.LIDS, blink < 5 ? 1 : 0.4 * hold);
            }
            case KNOCK -> {
                int beat = age % 18;
                boolean lifts = age < 45 && beat > 3 && beat < 12;
                set(Axis.STAFF_Y, lifts ? 7 * ramp(beat, 2, 10) : -5); // slowly up, and down at once
                add(Axis.HIP_Y, lifts ? 1 : -0.6);
                add(Axis.HEAD_PITCH, lifts ? -6 : 5);
                add(Axis.NECK, hold);
            }
            case WRAP -> {
                set(Axis.RIGHT_WING, mix(3, -9, hold));
                set(Axis.LEFT_WING, mix(3, -9, hold));
                add(Axis.CLOAK, -4 * hold);
                add(Axis.SHOULDERS, 2 * hold + 0.5 * hold * Math.sin(age * 1.2)); // shivers
                add(Axis.NECK, -2.6 * hold);
                add(Axis.HIP_Y, -2 * hold);
                add(Axis.PITCH, 6 * hold);
                set(Axis.LIDS, blink < 5 ? 1 : 0.6 * hold);
            }
            case UNVEIL -> {
                double open = ramp(age, 2, 11) * (0.5 + 0.5 * Math.max(talks, 1 - ramp(age, 50, 70)));
                double gathers = pulse(age, 0, 8); // first they close, like everything that wants to open wide
                double wave = Math.sin(age * 0.09) + 0.9 * accent;
                add(Axis.PITCH, 7 * gathers);
                add(Axis.CLOAK, -5 * gathers);
                add(Axis.HIP_Y, 2 * open);
                add(Axis.PITCH, -15 * open);
                add(Axis.CLOAK, 10 * open);
                set(Axis.RIGHT_WING, mix(3, 74 + 6 * wave, open));
                set(Axis.LEFT_WING, mix(3, 74 + 6 * wave, open));
                set(Axis.HOLD, 1 - open);
                hand(15, 1 + 1.5 * wave, 4);
                set(Axis.STAFF_X, -9);
                set(Axis.STAFF_Z, 9);
                set(Axis.STAFF_SIDE, 14);
                add(Axis.GRIP, 4 * open);
                add(Axis.NECK, 1.5 * open);
                if (age == 3) {
                    cues.add(Cue.RUFFLE);
                }
            }
            case RUFFLE -> shake(age - 4);
            case SWIVEL -> { // first the head goes round, and only then one hears him
                double round = ramp(age, 4, 30) - ramp(age, 62, 78);
                set(Axis.HEAD_YAW, 172 * round);
                set(Axis.HEAD_PITCH, 0);
                set(Axis.HEAD_ROLL, 28 * (ramp(age, 34, 36) - ramp(age, 56, 58)));
                add(Axis.NECK, 1.5 * round);
                if (age == 38 || age == 47) {
                    cues.add(Cue.HOOT);
                }
            }
            case BOB -> {
                circle(age, gesture.ticks, 2.1);
                add(Axis.REACH, 3 * hold);
                set(Axis.HEAD_ROLL, 8 * Math.sin(age * 0.46) * hold);
                set(Axis.LIDS, blink < 5 ? 1 : 0);
            }
            case GROAN -> { // all his weight on the crook, and up again
                double sinks = ramp(age, 4, 26) * (1 - ramp(age, 48, 66));
                double strain = age > 46 && age < 66 ? Math.sin(age * 1.3) : 0;
                add(Axis.HIP_Y, -5 * sinks + 0.5 * strain);
                add(Axis.PITCH, 14 * sinks + 2 * strain);
                add(Axis.SHOULDERS, 2.2 * sinks);
                add(Axis.HEAD_PITCH, 20 * sinks);
                add(Axis.NECK, -1.4 * sinks);
                add(Axis.GRIP, -3 * sinks);
                add(Axis.LEFT_GRIP, -3 * sinks);
                set(Axis.LIDS, blink < 5 ? 1 : 0.7 * sinks);
                groan(age, 8);
                groan(age, 50);
            }
            case SCORN -> { // he does not even start: the body is still, and the head goes slowly over
                double over = ramp(age, 8, 34) * (1 - ramp(age, 52, 56));
                set(Axis.HEAD_ROLL, 155 * over);
                add(Axis.NECK, 3 * over);
                add(Axis.REACH, 4 * over);
                add(Axis.HIP_Y, 1.5 * over);
                set(Axis.LIDS, 0); // and not a blink
                if (age == 1 || age == 38 || age == 42) { // his beak
                    cues.add(Cue.SNAP);
                }
            }
            case THREAT -> { // as owls do it: low, as wide as possible, and from side to side
                double wide = ramp(age, 0, 7) * (1 - ramp(age, 56, 70));
                double sway = Math.sin(age * 0.2);
                add(Axis.HIP_Y, -3 * wide * (1 - kneel));
                add(Axis.HIP_X, 3 * wide * sway);
                add(Axis.ROLL, -7 * wide * sway);
                add(Axis.PITCH, 14 * wide);
                add(Axis.NECK, -1.5 * wide);
                add(Axis.REACH, 5 * wide);
                set(Axis.HEAD_ROLL, 16 * wide * sway);
                add(Axis.CLOAK, 16 * wide);
                add(Axis.SHOULDERS, 2 * wide);
                add(Axis.RIGHT_WING, (74 + 6 * Math.sin(age * 0.9)) * wide);
                add(Axis.LEFT_WING, (74 - 6 * Math.sin(age * 0.9)) * wide);
                set(Axis.LIDS, 0);
                if (age == 4 || age == 40) {
                    cues.add(Cue.HISS);
                }
                if (age == 24 || age == 28 || age == 32) {
                    cues.add(Cue.SNAP);
                }
            }
            case STRIKE -> strike(age);
            case TOSS -> toss(age);
            case OFFER -> offer(age);
            case WITHDRAW -> withdraw(age);
            case GLAD -> glad(age);
            case SOOTHE -> { // shakes it off, and is above it all again
                shake(age - 6);
                double proud = ramp(age, 36, 46) * (1 - ramp(age, 72, 86));
                add(Axis.HIP_Y, 1.5 * proud);
                add(Axis.PITCH, -8 * proud);
                add(Axis.HEAD_YAW, 55 * proud);
                add(Axis.HEAD_PITCH, -12 * proud);
                if (age > 30) {
                    set(Axis.HEAD_ROLL, 0);
                    set(Axis.LIDS, blink < 5 ? 1 : 0.6 * proud);
                }
                if (age == 34) {
                    cues.add(Cue.BREATH);
                }
                if (age == 48) {
                    cues.add(Cue.MUTTER);
                }
            }
            case TALK, OPEN, SHRUG, CHEST, THINK, HUSH, CONFIDE, POINT, REFUSE -> words(gesture, age);
            default -> asOthers(gesture, age);
        }
    }

    /** The crook goes up behind his right shoulder and comes down in front of him; the left hand lets go and the wing opens. */
    private void strike(int age) {
        double back = 1 - ramp(age, 16, 28);
        double leans = 1 - ramp(age, 14, 22); // upright first, or the wood would be out of his reach on the way back
        double down = Math.clamp((age - (LANDS - 4)) / 3.0, 0, 1);
        haste = age < 14 ? 1 : 0.5;
        set(Axis.HIP_Y, mix(goal[Axis.HIP_Y.ordinal()], mix(23, 18, down), back));
        set(Axis.HIP_Z, mix(goal[Axis.HIP_Z.ordinal()], mix(-4, 1, down), back));
        set(Axis.PITCH, mix(goal[Axis.PITCH.ordinal()], mix(-6, 34, down), back));
        set(Axis.YAW, mix(goal[Axis.YAW.ordinal()], mix(-32, 14, down), back));
        set(Axis.STAFF_X, mix(goal[Axis.STAFF_X.ordinal()], -8, back));
        set(Axis.STAFF_Y, mix(0, mix(31, 27, down), back));
        set(Axis.STAFF_Z, mix(goal[Axis.STAFF_Z.ordinal()], mix(9, 5, down), back));
        set(Axis.STAFF_SIDE, mix(goal[Axis.STAFF_SIDE.ordinal()], mix(12, -4, down), back));
        set(Axis.STAFF_LEAN, mix(goal[Axis.STAFF_LEAN.ordinal()], mix(-40, 102, down), leans));
        set(Axis.STAFF_TWIST, mix(goal[Axis.STAFF_TWIST.ordinal()], 0, back));
        set(Axis.GRIP, mix(goal[Axis.GRIP.ordinal()], 14, back));
        set(Axis.HOLD, 1 - back);
        hand(mix(12, 14, down), mix(-2, 3, down), mix(8, -4, down));
        add(Axis.LEFT_WING, mix(50, 80, down) * back);
        add(Axis.RIGHT_WING, mix(60, 20, down) * back);
        add(Axis.CLOAK, 14 * back);
        add(Axis.REACH, 3 * down * back);
        set(Axis.HEAD_ROLL, 0);
        set(Axis.LIDS, 0);
        if (age == 1) {
            cues.add(Cue.SNAP);
        }
        if (age == LANDS - 3) {
            cues.add(Cue.SWING);
        }
    }

    /** Looks at the player, lifts a wing, digs under it, turns the thing before his own eyes, weighs it in his hand and throws. */
    private void toss(int age) {
        double leans = snap(age, 2, 8) * (1 - ramp(age, 18, 32));
        double gathers = pulse(age, 7, 9); // the wing goes down before it flies open
        double open = snap(age, 14, 11) * (1 - 0.7 * ramp(age, TAKES + 10, TAKES + 30));
        double under = ramp(age, 17, 27);
        double digs = pulse(age, 24, 9) + 1.4 * pulse(age, 32, 9);
        double found = snap(age, 41, 3) * (1 - snap(age, TAKES, 5));
        double out = snap(age, TAKES, 9);
        double studies = ramp(age, TAKES + 8, TAKES + 22) * (1 - ramp(age, 82, 91));
        double weighs = pulse(age, 85, 8) + 0.75 * pulse(age, 92, 7);
        double back = ramp(age, 97, THROWS - 5);
        double forth = snap(age, THROWS - 3, 5);
        double done = ramp(age, THROWS + 14, Gesture.TOSS.ticks - 2);
        set(Axis.HOLD, 1 - ramp(age, 12, 21) + done);
        hand(mix(mix(mix(mix(3, 7, under), 2.5, out), 7, back), 1, forth) - 2 * studies - 1.5 * digs,
                mix(mix(mix(mix(-8, -9, under), 1, out), -13, back), 1, forth) + 5 * studies + 3 * weighs - 3 * digs,
                mix(mix(mix(mix(8, -4, under), 13, out), -4, back), 17, forth) - 2.5 * studies - 2 * digs);
        add(Axis.LEFT_WING, (78 * open - 11 * gathers + 7 * digs) * (1 - forth) + 40 * forth * (1 - done));
        add(Axis.RIGHT_WING, 14 * back * (1 - done));
        add(Axis.CLOAK, 12 * forth * (1 - done));
        add(Axis.SHOULDERS, 1.6 * digs + 1.8 * back * (1 - forth));
        add(Axis.YAW, (-18 * under * (1 - out) - 6 * digs - 20 * back * (1 - forth) + 26 * forth) * (1 - done));
        add(Axis.ROLL, 4 * digs - 5 * back * (1 - forth));
        add(Axis.PITCH, (5 * leans - 11 * back * (1 - forth) + 12 * forth) * (1 - done));
        add(Axis.HIP_Y, (1.5 * forth - 2.4 * back * (1 - forth) - 1.2 * digs - 0.5 * weighs) * (1 - done));
        add(Axis.HIP_Z, (-1.8 * back * (1 - forth) + 2.2 * forth) * (1 - done));
        add(Axis.REACH, 3 * leans + 2 * studies);
        add(Axis.NECK, 1.6 * found);
        add(Axis.HEAD_PITCH, 12 * studies - 5 * weighs);
        // Like an owl: to one side at the player, to the other one while the hand looks for it, and slowly round it.
        set(Axis.HEAD_ROLL, (26 * snap(age, 4, 4) * (1 - ramp(age, 18, 24)) - 18 * under * (1 - found) * (1 - out)
                + 30 * studies * Math.sin((age - TAKES) * 0.11) - 16 * forth) * (1 - done));
        set(Axis.LIDS, blink < 5 ? 1 : (0.45 * leans + 0.3 * studies * (1 - back) + 0.3 * back * (1 - forth)) * (1 - found));
        haste = age >= THROWS - 4 && age < THROWS + 7 ? 0.7 : age >= TAKES && age < TAKES + 5 ? 0.35 : 0;
        if (age == 13 || age == THROWS + 16) {
            cues.add(Cue.RUFFLE);
        }
        if (age == 5) {
            cues.add(Cue.HOOT);
        }
        if (age == TAKES + 26) {
            cues.add(Cue.MUTTER);
        }
        if (age == THROWS) {
            cues.add(Cue.TOSS);
        }
    }

    /** Feels for something behind his back without a look at it, brings it around his side and holds it out, as long as it takes. */
    private void offer(int age) {
        double aside = ramp(age, 6, 18);
        double behind = ramp(age, 14, 28);
        double digs = pulse(age, 26, 9) + 1.3 * pulse(age, 34, 9);
        double around = ramp(age, DRAWS - 6, DRAWS + 6);
        double out = ramp(age, DRAWS + 2, DRAWS + 18);
        double far = ramp(age, DRAWS + 22, DRAWS + 46);
        double tempts = pulse(Math.max(0, age - 130) % 90, 0, 26);
        set(Axis.HOLD, 1 - ramp(age, 2, 12));
        carry(aside, behind * (1 - around), out, far, digs, tempts);
        add(Axis.LEFT_WING, 46 * snap(age, 6, 14) * (1 - 0.7 * out) + 8 * digs);
        add(Axis.SHOULDERS, 1.4 * digs);
        add(Axis.YAW, -14 * behind * (1 - out) - 4 * digs);
        set(Axis.HEAD_ROLL, 22 * snap(age, 3, 8) * (1 - ramp(age, 34, 48)) - 14 * out + 6 * tempts);
        add(Axis.REACH, 1.5 * far);
        set(Axis.LIDS, blink < 5 ? 1 : 0.35 * behind * (1 - around));
        if (age == 8) {
            cues.add(Cue.RUFFLE);
        }
        if (age == 28 || age == DRAWS + 50) {
            cues.add(age == 28 ? Cue.MUTTER : Cue.HOOT);
        }
    }

    /**
     * The way of the left hand between the crook, his back and the player.
     *
     * @param aside  it has gone to the side, so that it does not go through him
     * @param behind it is behind his back
     * @param out    it is before him
     * @param far    it is as near to the player as he can reach
     */
    private void carry(double aside, double behind, double out, double far, double digs, double tempts) {
        double x = mix(mix(3, 11, aside), 1, behind);
        double y = mix(mix(-10, -9, aside), -11, behind);
        double z = mix(mix(9, -1, aside), -9, behind);
        hand(mix(mix(x, 2, out), 2.6, far) - 0.8 * digs, mix(mix(y, -5, out), -3, far) - 2 * digs + 1.2 * tempts,
                mix(mix(z, 12, out), 18.5, far) + 0.8 * tempts);
        add(Axis.PITCH, 9 * far);
        add(Axis.HIP_Z, 2.5 * far);
        add(Axis.HIP_Y, -0.8 * digs + far);
        add(Axis.YAW, -12 * far);
    }

    /** Looks at the player with narrow eyes, long enough, and puts it back where it was. */
    private void withdraw(int age) {
        double back = ramp(age, 16, 34);
        double around = ramp(age, 28, 40);
        double behind = ramp(age, 36, HIDES);
        double done = ramp(age, HIDES + 6, Gesture.WITHDRAW.ticks);
        double narrow = snap(age, 1, 7) * (1 - ramp(age, HIDES + 12, Gesture.WITHDRAW.ticks));
        set(Axis.HOLD, done);
        carry(Math.max(around, behind), behind * (1 - done), 1 - around, 1 - back, 0, 0);
        add(Axis.LEFT_WING, 34 * around * (1 - done));
        add(Axis.YAW, -12 * behind * (1 - done));
        add(Axis.PITCH, -7 * back * (1 - done));
        add(Axis.HEAD_PITCH, 6 * narrow);
        add(Axis.REACH, 2.5 * narrow * (1 - back));
        set(Axis.HEAD_ROLL, 9 * narrow);
        set(Axis.LIDS, blink < 5 ? 1 : 0.62 * narrow);
        if (age == 3) {
            cues.add(Cue.SNAP);
        }
        if (age == 40) {
            cues.add(Cue.RUFFLE);
        }
    }

    /** As much joy as he allows himself: two small hops, the wings, half closed eyes. */
    private void glad(int age) {
        double much = ramp(age, 0, 8) * (1 - ramp(age, Gesture.GLAD.ticks - 16, Gesture.GLAD.ticks));
        double hops = pulse(age, 4, 13) + 0.8 * pulse(age, 17, 13);
        add(Axis.HIP_Y, 2.6 * hops);
        add(Axis.NECK, 1.6 * hops);
        add(Axis.PITCH, -7 * much);
        add(Axis.RIGHT_WING, 13 * much + 24 * hops);
        add(Axis.LEFT_WING, 13 * much + 24 * hops);
        add(Axis.SHOULDERS, 1.4 * hops);
        add(Axis.HEAD_PITCH, 9 * pulse(age, 30, 16));
        set(Axis.HEAD_ROLL, 21 * much * Math.sin(age * 0.16));
        set(Axis.LIDS, blink < 5 ? 1 : 0.5 * much);
        if (age == 3) {
            cues.add(Cue.HOOT);
        }
        if (age == 6) {
            cues.add(Cue.RUFFLE);
        }
    }

    /** Starts at once and arrives softly: for what is quick. */
    static double snap(int age, int from, int ticks) {
        double left = 1 - Math.clamp((age - from) / (double) ticks, 0, 1);
        return 1 - left * left * left;
    }

    /** There and back again. */
    static double pulse(int age, int from, int ticks) {
        double part = Math.clamp((age - from) / (double) ticks, 0, 1);
        return Math.pow(Math.sin(Math.PI * part), 2);
    }

    private void groan(int age, int when) {
        if (age == when) {
            cues.add(Cue.GROAN);
        }
    }

    private void hand(double x, double y, double z) {
        set(Axis.HAND_X, x);
        set(Axis.HAND_Y, y);
        set(Axis.HAND_Z, z);
    }

    /**
     * What everybody does, with the left fist only, for the right one stays on the crook. When others do it with
     * the right hand, it is mirrored. His arm is longer, so the hand is the farther away the more it is stretched.
     */
    private void asOthers(Gesture gesture, int age) {
        NpcPose pose = NpcPose.of(gesture, age, 0, 0, 0);
        float[] body = pose.of(Part.BODY);
        float[] head = pose.of(Part.HEAD);
        boolean mirrored = switch (gesture) {
            case HUSH, THINK, CONFIDE -> true;
            default -> false;
        };
        int side = mirrored ? -1 : 1;
        add(Axis.PITCH, 1.2 * body[0]);
        add(Axis.YAW, 1.4 * side * body[1]);
        add(Axis.ROLL, 1.4 * side * body[2]);
        add(Axis.HEAD_PITCH, head[0]);
        add(Axis.HEAD_YAW, side * head[1]);
        add(Axis.HEAD_ROLL, 1.6 * side * head[2]);
        Vector3f hand = pose.hand(!mirrored);
        double whole = NpcPose.ELBOW + NpcPose.HAND;
        hand.mul((float) ((ELBOW + FIST) * Math.pow(hand.length() / whole, 1.5) / hand.length()));
        set(Axis.HOLD, 0);
        hand(side * hand.x, hand.y, hand.z);
        add(Axis.LEFT_WING, Math.max(0, 14 + 1.5 * hand.y + 2.5 * Math.max(0, side * hand.x)));
    }

    static double ramp(int age, int from, int to) {
        return NpcPose.smooth(Math.clamp((age - from) / (double) (to - from), 0, 1));
    }

    private static double mix(double from, double to, double part) {
        return from + (to - from) * part;
    }

    // ── places ───────────────────────────────────────────────────

    private Vector3f hip() {
        return new Vector3f((float) at(Axis.HIP_X), (float) at(Axis.HIP_Y), (float) at(Axis.HIP_Z));
    }

    private Quaternionf body() {
        return turn(at(Axis.PITCH), at(Axis.YAW), at(Axis.ROLL));
    }

    private Quaternionf staff() {
        return new Quaternionf().rotationZ(radians(at(Axis.STAFF_SIDE))).rotateX(radians(at(Axis.STAFF_LEAN))).rotateY(radians(at(Axis.STAFF_TWIST)));
    }

    /** A place on the crook. */
    private Vector3f crook(Vector3f on) {
        return staff().transform(new Vector3f(on)).add((float) at(Axis.STAFF_X), (float) Math.max(0, at(Axis.STAFF_Y)), (float) at(Axis.STAFF_Z));
    }

    /** All his parts. @param yaw the way he is turned, as in the game */
    Map<Part, Placed> place(float yaw) {
        Map<Part, Placed> parts = new EnumMap<>(Part.class);
        Vector3f hip = hip();
        Quaternionf body = body();
        parts.put(Part.BODY, new Placed(hip, body));

        Quaternionf head = turn(at(Axis.HEAD_PITCH), at(Axis.HEAD_YAW), at(Axis.HEAD_ROLL));
        Vector3f neck = body.transform(new Vector3f(0, NECK, 0)).add(hip)
                .add((float) at(Axis.SIDE), (float) at(Axis.NECK), (float) at(Axis.REACH));
        parts.put(Part.HEAD, new Placed(neck, head));
        float open = (float) (1 - Math.clamp(at(Axis.LIDS), 0, 1));
        parts.put(Part.LIDS, new Placed(head.transform(new Vector3f(0, LID * open, 0)).add(neck), new Quaternionf(head)));

        parts.put(Part.CROOK, new Placed(crook(new Vector3f()), staff()));
        parts.put(Part.VIAL_TIP, new Placed(crook(TIP), tip.turn()));
        parts.put(Part.VIAL_RING, new Placed(crook(RING), ring.turn()));
        arm(parts, body, hip, true);
        arm(parts, body, hip, false);
        parts.put(Part.LEFT_FIST, new Placed(parts.get(Part.LEFT_FIST).at(), new Quaternionf(wrist)));

        float sway = (float) (at(Axis.CLOAK) - 0.35 * at(Axis.PITCH) - 1.6 * speed[Axis.PITCH.ordinal()]);
        parts.put(Part.CLOAK, new Placed(body.transform(new Vector3f(0, SHOULDER + 0.5f, -2.4f)).add(hip),
                new Quaternionf(body).rotateX(radians(sway))));
        for (boolean right : new boolean[] {true, false}) {
            int side = right ? -1 : 1;
            double wing = at(right ? Axis.RIGHT_WING : Axis.LEFT_WING);
            Vector3f joint = body.transform(new Vector3f(side * 4.8f, SHOULDER + 1 + (float) at(Axis.SHOULDERS), -1.8f)).add(hip);
            parts.put(right ? Part.RIGHT_WING : Part.LEFT_WING, new Placed(joint,
                    new Quaternionf(body).rotateZ(radians(side * wing)).rotateX(radians(0.6 * sway + 0.1 * Math.max(0, wing)))));
            leg(parts, hip, right);
        }
        Quaternionf root = new Quaternionf().rotationY(radians(-yaw));
        parts.replaceAll((part, placed) -> new Placed(root.transform(placed.at()).mul(PIXEL), new Quaternionf(root).mul(placed.turn())));
        return parts;
    }

    private void arm(Map<Part, Placed> parts, Quaternionf body, Vector3f hip, boolean right) {
        int side = right ? -1 : 1;
        Vector3f shoulder = body.transform(new Vector3f(side * APART, SHOULDER + (float) at(Axis.SHOULDERS), 0)).add(hip);
        Vector3f fist = crook(new Vector3f(0, (float) at(right ? Axis.GRIP : Axis.LEFT_GRIP), 0));
        float hold = 1;
        if (!right) {
            hold = (float) Math.clamp(at(Axis.HOLD), 0, 1);
            Vector3f free = body.transform(new Vector3f((float) at(Axis.HAND_X), (float) at(Axis.HAND_Y), (float) at(Axis.HAND_Z))).add(shoulder);
            fist = free.lerp(fist, hold);
        }
        ease(shoulder, fist, ELBOW + FIST);
        Vector3f back = elbow(body, side, new Vector3f(fist).sub(shoulder), new Vector3f(side * 0.62f, -0.72f, -0.42f), 0);
        Vector3f elbow = bend(shoulder, fist, ELBOW, FIST, back);
        Vector3f front = new Vector3f(back).negate();
        Vector3f along = new Vector3f(fist).sub(elbow).normalize();
        parts.put(right ? Part.RIGHT_ARM : Part.LEFT_ARM, new Placed(shoulder, aim(new Vector3f(elbow).sub(shoulder), front)));
        parts.put(right ? Part.RIGHT_FOREARM : Part.LEFT_FOREARM, new Placed(elbow, aim(along, front)));
        // The fist is closed around the wood; an empty one has its thumb where it is up or in front.

        Quaternionf free = aim(square(new Vector3f(0.05f * side, -1, -0.3f), along), along);
        Quaternionf held = aim(staff().transform(new Vector3f(0, -1, 0)), along);
        parts.put(right ? Part.RIGHT_FIST : Part.LEFT_FIST, new Placed(fist, free.slerp(held, hold)));
    }

    /** Knees of a bird: what bends to the back is the heel. */
    private void leg(Map<Part, Placed> parts, Vector3f hip, boolean right) {
        int side = right ? -1 : 1;
        double[] foot = feet[right ? 0 : 1];
        double x = side * 3.6 + foot[0] * (1 - kneel);
        double z = right ? mix(-0.8, 2, kneel) : mix(1.2, 7.5, kneel);
        double up = foot[2];
        z += foot[1] * (1 - kneel);
        if (walkMuch > 0.02) {
            double phase = right ? walkPhase : (walkPhase + 0.5) % 1;
            z = mix(z, NpcPose.forward(phase, walkSpeed) * Build.MERCHANT.legs() * NpcPose.SCALE / Build.MERCHANT.scale, walkMuch);
            up = Math.max(up, 5 * walkMuch * NpcPose.lifted(phase, walkSpeed));
        }
        Vector3f joint = new Quaternionf().rotationY(radians(at(Axis.YAW) * 0.5)).transform(new Vector3f(side * 2.5f, 0, 0)).add(hip);
        Vector3f ankle = new Vector3f((float) x, ANKLE + (float) up, (float) z);
        Vector3f back = new Vector3f(side * 0.16f, 0, -1).normalize();
        Vector3f heel = bend(joint, ankle, THIGH, SHANK, back);
        Vector3f front = new Vector3f(0, 0, 1);
        parts.put(right ? Part.RIGHT_LEG : Part.LEFT_LEG, new Placed(joint, aim(new Vector3f(heel).sub(joint), front)));
        parts.put(right ? Part.RIGHT_SHIN : Part.LEFT_SHIN, new Placed(heel, aim(new Vector3f(ankle).sub(heel), new Vector3f(0, 0.4f, 1))));
        parts.put(right ? Part.RIGHT_FOOT : Part.LEFT_FOOT, new Placed(ankle,
                new Quaternionf().rotationY(radians(side * 12)).rotateX(radians(9 * up))));
    }

    /**
     * Where an elbow points to. For a hand that hangs or is before the belly that is down and back; the higher the hand
     * goes, the more it goes out to the side, otherwise it would have to jump over to the other side of the arm there.
     *
     * @param way    from the shoulder to the hand
     * @param spread from 0 to 1: it is out to the side, whatever the hand does
     */
    static Vector3f elbow(Quaternionf body, int side, Vector3f way, Vector3f back, float spread) {
        float up = new Quaternionf(body).conjugate().transform(new Vector3f(way)).normalize().y;
        float out = (float) NpcPose.smooth(Math.clamp((up + 0.75f) / 1.05f, 0, 1));
        return body.transform(back.lerp(new Vector3f(side * 0.95f, -0.45f, 0.25f), Math.max(out, spread))).normalize();
    }

    /**
     * An arm never becomes quite straight: shortly before that an elbow would snap. The hand comes a little nearer instead.
     *
     * @param whole length of the arm
     */
    static void ease(Vector3f shoulder, Vector3f hand, float whole) {
        float far = hand.distance(shoulder);
        float soft = 0.07f * whole;
        if (far > whole - soft) {
            float less = whole - soft * (float) Math.exp(-(far - whole + soft) / soft);
            hand.sub(shoulder).mul(less / far).add(shoulder);
        }
    }

    /** Where a joint is between two ends. The far end comes nearer when it is out of reach. @param to the way it is bent */
    static Vector3f bend(Vector3f from, Vector3f end, float upper, float lower, Vector3f to) {
        Vector3f way = new Vector3f(end).sub(from);
        float far = Math.clamp(way.length(), Math.abs(upper - lower) + 0.2f, upper + lower - 0.02f);
        way.normalize();
        end.set(from).add(new Vector3f(way).mul(far));
        float along = (upper * upper - lower * lower + far * far) / (2 * far);
        float out = (float) Math.sqrt(Math.max(0, upper * upper - along * along));
        return new Vector3f(from).add(new Vector3f(way).mul(along)).add(square(to, way).mul(out));
    }

    /** The part of a direction that is square to another one. */
    private static Vector3f square(Vector3f to, Vector3f way) {
        return new Vector3f(to).sub(new Vector3f(way).mul(to.dot(way))).normalize();
    }

    /** Lets something that hangs down point there, with its front as near to {@code front} as possible. */
    static Quaternionf aim(Vector3f down, Vector3f front) {
        Vector3f y = new Vector3f(down).normalize().negate();
        Vector3f z = square(front, y);
        return new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(y).cross(z), y, z));
    }

    static Quaternionf turn(double x, double y, double z) {
        return new Quaternionf().rotationZYX(radians(z), radians(y), radians(x));
    }

    private static float radians(double degrees) {
        return (float) Math.toRadians(degrees);
    }

    /** A vial that hangs on something that moves. */
    private static final class Pendulum {

        private Vector3f last;
        private final Vector3f before = new Vector3f();
        private double x;
        private double z;
        private double fastX;
        private double fastZ;

        void swing(Vector3f hook, long time) {
            Vector3f moved = last == null ? new Vector3f() : new Vector3f(hook).sub(last);
            Vector3f pushed = new Vector3f(moved).sub(before);
            before.set(moved);
            last = hook;
            fastX += -0.06 * x - 0.05 * fastX - 0.09 * Math.clamp(pushed.x, -2, 2) + 0.0016 * Math.sin(time * 0.05);
            fastZ += -0.06 * z - 0.05 * fastZ - 0.09 * Math.clamp(pushed.z, -2, 2) + 0.0016 * Math.sin(time * 0.037);
            x = Math.clamp(x + fastX, -0.8, 0.8);
            z = Math.clamp(z + fastZ, -0.8, 0.8);
        }

        Quaternionf turn() {
            return new Quaternionf().rotationZ((float) x).rotateX((float) -z);
        }
    }
}
