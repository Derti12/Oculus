package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.turn;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The film in which the mechanic examines the player: he comes up to them, turns their head with one hand and feels
 * their temple with the other, takes a closer look, thinks about what he has seen and goes back to his place. What he
 * has found he says after that. Every tick once. No game classes.
 * <p>
 * Places are in blocks from the feet of the player, who looks to the south (+Z), where he comes from.
 */
final class Checkup {

    /** Ticks since the beginning: he stands before the player, his hands are at their head, there is something to see. */
    static final int THERE = 26;
    static final int TOUCHES = THERE + 14;
    static final int SEES = TOUCHES + 24;
    /** The camera looks at his face; he goes back; it is over. */
    static final int THINKS = SEES + 46;
    static final int GOES = THINKS + 34;
    static final int OVER = GOES + 26;

    private static final float PIXEL = Puppet.PIXEL;
    /** Where he stands then, beside the head and not before it. */
    private static final float NEAR = 0.72f;
    private static final float BESIDE = 0.4f;
    private static final float TEMPLE_X = 4.2f;
    private static final float TEMPLE_Y = 4.4f;
    private static final float TEMPLE_Z = 1;

    private static final int HEAD_PITCH = 0;
    private static final int HEAD_YAW = 1;
    private static final int HEAD_ROLL = 2;
    private static final int PITCH = 3;
    private static final int YAW = 4;
    /** Of the mechanic: the same, and his hands. */
    private static final int HIS = 5;
    private static final int HIS_RIGHT = HIS + 5;
    private static final int HIS_LEFT = HIS_RIGHT + 3;
    private static final int AXES = HIS_LEFT + 3;

    private final Vector3f start;
    /** Which temple: 1 the left one of the player, where the cameras are. */
    private final int side;
    private final double[] at = new double[AXES];
    private final double[] speed = new double[AXES];
    private final double[] goal = new double[AXES];
    private Vector3f stands;
    private double phase;
    private double much;
    private int age;

    /** @param start of the mechanic */
    Checkup(Vector3f start, double side) {
        this.start = new Vector3f(start);
        this.side = side < 0 ? -1 : 1;
        stands = new Vector3f(start);
        goals();
        System.arraycopy(goal, 0, at, 0, AXES);
    }

    int age() {
        return age;
    }

    boolean over() {
        return age >= OVER;
    }

    void tick() {
        age++;
        double gone = ramp(age, 3, THERE) * (1 - ramp(age, GOES, OVER - 4));
        Vector3f next = new Vector3f(start).lerp(new Vector3f(side * BESIDE, 0, NEAR), (float) gone);
        double step = next.distance(stands);
        much += ((step > 0.004 ? 1 : 0) - much) * 0.3;
        double pace = Math.max(1.4, step * 20);
        phase = (phase + (age > GOES ? -1 : 1) * step / NpcPose.cycle(pace) + 1) % 1; // he goes back without turning round
        stands = next;
        goals();
        for (int i = 0; i < AXES; i++) {
            speed[i] += (goal[i] - at[i]) * 0.12 - speed[i] * 0.52;
            at[i] += speed[i];
        }
    }

    // ── the player ───────────────────────────────────────────────

    private Quaternionf head() {
        return turn(at[HEAD_PITCH], at[HEAD_YAW], at[HEAD_ROLL]);
    }

    private Quaternionf leaning() {
        return turn(at[PITCH], at[YAW], 0);
    }

    /** Of a place on the head, in pixels from its joint; the result is in blocks. */
    private Vector3f onHead(float x, float y, float z) {
        return head().transform(new Vector3f(x, y, z)).add(leaning().transform(new Vector3f(0, 12, 0))).add(0, 12, 0).mul(PIXEL);
    }

    /** Right before the skin. */
    Vector3f temple() {
        return onHead(side * (TEMPLE_X + 0.4f), TEMPLE_Y, TEMPLE_Z);
    }

    /** Of something flat that grows out of the temple. */
    Quaternionf temples() {
        return head().rotateY((float) Math.toRadians(side * 112)).rotateZ((float) Math.toRadians(-side * 24));
    }

    /** How much of it can be seen, from 0 to 1. */
    double seen() {
        return ramp(age, SEES - 4, SEES + 14) * (1 - ramp(age, GOES - 10, GOES + 6));
    }

    private void goals() {
        double breath = Math.sin(age * 0.1);
        double held = ramp(age, TOUCHES - 5, TOUCHES + 6) * (1 - ramp(age, THINKS + 4, THINKS + 16));
        double nears = ramp(age, 4, THERE);
        double winces = MerchantPose.pulse(age, SEES + 8, 12);
        // His hand turns the head, so the temple is before his eyes.
        goal[HEAD_YAW] = -side * 20 * held + side * 14 * nears * (1 - held);
        goal[HEAD_PITCH] = mix(-8 * nears, 5, held) + breath;
        goal[HEAD_ROLL] = side * 13 * held - side * 6 * winces;
        goal[PITCH] = breath - 3 * nears;
        goal[YAW] = -side * 5 * held;

        double works = ramp(age, THERE - 2, TOUCHES) * (1 - ramp(age, THINKS, THINKS + 12));
        double closer = ramp(age, SEES - 6, SEES + 8) * (1 - ramp(age, THINKS - 6, THINKS + 4));
        double thinks = ramp(age, THINKS + 2, THINKS + 14) * (1 - ramp(age, GOES - 4, GOES + 6));
        goal[HIS] = 1 + breath + 8 * works + 3 * closer - 3 * thinks;
        goal[HIS + 1] = 0;
        goal[HIS + 2] = 4 - 2 * works + 5 * closer + 9 * thinks + 7 * Math.max(0, Math.sin((age - THINKS - 14) * 0.45)) * thinks;
        goal[HIS + 3] = side * 7 * works + side * 9 * Math.sin(age * 0.17) * closer;
        goal[HIS + 4] = side * 9 * closer;
        for (int which = -1; which <= 1; which += 2) {
            int hand = which < 0 ? HIS_RIGHT : HIS_LEFT;
            goal[hand] = which * 6.5;
            goal[hand + 1] = 12.6 + 0.4 * breath;
            goal[hand + 2] = 1 + 5 * much * which * Math.sin(phase * Math.PI * 2);
        }
        // He is turned to the player, so the hand on this side is his right one when it is their left temple.
        int feels = side > 0 ? HIS_RIGHT : HIS_LEFT;
        int holds = side > 0 ? HIS_LEFT : HIS_RIGHT;
        double searches = 0.5 * Math.sin(age * 0.5) * ramp(age, TOUCHES, TOUCHES + 6);
        reach(feels, his(onHead(side * (TEMPLE_X + 2.2f), TEMPLE_Y - 0.6f + (float) searches, TEMPLE_Z + 3.2f)), works);
        reach(holds, his(onHead(-side * 2.6f, 0.4f, 5.6f)), works);
        int nearer = side > 0 ? HIS_RIGHT : HIS_LEFT;
        reach(nearer, new Vector3f(side > 0 ? -1.6f : 1.6f, 23.4f, 6.4f), thinks); // to his chin
    }

    private void reach(int hand, Vector3f to, double part) {
        goal[hand] += (to.x - goal[hand]) * part;
        goal[hand + 1] += (to.y - goal[hand + 1]) * part;
        goal[hand + 2] += (to.z - goal[hand + 2]) * part;
    }

    private static double mix(double from, double to, double part) {
        return from + (to - from) * part;
    }

    Map<Part, Placed> player(float yaw) {
        Puppet puppet = new Puppet();
        puppet.body = leaning();
        puppet.head = head();
        Map<Part, Placed> parts = puppet.place();
        Puppet.turn(parts, yaw);
        return parts;
    }

    // ── the mechanic ─────────────────────────────────────────────

    /** Which way he is turned: at the player, whom he does not stand quite before. */
    private double faces() {
        return Math.atan2(-stands.x * 0.55, -stands.z);
    }

    /** From blocks beside the player to pixels of his own body. */
    private Vector3f his(Vector3f place) {
        return new Quaternionf().rotationY((float) -faces()).transform(new Vector3f(place).sub(stands)).div(PIXEL);
    }

    Map<Part, Placed> mechanic(float yaw) {
        Puppet puppet = new Puppet();
        double pace = 3;
        double lowest = 0;
        for (int i = 0; i < 2; i++) {
            double part = (phase + i * 0.5) % 1;
            double ahead = NpcPose.forward(part, pace) * much;
            puppet.soles[i].set(i == 0 ? -2 : 2, (float) (1.2 * NpcPose.lifted(part, pace) * much), (float) ahead);
            lowest = Math.max(lowest, Math.abs(ahead));
        }
        puppet.hip.set(0, (float) Math.sqrt(144 - Math.min(80, lowest * lowest)) - 0.1f, 0);
        puppet.body = turn(at[HIS], at[HIS + 1], 0);
        puppet.head = turn(at[HIS] * 0.5 + at[HIS + 2], at[HIS + 3], at[HIS + 4]);
        for (int i = 0; i < 2; i++) {
            int hand = i == 0 ? HIS_RIGHT : HIS_LEFT;
            puppet.hands[i].set((float) at[hand], (float) at[hand + 1], (float) at[hand + 2]);
        }
        Map<Part, Placed> parts = puppet.place();
        Quaternionf root = new Quaternionf().rotationY((float) faces());
        parts.replaceAll((part, placed) -> new Placed(root.transform(new Vector3f(placed.at())).add(stands), new Quaternionf(root).mul(placed.turn())));
        Puppet.turn(parts, yaw);
        return parts;
    }

    // ── the camera ───────────────────────────────────────────────

    View view() {
        float far = start.z;
        if (age < THERE) { // both from the side, and he comes
            double gone = age / (double) THERE;
            return View.between(0, new Vector3f(side * (1.7f + far * 0.35f), 1.5f, far * 0.5f), new Vector3f(side * 2.1f, 1.5f, 0.6f),
                    new Vector3f(0, 1.25f, far * 0.5f), new Vector3f(0, 1.3f, 0.35f), NpcPose.smooth(gone));
        }
        if (age < SEES - 8) {
            double gone = (age - THERE) / (double) (SEES - 8 - THERE);
            return View.between(1, new Vector3f(-side * 1.5f, 1.65f, 1.05f), new Vector3f(-side * 1.25f, 1.68f, 0.95f),
                    new Vector3f(side * 0.12f, 1.45f, 0.3f), new Vector3f(side * 0.14f, 1.5f, 0.3f), gone);
        }
        if (age < THINKS) { // the temple, very near
            double gone = (age - SEES + 8) / (double) (THINKS - SEES + 8);
            Vector3f temple = new Vector3f(side * 0.27f, 1.66f, 0.05f);
            return View.between(2, new Vector3f(side * 1.1f, 1.8f, -0.4f), new Vector3f(side * 0.88f, 1.76f, -0.3f), temple, temple, gone);
        }
        double gone = Math.min(1, (age - THINKS) / (double) (GOES + 8 - THINKS));
        return View.between(3, new Vector3f(side * 0.85f, 1.7f, -0.6f), new Vector3f(side * 0.95f, 1.7f, -0.85f),
                new Vector3f(side * 0.3f, 1.55f, 0.75f), new Vector3f(side * 0.15f, 1.45f, 0.95f), gone);
    }
}
