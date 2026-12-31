package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.turn;

import derti.oculus.applications.npc.NpcPose.Build;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.EnumMap;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How Gerbi moves, a small stump: he has no neck, so all of him turns, his eyes wander, and his leaf comes a little
 * after everything else. The joints are those of tools/Stump.java. Every tick once. No game classes.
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

    private static final int PITCH = 0;
    private static final int YAW = 1;
    private static final int ROLL = 2;
    private static final int LIFT = 3;
    /** Of each arm: to the front and up, and out to the side. The right one first. */
    private static final int ARMS = 4;
    private static final int LOOK_X = 8;
    private static final int LOOK_Y = 9;
    private static final int AXES = 10;

    private final double[] at = new double[AXES];
    private final double[] goal = new double[AXES];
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
        time++;
        double breath = Math.sin(time * 0.09);
        double wave = jerk(Math.sin(age * 0.4));
        double hold = gesture.ticks == 0 ? ramp(age, 0, 5) : ramp(age, 0, 6) * (1 - ramp(age, gesture.ticks - 8, gesture.ticks));
        set(3 + 1.5 * breath, 0, 1.2 * Math.sin(time * 0.05), 0, 4 + 3 * breath, 14, 4 - 3 * breath, 14);
        goal[LOOK_X] = sees ? Math.clamp(yaw / 40, -1, 1) : Math.tanh(3 * Math.sin(time * 0.031)) * 0.8;
        goal[LOOK_Y] = sees ? Math.clamp(-pitch / 35, -1, 1) : 0.4 * Math.sin(time * 0.017);
        double open = switch (gesture) {
            case START -> 3.6;
            case PEER, LOOM, SCORN, BOB, REFUSE, THREAT, WITHDRAW, CROSSED -> 1.5;
            case LAUGH, GLAD -> 1.1;
            default -> TIRED;
        };
        if (gesture == Gesture.STAND && much < 0.1 && hangs < 0.1 && time % 67 < 8) { // he cannot sit still
            int which = time / 67 % 2 == 0 ? 1 : -1;
            goal[YAW] += 17 * which;
            goal[ROLL] += 6 * which;
            goal[LIFT] += time % 67 < 3 ? 0.9 : 0;
        }
        shut = (time % 97 < 4 || time % 233 < 3) && gesture != Gesture.START;
        switch (gesture) {
            case STAND, STOW, WORK -> { }
            case OPEN, UNVEIL, OFFER -> blend(hold, -6, 0, 3 * wave, 0, 35 + 10 * wave, 75, 35 - 10 * wave, 75);
            case SHRUG -> blend(hold, 0, 0, 12, 0.6, 20, 80 + 12 * wave, 20, 80 + 12 * wave);
            case POINT, TOSS, STRIKE -> blend(hold, 7, -8, 0, 0, 86 + 9 * wave, 6, 0, 24);
            case CHEST, THINK, VIAL, TILT -> blend(hold, 0, 0, 9 + 2 * wave, 0, 70, -18, 4, 16);
            case REFUSE, THREAT, WITHDRAW -> blend(hold, 0, 20 * Math.sin(age * 0.6), 0, 0, 40, 34, 40, 34);
            case CROSSED, WRAP, SOOTHE -> blend(hold, -4, 14, 0, 0, 52, -26, 52, -26);
            case HUSH, CONFIDE -> blend(hold, 15, 0, 7, 0, 105, -26, 10, 14);
            case PEER, LOOM, SCORN, BOB -> blend(hold, 17, 0, 7 * wave, 0, -26, 20, -26, 20);
            case TURN -> blend(hold, 6, -52, 0, 0, 0, 10, 0, 10);
            case LAUGH, GLAD -> blend(hold, -9 + 5 * Math.sin(age * 1.1), 0, 0, 0.8 * Math.abs(Math.sin(age * 0.55)), 30, 50, 30, 50);
            case NERVOUS -> {
                blend(hold, 3, 3 * Math.sin(age * 1.7), 0, 0, 48 + 6 * wave, -16, 48 - 6 * wave, -16);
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
            case PONDER -> blend(hold, 0, 0, 6 * wave, 0, 56, -26, 56, -26);
            case SLEEP -> {
                double deep = ramp(age, 0, 40);
                blend(deep, 9 + 3 * breath, 0, 5, -0.6, 6, 6, 6, 6);
                shut |= age > 26;
            }
            default -> blend(hold, 2 + 6 * jerk(Math.sin(age * 0.46)), 9 * jerk(Math.sin(age * 0.17)), 6 * jerk(Math.sin(age * 0.27)), // he scolds
                    0.7 * Math.max(0, jerk(Math.sin(age * 0.46))), 36 + 32 * wave, 26, 32 + 32 * jerk(Math.sin(age * 0.33 + 2)), 26);
        }
        if (hangs > 0) {
            blend(hangs, -2, 0, 0, 0, 0, 176, 0, 176);
        }
        if (beside != 0) { // nothing of him may get into the head
            goal[ROLL] = beside * Math.min(beside * goal[ROLL], 0);
            goal[YAW] = Math.clamp(goal[YAW], -18, 18);
            int near = ARMS + (beside > 0 ? 1 : 3);
            goal[near] = Math.min(goal[near], 12);
        }
        sitting += ((sits ? 1 : 0) - sitting) * 0.5;
        double before = at[LIFT];
        double bobs = much * Math.abs(Math.sin(phase * Math.PI * 2));
        goal[PITCH] += 9 * much;
        goal[ROLL] += 9 * much * Math.sin(phase * Math.PI * 2);
        lids += ((shut ? 0 : open) - lids) * 0.7;
        for (int i = 0; i < AXES; i++) {
            at[i] += (goal[i] - at[i]) * (i == LIFT || hangs > 0.5 ? 0.75 : 0.58);
        }
        // The leaf is on a spring: it goes where he goes, only later.
        double droops = gesture == Gesture.SLEEP ? 26 : 0;
        leafPitching += (-at[PITCH] * 0.9 - (at[LIFT] - before) * 9 - 14 * bobs + 3 * breath + droops - 46 * hangs - leafPitch) * 0.22 - leafPitching * 0.24;
        leafPitch += leafPitching;
        leafRolling += (-at[ROLL] * 1.1 + 4 * Math.sin(time * 0.06) - leafRoll) * 0.22 - leafRolling * 0.24;
        leafRoll += leafRolling;
    }

    /** From one side to the other at once, and then it stays there. */
    private static double jerk(double wave) {
        return Math.tanh(3 * wave);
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
