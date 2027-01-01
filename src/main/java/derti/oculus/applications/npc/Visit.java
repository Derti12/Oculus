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
    /** Degrees he leans for every block a tick that he becomes faster. */
    private static final double STARTS = 420;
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
    /** Of the one who comes: how he leans and turns, his head on top of that, his hands. */
    static final int HIS = LEFT + 3;
    static final int HIS_RIGHT = HIS + 5;
    static final int HIS_LEFT = HIS_RIGHT + 3;
    /** On which foot they stand, the player and he. */
    private static final int SWAY = HIS_LEFT + 3;
    private static final int HIS_SWAY = SWAY + 1;
    private static final int AXES = HIS_SWAY + 1;

    final Vector3f start;
    /** Which temple: 1 the left one of the player, where the cameras are. */
    final int side;
    /** How many times he is as tall as a player. His own pixels are bigger by this. */
    private final float tall;
    /** When he goes back. */
    private final int goes;
    private final Springs springs = new Springs(AXES).head(HEAD_PITCH).head(HIS + 2).hand(RIGHT).hand(LEFT).hand(HIS_RIGHT).hand(HIS_LEFT);
    final double[] at = springs.at;
    final double[] goal = springs.goal;
    private Vector3f stands;
    /** Blocks he went in the last tick, and how long his steps are for that, in blocks a second. */
    private double pace;
    private double going = 1.4;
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
        springs.settle();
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
        going += (Math.max(1.4, step * 20 / tall) - going) * 0.5;
        phase = (phase + (age > goes ? -1 : 1) * step / tall / NpcPose.cycle(going) + 1) % 1; // he goes back without turning round
        double gains = (step - pace) * (age > goes ? -1 : 1);
        pace = step;
        stands = next;
        settle();
        // Who sets off leans ahead, who stops leans back, and the shoulders go against the feet.
        goal[HIS] += Math.clamp(STARTS * gains, -7, 7) + 3 * much * (age > goes ? -1 : 1);
        goal[HIS + 1] += 6 * much * Math.sin(phase * Math.PI * 2);
        goal[HIS_SWAY] += 0.8 * much * Math.cos(phase * Math.PI * 2);
        springs.move(quick());
    }

    /** Somebody's hand is exactly there, whatever its springs want. */
    final void hold(int which, Vector3f place) {
        springs.hold(which, place.x);
        springs.hold(which + 1, place.y);
        springs.hold(which + 2, place.z);
    }

    /** Both stand and breathe, now on one foot and now on the other; the film says the rest. */
    private void settle() {
        double breath = Math.sin(age * 0.1);
        goal[KNEES] = 0;
        goal[SWAY] = 0.9 * Math.sin(age * 0.047 + 1);
        goal[HIS_SWAY] = 0.8 * Math.sin(age * 0.053) * (1 - much);
        for (int which = -1; which <= 1; which += 2) {
            set(which < 0 ? RIGHT : LEFT, which * 6.4 + 0.5 * goal[SWAY], 12.4 + 0.35 * breath, 1 + 0.4 * which * goal[SWAY]);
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
        return turn(at[PITCH], at[YAW], -1.3 * at[SWAY]);
    }

    private Vector3f hips() {
        return new Vector3f((float) at[SWAY], 12 - (float) at[KNEES], 0);
    }

    /** Of a place on the head, in pixels from its joint; the result is in blocks. */
    final Vector3f onHead(float x, float y, float z) {
        return head().transform(new Vector3f(x, y, z)).add(leaning().transform(new Vector3f(0, 12, 0))).add(hips()).mul(PIXEL);
    }

    /** Right before the skin. */
    final Vector3f temple() {
        return onHead(side * (TEMPLE_X + 0.4f), TEMPLE_Y, TEMPLE_Z);
    }

    final Map<Part, Placed> player(float yaw) {
        Puppet puppet = new Puppet();
        puppet.hip.set(hips());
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


    final Quaternionf facing() {
        return new Quaternionf().rotationY((float) faces());
    }

    /** A place on his chest, in pixels from his hips; the result is in his pixels, too. */
    final Vector3f onChest(float x, float y, float z) {
        return bowed().transform(new Vector3f(x, y, z)).add((float) at[HIS_SWAY], 12, 0);
    }

    final Quaternionf bowed() {
        return turn(at[HIS], at[HIS + 1], -1.3 * at[HIS_SWAY]);
    }

    final Map<Part, Placed> visitor(float yaw) {
        Puppet puppet = new Puppet();
        double lowest = 0;
        for (int i = 0; i < 2; i++) {
            double part = (phase + i * 0.5) % 1;
            double ahead = NpcPose.forward(part, going) * much;
            puppet.soles[i].set(i == 0 ? -2 : 2, (float) (1.2 * NpcPose.lifted(part, going) * much), (float) ahead);
            lowest = Math.max(lowest, Math.abs(ahead));
        }
        puppet.hip.set((float) at[HIS_SWAY], (float) Math.sqrt(144 - Math.min(80, lowest * lowest)) - 0.1f, 0);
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
