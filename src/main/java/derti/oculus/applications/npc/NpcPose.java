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
        /** Only the merchant has them: they hang from his shoulders and from the crook in his right hand. */
        CLOAK, VIAL_TIP, VIAL_RING;

        /** Everybody has these. */
        static final List<Part> USUAL = List.of(values()).subList(0, 10);

        /** Name of the item model in the folder of a skin. */
        String model() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** How somebody is made. Sizes are in pixels of his model; joints of the merchant are repeated in tools/Merchant.java. */
    enum Build {
        /** A player is drawn a little smaller than 16 pixels per block. */
        HUMAN(SCALE, 6, 10, 5, 12, 4, 6, 1.62, 1.62, 0.9f, 1.95f, Part.USUAL, TalkCamera.Frame.HUMAN),
        /** Four blocks up to the tips of his horns. */
        MERCHANT(1.35f * SCALE, 10, 16, 5.4f, 18, 9, 11, 3.28, 2.5, 1.3f, 3.8f, List.of(Part.values()),
                new TalkCamera.Frame(2.8, 2.5, 0.75, 1.6, 3.4, 2.1, 2.6, 2.45, 1.75, -0.16));

        /** The cloak is longer than a model may be, so its model is smaller by this. */
        private static final float CLOAK = 1.5f;

        /** The model compared with one that has 16 pixels in a block. */
        final float scale;
        /** From the hip to the knee, and from the knee to the sole. */
        private final float thigh;
        /** From the hips up to the shoulders and to the neck, from the middle to a shoulder, from a shoulder to the elbow
         * and from there to the hand. */
        private final float shoulder;
        private final float side;
        private final float neck;
        private final float elbow;
        private final float hand;
        /** Height of the eyes when he stands and while he talks, and of the box that catches clicks, in blocks. */
        final double eyes;
        final double talking;
        final float width;
        final float height;
        final List<Part> parts;
        final TalkCamera.Frame frame;

        Build(float scale, float thigh, float shoulder, float side, float neck, float elbow, float hand, double eyes, double talking,
              float width, float height, List<Part> parts, TalkCamera.Frame frame) {
            this.scale = scale;
            this.thigh = thigh;
            this.shoulder = shoulder;
            this.side = side;
            this.neck = neck;
            this.elbow = elbow;
            this.hand = hand;
            this.eyes = eyes;
            this.talking = talking;
            this.width = width;
            this.height = height;
            this.parts = parts;
            this.frame = frame;
        }

        private float pixel() {
            return scale / 16;
        }

        float scale(Part part) {
            return part == Part.CLOAK ? scale * CLOAK : scale;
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
        /** Only the merchant does these; anybody else does something like it. Hangs over the player; a mocking bow; the
         * head to one side like a bird; looks at a vial against the light; knocks with the crook; wraps himself in the
         * cloak; throws it open. */
        LOOM(PEER), BOW(66, true, CHEST), TILT(84, true, THINK), VIAL(120, THINK), KNOCK(48, NOD), WRAP(110, CROSSED), UNVEIL(OPEN);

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
            return human == null || build == Build.MERCHANT ? this : human;
        }
    }

    /** @param at in blocks from the feet */
    record Placed(Vector3f at, Quaternionf turn) {
    }

    /** A player is drawn a little smaller than 16 pixels per block. */
    static final float SCALE = 0.9375f;
    private static final float PIXEL = SCALE / 16;
    /** Part of the way to the wanted pose that is made in one tick. */
    private static final float EASE = 0.4f;
    /** Ticks after which the tool is out of the pocket and at work. */
    static final int TOOL_READY = 22;

    /** How far the elbow is bent when the arm just hangs. */
    private static final double RELAXED = 7;
    /** Ticks between two moments when he almost falls. */
    private static final int NAP = 170;

    private final Build build;
    private final float[][] angles = new float[Part.values().length][3];
    /** The hips are out of their place while he walks, in pixels: to his left and up. */
    private double aside;
    private double lift;
    /** Degrees the lower end of a cloak is farther back than it would hang, and ticks for what sways. */
    private double blown;
    private long time;

    NpcPose() {
        this(Build.HUMAN);
    }

    NpcPose(Build build) {
        this.build = build;
    }

    private NpcPose copy() {
        NpcPose pose = new NpcPose(build);
        for (int part = 0; part < angles.length; part++) {
            pose.angles[part] = angles[part].clone();
        }
        pose.time = time;
        return pose;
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

    private void add(Part part, double x, double y, double z) {
        float[] joint = of(part);
        joint[0] += (float) x;
        joint[1] += (float) y;
        joint[2] += (float) z;
    }

    /** Moves towards another pose; that is why any gesture may be interrupted at any moment. */
    void approach(NpcPose wanted) {
        time = wanted.time;
        blown += (wanted.blown - blown) * EASE;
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
    static NpcPose of(Gesture gesture, int age, long time, float yaw, float pitch) {
        NpcPose pose = new NpcPose();
        pose.time = time;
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
            case LOOM -> {
                double jerk = Math.tanh(4 * Math.sin(age * 0.06)); // the head changes its side all at once
                pose.blown = 4;
                pose.add(Part.BODY, 20 + 2 * Math.sin(age * 0.08), 6 * Math.sin(age * 0.05), 0);
                pose.add(Part.HEAD, -12, 5 * jerk, 17 * jerk);
                pose.right(14, 0, 24 + 3 * breath, 34, 0);
                pose.left(14, 0, 24 + 3 * breath, 34, 0);
            }
            case BOW -> {
                pose.blown = 10 * hold;
                pose.add(Part.BODY, 30 * hold, 0, 0);
                pose.set(Part.HEAD, mix(pitch, 12 - 34 * ramp(age, 28, 42), hold), mix(-yaw, 0, hold), 9 * hold);
                pose.arms(hold, 26, -10, 52, 18, 0, -30, 14, 8, 96, 50);
            }
            case TILT -> {
                double side = ramp(age, 6, 10) - 2 * ramp(age, 34, 38) + ramp(age, 62, 66);
                pose.add(Part.HEAD, 5 * hold, 9 * side, 26 * side);
                pose.add(Part.BODY, 5 * hold, -5 * side, 0);
            }
            case VIAL -> {
                double turn = Math.sin(age * 0.09);
                pose.set(Part.HEAD, mix(pitch, -7, hold), mix(-yaw, -20, hold), (9 + 6 * turn) * hold);
                pose.add(Part.BODY, -3 * hold, -8 * hold, 0);
                pose.arms(hold, -58, 4, 20 + 3 * turn, 34, 0, -48, 24, 0, 66 + 6 * turn, 30);
            }
            case KNOCK -> {
                double beat = Math.pow(Math.max(0, Math.sin((age - 8) * 0.42)), 0.6) * hold;
                pose.add(Part.BODY, 4 * hold - 3 * beat, 0, 0);
                pose.add(Part.HEAD, 3 * hold - 5 * beat, 0, 0);
                pose.arms(hold, -22 - 30 * beat, 0, 12, 42 + 26 * beat, 0, 6, 0, 8, 16, 0);
            }
            case WRAP -> {
                pose.blown = -3 * hold;
                pose.add(Part.BODY, 8 * hold + breath, 0, 0);
                pose.add(Part.HEAD, 7 * hold, 16 * hold * Math.sin(progress * Math.PI * 2), 0);
                pose.arms(hold, -22, 16, 0, 62, 56, -30, 20, 0, 74, 62);
            }
            case UNVEIL -> {
                double open = ramp(age, 0, 9);
                pose.blown = 14 * open + 2 * breath;
                pose.add(Part.BODY, -9 * open, 0, 2 * Math.sin(age * 0.07));
                pose.add(Part.HEAD, 4 * open, 0, 5 * Math.sin(age * 0.1));
                pose.right(-14 - 3 * breath, 0, 68 * open + 4, 22, 0);
                pose.left(-14 + 3 * breath, 0, 68 * open + 4, 22, 0);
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
        pose.blown = (5 + 9 * Math.clamp((speed - 1.5) / 4, 0, 1) + 2 * Math.sin(phase * Math.PI * 4)) * much;
        double fast = Math.clamp((speed - 1.5) / 4, 0, 1);
        double swing = Math.cos(phase * Math.PI * 2);
        double right = forward(phase, speed);
        double left = forward((phase + 0.5) % 1, speed);
        pose.lift = (Math.max(height(right), height(left)) - 2 * SHANK) * build.thigh / SHANK * much; // whichever leg reaches lower carries him
        pose.aside = -0.45 * Math.sin(phase * Math.PI * 2) * much;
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

    /** How the thighs and the shin behind him are turned when he kneels. */
    private static final double FRONT_THIGH = -83;
    private static final double BACK_THIGH = 6;
    private static final double BACK_SHIN = 81;

    /**
     * This pose on the right knee, bent to somebody, but with the chin up. What his hands do stays.
     *
     * @param much  0 stands, 1 kneels
     * @param rests whether his left hand may lie on the other knee
     */
    NpcPose kneeling(double much, boolean rests) {
        NpcPose pose = copy();
        pose.lift = -build.thigh * (1 - Math.cos(Math.toRadians(FRONT_THIGH))) * much;
        pose.blown = blown + 3 * much;
        pose.mix(Part.LEFT_LEG, much, FRONT_THIGH, -4, 0);
        pose.mix(Part.LEFT_SHIN, much, -FRONT_THIGH, 0, 0);
        pose.mix(Part.RIGHT_LEG, much, BACK_THIGH, 4, 0);
        pose.mix(Part.RIGHT_SHIN, much, BACK_SHIN, 0, 0);
        pose.of(Part.BODY)[0] *= (float) (1 - 0.6 * much); // he is bent already
        pose.add(Part.BODY, 17 * much, 0, 0);
        pose.add(Part.HEAD, -15 * much, 0, 0);
        if (rests) {
            pose.mix(Part.LEFT_ARM, much, -8, 0, 3);
            pose.mix(Part.LEFT_FOREARM, much, -50, 0, 0);
            pose.mix(Part.RIGHT_ARM, much, -40, 0, -12);
            pose.mix(Part.RIGHT_FOREARM, much, -26, 0, 0);
        }
        return pose;
    }

    /** How far a foot is in front of the hip. */
    private static double forward(double phase, double speed) {
        double ground = ground(speed);
        double step = step(speed);
        return phase < ground ? step / 2 - step * phase / ground : -step / 2 + step * smooth((phase - ground) / (1 - ground));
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
    private void arms(double part, double rx, double rin, double rout, double rbend, double racross,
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
    private void crossed(double part, double lift) {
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

    private void mix(Part part, double share, double x, double y, double z) {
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
        float pixel = build.pixel();
        Quaternionf root = new Quaternionf().rotationY((float) Math.toRadians(-yaw));
        if (part == Part.RIGHT_LEG || part == Part.LEFT_LEG) {
            Vector3f joint = new Vector3f((float) aside + (part == Part.RIGHT_LEG ? -2 : 2), 2 * build.thigh + (float) lift, 0);
            return new Placed(root.transform(joint).mul(pixel), root.mul(turn(part)));
        }
        if (part == Part.VIAL_TIP || part == Part.VIAL_RING) { // straight down, whatever the hand does
            Placed hand = place(Part.RIGHT_FOREARM, yaw);
            Vector3f end = part == Part.VIAL_TIP ? new Vector3f(-7, -10.2f, 14.6f) : new Vector3f(-3.3f, -9, 8.1f);
            double phase = time * 0.07 + (part == Part.VIAL_TIP ? 0 : 1.3);
            return new Placed(hand.turn().transform(end).mul(pixel).add(hand.at()),
                    root.rotateX((float) (0.06 * Math.sin(phase))).rotateZ((float) (0.05 * Math.sin(phase * 0.8 + 2))));
        }
        if (part == Part.RIGHT_SHIN || part == Part.LEFT_SHIN) {
            return below(place(part == Part.RIGHT_SHIN ? Part.RIGHT_LEG : Part.LEFT_LEG, yaw), build.thigh, part);
        }
        Vector3f hip = root.transform(new Vector3f((float) aside, 2 * build.thigh + (float) lift, 0));
        Quaternionf body = root.mul(turn(Part.BODY));
        if (part == Part.BODY) {
            return new Placed(hip.mul(pixel), body);
        }
        if (part == Part.CLOAK) { // lies on his back when he is bent and hangs free when he leans back
            double free = Math.max(0, -of(Part.BODY)[0]) * 0.85 + blown + 1.2 * Math.sin(time * 0.05);
            Vector3f at = body.transform(new Vector3f(0, build.shoulder + 0.5f, -2.4f)).add(hip).mul(pixel);
            return new Placed(at, body.rotateX((float) Math.toRadians(free)));
        }
        if (part == Part.RIGHT_FOREARM || part == Part.LEFT_FOREARM) {
            boolean right = part == Part.RIGHT_FOREARM;
            Placed upper = place(right ? Part.RIGHT_ARM : Part.LEFT_ARM, yaw);
            if (build == Build.HUMAN) {
                return below(upper, build.elbow, part);
            }
            return new Placed(upper.turn().transform(new Vector3f(0, -build.elbow, 0)).mul(pixel).add(upper.at()),
                    body.mul(reach(right)[1]));
        }
        Vector3f joint = switch (part) {
            case RIGHT_ARM -> new Vector3f(-build.side, build.shoulder, 0);
            case LEFT_ARM -> new Vector3f(build.side, build.shoulder, 0);
            default -> new Vector3f(0, build.neck, 0);
        };
        Vector3f at = body.transform(joint).add(hip).mul(pixel);
        return new Placed(at, body.mul(part == Part.HEAD || build == Build.HUMAN ? turn(part) : reach(part == Part.RIGHT_ARM)[0]));
    }

    /**
     * All gestures are made for arms of a player. Longer ones would go past the face or into the body with the same
     * angles, so here the hand comes to where it would be, only the farther away the more the arm is stretched, and
     * the elbow finds its place.
     *
     * @return how the upper arm and the forearm are turned, both from the body
     */
    private Quaternionf[] reach(boolean right) {
        Quaternionf upper = turn(right ? Part.RIGHT_ARM : Part.LEFT_ARM);
        Quaternionf fore = new Quaternionf(upper).mul(turn(right ? Part.RIGHT_FOREARM : Part.LEFT_FOREARM));
        Vector3f down = upper.transform(new Vector3f(0, -1, 0));
        Vector3f along = fore.transform(new Vector3f(0, -1, 0));
        Vector3f hand = new Vector3f(down).mul(Build.HUMAN.elbow).add(new Vector3f(along).mul(Build.HUMAN.hand));
        float whole = build.elbow + build.hand;
        float far = whole * (float) Math.pow(hand.length() / (Build.HUMAN.elbow + Build.HUMAN.hand), 1.6);
        far = Math.clamp(far, Math.abs(build.hand - build.elbow) + 0.5f, whole - 0.01f);
        hand.normalize();
        Vector3f out = new Vector3f(down).sub(new Vector3f(hand).mul(down.dot(hand)));
        if (out.length() < 0.01f) { // a straight arm: the elbow is behind
            out = upper.transform(new Vector3f(0, 0, -1));
        }
        out.normalize();
        float cosine = Math.clamp((build.elbow * build.elbow + far * far - build.hand * build.hand) / (2 * build.elbow * far), -1, 1);
        Vector3f elbow = new Vector3f(hand).mul(cosine).add(out.mul((float) Math.sqrt(1 - cosine * cosine)));
        Vector3f rest = new Vector3f(hand).mul(far).sub(new Vector3f(elbow).mul(build.elbow)).normalize();
        return new Quaternionf[] {new Quaternionf().rotationTo(down, elbow).mul(upper), new Quaternionf().rotationTo(along, rest).mul(fore)};
    }

    /** An elbow or a knee. */
    private Placed below(Placed upper, float pixels, Part part) {
        return new Placed(upper.turn().transform(new Vector3f(0, -pixels, 0)).mul(build.pixel()).add(upper.at()),
                new Quaternionf(upper.turn()).mul(turn(part)));
    }

    /** The tool in the left hand: its picture is upright, the handle in the lower left corner. */
    Placed tool(float yaw, float scale) {
        Placed arm = place(Part.LEFT_FOREARM, yaw);
        Quaternionf turn = new Quaternionf(arm.turn()).rotateX((float) Math.toRadians(30)).rotateY((float) Math.toRadians(90));
        Vector3f hand = arm.turn().transform(new Vector3f(0.5f, -5.5f, 0)).mul(build.pixel());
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
