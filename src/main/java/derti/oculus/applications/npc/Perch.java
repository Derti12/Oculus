package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.turn;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A conversation with Gerbi: he runs up the leg of the player and talks from a shoulder. For every answer he goes to
 * the other one, always behind the back, or he hangs on an arm that the player holds out. At the end he jumps off and
 * runs back to his place. All of it is quick: he has no time. Every tick once.
 * No game classes.
 * <p>
 * Places are in blocks from the feet of the player, who looks to the south (+Z); their left is east (+X). Those of
 * his way are in pixels of the player's body, see {@link Puppet}.
 */
final class Perch {

    /** Ticks since the beginning: he is at the foot, he is on the shoulder, and the conversation begins. */
    static final int FOOT = 11;
    static final int UP = FOOT + 12;
    static final int TALKS = UP + 8;
    /** Ticks since the end: he is on the ground, he runs, he is at home, and it is over. */
    static final int LANDS = 9;
    static final int RUNS = LANDS + 2;
    static final int HOME = RUNS + 13;
    static final int OVER = HOME + 8;

    private static final float PIXEL = Puppet.PIXEL;
    /** A jacket is a little outside of the back. */
    private static final float BACK = -2.6f;
    /** On the very edge, his legs hang down: nearer he would be inside of the head. */
    static final float SHOULDER_X = 9.2f;
    /** Degrees the head may turn while he is beside it: its corners would go through him. */
    private static final double BESIDE = 8;
    /** Where he holds on, on the only arm the camera has room for beside the answers. */
    private static final int ARM = -1;
    private static final float GRIP_X = 12.4f;
    private static final float GRIP_Y = 20.2f;
    /** Ticks in which an arm comes up before he goes there. */
    private static final int RAISE = 6;

    private static final int HEAD_PITCH = 0;
    private static final int HEAD_YAW = 1;
    private static final int HEAD_ROLL = 2;
    private static final int PITCH = 3;
    private static final int YAW = 4;
    private static final int ROLL = 5;
    private static final int HIP_X = 6;
    private static final int HIP_Y = 7;
    private static final int RIGHT = 8;
    private static final int LEFT = 11;
    private static final int AXES = 14;

    /** What he does on his way, which others may hear. */
    enum Cue { STEP, JUMP, LAND }

    /** @param up away from what he stands on @param ticks from the one before */
    private record Key(Vector3f at, Quaternionf turn, int ticks) {
    }

    private final Vector3f home;
    private final Quaternionf homeTurn;
    private final int side;
    private final RandomGenerator random;
    private final StumpPose stump;
    private final Springs springs = new Springs(AXES).head(HEAD_PITCH).hand(RIGHT).hand(LEFT);
    private final double[] at = springs.at;
    private final double[] goal = springs.goal;
    private final List<Key> way = new ArrayList<>();
    private final List<Cue> heard = new ArrayList<>();
    /** Ticks since the last of {@link #way} that he has passed. */
    private int gone;
    private Key from;
    /** How fast he was there. */
    private Vector3f fast = new Vector3f();
    private Vector3f spot;
    private Quaternionf facing;
    private double phase;
    private double walks;
    private double hanging;
    private double swing;
    private double swinging;
    private int age;
    /** Ticks since the end began; 0: not yet. */
    private int since;
    /** The shoulder he is on or goes to: 1 the left one. */
    private int perched = 1;
    private boolean hangs;
    /** Ticks until he may go along the arm. */
    private int arm;
    private boolean answers;
    private Gesture gesture = Gesture.STAND;
    private int acted;
    private final Vector3f calm = new Vector3f(0, 0.4f, 1);

    /**
     * @param home where he lives @param yaw the way he looks there, in degrees from the way the player looks, as the game counts
     * @param side of the cameras: 1 is to the left of the player
     */
    Perch(Vector3f home, float yaw, double side, RandomGenerator random) {
        this.home = new Vector3f(home).div(PIXEL);
        this.side = side < 0 ? -1 : 1;
        this.random = random;
        homeTurn = new Quaternionf().rotationY((float) Math.toRadians(-yaw));
        stump = new StumpPose(random.nextInt(1000));
        from = new Key(this.home, homeTurn, 0);
        spot = new Vector3f(this.home);
        facing = new Quaternionf(homeTurn);
        // Straight at the foot, up the leg, round the hip, and up the back to the shoulder.
        Vector3f foot = new Vector3f(2.8f, 0, 5);
        Vector3f run = new Vector3f(foot).sub(this.home).setComponent(1, 0);
        run = run.length() < 0.5f ? new Vector3f(0, 0, -1) : run.normalize();
        Vector3f behind = new Vector3f(0, 0, -1);
        go(3, new Vector3f(this.home), new Vector3f(0, 1, 0), run);
        go(FOOT - 3, foot, new Vector3f(0, 1, 0), run);
        go(2, new Vector3f(2.6f, 2.5f, 2.4f), new Vector3f(0, 0, 1), new Vector3f(0, 1, 0));
        go(2, new Vector3f(4.3f, 7, 0.6f), new Vector3f(1, 0, 0), new Vector3f(0, 1, -0.6f));
        go(2, new Vector3f(3, 12, BACK), behind, new Vector3f(-0.2f, 1, 0));
        go(3, new Vector3f(8.6f, 19.5f, BACK), behind, new Vector3f(0, 1, 0));
        shoulder(3);
        goals();
        springs.settle();
    }

    // ── his way ──────────────────────────────────────────────────

    private void go(int ticks, Vector3f to, Vector3f up, Vector3f ahead) {
        Vector3f y = new Vector3f(up).normalize();
        Vector3f z = new Vector3f(ahead).sub(new Vector3f(y).mul(ahead.dot(y))).normalize();
        way.add(new Key(to, new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(y).cross(z), y, z)), ticks));
    }

    private void shoulder(int ticks) {
        go(ticks, new Vector3f(perched * SHOULDER_X, 24, 0.4f), new Vector3f(0, 1, 0), new Vector3f(-perched * 0.1f, 0, 1));
    }

    /** The next answer: he goes somewhere else. */
    void onward() {
        if (age < TALKS || since > 0) {
            return;
        }
        arrive();
        if (hangs) { // up again, and on to the other side
            hangs = false;
            go(3, new Vector3f(ARM * GRIP_X, 19, 5.5f), new Vector3f(0, 1, 0.4f), new Vector3f(0, 0, -1));
            go(3, new Vector3f(ARM * GRIP_X, 24.1f, 0.4f), new Vector3f(0, 1, 0), new Vector3f(-ARM, 0, 0));
            cross();
        } else if (perched == ARM && random.nextInt(5) < 2) {
            hangs = true;
            arm = RAISE;
            Vector3f out = new Vector3f(ARM, 0, 0);
            go(RAISE, new Vector3f(ARM * SHOULDER_X, 24, 0.4f), new Vector3f(0, 1, 0), out);
            go(4, new Vector3f(ARM * GRIP_X, 24.1f, 0.4f), new Vector3f(0, 1, 0), out);
            go(3, new Vector3f(ARM * GRIP_X, 19, 5), new Vector3f(0, 1, 0.3f), new Vector3f(0, 0, 1));
            go(3, new Vector3f(ARM * GRIP_X, GRIP_Y - StumpPose.REACH / PIXEL, 0.4f), new Vector3f(0, 1, 0), new Vector3f(-ARM * 0.3f, 0, 1));
        } else {
            cross();
        }
    }

    /** From this shoulder to the other one: right below the neck, or down to the belt and up again. */
    private void cross() {
        int s = perched;
        Vector3f behind = new Vector3f(0, 0, -1);
        perched = -s;
        // He turns round first and goes over the edge headlong: sideways he would fall through the head.
        go(3, new Vector3f(s * SHOULDER_X, 24, -0.8f), new Vector3f(0, 1, 0), behind);
        go(3, new Vector3f(s * 7.5f, 19.5f, BACK), behind, new Vector3f(-s * 0.2f, -1, 0));
        if (random.nextBoolean()) {
            go(4, new Vector3f(-s * 3, 17.5f, BACK), behind, new Vector3f(-s, 0, 0));
        } else {
            go(3, new Vector3f(s * 2.6f, 13, BACK), behind, new Vector3f(-s * 0.5f, -1, 0));
            go(2, new Vector3f(-s * 2.6f, 13, BACK), behind, new Vector3f(-s, 0, 0));
        }
        go(3, new Vector3f(-s * 8.6f, 19.5f, BACK), behind, new Vector3f(0, 1, 0));
        shoulder(3);
    }

    /** Whoever reads quickly does not wait for him: he is there already. */
    private void arrive() {
        if (!way.isEmpty()) {
            from = way.getLast();
            fast = new Vector3f();
            way.clear();
            gone = 0;
        }
    }

    /** The conversation is over: down, and back home. */
    void part() {
        since = 1;
        from = new Key(new Vector3f(spot), new Quaternionf(facing), 0);
        fast = new Vector3f();
        way.clear();
        gone = 0;
        Vector3f landing = new Vector3f(perched * 8, 0, 17);
        Vector3f back = new Vector3f(home).sub(landing).setComponent(1, 0);
        back = back.length() < 0.5f ? new Vector3f(0, 0, 1) : back.normalize();
        Vector3f top = new Vector3f(0, 1, 0);
        go(LANDS - 1, landing, top, new Vector3f(0, 0, 1));
        go(RUNS - LANDS, new Vector3f(landing), top, back);
        go(HOME - RUNS, new Vector3f(home), top, back);
        way.add(new Key(new Vector3f(home), homeTurn, 4));
        heard.add(Cue.JUMP);
    }

    void act(Gesture next) {
        if (gesture != next) {
            gesture = next;
            acted = 0;
        }
    }

    /** @param player the player speaks now, not he */
    void speaker(boolean player) {
        answers = player;
    }

    void tick() {
        tick(Mimic.Beat.SILENT);
    }

    /** @param beat where he is in his words */
    void tick(Mimic.Beat beat) {
        age++;
        since += since > 0 ? 1 : 0;
        acted++;
        arm = Math.max(0, arm - 1);
        if (gesture.ticks > 0 && acted >= gesture.ticks) {
            act(Gesture.STAND);
        }
        Vector3f before = new Vector3f(spot);
        travel();
        double steps = spot.distance(before);
        boolean leaps = since > 0 && since <= LANDS;
        walks += ((steps > 0.25 && !leaps ? 1 : 0) - walks) * 0.5;
        double turned = phase;
        phase = (phase + (leaps ? 0 : steps / 7)) % 1;
        if (walks > 0.5 && (turned < 0.5) != (phase < 0.5)) {
            heard.add(Cue.STEP);
        }
        if (since == LANDS) {
            heard.add(Cue.LAND);
        }
        double wasHanging = hanging;
        hanging += ((hangs && way.isEmpty() && since == 0 ? 1 : 0) - hanging) * 0.5;
        swinging += wasHanging < 0.05 && hanging > 0.05 ? 5 : 0;
        swinging += -swing * 0.035 - swinging * 0.03 + (hangs ? 0.12 * Math.sin(age * 0.19) : -swinging * 0.3);
        swing += swinging;
        stump.walk(phase, walks);
        stump.hang(hanging);
        stump.beside(beside() ? perched : 0, way.isEmpty() && since == 0 && !hangs);
        // From the shoulder he looks at the face beside him; on his way ahead.
        boolean sits = way.isEmpty() && since == 0;
        stump.tick(leaps ? Gesture.START : gesture, leaps ? Math.min(6, since) : acted, sits, sits ? perched * 26 : 0, -8, beat);
        goals();
        springs.move(0);
        calm.lerp(new Vector3f(spot).mul(PIXEL), age < 3 ? 1 : 0.2f);
    }

    /** Whether he is next to the head. */
    private boolean beside() {
        return spot.y > 14 && Math.abs(spot.x) < 12.5;
    }

    private void travel() {
        if (way.isEmpty()) {
            spot = new Vector3f(from.at());
            facing = new Quaternionf(from.turn());
            return;
        }
        Key to = way.getFirst();
        gone++;
        double part = Math.min(1, gone / (double) to.ticks());
        boolean leaps = since > 0 && since <= LANDS;
        Vector3f then = leaps || way.size() < 2 ? new Vector3f() : passes(from, to, way.get(1));
        spot = leaps ? new Vector3f(from.at()).lerp(to.at(), (float) part) : curve(from.at(), fast, to.at(), then, (float) part, to.ticks());
        facing = new Quaternionf(from.turn()).slerp(to.turn(), (float) NpcPose.smooth(Math.min(1, part * 1.4)));
        if (leaps) { // a jump
            spot.y += (float) (Math.sin(Math.PI * part) * 6);
        }
        if (gone >= to.ticks()) {
            from = to;
            fast = then;
            way.removeFirst();
            gone = 0;
        }
    }

    /** How fast he goes by a place on his way, in pixels a tick; he stops where he only turns round. */
    private static Vector3f passes(Key before, Key here, Key after) {
        if (before.at().distance(here.at()) < 0.1f || here.at().distance(after.at()) < 0.1f) {
            return new Vector3f();
        }
        return new Vector3f(after.at()).sub(before.at()).div(here.ticks() + after.ticks());
    }

    /** Round the corners instead of from one to the next. */
    private static Vector3f curve(Vector3f from, Vector3f begins, Vector3f to, Vector3f ends, float part, int ticks) {
        float two = part * part;
        float three = two * part;
        return new Vector3f(from).mul(2 * three - 3 * two + 1).add(new Vector3f(begins).mul((three - 2 * two + part) * ticks))
                .add(new Vector3f(to).mul(3 * two - 2 * three)).add(new Vector3f(ends).mul((three - two) * ticks));
    }

    // ── what is asked about it ───────────────────────────────────

    int age() {
        return age;
    }

    int since() {
        return since;
    }

    /** Whether the camera belongs to the scene: at the beginning and at the end. */
    boolean films() {
        return age < TALKS || since > 0;
    }

    boolean over() {
        return since >= OVER;
    }

    boolean hangs() {
        return hangs;
    }

    int perched() {
        return perched;
    }

    /** Since the last call. */
    List<Cue> heard() {
        List<Cue> all = List.copyOf(heard);
        heard.clear();
        return all;
    }

    /** Under his feet, in blocks. */
    Vector3f spot() {
        return held(spot).mul(PIXEL);
    }

    // ── bodies ───────────────────────────────────────────────────

    private Quaternionf leaning() {
        return turn(at[PITCH], at[YAW], at[ROLL]);
    }

    /** What is above the hips moves with them. */
    private Vector3f held(Vector3f pixels) {
        float part = since > 0 ? 0 : Math.clamp((pixels.y - 8) / 6, 0, 1);
        Vector3f hip = new Vector3f(0, 12, 0);
        Vector3f moved = leaning().transform(new Vector3f(pixels).sub(hip)).add(hip).add((float) at[HIP_X], (float) at[HIP_Y], 0);
        return new Vector3f(pixels).lerp(moved, part);
    }

    /** @param yaw all of it is turned this way, as the game counts it */
    Map<Part, Placed> stump(float yaw) {
        Vector3f feet = held(spot);
        Quaternionf root = new Quaternionf(facing);
        if (hanging > 0.01) { // like a pendulum, about his hands
            Quaternionf swings = new Quaternionf().rotationZ((float) Math.toRadians(swing * hanging));
            Vector3f hands = new Vector3f(0, StumpPose.REACH / PIXEL, 0);
            feet.add(hands).sub(swings.transform(new Vector3f(hands)));
            root.premul(swings);
        }
        Map<Part, Placed> parts = stump.place(feet.mul(PIXEL), root);
        Puppet.turn(parts, yaw);
        return parts;
    }

    Map<Part, Placed> player(float yaw) {
        Puppet puppet = new Puppet();
        puppet.hip.set((float) at[HIP_X], 12 + (float) Math.min(0, at[HIP_Y]), 0);
        puppet.body = leaning();
        puppet.head = turn(at[HEAD_PITCH], at[HEAD_YAW], at[HEAD_ROLL]);
        for (int i = 0; i < 2; i++) {
            int hand = i == 0 ? RIGHT : LEFT;
            puppet.hands[i].set((float) at[hand], (float) at[hand + 1], (float) at[hand + 2]);
        }
        puppet.spread = (float) (hangs ? 1 - ramp(arm, 0, RAISE) : 0);
        Map<Part, Placed> parts = puppet.place();
        Puppet.turn(parts, yaw);
        return parts;
    }

    private void goals() {
        double breath = Math.sin(age * 0.1);
        double sways = Math.sin(age * 0.047);
        goal[HIP_X] = 0.4 * sways;
        goal[HIP_Y] = -0.2 + 0.2 * breath;
        goal[PITCH] = 1 + breath;
        goal[YAW] = 2 * sways;
        goal[ROLL] = 0;
        for (int which = -1; which <= 1; which += 2) {
            int hand = which < 0 ? RIGHT : LEFT;
            goal[hand] = which * (6.6 + 0.3 * breath);
            goal[hand + 1] = 12.5 + 0.5 * breath;
            goal[hand + 2] = 1 + 0.6 * sways * which;
        }
        // The eyes follow him.
        Vector3f look = new Vector3f(spot).sub(0, 27, 0);
        double aside = Math.toDegrees(Math.atan2(look.x, Math.max(3, look.z + 4)));
        double low = -Math.toDegrees(Math.atan2(look.y, Math.max(4, Math.hypot(look.x, look.z))));
        double most = beside() ? BESIDE : 44;
        goal[HEAD_YAW] = Math.clamp(aside * 0.62, -most, most);
        goal[HEAD_PITCH] = Math.clamp(low, -24, 48);
        goal[HEAD_ROLL] = 0;
        if (since > 0) {
            return;
        }
        if (age < UP) { // one foot is not lifted, but the player would like to
            double climbs = ramp(age, FOOT - 2, FOOT + 6);
            goal[PITCH] += 6 * climbs;
            goal[ROLL] += -4 * climbs;
            reach(RIGHT, -10.5, 15, 3, climbs);
            reach(LEFT, 11.5, 17, 4, climbs);
        } else if (hangs) {
            double up = 1 - ramp(arm, 0, RAISE);
            double heavy = hanging;
            goal[ROLL] += -ARM * 5 * heavy;
            goal[HIP_X] += -ARM * 1.4 * heavy;
            reach(RIGHT, ARM * 15.2, 22.4 - 0.7 * heavy + 0.25 * Math.sin(age * 0.8) * heavy, 0.6, up);
            goal[HEAD_YAW] = ARM * (beside() ? BESIDE : 38);
            goal[HEAD_PITCH] = 14;
        } else if (way.isEmpty()) { // he has a weight, and he is very near
            goal[ROLL] += -perched * 2.5;
            goal[HEAD_YAW] = perched * BESIDE;
            goal[HEAD_PITCH] = answers ? 2 + 3 * Math.sin(age * 0.3) : 4;
            goal[HEAD_ROLL] = perched * 8; // away from him
            reach(perched > 0 ? LEFT : RIGHT, perched * 9.6, 13.4, 1.5, 1); // so that he does not slide off
            if (answers) {
                double wave = Math.sin(age * 0.2);
                reach(perched > 0 ? RIGHT : LEFT, -perched * (7.5 + wave), 17.5 + 1.2 * wave, 6.5, 1);
            }
        }
    }

    private void reach(int hand, double x, double y, double z, double part) {
        goal[hand] += (x - goal[hand]) * part;
        goal[hand + 1] += (y - goal[hand + 1]) * part;
        goal[hand + 2] += (z - goal[hand + 2]) * part;
    }

    // ── the camera, while it belongs to the scene ────────────────

    View view() {
        if (since == 0) {
            float far = Math.max(1.6f, home.z * PIXEL);
            if (age < FOOT - 1) { // low beside his way
                return View.between(0, new Vector3f(side * 1.75f, 0.62f, far * 0.55f + 0.7f), new Vector3f(side * 1.6f, 0.5f, far * 0.5f + 0.4f),
                        new Vector3f(calm.x * 0.6f, calm.y + 0.3f, calm.z * 0.8f), new Vector3f(calm.x * 0.6f, calm.y + 0.3f, calm.z * 0.8f), age / (double) FOOT);
            }
            double rises = ramp(age, FOOT, UP + 6); // up with him, to where the conversation is seen from
            return View.between(1, new Vector3f(side * 0.95f, 0.8f, 1.75f), new Vector3f(side * 0.4f, 1.62f, 1.7f),
                    new Vector3f(0, 0.5f, 0), new Vector3f(0, 1.58f, 0), rises);
        }
        if (since < RUNS + 2) {
            return View.between(2, new Vector3f(side * 1.8f, 1.2f, 2.4f), new Vector3f(side * 2, 1.05f, 2.6f),
                    new Vector3f(0, 0.95f + 0.1f * calm.y, 0.35f), new Vector3f(0, 0.9f + 0.1f * calm.y, 0.35f), since / (double) (RUNS + 2));
        }
        Vector3f there = new Vector3f(home).mul(PIXEL);
        Vector3f aim = new Vector3f(there.x * 0.8f, there.y + 0.45f, Math.max(0.9f, there.z));
        return View.between(3, new Vector3f(side * 0.9f, 1.8f, -1.15f), new Vector3f(side * 0.8f, 1.72f, -0.9f), aim, aim,
                Math.min(1, (since - RUNS - 2) / (double) (OVER - RUNS - 2)));
    }
}
