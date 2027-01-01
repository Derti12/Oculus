package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.turn;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A film in which somebody comes up to the player, does something at their temple and goes back to his place. Every
 * tick once. No game classes.
 * <p>
 * Places are in blocks from the feet of the player, who looks to the south (+Z), where he comes from.
 */
abstract class Visit {

    /** Ticks until he stands before the player. */
    static final int THERE = 26;
    /** Ticks for the way back. */
    static final int BACK = 26;

    static final float PIXEL = Puppet.PIXEL;
    /** Where he stands then, beside the head and not before it. */
    private static final float NEAR = 0.72f;
    private static final float BESIDE = 0.4f;
    static final float TEMPLE_X = 4.2f;
    static final float TEMPLE_Y = 4.4f;
    static final float TEMPLE_Z = 1;

    /** Of the player: the head, how the body leans, how deep the knees are bent, the hands. */
    static final int HEAD_PITCH = 0;
    static final int HEAD_YAW = 1;
    static final int HEAD_ROLL = 2;
    static final int PITCH = 3;
    static final int YAW = 4;
    static final int KNEES = 5;
    static final int RIGHT = 6;
    static final int LEFT = RIGHT + 3;
    /** Of the one who comes: how he leans and turns, his head on top of that, his hands; the end of what he holds. */
    static final int HIS = LEFT + 3;
    static final int HIS_RIGHT = HIS + 5;
    static final int HIS_LEFT = HIS_RIGHT + 3;
    static final int TIP = HIS_LEFT + 3;
    private static final int AXES = TIP + 3;

    final Vector3f start;
    /** Which temple: 1 the left one of the player, where the cameras are. */
    final int side;
    /** How many times he is as tall as a player. His own pixels are bigger by this. */
    private final float tall;
    /** When he goes back. */
    private final int goes;
    final double[] at = new double[AXES];
    private final double[] speed = new double[AXES];
    final double[] goal = new double[AXES];
    private Vector3f stands;
    private double phase;
    private double much;
    private int age;

    /** @param start of the one who comes */
    Visit(Vector3f start, double side, int goes) {
        this(start, side, goes, 1);
    }

    Visit(Vector3f start, double side, int goes, float tall) {
        this.tall = tall;
        this.start = new Vector3f(start);
        this.side = side < 0 ? -1 : 1;
        this.goes = goes;
        stands = new Vector3f(start);
        settle();
        System.arraycopy(goal, 0, at, 0, AXES);
    }

    final int age() {
        return age;
    }

    final boolean over() {
        return age >= goes + BACK;
    }

    void tick() {
        age++;
        double gone = ramp(age, 3, THERE) * (1 - ramp(age, goes, goes + BACK - 4));
        Vector3f next = new Vector3f(start).lerp(new Vector3f(side * BESIDE, 0, NEAR * tall), (float) gone);
        double step = next.distance(stands);
        much += ((step > 0.004 ? 1 : 0) - much) * 0.3;
        double pace = Math.max(1.4, step * 20);
        phase = (phase + (age > goes ? -1 : 1) * step / tall / NpcPose.cycle(pace) + 1) % 1; // he goes back without turning round
        stands = next;
        settle();
        double quick = quick();
        for (int i = 0; i < AXES; i++) {
            speed[i] += (goal[i] - at[i]) * (0.12 + 0.3 * quick) - speed[i] * (0.52 + 0.2 * quick);
            at[i] += speed[i];
        }
    }

    /** Both stand and do nothing; the film says the rest. */
    private void settle() {
        double breath = Math.sin(age * 0.1);
        goal[KNEES] = 0;
        for (int which = -1; which <= 1; which += 2) {
            set(which < 0 ? RIGHT : LEFT, which * 6.4, 12.4, 1);
            set(which < 0 ? HIS_RIGHT : HIS_LEFT, which * 6.5, 12.6 + 0.4 * breath, 1 + 5 * much * which * Math.sin(phase * Math.PI * 2));
        }
        goals(breath);
    }

    /** Where everything wants to be now. */
    abstract void goals(double breath);

    /** From 0 to 1: how suddenly all of it happens. */
    double quick() {
        return 0;
    }

    abstract View view();

    private void set(int which, double x, double y, double z) {
        goal[which] = x;
        goal[which + 1] = y;
        goal[which + 2] = z;
    }

    final void reach(int which, Vector3f to, double part) {
        goal[which] += (to.x - goal[which]) * part;
        goal[which + 1] += (to.y - goal[which + 1]) * part;
        goal[which + 2] += (to.z - goal[which + 2]) * part;
    }

    final Vector3f now(int which) {
        return new Vector3f((float) at[which], (float) at[which + 1], (float) at[which + 2]);
    }

    static double mix(double from, double to, double part) {
        return from + (to - from) * part;
    }

    // ── the player ───────────────────────────────────────────────

    final Quaternionf head() {
        return turn(at[HEAD_PITCH], at[HEAD_YAW], at[HEAD_ROLL]);
    }

    private Quaternionf leaning() {
        return turn(at[PITCH], at[YAW], 0);
    }

    /** Of a place on the head, in pixels from its joint; the result is in blocks. */
    final Vector3f onHead(float x, float y, float z) {
        return head().transform(new Vector3f(x, y, z)).add(leaning().transform(new Vector3f(0, 12, 0))).add(0, 12 - (float) at[KNEES], 0).mul(PIXEL);
    }

    /** Right before the skin. */
    final Vector3f temple() {
        return onHead(side * (TEMPLE_X + 0.4f), TEMPLE_Y, TEMPLE_Z);
    }

    final Map<Part, Placed> player(float yaw) {
        Puppet puppet = new Puppet();
        puppet.hip.y -= (float) at[KNEES];
        puppet.body = leaning();
        puppet.head = head();
        puppet.hands[0].set(now(RIGHT));
        puppet.hands[1].set(now(LEFT));
        Map<Part, Placed> parts = puppet.place();
        Puppet.turn(parts, yaw);
        return parts;
    }

    // ── the one who comes ────────────────────────────────────────

    /** Which way he is turned: at the player, whom he does not stand quite before. */
    private double faces() {
        return Math.atan2(-stands.x * 0.55, -stands.z);
    }

    /** From blocks beside the player to pixels of his own body. */
    final Vector3f his(Vector3f place) {
        return new Quaternionf().rotationY((float) -faces()).transform(new Vector3f(place).sub(stands)).div(PIXEL * tall);
    }

    /** And back again. */
    final Vector3f outside(Vector3f pixels) {
        return facing().transform(new Vector3f(pixels).mul(PIXEL * tall)).add(stands);
    }

    final Quaternionf facing() {
        return new Quaternionf().rotationY((float) faces());
    }

    /** A place on his chest, in pixels from his hips; the result is in his pixels, too. */
    final Vector3f onChest(float x, float y, float z) {
        return bowed().transform(new Vector3f(x, y, z)).add(0, 12, 0);
    }

    final Quaternionf bowed() {
        return turn(at[HIS], at[HIS + 1], 0);
    }

    final Map<Part, Placed> visitor(float yaw) {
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
        puppet.body = bowed();
        puppet.head = turn(at[HIS] * 0.5 + at[HIS + 2], at[HIS + 3], at[HIS + 4]);
        puppet.hands[0].set(now(HIS_RIGHT));
        puppet.hands[1].set(now(HIS_LEFT));
        Map<Part, Placed> parts = puppet.place();
        Quaternionf root = facing();
        parts.replaceAll((part, placed) -> new Placed(root.transform(new Vector3f(placed.at()).mul(tall)).add(stands), new Quaternionf(root).mul(placed.turn())));
        Puppet.turn(parts, yaw);
        return parts;
    }
}
