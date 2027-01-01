package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.turn;

import derti.oculus.applications.npc.Mimic.Beat;
import derti.oculus.applications.npc.NpcPose.Build;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How Gerbi moves, a small stump: he has no neck, so all of him turns, his eyes wander, and his leaf comes a little
 * after everything else. He is light and short of temper: every phrase is a small hop and another way to scold, and
 * whatever he does he does a little too far. The joints are those of tools/Stump.java. Every tick once. No game classes.
 */
final class StumpPose {

    static final float PIXEL = Build.STUMP.scale / 16;
    /** The lower edge of the bark above the ground, in pixels. */
    private static final float LEG = 2;
    private static final float ARM_Y = 6.6f;
    private static final float ARM = 5;
    /** From his feet to his hands when they are up, in blocks. */
    static final float REACH = (LEG + ARM_Y + ARM - 0.5f) * PIXEL;
    /** Of the eyes, from the lower edge of the bark. */
    private static final float EYES = 4.5f;

    private static final float TIRED = 2.2f;
    /** Letters a phrase of his has at least: he speaks in short ones. */
    static final int PHRASE = 13;
    /** Degrees he may be turned or leaned with a head beside him, and how far that arm may be away from him. */
    private static final double BESIDE = 18;
    private static final double TUCKED = 12;

    /** With every phrase another way to scold: both arms as in {@link #ARMS}, then how he leans, turns and bends to a side. */
    private static final double[][] SCOLDS = {
            {80, 8, -16, 40, 7, -9, 4}, // a fist, the other one on the hip
            {36, 98, 36, 98, -8, 0, 0}, // what can one do
            {-28, 22, -28, 22, 15, 7, -5}, // right into the face
            {10, 18, 32, 90, 0, 15, 7}, // all of that over there
            {54, -22, 54, -22, -4, -13, 5},
            {64, 30, 8, 20, 4, 13, -7}};

    private static final int PITCH = 0;
    private static final int YAW = 1;
    private static final int ROLL = 2;
    private static final int LIFT = 3;
    /** Of each arm: to the front and up, and out to the side. The right one first. */
    private static final int ARMS = 4;
    private static final int LOOK_X = 8;
    private static final int LOOK_Y = 9;
    private static final int AXES = 10;
    /** Of the springs, and how softly their goals begin. The arms come after the body. */
    private static final double[] PULL = {0.2, 0.2, 0.18, 0.32, 0.2, 0.2, 0.17, 0.17, 0.5, 0.5};
    private static final double[] BRAKE = {0.44, 0.48, 0.42, 0.52, 0.42, 0.42, 0.4, 0.4, 0.95, 0.95};
    private static final double[] SOFT = {0.6, 0.6, 0.6, 0.8, 0.5, 0.5, 0.42, 0.42, 1, 1};

    /** What he does when nobody gives him anything else to do. */
    private enum Habit {
        /** Hops to the other foot; sighs; looks at his own leaf and blows at it; waits with his arms on his hips. */
        SHIFT(22), SIGH(48), LEAF(46), WAIT(54);

        private final int ticks;

        Habit(int ticks) {
            this.ticks = ticks;
        }
    }

    private final double[] at = new double[AXES];
    private final double[] speed = new double[AXES];
    private final double[] pulls = new double[AXES];
    private final double[] goal = new double[AXES];
    private final Random random;
    private Habit habit = Habit.SHIFT;
    private int habitAge = 1000;
    private int nextHabit = 40;
    /** The foot he stands on. */
    private int foot = 1;
    /** Of what he says: how much of it there is just now, the phrase, and ticks since it or the gesture began. */
    private double talks;
    private int phrase;
    private int fresh;
    private double leafPitch;
    private double leafRoll;
    private double leafPitching;
    private double leafRolling;
    private double phase;
    private double much;
    private double hangs;
    /** 1: a head is to his right, -1: to his left, 0: he has room. */
    private int beside;
    private boolean sits;
    private double sitting;
    private boolean shut;
    /** How far his lids are up, in pixels: he is too tired to open his eyes wholly. */
    private double lids = TIRED;
    private long time;

    /** @param seed so two of them do not blink together */
    StumpPose(long seed) {
        time = Math.floorMod(seed, 1000);
        random = new Random(seed);
    }

    /** @param phase of his steps, from 0 to 1 @param much 0 stands, 1 walks */
    void walk(double phase, double much) {
        this.phase = phase;
        this.much = much;
    }

    /** @param much 1: he hangs on his hands */
    void hang(double much) {
        hangs = much;
    }

    /** @param side of the shoulder he is on, 1: the left one; 0: none @param sits his legs hang over the edge */
    void beside(int side, boolean sits) {
        beside = side;
        this.sits = sits;
    }

    /** @param yaw where he looks, relative to himself; positive is to his right @param pitch positive is down */
    void tick(Gesture gesture, int age, boolean sees, double yaw, double pitch) {
        tick(gesture, age, sees, yaw, pitch, Beat.SILENT);
    }

    /** @param beat where he is in his words */
    void tick(Gesture gesture, int age, boolean sees, double yaw, double pitch, Beat beat) {
        time++;
        double breath = Math.sin(time * 0.09);
        talks = beat.wordless() && gesture != Gesture.STAND && gesture != Gesture.SLEEP ? 1 : beat.talks();
        phrase = Math.floorMod(beat.number(), SCOLDS.length);
        fresh = Math.min(age, beat.since());
        int other = phrase % 2 == 0 ? 1 : -1;
        double stress = pulse(fresh, 2, 9) * talks;
        // What he holds while he speaks he holds only half when he is silent.
        double hold = gesture.ticks == 0 ? ramp(age, 0, 5) * (0.45 + 0.55 * talks) : ramp(age, 0, 6) * (1 - ramp(age, gesture.ticks - 8, gesture.ticks));
        set(3 + 1.5 * breath, 0, 1.2 * Math.sin(time * 0.05), 0, 4 + 3 * breath, 14, 4 - 3 * breath, 14);
        goal[LOOK_X] = sees ? Math.clamp(yaw / 40, -1, 1) : Math.tanh(3 * Math.sin(time * 0.031)) * 0.8;
        goal[LOOK_Y] = sees ? Math.clamp(-pitch / 35, -1, 1) : 0.4 * Math.sin(time * 0.017);
        double open = switch (gesture) {
            case START -> 3.6;
            case PEER, LOOM, SCORN, BOB, REFUSE, THREAT, WITHDRAW, CROSSED -> 1.5;
            case LAUGH, GLAD -> 1.1;
            default -> TIRED;
        };
        shut = (time % 97 < 4 || time % 233 < 3) && gesture != Gesture.START;
        if (gesture == Gesture.STAND && much < 0.1 && hangs < 0.1) {
            open = idles(open);
        }
        switch (gesture) {
            case STAND, STOW, WORK -> { }
            case OPEN, UNVEIL, OFFER -> { // together first, and then apart
                double out = ramp(age, 3, 10);
                blend(hold, 5 - 11 * out, 4 * other, 4 * other, 0, 58 - 22 * out + 8 * stress, -16 + 92 * out, 58 - 22 * out + 8 * stress, -16 + 92 * out);
            }
            case SHRUG -> {
                double up = ramp(fresh, 0, 4) * (1 - 0.6 * ramp(fresh, 13, 24));
                blend(hold, -3 * up, 0, 13 * other * up, 0.8 * up, 24, 30 + 66 * up, 24, 30 + 66 * up);
            }
            case POINT, TOSS, STRIKE -> { // behind him first
                double out = ramp(age, 4, 10);
                blend(hold, -5 + 13 * out, 8 - 16 * out, 0, 0, -30 + 116 * out + 16 * (age < 16 ? 0 : stress), 6, 0, 24);
            }
            case CHEST, THINK, VIAL, TILT -> blend(hold, 0, 0, 9 * other, 0, 70 + 9 * stress, -18, 4, 16);
            case REFUSE, THREAT, WITHDRAW -> { // all of him says no, for he has no neck
                double shakes = Math.exp(-fresh / 15.0) * (gesture.ticks > 0 ? 1 : talks);
                blend(hold, 2, 24 * Math.sin(fresh * 0.55) * shakes, 4 * other, 0, 40, 34 + 10 * shakes, 40, 34 + 10 * shakes);
            }
            case CROSSED, WRAP, SOOTHE -> blend(hold, -5, 13 * other, 3 * other, 0, 52 + 5 * stress, -26, 52 + 5 * stress, -26);
            case HUSH, CONFIDE -> blend(hold, 15, 5 * other, 7, 0, 105, -26, 10, 14);
            case PEER, LOOM, SCORN, BOB -> blend(hold, 17, 5 * other, 8 * other, 0, -26, 20, -26, 20);
            case TURN -> blend(hold, 6, -52, 0, 0, 0, 10, 0, 10);
            case LAUGH, GLAD -> {
                double shakes = gesture.ticks > 0 ? 1 : 1 - 0.7 * ramp(age, 24, 44);
                blend(hold, -9 + 7 * shakes * Math.sin(age * 0.95), 0, 5 * shakes * Math.sin(age * 0.48), 1.1 * shakes * Math.abs(Math.sin(age * 0.48)), 30, 50, 30, 50);
            }
            case NERVOUS -> {
                double wave = Math.sin(age * 0.5);
                blend(hold, 3, 2.5 * Math.sin(age * 1.5), 3 * other, 0, 48 + 7 * wave, -16, 48 - 7 * wave, -16);
                goal[LOOK_X] = Math.tanh(4 * Math.sin(age * 0.23));
            }
            case WAVE, GOODBYE -> blend(hold, -3, 0, 5, 0, 0, 150 + 22 * Math.sin(age * 0.6), 6, 18);
            case NOD, KNOCK, BOW -> blend(hold, 17 * Math.pow(Math.sin(age * 0.35), 2), 0, 0, 0, 6, 18, 6, 18);
            case START -> {
                double fright = pulse(age, 0, 12);
                blend(ramp(age, 0, 2) * (1 - ramp(age, 16, 28)), -9, 0, 0, 5 * fright, 20, 120, 20, 120);
            }
            case STRETCH, GROAN -> {
                blend(hold, -11 + 1.5 * Math.sin(age * 0.8), 0, 0, 0.5, 0, 158, 0, 158);
                shut |= hold > 0.6;
            }
            case SCRATCH, RUFFLE -> blend(hold, 0, 0, -8, 0, 0, 150 + 12 * Math.sin(age * 1.2), 4, 14);
            case LOOK_AROUND, SWIVEL -> {
                double turn = Math.sin(age / (double) Math.max(1, gesture.ticks) * Math.PI * 2);
                blend(hold, 0, 46 * turn, 0, 0, 4, 18, 4, 18);
                goal[LOOK_X] = -turn;
            }
            case HANDS -> blend(hold, 6, 0, 0, 0, 62 + 12 * Math.sin(age * 0.85), -20, 62 - 12 * Math.sin(age * 0.85), -20);
            case PONDER -> blend(hold, 0, 0, 7 * Math.sin(age * 0.13), 0, 56, -26, 56, -26);
            case SLEEP -> {
                double deep = ramp(age, 0, 40);
                blend(deep, 9 + 3 * breath, 0, 5, -0.6, 6, 6, 6, 6);
                shut |= age > 26;
            }
            default -> scold();
        }
        if (talks > 0.01 && hangs < 0.5 && gesture != Gesture.START && gesture != Gesture.STRETCH) { // down a little and up: so every phrase begins
            goal[LIFT] += talks * (0.95 * pulse(fresh, 3, 8) - 0.45 * pulse(fresh, 0, 5));
            goal[PITCH] += talks * 7 * pulse(fresh, 7, 9);
            goal[ROLL] += 3 * other * talks;
        }
        if (hangs > 0) {
            blend(hangs, -2, 0, 0, 0, 0, 176, 0, 176);
        }
        keepOut(goal);
        sitting += ((sits ? 1 : 0) - sitting) * 0.5;
        double before = at[LIFT];
        double bobs = much * Math.abs(Math.sin(phase * Math.PI * 2));
        goal[PITCH] += 9 * much;
        goal[ROLL] += 9 * much * Math.sin(phase * Math.PI * 2);
        lids += ((shut ? 0 : open) - lids) * 0.7;
        double firm = Math.clamp(hangs * 2 - 0.4, 0, 1); // his hands must not lose what they hold on to
        for (int i = 0; i < AXES; i++) {
            pulls[i] += (goal[i] - pulls[i]) * (SOFT[i] + (1 - SOFT[i]) * firm);
            speed[i] += (pulls[i] - at[i]) * (PULL[i] + (0.5 - PULL[i]) * firm) - speed[i] * (BRAKE[i] + (0.9 - BRAKE[i]) * firm);
            at[i] += speed[i];
        }
        at[LIFT] = Math.max(at[LIFT], -0.8);
        keepOut(at);
        // The leaf is on a spring: it goes where he goes, only later.
        double droops = gesture == Gesture.SLEEP ? 26 : 0;
        leafPitching += (-at[PITCH] * 0.9 - (at[LIFT] - before) * 9 - 14 * bobs + 3 * breath + droops - 46 * hangs - leafPitch) * 0.22 - leafPitching * 0.24;
        leafPitch += leafPitching;
        leafRolling += (-at[ROLL] * 1.1 + 4 * Math.sin(time * 0.06) - leafRoll) * 0.22 - leafRolling * 0.24;
        leafRoll += leafRolling;
    }

    /** Nothing of him may get into the head beside him, not even when he swings. */
    private void keepOut(double[] all) {
        if (beside != 0) {
            all[ROLL] = beside * Math.min(beside * all[ROLL], 0);
            all[YAW] = Math.clamp(all[YAW], -BESIDE, BESIDE);
            int near = ARMS + (beside > 0 ? 1 : 3);
            all[near] = Math.min(all[near], TUCKED);
        }
    }

    /** What an ordinary sentence of his looks like. */
    private void scold() {
        double[] how = SCOLDS[phrase];
        double jabs = 20 * (pulse(fresh, 4, 7) + 0.8 * pulse(fresh, 11, 7));
        blend(talks, how[4], how[5], how[6], 0, how[0] + (how[0] > 50 ? jabs : 0.4 * jabs), how[1], how[2] + (how[2] > 30 ? 0.5 * jabs : 0), how[3]);
    }

    /** He cannot stand still, but he takes his time for it. @return how far his lids are up */
    private double idles(double open) {
        habitAge++;
        if (--nextHabit <= 0 && talks < 0.01) {
            habit = random.nextInt(5) < 2 ? Habit.SHIFT : Habit.values()[1 + random.nextInt(3)];
            habitAge = 0;
            nextHabit = habit.ticks + 24 + random.nextInt(70);
            foot = habit == Habit.SHIFT ? -foot : foot;
        }
        double quiet = 1 - talks;
        goal[ROLL] += 3.5 * foot * quiet;
        goal[YAW] += 7 * foot * quiet;
        double part = ramp(habitAge, 0, 8) * (1 - ramp(habitAge, habit.ticks - 12, habit.ticks)) * quiet;
        switch (habit) {
            case SHIFT -> goal[LIFT] += quiet * (1.1 * pulse(habitAge, 4, 9) - 0.5 * pulse(habitAge, 0, 6) - 0.4 * pulse(habitAge, 11, 7));
            case SIGH -> {
                double in = pulse(habitAge, 0, 18) * quiet; // all of him goes up, and then everything hangs
                double out = ramp(habitAge, 14, 24) * part;
                blend(out, 11, 0, goal[ROLL], -0.5, 9, 7, 9, 7);
                goal[LIFT] += 0.5 * in;
                goal[PITCH] -= 5 * in;
                return open - 0.9 * out;
            }
            case LEAF -> {
                blend(part, -12, 8, -5, 0, -8, 12, -8, 12);
                goal[LOOK_X] += (-0.6 - goal[LOOK_X]) * part;
                goal[LOOK_Y] += (1 - goal[LOOK_Y]) * part;
                if (habitAge == 24) {
                    leafPitching -= 9 * quiet;
                }
                return open + 0.7 * part;
            }
            case WAIT -> {
                blend(part, -3, goal[YAW], goal[ROLL], 0, -20, 42, -20, 42);
                goal[LIFT] += 0.35 * part * Math.pow(Math.max(0, Math.sin(habitAge * 0.55)), 3);
            }
        }
        return open;
    }

    private void set(double... goals) {
        System.arraycopy(goals, 0, goal, 0, goals.length);
    }

    private void blend(double part, double... goals) {
        for (int i = 0; i < goals.length; i++) {
            goal[i] += (goals[i] - goal[i]) * part;
        }
    }

    /** All his parts, in blocks from the ground under him. @param yaw as the game counts it */
    Map<Part, Placed> place(float yaw) {
        return place(new Vector3f(), new Quaternionf().rotationY((float) Math.toRadians(-yaw)));
    }

    /** @param feet what he stands on may be a wall: then {@code root} turns his feet to it */
    Map<Part, Placed> place(Vector3f feet, Quaternionf root) {
        Map<Part, Placed> parts = new EnumMap<>(Part.class);
        double hops = much * 1.1 * Math.abs(Math.sin(phase * Math.PI * 2));
        Quaternionf body = turn(at[PITCH], -at[YAW], at[ROLL]);
        Vector3f base = new Vector3f(0, (float) (LEG - 1.6 * sitting + at[LIFT] + hops), 0);
        put(parts, Part.BODY, feet, root, base, body);
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? -1 : 1;
            Vector3f shoulder = body.transform(new Vector3f(side * 4.9f, ARM_Y, 0)).add(base);
            put(parts, i == 0 ? Part.RIGHT_ARM : Part.LEFT_ARM, feet, root, shoulder,
                    new Quaternionf(body).mul(turn(-at[ARMS + 2 * i], 0, side * at[ARMS + 2 * i + 1])));
            double step = Math.sin((phase + i * 0.5) * Math.PI * 2);
            double dangles = hangs * 16 * Math.sin(time * 0.2 + i * 2);
            Vector3f hip = body.transform(new Vector3f(side * 2.3f, 0.2f, 0)).add(base);
            hip.y += (float) (0.7 * much * Math.max(0, Math.cos((phase + i * 0.5) * Math.PI * 2)));
            put(parts, i == 0 ? Part.RIGHT_LEG : Part.LEFT_LEG, feet, root, hip, turn(48 * much * step + dangles - sitting * (62 + 20 * Math.sin(time * 0.31 + i * 2.4)), 0, 0));
        }
        Vector3f eyes = body.transform(new Vector3f((float) (-0.55 * at[LOOK_X]), (float) (EYES + 0.5 * at[LOOK_Y]), 4.75f)).add(base);
        put(parts, Part.PUPILS, feet, root, eyes, body);
        // Open lids are his brows.
        put(parts, Part.LIDS, feet, root, body.transform(new Vector3f(0, (float) (EYES + lids), 4.9f)).add(base), body);
        put(parts, Part.LEAF, feet, root, body.transform(new Vector3f(1.6f, 11, -1.8f)).add(base), new Quaternionf(body).mul(turn(leafPitch, 0, leafRoll)));
        return parts;
    }

    private static void put(Map<Part, Placed> parts, Part part, Vector3f feet, Quaternionf root, Vector3f pixels, Quaternionf turn) {
        parts.put(part, new Placed(root.transform(new Vector3f(pixels).mul(PIXEL)).add(feet), new Quaternionf(root).mul(turn)));
    }
}
