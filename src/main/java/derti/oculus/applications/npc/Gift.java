package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.turn;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The film in which the merchant holds out to the player what they want to buy. The player waits before him; he takes
 * it from behind his back; then, through the eyes of the player, a hand goes for it and stops half way, for there is a
 * warning. Now they have to decide, and the camera stands still as long as that takes. This is what the player does,
 * where the thing is and what the camera sees. Every tick once, on springs like {@link MerchantPose}. No game classes.
 * <p>
 * Places are in blocks from the feet of the player; without {@code yaw} the merchant is in the south (+Z).
 */
final class Gift {

    /** Ticks since the beginning. The merchant begins to look for it. */
    static final int REACHES = 30;
    static final int SHOWN = REACHES + MerchantPose.DRAWS;
    /** From here on through the eyes of the player, whose hand goes for it. */
    static final int OWN = SHOWN + 30;
    static final int DOUBTS = OWN + 26;
    /** The camera stands from now on. */
    static final int WARNS = DOUBTS + 50;
    static final int ASKS = WARNS + 34;

    /** Ticks since the player has decided to take it: it is theirs; he lets go of it; he is glad; it is over. */
    static final int GRABS = 13;
    static final int LETS_GO = GRABS + 3;
    static final int GLAD = 62;
    static final int KEPT = GLAD + 62;
    /** Ticks since the player has decided against it: he looks at them, hides it, it is over. */
    static final int SQUINTS = 3;
    static final int HIDDEN = SQUINTS + MerchantPose.HIDES;
    static final int REFUSED = HIDDEN + 34;

    /** How the camera looks while the player decides, in steps the client is told; everything is left of the answers. */
    static final float ASK_YAW = 12 * 360f / 256;
    static final float ASK_PITCH = -6 * 360f / 256;

    /** When the picture changes, besides {@link #OWN}. */
    private static final int BACK_AT = REACHES + 13;
    private static final int SHOWS_AT = SHOWN - 7;

    /** Of the thing, compared with a block. */
    static final float SIZE = 0.5f;
    private static final float PIXEL = Puppet.PIXEL;
    /** Pixels to where the hands reach. */
    private static final double FARTHEST = 16;
    /** Where it is held while the player looks at it, in pixels from the feet; and then so that he sees it too. */
    static final Vector3f HELD = new Vector3f(0, 19, 7.6f);
    private static final Vector3f LIFTED = new Vector3f(0, 22.5f, 11);
    /** Then his face and the thing are in the picture. */
    private static final double BOTH_PITCH = -5;

    private static final int HIP_X = 0;
    private static final int HIP_Y = 1;
    private static final int HIP_Z = 2;
    private static final int PITCH = 3;
    private static final int YAW = 4;
    private static final int ROLL = 5;
    private static final int HEAD_PITCH = 6;
    private static final int HEAD_YAW = 7;
    private static final int HEAD_ROLL = 8;
    private static final int RIGHT = 9;
    private static final int LEFT = 12;
    private static final int AXES = 15;

    private final Vector3f eyes;
    /** On which side the cameras are: 1 to the left of the player. */
    private final float side;
    private final double[] at = new double[AXES];
    private final double[] speed = new double[AXES];
    private final double[] goal = new double[AXES];
    private int age;
    /** Ticks since the player has decided; 0: not yet. */
    private int since;
    private boolean taken;
    private Vector3f thing = new Vector3f(0, 1.6f, 2);
    /** Where the player took it. */
    private Vector3f grip = new Vector3f(0, 1.4f, 1);
    /** Slower than {@link #thing}: the camera does not tremble with the fist. */
    private final Vector3f calm = new Vector3f(0, 1.6f, 2);

    /** @param eyes of the merchant */
    Gift(Vector3f eyes, double side) {
        this.eyes = eyes;
        this.side = side < 0 ? -1 : 1;
        goals();
        System.arraycopy(goal, 0, at, 0, AXES);
    }

    int age() {
        return age;
    }

    int since() {
        return since;
    }

    boolean taken() {
        return taken;
    }

    /** The answers may hang before the camera: it stands. */
    boolean asks() {
        return age >= ASKS && since == 0;
    }

    /** Whether the camera stands. */
    boolean still() {
        return age >= WARNS && since == 0;
    }

    void decide(boolean takes) {
        taken = takes;
        since = 1;
    }

    boolean over() {
        return since >= (taken ? KEPT : REFUSED);
    }

    /** @param fist where the merchant has it, as long as he does */
    void tick(Vector3f fist) {
        age++;
        since += since > 0 ? 1 : 0;
        grip = since <= GRABS ? new Vector3f(fist) : grip;
        goals();
        double quick = taken ? pulse(since, 0, GRABS + 6) : 0;
        for (int i = 0; i < AXES; i++) {
            speed[i] += (goal[i] - at[i]) * mix(i >= RIGHT ? 0.09 : 0.11, 0.3, quick) - speed[i] * mix(0.5, 0.66, quick);
            at[i] += speed[i];
        }
        thing = new Vector3f(fist).lerp(between(), (float) given());
        calm.lerp(thing, age < SHOWN ? 1 : 0.22f);
    }

    /** From 0, in his fist, to 1, in the hands of the player. */
    private double given() {
        return taken ? ramp(since, GRABS - 3, GRABS + 3) : 0;
    }

    // ── the thing ────────────────────────────────────────────────

    boolean shown() {
        return age >= SHOWN && (taken || since < HIDDEN);
    }

    /** How big it is now: it breathes a little. */
    float size() {
        return (float) (SIZE * (1 + ramp(age, OWN, OWN + 16) * 0.04 * Math.sin((age - OWN) * 0.21)));
    }

    Vector3f thing() {
        return new Vector3f(thing);
    }

    /** Of a picture that is flat: its face is to the camera until the player has it. */
    Quaternionf facing() {
        Vector3f way = view().eye().sub(thing, new Vector3f());
        Quaternionf his = new Quaternionf().rotationY((float) Math.atan2(way.x, way.z)).rotateZ((float) Math.toRadians(5 * Math.sin(age * 0.09)));
        double sways = 14 * Math.sin((age - OWN) * 0.06); // as if it looked around in the hands
        Quaternionf own = new Quaternionf().rotationY((float) Math.toRadians(180 + sways)).rotateX((float) Math.toRadians(-34));
        return his.slerp(own, (float) (taken ? ramp(since, GRABS, GRABS + 16) : 0));
    }

    /** Where the hands bring it. */
    private Vector3f held() {
        return new Vector3f(HELD).lerp(LIFTED, (float) ramp(since, GLAD - 8, GLAD + 12));
    }

    /** Right in front of the fists. */
    private Vector3f between() {
        return new Vector3f((float) (at[RIGHT] + at[LEFT]) / 2, (float) (at[RIGHT + 1] + at[LEFT + 1]) / 2 + 2.6f,
                (float) (at[RIGHT + 2] + at[LEFT + 2]) / 2 + 0.8f).mul(PIXEL);
    }

    // ── the camera ───────────────────────────────────────────────

    /** Where it is now; walls are not its business. */
    View view() {
        float apart = eyes.z;
        if (age < BACK_AT) { // past the shoulder of the player, who waits
            double gone = NpcPose.smooth(age / (double) BACK_AT);
            return View.between(0, new Vector3f(side * 1.15f, 1.35f, -2.1f), new Vector3f(side * 0.95f, 1.4f, -1.5f),
                    new Vector3f(-side * 0.05f, 1.95f, apart), new Vector3f(-side * 0.05f, 2.15f, apart), gone);
        }
        if (age < SHOWS_AT) { // he looks at the player, and one hand is not to be seen; it is his left one, whatever side the cameras are on
            double gone = (age - BACK_AT) / (double) (SHOWS_AT - BACK_AT);
            return View.between(1, new Vector3f(-0.75f, eyes.y - 0.55f, apart - 2.1f), new Vector3f(-0.6f, eyes.y - 0.45f, apart - 1.75f),
                    new Vector3f(-0.25f, eyes.y - 0.2f, apart), new Vector3f(-0.25f, eyes.y - 0.2f, apart), gone);
        }
        if (age < OWN) { // both, and it between them
            double gone = NpcPose.smooth((age - SHOWS_AT) / (double) (OWN - SHOWS_AT));
            return View.between(2, new Vector3f(-2.35f, 1.5f, apart * 0.42f), new Vector3f(-2.0f, 1.5f, apart * 0.44f),
                    new Vector3f(0, 1.6f, apart * 0.62f), new Vector3f(0, 1.55f, apart * 0.52f), gone);
        }
        double settled = ramp(age, DOUBTS + 34, WARNS - 2) * (1 - ramp(since, 1, 16));
        double breath = Math.sin(age * 0.105) * (1 - settled);
        double leans = leans();
        Vector3f eye = new Vector3f(0, (float) (1.6 + 0.012 * breath - 0.03 * leans), (float) (0.12 + 0.2 * leans));
        // At it, up to him, at it again, and in the end at what was decided.
        double up = ramp(age, DOUBTS + 10, DOUBTS + 22) * (1 - ramp(age, DOUBTS + 34, DOUBTS + 46));
        up += since == 0 ? 0 : (taken ? ramp(since, GLAD - 8, GLAD + 14) : ramp(since, 1, 14)) * (1 - up);
        Vector3f held = taken ? new Vector3f(calm).lerp(held().mul(PIXEL).add(0, 0.12f, 0.05f), (float) ramp(since, GRABS, GRABS + 20)) : calm;
        double yaw = mix(mix(yaw(eye, held) * 0.8, yaw(eye, eyes), up), ASK_YAW, settled);
        double pitch = mix(mix(pitch(eye, held) - 3, taken ? BOTH_PITCH : pitch(eye, eyes) + 3, up) + 0.5 * breath, ASK_PITCH, settled);
        double yawing = Math.toRadians(yaw);
        double pitching = Math.toRadians(pitch);
        return new View(3, eye, new Vector3f((float) (-Math.sin(yawing) * Math.cos(pitching)), (float) -Math.sin(pitching),
                (float) (Math.cos(yawing) * Math.cos(pitching))).add(eye), true);
    }

    private static double yaw(Vector3f eye, Vector3f aim) {
        return Math.toDegrees(-Math.atan2(aim.x - eye.x, aim.z - eye.z));
    }

    private static double pitch(Vector3f eye, Vector3f aim) {
        return Math.toDegrees(-Math.atan2(aim.y - eye.y, aim.z - eye.z));
    }

    // ── the player ───────────────────────────────────────────────

    /** From 0 to 1: the player bends to what he holds out. */
    private double leans() {
        double doubts = 0.35 * ramp(age, OWN + 4, OWN + 20) * (1 - ramp(age, DOUBTS, DOUBTS + 12));
        return since == 0 ? doubts : taken ? ramp(since, 1, GRABS - 2) * (1 - ramp(since, GRABS + 2, GRABS + 20)) : 0;
    }

    private void goals() {
        double breath = Math.sin(age * 0.11);
        double waits = 1 - ramp(age, SHOWN - 8, SHOWN + 8); // never quite still
        double curious = ramp(age, SHOWN - 4, SHOWN + 10);
        double leans = leans();
        double wary = ramp(age, DOUBTS, DOUBTS + 12) * (1 - ramp(since, 1, 14));
        double sways = Math.sin(age * 0.052);
        goal[HIP_X] = 0.9 * sways * (0.4 + 0.6 * waits);
        goal[HIP_Y] = -0.3 + 0.2 * breath - 0.6 * leans;
        goal[HIP_Z] = 0.6 * curious - 1.4 * wary + 2.6 * leans;
        goal[PITCH] = 1.1 * breath + 3 * curious - 7 * wary + 15 * leans;
        goal[YAW] = 5 * waits * Math.sin(age * 0.041 + 1) + 6 * wary;
        goal[ROLL] = 1.6 * sways * waits;
        Vector3f way = new Vector3f(age < SHOWN ? eyes : thing).sub(0, 1.6f, 0);
        goal[HEAD_YAW] = Math.clamp(Math.toDegrees(Math.atan2(way.x, Math.max(0.2, way.z))) + 9 * waits * Math.sin(age * 0.09), -42, 42);
        goal[HEAD_PITCH] = Math.clamp(-Math.toDegrees(Math.atan2(way.y, Math.max(0.35, Math.hypot(way.x, way.z)))), -50, 46);
        goal[HEAD_ROLL] = 2 * sways + 6 * waits * ramp(age, 14, 26);
        for (int which = -1; which <= 1; which += 2) {
            int hand = which < 0 ? RIGHT : LEFT;
            goal[hand] = which * (6.4 + 0.3 * breath);
            goal[hand + 1] = 12.4 + 0.5 * breath;
            goal[hand + 2] = 1 + 0.8 * sways * which;
        }
        // One hand goes for it, stops, trembles, and is drawn back to the chest.
        double shakes = 0.35 * Math.sin(age * 1.1);
        reach(RIGHT, -3.4, 25.2 + shakes, 13, ramp(age, OWN + 2, OWN + 18));
        reach(RIGHT, -4.2, 21 + 0.5 * shakes, 8, ramp(age, DOUBTS, DOUBTS + 10));
        if (since > 0 && taken) { // both take it, as far as they reach, and draw it to the chest
            double there = ramp(since, 0, GRABS - 4);
            double home = ramp(since, GRABS + 1, GRABS + 22);
            Vector3f held = held();
            for (int which = -1; which <= 1; which += 2) {
                reach(which < 0 ? RIGHT : LEFT, which * 1.9 + mix(grip.x / PIXEL, held.x, home), mix(grip.y / PIXEL, held.y, home) - 2.6 + 0.25 * breath * home,
                        mix(Math.min(FARTHEST, grip.z / PIXEL), held.z, home) - 0.8, there);
            }
        } else if (since > 0) {
            reach(RIGHT, -6.4, 12.4, 1, ramp(since, 4, 20));
        }
    }

    private void reach(int hand, double x, double y, double z, double part) {
        goal[hand] += (x - goal[hand]) * part;
        goal[hand + 1] += (y - goal[hand + 1]) * part;
        goal[hand + 2] += (z - goal[hand + 2]) * part;
    }

    private static double mix(double from, double to, double part) {
        return from + (to - from) * part;
    }

    /** All parts of the player's body, where the player stands and turned that way. */
    Map<Part, Placed> place(float yaw) {
        Puppet puppet = new Puppet();
        puppet.hip.set((float) at[HIP_X], 12 + (float) Math.min(0, at[HIP_Y]), (float) at[HIP_Z]);
        puppet.body = turn(at[PITCH], at[YAW], at[ROLL]);
        puppet.head = turn(at[HEAD_PITCH], at[HEAD_YAW], at[HEAD_ROLL]);
        for (int i = 0; i < 2; i++) {
            int hand = i == 0 ? RIGHT : LEFT;
            puppet.hands[i].set((float) at[hand], (float) at[hand + 1], (float) at[hand + 2]);
        }
        Map<Part, Placed> parts = puppet.place();
        Puppet.turn(parts, yaw);
        return parts;
    }
}
