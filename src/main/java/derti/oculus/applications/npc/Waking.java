package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.turn;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The player wakes with a start: sits up at once, a hand at the chest, gasps for air, looks around, and gets out of
 * bed. No game classes.
 * <p>
 * Places are in blocks from the floor under the middle of the bed; +Z is from the pillow to the foot of it.
 */
final class Waking {

    /** Ticks since the beginning: sits up, puts the feet on the floor, stands. */
    static final int STARTS = 12;
    static final int LEAVES = 112;
    static final int STANDS = LEAVES + 26;
    static final int END = STANDS + 40;

    private static final int PITCH = 0;
    private static final int HIP_Z = 1;
    private static final int HEAD_PITCH = 2;
    private static final int HEAD_YAW = 3;
    private static final int SHOULDERS = 4;
    private static final int ROLL = 5;
    private static final int AXES = 6;

    /** Height of the bed in pixels, and the side where the player gets up: 1 is +X. */
    private final float top;
    private final int side;
    private final double[] at = new double[AXES];
    private final double[] speed = new double[AXES];
    private final double[] goal = new double[AXES];
    private int age;
    private double breath;

    Waking(double top, double side) {
        this.top = (float) (top / Puppet.PIXEL);
        this.side = side < 0 ? -1 : 1;
        goals();
        System.arraycopy(goal, 0, at, 0, AXES);
    }

    int age() {
        return age;
    }

    /** The same body at the end of it, to see what the camera will need. */
    Waking standing() {
        Waking later = new Waking(top * Puppet.PIXEL, side);
        later.age = STANDS;
        return later;
    }

    void tick() {
        age++;
        // Fast and deep at first; the player calms down little by little.
        breath += age < STARTS ? 0.05 : 0.36 - 0.17 * ramp(age, STARTS + 30, END);
        goals();
        for (int i = 0; i < AXES; i++) {
            boolean start = age >= STARTS && age < STARTS + 26;
            speed[i] += (goal[i] - at[i]) * (start ? 0.2 : 0.12) - speed[i] * (start ? 0.46 : 0.6);
            at[i] += speed[i];
        }
    }

    /** Whether a breath begins in this tick. */
    boolean inhales() {
        double before = breath - (0.36 - 0.17 * ramp(age, STARTS + 30, END));
        return age > STARTS + 8 && Math.floor(breath / (2 * Math.PI)) != Math.floor(before / (2 * Math.PI));
    }

    private void goals() {
        double up = age < STARTS ? 0 : 1;
        double heavy = up * (1 - 0.5 * ramp(age, STARTS + 40, END));
        double air = Math.sin(breath);
        double droops = ramp(age, STARTS + 16, STARTS + 34) * (1 - ramp(age, STARTS + 50, STARTS + 58));
        double looks = ramp(age, STARTS + 54, STARTS + 60);
        double stands = ramp(age, LEAVES + 12, STANDS);
        double leans = 24 * ramp(age, LEAVES + 6, LEAVES + 16) * (1 - ramp(age, LEAVES + 18, STANDS + 4));
        goal[PITCH] = up == 0 ? -90 + 1.2 * air : 13 + 9 * droops - 8 * looks - 6 * heavy * air + leans - 3 * stands;
        goal[HIP_Z] = up == 0 ? 3.5 : 1;
        goal[HEAD_PITCH] = up == 0 ? -84 : -4 + 38 * droops - 9 * heavy * air + 0.3 * leans + 12 * stands * (1 - ramp(age, STANDS + 14, STANDS + 24));
        goal[HEAD_YAW] = 52 * looks * (1 - 2 * ramp(age, STARTS + 72, STARTS + 78)) * (1 - ramp(age, LEAVES - 8, LEAVES)) * side;
        goal[SHOULDERS] = heavy * air;
        goal[ROLL] = up * 2 * Math.sin(age * 0.13) * heavy;
    }

    /** All parts of the player's body. @param yaw of the bed as the game counts it */
    Map<Part, Placed> place(float yaw) {
        Puppet puppet = new Puppet();
        double turns = ramp(age, LEAVES, LEAVES + 14);
        double down = ramp(age, LEAVES + 7, LEAVES + 16);
        double stands = ramp(age, LEAVES + 14, STANDS);
        double sits = ramp(age, STARTS, STARTS + 5);
        double bob = 0.5 * at[SHOULDERS];
        puppet.hip.set(0, (float) mix(mix(top + 2, 11.85 + 0.1 * at[SHOULDERS], stands), top + 2, 0), 0);
        puppet.body = turn(at[PITCH], 0, at[ROLL]);
        puppet.head = turn(at[HEAD_PITCH], at[HEAD_YAW], 0.6 * at[ROLL]);
        // The right hand is at the heart, the left one holds the player upright, later it pushes off the bed.
        Vector3f chest = puppet.body.transform(new Vector3f(1.1f, (float) (7.4 + bob), 3.4f)).add(puppet.hip);
        Vector3f lies = new Vector3f(-6.2f, top + 1.6f, -1);
        puppet.hands[0].set(lies.lerp(chest, (float) sits));
        Vector3f prop = new Vector3f(8, top + 0.8f, -6);
        Vector3f hangs = new Vector3f(6.6f, (float) (12 + bob), (float) (2.5 - 0.6 * at[SHOULDERS]));
        puppet.hands[1].set(new Vector3f(6.2f, top + 1.6f, -1).lerp(prop, (float) sits).lerp(hangs, (float) stands));
        for (int i = 0; i < 2; i++) {
            int foot = i == 0 ? -1 : 1;
            double drawn = i == 0 ? 3.2 * sits * (1 - turns) : 1.2 * sits * (1 - turns); // one knee is higher
            double sway = Math.sin(Math.PI * Math.clamp(turns, 0, 1)) * 1.5;
            puppet.soles[i].set((float) (foot * 2.1), (float) (mix(top + 1.7 + sway, 0, down)), (float) mix(mix(11.9 - drawn, 6.4, down), 0, stands));
        }
        double upright = Math.max(stands, down);
        puppet.knees = new Vector3f(0, (float) (1 - 0.75 * upright), (float) (0.12 + upright)).normalize();
        Map<Part, Placed> parts = puppet.place();
        Quaternionf round = new Quaternionf().rotationY((float) Math.toRadians(side * 90 * turns));
        Vector3f moved = new Vector3f((float) (side * mix(7.6 * turns, 14, stands)), 0, (float) (at[HIP_Z] * (1 - 0.3 * turns))).mul(Puppet.PIXEL);
        parts.replaceAll((part, placed) -> new Placed(round.transform(new Vector3f(placed.at())).add(moved), new Quaternionf(round).mul(placed.turn())));
        Puppet.turn(parts, yaw);
        return parts;
    }

    /** What the camera looks at. */
    Vector3f aim() {
        double stands = ramp(age, LEAVES + 4, STANDS + 6);
        float high = top * Puppet.PIXEL;
        float sits = (float) ramp(age, STARTS - 2, STARTS + 10);
        return new Vector3f((float) (side * 0.55 * stands), (float) mix(high + 0.25 + 0.42 * sits, 1.2, stands), (float) mix(-0.45 + 0.45 * sits, 0, stands));
    }

    /** From where; it comes nearer slowly. @param angle from the foot of the bed to the side where the player gets up, in degrees */
    Vector3f eye(double angle, double far) {
        double near = far * (1 - 0.16 * Math.min(1, age / (double) LEAVES) + 0.1 * ramp(age, LEAVES, STANDS));
        double turned = Math.toRadians(angle);
        return new Vector3f((float) (side * Math.sin(turned) * near), top * Puppet.PIXEL + 0.85f, (float) (Math.cos(turned) * near));
    }

    private static double mix(double from, double to, double part) {
        return from + (to - from) * part;
    }
}
