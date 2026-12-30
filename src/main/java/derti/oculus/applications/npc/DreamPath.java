package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.ramp;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What happens in the dark: the player opens their eyes, looks around, sees a light that becomes a mushroom, follows it
 * around themselves, and it stops before their face to talk. In the end it takes a run and flies into their head.
 * No game classes.
 * <p>
 * Places are in blocks from the eyes of the player, who looks to the south (+Z); their left is +X.
 */
final class DreamPath {

    /** Ticks since the beginning. */
    static final int GLINT = 112;
    static final int NEAR = 176;
    static final int ROUND = NEAR + 44;
    static final int TALKS = ROUND + 26;
    /** Ticks since it was told to go: it flies, everything is black, and the player wakes up. */
    static final int RUSH = 24;
    static final int BLACK = 31;
    static final int OVER = 38;

    /** Left of the middle, for the answers are on the right. */
    private static final Vector3f PLACE = new Vector3f(0.3f, 0.09f, 1.22f);
    private static final Vector3f AFAR = new Vector3f(2.6f, 1.5f, 8.6f);
    private static final Vector3f CLOSE = new Vector3f(0.75f, 0.22f, 1.75f);
    private static final float SIZE = 0.62f;
    private static final double ORBIT = 1.75;

    private int age;
    /** Ticks since it was told to go; 0: it was not. */
    private int gone;
    /** How loud it is just now, from 0 to 1. */
    private double voice;
    private double voiced;

    void tick() {
        age++;
        gone += gone > 0 ? 1 : 0;
        voiced += (voice - voiced) * 0.45;
        voice *= 0.6;
    }

    int age() {
        return age;
    }

    int gone() {
        return gone;
    }

    boolean talks() {
        return age >= TALKS && gone == 0;
    }

    /** A letter was said. */
    void speak() {
        voice = 1;
    }

    void go() {
        gone = Math.max(1, gone);
    }

    // ── the player ───────────────────────────────────────────────

    /** From 0, shut, to 1: the lids. They open twice before the player is awake enough. */
    double open() {
        if (gone > 0) {
            return 1 - ramp(gone, BLACK - 4, BLACK - 2);
        }
        return 0.3 * ramp(age, 14, 22) * (1 - ramp(age, 26, 31)) + 0.55 * ramp(age, 36, 44) * (1 - ramp(age, 48, 52)) + ramp(age, 55, 70);
    }

    /** They float, until somebody talks to them. */
    Vector3f eye() {
        double much = ramp(age, 56, 80) * (1 - ramp(age, ROUND, TALKS - 6));
        return new Vector3f((float) (0.07 * much * Math.sin(age * 0.043)), (float) (0.1 * much * Math.sin(age * 0.061)), (float) (0.05 * much * Math.sin(age * 0.037)));
    }

    /** As the game counts it: more is to the right. */
    float yaw() {
        double around = -44 * ramp(age, 68, 86) + 88 * ramp(age, 90, 110) - 44 * ramp(age, GLINT + 2, GLINT + 13);
        double light = age < GLINT ? 0 : ramp(age, GLINT + 2, GLINT + 13) * (1 - ramp(age, NEAR - 6, NEAR + 4)) * yaw(way(age));
        // After it over the shoulder as far as a neck can go, and back again: there it comes from the other side.
        double follows = 142 * swift(age, NEAR + 1, NEAR + 20) * (1 - swift(age, NEAR + 25, NEAR + 39)) - 17 * ramp(age, NEAR + 30, NEAR + 40) * (1 - ramp(age, ROUND + 2, TALKS - 5));
        return (float) (around + light + follows);
    }

    float pitch() {
        double around = -13 * ramp(age, 66, 80) * (1 - ramp(age, 84, 96)) + 17 * ramp(age, 88, 100) * (1 - ramp(age, 104, GLINT + 8));
        double light = age < GLINT ? 0 : ramp(age, GLINT + 2, GLINT + 13) * (1 - ramp(age, NEAR - 6, NEAR + 6)) * pitch(way(age));
        double behind = 9 * ramp(age, NEAR + 8, NEAR + 20) * (1 - ramp(age, NEAR + 24, NEAR + 34));
        return (float) (around + light + behind);
    }

    private static double swift(int age, int from, int to) {
        double part = Math.clamp((age - from) / (double) (to - from), 0, 1);
        return part * part * part * (part * (part * 6 - 15) + 10);
    }

    private static double yaw(Vector3f way) {
        return Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    private static double pitch(Vector3f way) {
        return Math.toDegrees(-Math.atan2(way.y, Math.hypot(way.x, way.z)));
    }

    // ── the mushroom ─────────────────────────────────────────────

    boolean shown() {
        return age >= GLINT && gone < BLACK;
    }

    Vector3f thing() {
        if (gone > 0) {
            // It ends with the cap at the lids: farther in they would look at the inside of the model.
            Vector3f back = new Vector3f(PLACE).lerp(new Vector3f(0.05f, 0.2f, 2.5f), (float) ramp(gone, 0, RUSH - 4));
            double fast = Math.clamp((gone - RUSH) / (double) (BLACK - 2 - RUSH), 0, 1);
            return back.lerp(new Vector3f(0, 0.02f, 0.68f), (float) (fast * fast));
        }
        return way(age);
    }

    private static Vector3f way(int age) {
        if (age < NEAR) {
            double part = Math.clamp((age - GLINT) / (double) (NEAR - GLINT), 0, 1);
            double eased = part * part * (2.6 - 1.6 * part); // slow at first, and it does not brake quite
            Vector3f at = new Vector3f(AFAR).lerp(CLOSE, (float) eased);
            double curl = Math.sin(part * Math.PI);
            return at.add((float) (1.5 * curl * Math.sin(part * 8)), (float) (0.55 * curl * Math.cos(part * 7)), 0);
        }
        if (age < ROUND) {
            double part = (age - NEAR) / (double) (ROUND - NEAR);
            double begin = yaw(CLOSE);
            double angle = Math.toRadians(begin + (360 - begin + yaw(PLACE)) * (1 - Math.pow(1 - part, 1.35)));
            double from = Math.hypot(CLOSE.x, CLOSE.z);
            double far = from + (ORBIT - from) * ramp(age, NEAR, NEAR + 10);
            far += (Math.hypot(PLACE.x, PLACE.z) + 0.25 - far) * ramp(age, ROUND - 16, ROUND);
            double up = CLOSE.y * (1 - part) + 0.42 * Math.sin(part * Math.PI * 2.4) * (1 - part) + PLACE.y * part;
            return new Vector3f((float) (-Math.sin(angle) * far), (float) up, (float) (Math.cos(angle) * far));
        }
        double much = ramp(age, ROUND, ROUND + 9);
        double swings = Math.exp(-(age - ROUND) * 0.13);
        Vector3f near = new Vector3f(PLACE).mul((float) (1 + 0.25 / Math.hypot(PLACE.x, PLACE.z) * (1 - much)));
        near.y = PLACE.y;
        return near.add((float) (0.018 * Math.sin(age * 0.05)), (float) (0.028 * Math.sin(age * 0.085) * much), (float) (-0.1 * swings * Math.sin((age - ROUND) * 0.36)));
    }

    /** Wide and high, compared with a block: it stretches when it flies and jumps with every word. */
    Vector3f size() {
        double far = age < NEAR ? 0.16 + 0.84 * Math.pow(Math.clamp((age - GLINT) / (double) (NEAR - GLINT), 0, 1), 2) : 1; // so it seems to come from very far
        double grows = 1 + 0.5 * ramp(gone, RUSH, BLACK - 2);
        double squash = 0.11 * voiced + 0.02 * Math.sin(age * 0.17) + 0.16 * ramp(gone, 6, RUSH - 2) * (1 - ramp(gone, RUSH - 2, RUSH + 2));
        double wide = SIZE * far * grows * (1 + squash * 0.7);
        return new Vector3f((float) wide, (float) (SIZE * far * grows * (1 - squash)), (float) wide);
    }

    /** With its front to the eyes, leaning into its flight. */
    Quaternionf turn() {
        Vector3f at = thing();
        Vector3f before = gone > 0 ? at : way(Math.max(GLINT, age - 2));
        Vector3f fast = new Vector3f(at).sub(before).mul(0.5f);
        double leans = Math.min(1, fast.length() * 4.5);
        Quaternionf front = new Quaternionf().rotationY((float) Math.toRadians(180 - yaw(at)));
        double trembles = gone > 6 && gone < RUSH ? 7 * Math.sin(gone * 2.3) : 0;
        double idle = age > ROUND ? 1 : 0;
        front.rotateZ((float) Math.toRadians(idle * (7 * Math.sin(age * 0.047) + 5 * voiced * Math.sin(age * 0.6)) + trembles));
        front.rotateX((float) Math.toRadians(idle * 5 * Math.sin(age * 0.063) - 22 * ramp(gone, 4, RUSH - 4) + 112 * ramp(gone, RUSH - 2, RUSH + 3)));
        if (leans < 0.02) {
            return front;
        }
        Vector3f axis = new Vector3f(0, 1, 0).cross(fast);
        return axis.length() < 0.0001 ? front : new Quaternionf().rotationAxis((float) (leans * Math.toRadians(52)), axis.normalize()).mul(front);
    }

    // ── dust ─────────────────────────────────────────────────────

    /** Where one of the sparks floats. Without them nobody would see that they turn in the dark. */
    static Vector3f spark(int which, double age) {
        double angle = which * 2.39996; // spreads them evenly
        double up = ((which * 0.7548777) % 1 * 2 - 1) * 0.8;
        double far = 2.6 + (which * 0.5698403) % 1 * 5.5;
        double slow = 0.0016 + (which % 5) * 0.0005;
        double round = Math.sqrt(1 - up * up) * far;
        return new Vector3f((float) (Math.cos(angle + age * slow) * round), (float) (up * far + 0.35 * Math.sin(age * 0.011 + which)), (float) (Math.sin(angle + age * slow) * round));
    }
}
