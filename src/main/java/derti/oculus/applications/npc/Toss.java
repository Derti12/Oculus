package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.aim;
import static derti.oculus.applications.npc.MerchantPose.bend;
import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.turn;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.EnumMap;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What the player does while the merchant throws them what they have bought: comes nearer, waits, almost drops it and
 * holds it at last; and the way of the thing. Every tick once, on springs like {@link MerchantPose}. No game classes.
 * <p>
 * Places are in blocks from where the player stands in the end; without {@code yaw} the merchant is in the south (+Z).
 */
final class Toss {

    /** Ticks since the beginning: the merchant looks at the player and looks for it, throws it, and it touches one hand, the other one, both. */
    static final int NOTICES = 60;
    static final int THROWN = NOTICES + MerchantPose.THROWS;
    static final int FIRST = THROWN + 15;
    static final int SECOND = FIRST + 12;
    static final int CAUGHT = SECOND + 10;
    /** From here on through the eyes of the player: at the hands, then up to the merchant. */
    static final int OWN = CAUGHT + 24;
    static final int GAZE = OWN + 46;
    static final int GAZE_TICKS = 26;
    static final int END = GAZE + GAZE_TICKS + 18;

    /** Of the thing, compared with a block. */
    static final float SIZE = 0.5f;
    private static final float PIXEL = NpcPose.SCALE / 16;
    /** Blocks per second of somebody who does not quite want to come. */
    private static final double PACE = 1.9;
    /** Where it touches the hands and where it is held, in pixels from the feet. */
    private static final Vector3f HIT = new Vector3f(-3, 23, 9);
    private static final Vector3f HIT_AGAIN = new Vector3f(4, 17, 9);
    private static final Vector3f CLASPED = new Vector3f(0, 14, 7.5f);
    static final Vector3f HELD = new Vector3f(0, 19, 7.6f);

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

    private final double far;
    /** Ticks for the way; then the player stands. */
    private final int walk;
    private final Vector3f eyes;
    private final double[] at = new double[AXES];
    private final double[] speed = new double[AXES];
    private final double[] goal = new double[AXES];
    private int age;
    /** Where the hand of the merchant let go of it. */
    private Vector3f from = new Vector3f(0, 1.6f, 2);
    private Vector3f thing = new Vector3f();
    private double spin;

    /**
     * @param far  blocks the player comes from
     * @param eyes of the merchant
     */
    Toss(double far, Vector3f eyes) {
        this.far = far;
        this.eyes = eyes;
        walk = (int) Math.min(NOTICES - 6, Math.round(far / PACE * 20));
        goals();
        System.arraycopy(goal, 0, at, 0, AXES);
    }

    int age() {
        return age;
    }

    /** @param fist where the merchant has it, as long as he does */
    void tick(Vector3f fist) {
        age++;
        if (age <= THROWN) {
            from = new Vector3f(fist);
            thing = new Vector3f(fist);
        } else {
            thing = way();
        }
        goals();
        boolean quick = age > THROWN && age < CAUGHT + 6;
        for (int i = 0; i < AXES; i++) {
            speed[i] += (goal[i] - at[i]) * (i >= RIGHT && quick ? 0.42 : 0.16) - speed[i] * (i >= RIGHT && quick ? 0.72 : 0.6);
            at[i] += speed[i];
        }
        if (age > CAUGHT) { // it is where the hands are, not the other way round
            thing = between();
        }
        spin += age <= THROWN ? 0 : age <= FIRST ? 26 : age <= SECOND ? -38 : age <= CAUGHT ? 24 : 0;
    }

    // ── the thing ────────────────────────────────────────────────

    /** Whether it can be seen yet. */
    boolean shown() {
        return age >= NOTICES + MerchantPose.TAKES;
    }

    Vector3f thing() {
        return new Vector3f(thing);
    }

    /** Of a picture that is upright and looks to the south: to the camera, which stands on one side, and round and round in the air. */
    Quaternionf facing(double side) {
        double settles = ramp(age, CAUGHT - 2, CAUGHT + 8);
        double leans = age < OWN ? 0 : 1;
        double rest = Math.round(spin / 360) * 360;
        double across = -48 - 84 * ramp(age, THROWN, FIRST); // to those who look at the merchant, and past those beside, to those who look at the player
        return new Quaternionf().rotationY((float) Math.toRadians(side * across * (1 - leans)))
                .rotateX((float) Math.toRadians(42 * leans))
                .rotateZ((float) Math.toRadians(spin + (rest - spin) * settles));
    }

    private Vector3f way() {
        if (age <= FIRST) {
            return arc(from, pixels(HIT), 0.45f, (age - THROWN) / (float) (FIRST - THROWN));
        }
        if (age <= SECOND) {
            return arc(pixels(HIT), pixels(HIT_AGAIN), 0.62f, (age - FIRST) / (float) (SECOND - FIRST));
        }
        return arc(pixels(HIT_AGAIN), pixels(CLASPED), 0.34f, Math.min(1, (age - SECOND) / (float) (CAUGHT - SECOND)));
    }

    private static Vector3f arc(Vector3f from, Vector3f to, float high, float part) {
        return new Vector3f(from).lerp(to, part).add(0, 4 * high * part * (1 - part), 0);
    }

    private static Vector3f pixels(Vector3f place) {
        return new Vector3f(place).mul(PIXEL);
    }

    /** Right in front of the fists. */
    private Vector3f between() {
        return new Vector3f((float) (at[RIGHT] + at[LEFT]) / 2, (float) (at[RIGHT + 1] + at[LEFT + 1]) / 2 + 1.6f,
                (float) (at[RIGHT + 2] + at[LEFT + 2]) / 2 + 0.8f).mul(PIXEL);
    }

    // ── the player ───────────────────────────────────────────────

    private void goals() {
        double breath = Math.sin(age * 0.09);
        double wakes = ramp(age, THROWN - 14, THROWN + 4);
        double hit = age < FIRST ? 0 : 1 - ramp(age, SECOND - 2, SECOND + 3);
        double again = ramp(age, SECOND - 4, SECOND + 2) * (1 - ramp(age, CAUGHT + 8, CAUGHT + 20));
        double calm = ramp(age, CAUGHT + 4, CAUGHT + 18);
        double sigh = ramp(age, CAUGHT + 12, CAUGHT + 18) * (1 - ramp(age, CAUGHT + 18, CAUGHT + 28));
        goal[HIP_X] = 1.6 * again - 1.2 * hit;
        goal[HIP_Y] = -0.15 - 1.2 * wakes * (1 - calm) - 1.4 * hit - 4.2 * again;
        goal[HIP_Z] = -3.4 * hit + 1.4 * again;
        goal[PITCH] = breath * 0.6 - 3 * wakes * (1 - calm) - 15 * hit + 22 * again - 7 * sigh;
        goal[YAW] = 14 * hit - 16 * again;
        goal[ROLL] = -7 * hit + 9 * again;
        boolean follows = age > THROWN - 4;
        Vector3f way = new Vector3f(follows ? thing : eyes).sub(0, 1.6f, 0);
        goal[HEAD_YAW] = Math.clamp(Math.toDegrees(Math.atan2(way.x, Math.max(0.2, way.z))), -40, 40);
        goal[HEAD_PITCH] = Math.clamp(-Math.toDegrees(Math.atan2(way.y, Math.max(0.35, Math.hypot(way.x, way.z)))), -50, 46);
        goal[HEAD_ROLL] = -10 * hit + 12 * again;
        for (int side = -1; side <= 1; side += 2) {
            int hand = side < 0 ? RIGHT : LEFT;
            double x = mix(side * 6.4, side * 4.4, wakes);
            double y = mix(12.4 + 0.2 * breath, 21, wakes);
            double z = mix(1, 7.5, wakes);
            if (age > FIRST - 5 && age <= CAUGHT) { // after it, each hand a little too late and too far
                double wild = 1.8 * Math.sin(age * 1.4 + side);
                x = thing.x / PIXEL + side * (2.6 + 0.8 * hit) + wild;
                y = thing.y / PIXEL - 1.5 - side * wild;
                z = Math.min(9.5, thing.z / PIXEL - 0.5);
            } else if (age > CAUGHT) {
                x = side * 1.9;
                y = mix(CLASPED.y, HELD.y, calm) - 1.6 + 0.15 * breath;
                z = mix(CLASPED.z, HELD.z, calm) - 0.8;
            }
            goal[hand] = x;
            goal[hand + 1] = y;
            goal[hand + 2] = z;
        }
    }

    private static double mix(double from, double to, double part) {
        return from + (to - from) * part;
    }

    /** All parts of the player's body, where the player stands and turned that way. */
    Map<Part, Placed> place(float yaw) {
        Map<Part, Placed> parts = age < walk + 6 ? walking() : standing();
        Quaternionf root = new Quaternionf().rotationY((float) Math.toRadians(-yaw));
        parts.replaceAll((part, placed) -> new Placed(root.transform(placed.at()), new Quaternionf(root).mul(placed.turn())));
        return parts;
    }

    private Map<Part, Placed> walking() {
        double much = ramp(age, -4, 2) * (1 - ramp(age, walk - 5, walk + 3));
        double gone = Math.min(1, age / (double) Math.max(1, walk));
        double left = far * (1 - gone) * (1 - gone * gone * 0.15);
        double pace = PACE * NpcPose.SCALE;
        NpcPose pose = NpcPose.of(Gesture.STAND, age, age, 0, (float) at[HEAD_PITCH]).walking((far - left) / NpcPose.cycle(pace) % 1, much, pace, true);
        Map<Part, Placed> parts = new EnumMap<>(Part.class);
        for (Part part : Part.USUAL) {
            Placed placed = pose.place(part, 0);
            parts.put(part, new Placed(placed.at().add(0, 0, (float) -left), placed.turn()));
        }
        return parts;
    }

    private Map<Part, Placed> standing() {
        Map<Part, Placed> parts = new EnumMap<>(Part.class);
        Vector3f hip = new Vector3f((float) at[HIP_X], 12 + (float) Math.min(0, at[HIP_Y]), (float) at[HIP_Z]);
        Quaternionf body = turn(at[PITCH], at[YAW], at[ROLL]);
        parts.put(Part.BODY, new Placed(new Vector3f(hip), body));
        parts.put(Part.HEAD, new Placed(body.transform(new Vector3f(0, 12, 0)).add(hip), turn(at[HEAD_PITCH], at[HEAD_YAW], at[HEAD_ROLL])));
        double step = ramp(age, FIRST - 1, FIRST + 5) * (1 - ramp(age, CAUGHT + 10, CAUGHT + 17)); // one foot goes back so as not to fall
        double lifted = Math.sin(Math.PI * ramp(age, FIRST - 1, FIRST + 5)) + Math.sin(Math.PI * ramp(age, CAUGHT + 10, CAUGHT + 17));
        for (int side = -1; side <= 1; side += 2) {
            boolean right = side < 0;
            int hand = right ? RIGHT : LEFT;
            Vector3f shoulder = body.transform(new Vector3f(side * 5, 10, 0)).add(hip);
            Vector3f fist = new Vector3f((float) at[hand], (float) at[hand + 1], (float) at[hand + 2]);
            Vector3f back = body.transform(new Vector3f(side * 0.55f, -0.75f, -0.45f)).normalize();
            Vector3f elbow = bend(shoulder, fist, NpcPose.ELBOW, NpcPose.HAND, back);
            Vector3f front = new Vector3f(back).negate();
            parts.put(right ? Part.RIGHT_ARM : Part.LEFT_ARM, new Placed(shoulder, aim(new Vector3f(elbow).sub(shoulder), front)));
            parts.put(right ? Part.RIGHT_FOREARM : Part.LEFT_FOREARM, new Placed(elbow, aim(new Vector3f(fist).sub(elbow), front)));

            Vector3f joint = new Vector3f(side * 2, 0, 0).add(hip);
            Vector3f sole = new Vector3f(side * 2 + (right ? (float) -step : 0), right ? (float) (1.6 * lifted) : 0, right ? (float) (-5 * step) : 0);
            Vector3f ahead = new Vector3f(side * 0.12f, 0, 1).normalize();
            Vector3f knee = bend(joint, sole, 6, 6, ahead);
            parts.put(right ? Part.RIGHT_LEG : Part.LEFT_LEG, new Placed(joint, aim(new Vector3f(knee).sub(joint), ahead)));
            parts.put(right ? Part.RIGHT_SHIN : Part.LEFT_SHIN, new Placed(knee, aim(new Vector3f(sole).sub(knee), ahead)));
        }
        parts.values().forEach(placed -> placed.at().mul(PIXEL));
        return parts;
    }
}
