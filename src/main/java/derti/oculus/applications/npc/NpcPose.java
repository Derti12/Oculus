package derti.oculus.applications.npc;

import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Angles of the joints of a mechanic and the arithmetic that turns them into places of his parts.
 * No game classes here, so it can be checked and drawn without a server.
 * <p>
 * He looks south (+Z) and his left hand is east (+X). Angles are in degrees: a positive X angle
 * bends the head and the body forward and moves a hanging arm back; -180 is an arm straight up.
 */
final class NpcPose {

    enum Part {
        BODY, HEAD, RIGHT_ARM, LEFT_ARM, RIGHT_FOREARM, LEFT_FOREARM, RIGHT_LEG, LEFT_LEG, RIGHT_SHIN, LEFT_SHIN,
        /** Only the merchant has them, see {@link MerchantPose}. */
        CLOAK, RIGHT_WING, LEFT_WING, CROOK, VIAL_TIP, VIAL_RING, RIGHT_FIST, LEFT_FIST, RIGHT_FOOT, LEFT_FOOT, LIDS,
        /** Only Gerbi has them, see {@link StumpPose}. */
        PUPILS, LEAF;

        /** Everybody has these. */
        static final List<Part> USUAL = List.of(values()).subList(0, 10);
        static final List<Part> MERCHANT = List.of(values()).subList(0, 21);
        static final List<Part> STUMP = List.of(BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG, LIDS, PUPILS, LEAF);

        /** Name of the item model in the folder of a skin. */
        String model() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** How big somebody is. */
    enum Build {
        /** A player is drawn a little smaller than 16 pixels per block. */
        HUMAN(SCALE, 6, 1.62, 1.62, 0.9f, 1.95f, Part.USUAL, TalkCamera.Frame.HUMAN),
        /** A head taller than anybody else, and broader. */
        BROKER(1.16f * SCALE, 6, 1.88, 1.88, 1.05f, 2.35f, Part.USUAL, new TalkCamera.Frame(1.95, 1.88, 0, 1.35, 2.75, 1.62, 1.85, 1.86, 1.14, 0.04)),
        /** Four blocks up to the tips of his horns. */
        MERCHANT(1.38f * SCALE, 10, 3.3, 2.5, 1.4f, 3.8f, Part.MERCHANT,
                new TalkCamera.Frame(2.8, 2.5, 0.75, 1.6, 3.4, 2.1, 2.7, 2.5, 1.75, -0.16)),
        /** Half a block of bark and a leaf on top of it. */
        STUMP(0.6f, 2, 0.21, 0.21, 0.6f, 0.9f, Part.STUMP, new TalkCamera.Frame(0.9, 0.4, 0, 0.9, 2.2, 0.35, 1.15, 0.3, 0.8, 0.35));

        /** The cloak, the wings and the crook are longer than a model may be, so their models are smaller by this. */
        private static final float CLOAK = 1.5f;
        private static final float CROOK = 2;

        /** The model compared with one that has 16 pixels in a block. */
        final float scale;
        /** Half of the height of the hips when he walks, in pixels. */
        private final float thigh;
        /** Height of the eyes when he stands and while he talks, and of the box that catches clicks, in blocks. */
        final double eyes;
        final double talking;
        final float width;
        final float height;
        final List<Part> parts;
        final TalkCamera.Frame frame;

        Build(float scale, float thigh, double eyes, double talking, float width, float height, List<Part> parts, TalkCamera.Frame frame) {
            this.scale = scale;
            this.thigh = thigh;
            this.eyes = eyes;
            this.talking = talking;
            this.width = width;
            this.height = height;
            this.parts = parts;
            this.frame = frame;
        }

        float scale(Part part) {
            return switch (part) {
                case CLOAK, RIGHT_WING, LEFT_WING -> scale * CLOAK;
                case CROOK -> scale * CROOK;
                default -> scale;
            };
        }

        /** Whether he moves as a player would, however tall he is. */
        boolean human() {
            return parts == Part.USUAL;
        }

        /** How many times he is as tall as a player who moves in the same way. */
        float tall() {
            return human() ? scale / SCALE : 1;
        }

        /** How many times his steps are longer than those of a player. */
        double legs() {
            return scale / SCALE * thigh / SHANK;
        }
    }

    /** What he does. Those with {@link #ticks} end by themselves; STOW puts the tool back into the pocket. */
    enum Gesture {
        STAND(0), STRETCH(46), SCRATCH(50), LOOK_AROUND(64), TALK(0), WORK(0), STOW(18), WAVE(0),
        /** To somebody who comes, who goes; at a blow or an explosion. */
        NOD(18, true), GOODBYE(44, true), START(28, true),
        SLEEP(0), NERVOUS(0),
        /** Out of boredom: arms crossed and a foot that taps; rubs his hands and looks at them. */
        PONDER(96), HANDS(64),
        /** While he speaks. TURN: half away from the player, with a look over the shoulder. */
        OPEN(0), SHRUG(0), POINT(0), CHEST(0), REFUSE(0), CROSSED(0), THINK(0), HUSH(0), CONFIDE(0), PEER(0), TURN(0), LAUGH(0),
        /** Only the merchant does these, see {@link MerchantPose}; anybody else does something like it. Hangs over the
         * player; a mocking bow; the head to one side; looks at a vial; knocks with the crook; wraps himself in his wings;
         * opens them; shakes his feathers; the head all the way round; the head goes in circles; a groan on the crook.
         * When he is hit: the head slowly turns upside down; spreads his wings and hisses; a blow with the crook; is calm again. */
        LOOM(PEER), BOW(66, true, CHEST), TILT(84, true, THINK), VIAL(120, THINK), KNOCK(58, NOD), WRAP(110, CROSSED), UNVEIL(OPEN),
        RUFFLE(34, true, SCRATCH), SWIVEL(84, LOOK_AROUND), BOB(56, true, PEER), GROAN(76, STRETCH),
        SCORN(64, true, PEER), THREAT(70, true, REFUSE), STRIKE(28, true, POINT), SOOTHE(86, CROSSED),
        /** Takes something from under his wing and throws it to the player. */
        TOSS(150, true, POINT),
        /** Holds out something from behind his back, and waits; puts it back again; is a little glad. */
        OFFER(0, true, POINT), WITHDRAW(76, true, REFUSE), GLAD(64, true, LAUGH),
        /** The right hand goes to the box on the left shoulder, see tools/Amelie.java: turns its knob; slaps it. */
        TUNE(72), MUTE(36);

        final int ticks;
        /** What a human does instead; {@code null}: the same. */
        final @Nullable Gesture human;
        /** Whether his eyes stay on somebody meanwhile. */
        final boolean looks;

        Gesture(int ticks) {
            this(ticks, false);
        }

        Gesture(int ticks, boolean looks) {
            this(ticks, looks, null);
        }

        Gesture(Gesture human) {
            this(0, human);
        }

        Gesture(int ticks, Gesture human) {
            this(ticks, false, human);
        }

        Gesture(int ticks, boolean looks, @Nullable Gesture human) {
            this.ticks = ticks;
            this.looks = looks;
            this.human = human;
        }

        Gesture by(Build build) {
            return human == null || !build.human() ? this : human;
        }
    }

    /** @param at in blocks from the feet */
    record Placed(Vector3f at, Quaternionf turn) {
    }

    /** A player is drawn a little smaller than 16 pixels per block. */
    static final float SCALE = 0.9375f;
    private static final float PIXEL = SCALE / 16;
    /** From the hips up to the shoulders and to the neck, from the middle to a shoulder, from there to the elbow and to the hand. */
    private static final float SHOULDER = 10;
    private static final float NECK = 12;
    private static final float SIDE = 5;
    static final float ELBOW = 4;
    static final float HAND = 6;
    /** Part of the way to the wanted pose that is made in one tick. */
    static final float EASE = 0.4f;
    /** Ticks after which the tool is out of the pocket and at work. */
    static final int TOOL_READY = 22;

    /** How far the elbow is bent when the arm just hangs. */
    private static final double RELAXED = 7;
    /** Ticks between two moments when he almost falls. */
    private static final int NAP = 170;

    private final float[][] angles = new float[Part.values().length][3];
    /** The hips are out of their place while he walks or sits, in pixels: to his left and up. */
    private double aside;
    private double lift;
    /** Forward, while he sits or leans. */
    private double ahead;

    private NpcPose copy() {
        NpcPose pose = new NpcPose();
        for (int part = 0; part < angles.length; part++) {
            pose.angles[part] = angles[part].clone();
        }
        pose.hips(aside, lift, ahead);
        return pose;
    }

    void hips(double left, double up, double forward) {
        aside = left;
        lift = up;
        ahead = forward;
    }

    /** As they are given to {@link #hips(double, double, double)}. */
    double[] hips() {
        return new double[] {aside, lift, ahead};
    }

    /** How much lower than on his feet his hips are, below zero, in pixels. */
    double lift() {
        return lift;
    }

    float[] of(Part part) {
        return angles[part.ordinal()];
    }

    private void set(Part part, double x, double y, double z) {
        float[] joint = of(part);
        joint[0] = (float) x;
        joint[1] = (float) y;
        joint[2] = (float) z;
    }

    void add(Part part, double x, double y, double z) {
        float[] joint = of(part);
        joint[0] += (float) x;
        joint[1] += (float) y;
        joint[2] += (float) z;
    }

    /** Moves towards another pose; that is why any gesture may be interrupted at any moment. */
    void approach(NpcPose wanted) {
        hips(aside + (wanted.aside - aside) * EASE, lift + (wanted.lift - lift) * EASE, ahead + (wanted.ahead - ahead) * EASE);
        for (int part = 0; part < angles.length; part++) {
            for (int axis = 0; axis < 3; axis++) {
                angles[part][axis] += (wanted.angles[part][axis] - angles[part][axis]) * EASE;
            }
        }
    }

    /**
     * @param age     ticks since the gesture began
     * @param time    ticks, for breathing
     * @param yaw     where the head is turned to, relative to the body; positive is to his right
     * @param pitch   positive is down
     */
    static NpcPose of(Gesture gesture, int age, double time, float yaw, float pitch) {
        NpcPose pose = new NpcPose();
        double breath = Math.sin(time * 0.08);
        pose.set(Part.HEAD, pitch, -yaw, 0);
        pose.set(Part.BODY, breath * 0.5, 0, 0);
        pose.set(Part.RIGHT_ARM, 2 + breath * 1.5, 0, -4 - breath);
        pose.set(Part.LEFT_ARM, 2 - breath * 1.5, 0, 4 + breath);
        pose.elbows(RELAXED, 0, RELAXED, 0);
        double progress = gesture.ticks == 0 ? 1 : Math.clamp(age / (double) gesture.ticks, 0, 1);
        // Up in the first quarter, down in the last one.
        double hold = smooth(Math.min(1, Math.min(progress, 1 - progress) * 4));
        switch (gesture) {
            case STAND -> { }
            case STRETCH -> {
                double strain = hold * Math.sin(age * 0.9) * 1.5;
                pose.set(Part.HEAD, mix(pitch, -28, hold), -yaw * (1 - hold), 0);
                pose.add(Part.BODY, -9 * hold, 0, 4 * hold * Math.sin(progress * Math.PI * 2));
                pose.set(Part.RIGHT_ARM, mix(2, -188, hold) + strain, 0, mix(-4, 16, hold));
                pose.set(Part.LEFT_ARM, mix(2, -188, hold) - strain, 0, mix(4, -16, hold));
            }
            case SCRATCH -> {
                double rub = hold * Math.sin(age * 0.95);
                pose.set(Part.HEAD, mix(pitch, 14, hold) + rub, mix(-yaw, -12, hold), 5 * hold);
                pose.set(Part.LEFT_ARM, mix(2, -209, hold) + rub * 13, 0, mix(4, 24, hold) + rub * 7);
            }
            case LOOK_AROUND -> {
                double turn = hold * Math.sin(progress * Math.PI * 2);
                pose.set(Part.HEAD, mix(pitch, 2 + 5 * Math.sin(progress * 14), hold), mix(-yaw, 0, hold) + 62 * turn, 0);
                pose.add(Part.BODY, 0, 14 * turn, 0);
                pose.add(Part.RIGHT_LEG, 0, 4 * turn, 0);
                pose.add(Part.LEFT_LEG, 0, 4 * turn, 0);
            }
            case TALK -> {
                double wave = Math.sin(age * 0.21);
                pose.add(Part.HEAD, 2.5 * Math.sin(age * 0.33), 0, 4 * Math.sin(age * 0.11));
                pose.sway(age, 1);
                pose.right(-20 - 8 * wave, 4, 8, 50 + 16 * wave, 8);
                pose.left(-22 + 9 * Math.sin(age * 0.17 + 1), 4, 9 + 4 * wave, 52 + 20 * Math.sin(age * 0.26 + 2), 6);
            }
            case OPEN -> {
                double wave = Math.sin(age * 0.16);
                pose.add(Part.HEAD, -4, 0, 5 * Math.sin(age * 0.09));
                pose.add(Part.BODY, -4, 0, 0);
                pose.sway(age, 1);
                pose.right(-26 - 5 * wave, -18, 34 + 5 * wave, 42 + 6 * wave, -20);
                pose.left(-26 + 5 * wave, -18, 34 + 5 * wave, 42 - 6 * wave, -20);
            }
            case SHRUG -> {
                double up = ramp(age, 0, 6) * (0.72 + 0.28 * Math.cos(age * 0.2));
                pose.add(Part.HEAD, 4 * up, 0, 11 * up);
                pose.sway(age, 0.6);
                pose.right(-14, -6, 12 + 16 * up, 60 + 28 * up, -44 * up);
                pose.left(-14, -6, 12 + 16 * up, 60 + 28 * up, -44 * up);
            }
            case POINT -> {
                double jab = Math.pow(Math.sin(age * 0.24), 2);
                pose.add(Part.HEAD, 3 * jab, 0, -4);
                pose.add(Part.BODY, 6 + 2 * jab, 0, 0);
                pose.left(-62 - 10 * jab, 8, 2, 34 - 26 * jab, 0);
                pose.right(12, 0, 16, 74, 30);
            }
            case CHEST -> {
                pose.add(Part.HEAD, -4 + 2 * Math.sin(age * 0.25), 0, -5);
                pose.add(Part.BODY, -4, 0, 0);
                pose.sway(age, 0.7);
                pose.left(-34 + 3 * Math.sin(age * 0.3), 14, 10, 102, 52);
                pose.right(-10 - 6 * Math.sin(age * 0.18), 0, 12, 34, 0);
            }
            case REFUSE -> {
                double shake = Math.sin(age * 0.45);
                pose.add(Part.HEAD, 2, 13 * shake, 0);
                pose.add(Part.BODY, -3, 0, 0);
                pose.right(-44, 4, 10, 62, 10 - 22 * shake);
                pose.left(-44, 4, 10, 62, 10 + 22 * shake);
            }
            case CROSSED -> {
                pose.add(Part.HEAD, 1.5 * Math.sin(age * 0.2), 0, 5);
                pose.add(Part.BODY, -3, 0, 0);
                pose.crossed(1, 0);
            }
            case THINK -> {
                pose.crossed(1, 0);
                pose.chin(1, age);
                pose.add(Part.HEAD, -7, 16 * Math.tanh(2 * Math.sin(age * 0.07)), 7);
            }
            case HUSH -> {
                double look = Math.tanh(3 * Math.sin(age * 0.13));
                pose.set(Part.HEAD, pitch + 4, -yaw + 26 * look, 0);
                pose.add(Part.BODY, 9, 5 * look, 0);
                // The hand the camera does not have before his face; the same below.
                pose.right(-66, 24, 0, 104, 14);
                pose.left(-16, 4, 8, 60, 20);
            }
            case CONFIDE -> {
                pose.add(Part.BODY, 15 + 1.5 * Math.sin(age * 0.12), -8, 0);
                pose.add(Part.HEAD, -9, 8, -7);
                pose.right(-70, -2, 14, 112, 26);
                pose.left(8, 0, 6, 40, 20);
                pose.add(Part.RIGHT_LEG, 9, 0, 0);
            }
            case PEER -> {
                double look = Math.sin(age * 0.12);
                pose.add(Part.BODY, 14, 4 * look, 0);
                pose.add(Part.HEAD, -7, 7 * look, 12 * look);
                pose.right(24, 0, 10, 62, 40);
                pose.left(24, 0, 10, 62, 40);
                pose.add(Part.LEFT_LEG, 8, 0, 0);
            }
            case TURN -> {
                double away = ramp(age, 0, 12);
                double back = Math.max(0, Math.sin(age * 0.09 - 0.9)); // from time to time a look at the player
                pose.add(Part.BODY, 4, 38 * away, 0);
                pose.add(Part.RIGHT_LEG, 0, 26 * away, 0);
                pose.add(Part.LEFT_LEG, 0, 26 * away, 0);
                pose.add(Part.HEAD, 10 - 8 * back, away * (14 - 48 * back), 0);
                pose.left(-30, 16, 4, 96, 40);
                pose.right(10, 0, 8, 24, 0);
            }
            case LAUGH -> {
                double shake = Math.sin(age * 1.05);
                pose.add(Part.HEAD, -11 + 2.5 * shake, 0, 6);
                pose.add(Part.BODY, -7 + 1.6 * shake, 0, 0);
                pose.left(-24 + 2 * shake, 14, 8, 84, 56);
                pose.right(-18, -10, 26, 46 + 4 * shake, -16);
            }
            case PONDER -> {
                pose.crossed(hold, 0);
                pose.chin(hold * ramp(age, 34, 46) * (1 - ramp(age, 74, 84)), age);
                pose.add(Part.HEAD, -5 * hold, 14 * hold * Math.sin(progress * Math.PI * 2), 5 * hold);
                pose.add(Part.RIGHT_LEG, -7 * hold * Math.max(0, Math.sin(age * 0.8)), 0, 0);
            }
            case HANDS -> {
                double rub = Math.sin(age * 0.85);
                pose.set(Part.HEAD, mix(pitch, 27, hold), mix(-yaw, 0, hold), 0);
                pose.add(Part.BODY, 3 * hold, 0, 0);
                pose.arms(hold, -34 + 5 * rub, 14, 0, 66, 26, -34 - 5 * rub, 14, 0, 66, 26);
            }
            case WORK -> {
                pose.pocket(ramp(age, 0, 7), yaw, pitch);
                pose.work(ramp(age, 13, TOOL_READY), age);
            }
            case STOW -> {
                pose.pocket(1 - ramp(age, 12, gesture.ticks), yaw, pitch);
                pose.work(1 - ramp(age, 0, 8), age);
            }
            case WAVE -> pose.set(Part.LEFT_ARM, -168, 0, -20 + 18 * Math.sin(age * 0.55));
            case GOODBYE -> pose.set(Part.LEFT_ARM, mix(2, -168, hold), 0, mix(4, -20 + 18 * Math.sin(age * 0.55), hold));
            case NOD -> pose.add(Part.HEAD, 20 * Math.pow(Math.sin(progress * Math.PI * 2), 2), 0, 0);
            case START -> {
                double fright = ramp(age, 0, 3) * (1 - ramp(age, 12, gesture.ticks));
                pose.add(Part.HEAD, -8 * fright, 0, 0);
                pose.elbows(mix(RELAXED, 14, fright), 0, mix(RELAXED, 14, fright), 0);
                pose.add(Part.BODY, -13 * fright, 0, 0);
                pose.mix(Part.RIGHT_ARM, fright, -88, 24, 0);
                pose.mix(Part.LEFT_ARM, fright, -96, -24, 0);
            }
            case SLEEP -> {
                double deep = ramp(age, 0, 40);
                double nap = (age % NAP) / (double) NAP; // the head sinks slowly and starts up again
                pose.set(Part.HEAD, mix(pitch, 22 + 20 * nap * nap + 1.5 * breath, deep), mix(-yaw, 5, deep), 7 * deep);
                pose.add(Part.BODY, (4 + breath) * deep, 0, 0);
            }
            case NERVOUS -> {
                pose.elbows(20 + 10 * Math.sin(age * 0.3), 10, 24, 0);
                pose.set(Part.HEAD, 7, -yaw + 26 * Math.tanh(3 * Math.sin(age * 0.15)), 0);
                pose.add(Part.BODY, 5, 0, 0);
                pose.set(Part.LEFT_ARM, -205 + 9 * Math.sin(age * 0.6), 0, 22);
            }
            case TUNE -> {
                double busy = hold * Math.sin(age * 0.7) * 5;
                pose.box(hold, 0, yaw, pitch);
                pose.add(Part.RIGHT_FOREARM, busy, busy, 0);
                pose.add(Part.HEAD, 0, 0, 4 * hold * Math.sin(age * 0.12));
            }
            case MUTE -> {
                double slap = age < 10 || age > 24 ? 0 : Math.abs(Math.sin((age - 10) * Math.PI / 7)); // twice
                pose.box(hold, slap, yaw, pitch);
            }
            default -> { } // those of the merchant
        }
        return pose;
    }

    // ── walking ──────────────────────────────────────────────────

    /** Pixels from the hip to the knee and from the knee to the sole. */
    private static final double SHANK = 6;
    /** From the ankle to the toes and to the heel. */
    private static final double SOLE = 2;

    /** How far a foot goes while it is on the ground, in pixels. @param speed blocks per second */
    private static double step(double speed) {
        return Math.clamp(5 + 2 * speed, 5.5, 16);
    }

    /** The part of the time a foot is on the ground; less than half of it is running. With straight legs never more: the
     * other one could not pass. */
    private static double ground(double speed) {
        return Math.clamp(0.54 - 0.02 * speed, 0.42, 0.5);
    }

    /** Blocks he comes forward with a step of each foot. */
    static double cycle(double speed) {
        return step(speed) / ground(speed) * PIXEL;
    }

    /**
     * This pose while he walks, on straight legs like everybody in the game. A foot on the ground stays where it is,
     * because it goes back under him exactly as fast as he comes forward.
     *
     * @param phase  part of the cycle, from 0 to 1; at 0 the right foot comes down
     * @param much   0 stands, 1 walks
     * @param speed  blocks per second
     * @param arms   whether they swing; otherwise they do what the gesture wants
     */
    NpcPose walking(double phase, double much, double speed, boolean arms) {
        NpcPose pose = copy();
        double fast = Math.clamp((speed - 1.5) / 4, 0, 1);
        double swing = Math.cos(phase * Math.PI * 2);
        double right = forward(phase, speed);
        double left = forward((phase + 0.5) % 1, speed);
        pose.lift = lift * (1 - much) + (Math.max(height(right), height(left)) - 2 * SHANK) * much; // whichever leg reaches lower carries him
        pose.aside = aside * (1 - much) - 0.45 * Math.sin(phase * Math.PI * 2) * much;
        pose.ahead = ahead * (1 - much);
        pose.leg(Part.RIGHT_LEG, Part.RIGHT_SHIN, right, much);
        pose.leg(Part.LEFT_LEG, Part.LEFT_SHIN, left, much);

        double lean = (3 + 7 * fast) * much;
        double twist = 7 * swing * much; // the right shoulder goes back when the right foot is in front
        pose.add(Part.BODY, lean, -twist, 1.6 * Math.sin(phase * Math.PI * 2) * much);
        pose.add(Part.HEAD, -lean * 0.8 + 1.2 * Math.cos(phase * Math.PI * 4 + 0.8) * much, twist, 0);
        if (arms) {
            double wide = 24 + 14 * fast;
            double bend = 16 + 46 * fast;
            pose.mix(Part.RIGHT_ARM, much, 4 + wide * swing - lean, 0, -5);
            pose.mix(Part.LEFT_ARM, much, 4 - wide * swing - lean, 0, 5);
            pose.mix(Part.RIGHT_FOREARM, much, -bend + 11 * swing, 10, 0);
            pose.mix(Part.LEFT_FOREARM, much, -bend - 11 * swing, -10, 0);
        }
        return pose;
    }

    /** How far a foot is in front of the hip. */
    static double forward(double phase, double speed) {
        double ground = ground(speed);
        double step = step(speed);
        if (phase < ground) {
            return step / 2 - step * phase / ground;
        }
        // It leaves the ground and comes back to it as fast as the ground goes by, so there is no jerk in a step.
        double part = (phase - ground) / (1 - ground);
        double slope = -step * (1 - ground) / ground;
        return -step / 2 + step * smooth(part) + slope * part * (1 - part) * (1 - 2 * part);
    }

    /** How high a foot is on its way to the front, from 0 to 1. */
    static double lifted(double phase, double speed) {
        double ground = ground(speed);
        return phase < ground ? 0 : Math.pow(Math.sin(Math.PI * (phase - ground) / (1 - ground)), 1.4);
    }

    /** Of the hip above the lowest edge of the sole, when the foot is there. */
    private static double height(double forward) {
        double sine = forward / (2 * SHANK);
        return 2 * SHANK * Math.sqrt(1 - sine * sine) + SOLE * Math.abs(sine);
    }

    private void leg(Part thigh, Part shin, double forward, double much) {
        mix(thigh, much, -Math.toDegrees(Math.asin(forward / (2 * SHANK))), 0, 0);
        mix(shin, much, 0, 0, 0);
    }

    // Arms as one thinks of them: in and across are to the middle of the body, out is away from it.

    private void right(double x, double in, double out, double bend, double across) {
        set(Part.RIGHT_ARM, x, in, -out);
        set(Part.RIGHT_FOREARM, -bend, across, 0);
    }

    private void left(double x, double in, double out, double bend, double across) {
        set(Part.LEFT_ARM, x, -in, out);
        set(Part.LEFT_FOREARM, -bend, -across, 0);
    }

    /** Both, from wherever they are now. */
    void arms(double part, double rx, double rin, double rout, double rbend, double racross,
                      double lx, double lin, double lout, double lbend, double lacross) {
        mix(Part.RIGHT_ARM, part, rx, rin, -rout);
        mix(Part.RIGHT_FOREARM, part, -rbend, racross, 0);
        mix(Part.LEFT_ARM, part, lx, -lin, lout);
        mix(Part.LEFT_FOREARM, part, -lbend, -lacross, 0);
    }

    private void elbows(double right, double rightAcross, double left, double leftAcross) {
        set(Part.RIGHT_FOREARM, -right, rightAcross, 0);
        set(Part.LEFT_FOREARM, -left, -leftAcross, 0);
    }

    /** One forearm lies on the other. */
    void crossed(double part, double lift) {
        arms(part, -40 - lift, 6, 2, 70, 66, -24 - lift, 6, 2, 82, 66);
    }

    /** The right hand from the crossed arms to the chin. */
    private void chin(double part, int age) {
        mix(Part.RIGHT_ARM, part, -46, 20, 0);
        mix(Part.RIGHT_FOREARM, part, -122 + 3 * Math.sin(age * 0.35), 14, 0);
    }

    /** The weight goes from one leg to the other. */
    private void sway(int age, double much) {
        add(Part.BODY, 1.5 * much * Math.sin(age * 0.13), 5 * much * Math.sin(age * 0.09), 1.5 * much * Math.sin(age * 0.07));
    }

    /** The right hand at the outer side of the left shoulder, which comes to meet it. @param away how far the hand is from it, 0 to 1 */
    private void box(double part, double away, float yaw, float pitch) {
        set(Part.HEAD, mix(pitch, 16, part), mix(-yaw, 44, part), 0);
        add(Part.BODY, 2 * part, -16 * part, 0);
        arms(part, -74 - 6 * away, 48 - 20 * away, 0, 22 + 26 * away, 48 - 20 * away, -26, 32, 0, 34, 10);
    }

    /** With the arms of the other side: the box on the left shoulder is no thing to wave about. */
    NpcPose otherHand() {
        NpcPose pose = copy();
        for (Part[] pair : new Part[][] {{Part.RIGHT_ARM, Part.LEFT_ARM}, {Part.RIGHT_FOREARM, Part.LEFT_FOREARM}}) {
            float[] right = of(pair[0]);
            float[] left = of(pair[1]);
            pose.set(pair[0], left[0], -left[1], -left[2]);
            pose.set(pair[1], right[0], -right[1], -right[2]);
        }
        return pose;
    }

    /** The left hand at the pocket, the eyes on it. It is the left one because the camera sees that side of him. */
    private void pocket(double part, float yaw, float pitch) {
        set(Part.HEAD, mix(pitch, 28, part), mix(-yaw, 26, part), 0);
        add(Part.BODY, 3 * part, 0, 0);
        set(Part.LEFT_ARM, mix(of(Part.LEFT_ARM)[0], 20, part), 0, mix(of(Part.LEFT_ARM)[2], 1, part));
    }

    /** Both hands at the head of the player. */
    private void work(double part, int age) {
        mix(Part.HEAD, part, 4, 4, -4);
        mix(Part.BODY, part, 9, 0, 0);
        mix(Part.LEFT_ARM, part, -112 + 9 * Math.sin(age * 1.1), -12, 0);
        mix(Part.RIGHT_ARM, part, -84, 14, 0);
        mix(Part.RIGHT_FOREARM, part, -24, 0, 0);
    }

    void mix(Part part, double share, double x, double y, double z) {
        float[] joint = of(part);
        set(part, mix(joint[0], x, share), mix(joint[1], y, share), mix(joint[2], z, share));
    }

    /** How much of the tool is out of the pocket, from 0 to 1. */
    static double toolOut(Gesture gesture, int age) {
        return switch (gesture) {
            case WORK -> ramp(age, 9, 13);
            case STOW -> 1 - ramp(age, 8, 12);
            default -> 0;
        };
    }

    /** From 0 at one tick to 1 at another. */
    private static double ramp(int age, int from, int to) {
        return smooth(Math.clamp((age - from) / (double) (to - from), 0, 1));
    }

    private static double mix(double from, double to, double part) {
        return from + (to - from) * part;
    }

    static double smooth(double part) {
        return part * part * (3 - 2 * part);
    }

    /** @param yaw the way the whole mechanic is turned, as in the game */
    Placed place(Part part, float yaw) {
        Quaternionf root = new Quaternionf().rotationY((float) Math.toRadians(-yaw));
        if (part == Part.RIGHT_LEG || part == Part.LEFT_LEG) {
            Vector3f joint = new Vector3f((float) aside + (part == Part.RIGHT_LEG ? -2 : 2), 2 * (float) SHANK + (float) lift, (float) ahead);
            return new Placed(root.transform(joint).mul(PIXEL), root.mul(turn(part)));
        }
        if (part == Part.RIGHT_SHIN || part == Part.LEFT_SHIN) {
            return below(place(part == Part.RIGHT_SHIN ? Part.RIGHT_LEG : Part.LEFT_LEG, yaw), (float) SHANK, part);
        }
        Vector3f hip = root.transform(new Vector3f((float) aside, 2 * (float) SHANK + (float) lift, (float) ahead));
        Quaternionf body = root.mul(turn(Part.BODY));
        if (part == Part.BODY) {
            return new Placed(hip.mul(PIXEL), body);
        }
        if (part == Part.RIGHT_FOREARM || part == Part.LEFT_FOREARM) {
            return below(place(part == Part.RIGHT_FOREARM ? Part.RIGHT_ARM : Part.LEFT_ARM, yaw), ELBOW, part);
        }
        Vector3f joint = switch (part) {
            case RIGHT_ARM -> new Vector3f(-SIDE, SHOULDER, 0);
            case LEFT_ARM -> new Vector3f(SIDE, SHOULDER, 0);
            default -> new Vector3f(0, NECK, 0);
        };
        Vector3f at = body.transform(joint).add(hip).mul(PIXEL);
        return new Placed(at, body.mul(turn(part)));
    }

    /** Where a hand is, in pixels from its shoulder and as the body is turned. */
    Vector3f hand(boolean left) {
        Quaternionf upper = turn(left ? Part.LEFT_ARM : Part.RIGHT_ARM);
        Vector3f elbow = upper.transform(new Vector3f(0, -ELBOW, 0));
        return upper.mul(turn(left ? Part.LEFT_FOREARM : Part.RIGHT_FOREARM)).transform(new Vector3f(0, -HAND, 0)).add(elbow);
    }

    /** An elbow or a knee. */
    private Placed below(Placed upper, float pixels, Part part) {
        return new Placed(upper.turn().transform(new Vector3f(0, -pixels, 0)).mul(PIXEL).add(upper.at()),
                new Quaternionf(upper.turn()).mul(turn(part)));
    }

    /** The tool in the left hand: its picture is upright, the handle in the lower left corner. */
    Placed tool(float yaw, float scale) {
        Placed arm = place(Part.LEFT_FOREARM, yaw);
        Quaternionf turn = new Quaternionf(arm.turn()).rotateX((float) Math.toRadians(30)).rotateY((float) Math.toRadians(90));
        Vector3f hand = arm.turn().transform(new Vector3f(0.5f, -5.5f, 0)).mul(PIXEL);
        // From the grip to the middle of the picture; items are drawn from behind, so its left is +X.
        Vector3f grip = turn.transform(new Vector3f(-4, 4, 0)).mul(scale / 16);
        return new Placed(new Vector3f(arm.at()).add(hand).add(grip), turn);
    }

    private Quaternionf turn(Part part) {
        float[] joint = of(part);
        return new Quaternionf().rotationZYX((float) Math.toRadians(joint[2]), (float) Math.toRadians(joint[1]),
                (float) Math.toRadians(joint[0]));
    }
}
