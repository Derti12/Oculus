package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.snap;
import static derti.oculus.applications.npc.MerchantPose.turn;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What happens in the nightmare of somebody with an implant. Darkness; a spotlight goes on, and the player sits alone
 * in an empty theater. They look around; then through their own eyes: on the seat beside them they sit themselves and
 * tear the implant out of their temple, and get it out. No game classes.
 * <p>
 * Places are in blocks from the floor under the seat of the player, who looks to the south (+Z); their left is +X.
 */
final class NightmarePath {

    /** Ticks since the beginning: the spotlight goes on. */
    static final int LIGHT = 36;
    /** From here on through the eyes of the player, who turns to the left at {@link #TURN}. */
    static final int OWN = LIGHT + 104;
    static final int TURN = OWN + 20;
    static final int SEES = TURN + 15;
    /** The double pulls; with the last pull it comes out. */
    static final int[] TUGS = {SEES + 14, SEES + 36, SEES + 60};
    static final int TORN = TUGS[2] + 7;
    /** It looks at the player. */
    static final int FACES = TORN + 6;
    static final int BLACK = TORN + 26;
    static final int OVER = BLACK + 8;

    /** Of a seat with its armrests. */
    static final float APART = 1.19f;
    private static final float ROW = 1.3f;
    private static final float STEP = 0.3f;
    /** Of the implant, compared with the body. */
    static final float IMPLANT = 0.75f * NpcPose.SCALE;
    private static final float PIXEL = Puppet.PIXEL;
    private static final float HIP = 9.3f;
    /** On the right temple, in pixels from the neck. */
    private static final Vector3f TEMPLE = new Vector3f(-4.75f, 4.6f, 0.9f);

    private static final Vector3f CAMERA = new Vector3f(0, 2.1f, 2.75f);
    private static final Vector3f AIM = new Vector3f(0, 1.12f, 0);

    /** @param light of 15 */
    record Chair(Vector3f at, int light) {
    }

    /** Stepped like in a theater, every second row between the seats of the one before it. */
    static List<Chair> chairs() {
        List<Chair> chairs = new ArrayList<>();
        int[][] lights = {{7, 12, 12, 7}, {8, 14, 15, 14, 8}, {9, 14, 14, 9}, {8, 11, 8}, {5, 5}};
        for (int row = 0; row < lights.length; row++) {
            int count = lights[row].length;
            for (int i = 0; i < count; i++) {
                chairs.add(new Chair(new Vector3f((i - (count - 1) / 2f) * APART, (1 - row) * STEP, (row - 1) * ROW), lights[row][i]));
            }
        }
        return chairs;
    }

    private static final int LEAN = 0;
    private static final int TWIST = 1;
    private static final int ROLL = 2;
    private static final int HEAD_PITCH = 3;
    private static final int HEAD_YAW = 4;
    private static final int HEAD_ROLL = 5;
    private static final int RIGHT = 6;
    private static final int LEFT = 9;
    private static final int AXES = 12;

    /** Somebody who sits, on springs. */
    private static final class Sitter {

        private final double[] at = new double[AXES];
        private final double[] speed = new double[AXES];
        private final double[] goal = new double[AXES];

        private void hand(int which, double x, double y, double z, double part) {
            goal[which] += (x - goal[which]) * part;
            goal[which + 1] += (y - goal[which + 1]) * part;
            goal[which + 2] += (z - goal[which + 2]) * part;
        }

        private void body(double lean, double twist, double roll, double pitch, double yaw, double headRoll) {
            goal[LEAN] = lean;
            goal[TWIST] = twist;
            goal[ROLL] = roll;
            goal[HEAD_PITCH] = pitch;
            goal[HEAD_YAW] = yaw;
            goal[HEAD_ROLL] = headRoll;
        }

        private void move(double quick) {
            for (int i = 0; i < AXES; i++) {
                speed[i] += (goal[i] - at[i]) * (0.12 + 0.3 * quick) - speed[i] * (0.52 + 0.2 * quick);
                at[i] += speed[i];
            }
        }

        private Vector3f neck() {
            return turn(at[LEAN], at[TWIST], at[ROLL]).transform(new Vector3f(0, 12, 0)).add(0, HIP, 0);
        }

        private Quaternionf head() {
            return turn(at[HEAD_PITCH], at[HEAD_YAW], at[HEAD_ROLL]);
        }

        private Vector3f onHead(Vector3f place) {
            return head().transform(new Vector3f(place)).add(neck());
        }

        private Map<Part, Placed> place(double feet) {
            Puppet puppet = new Puppet();
            puppet.hip.set(0, HIP, 0);
            puppet.body = turn(at[LEAN], at[TWIST], at[ROLL]);
            puppet.head = head();
            puppet.knees = new Vector3f(0, 1, 0.35f).normalize();
            for (int i = 0; i < 2; i++) {
                int hand = i == 0 ? RIGHT : LEFT;
                puppet.hands[i].set((float) at[hand], (float) at[hand + 1], (float) at[hand + 2]);
                double kicks = feet * (i == 0 ? 1 : -0.7);
                puppet.soles[i].set((i == 0 ? -1 : 1) * 2.2f, (float) Math.max(0, 1.6 * kicks), (float) (7.4 + 1.8 * kicks));
            }
            return puppet.place();
        }
    }

    private final Sitter player = new Sitter();
    private final Sitter copy = new Sitter();
    private int age;

    NightmarePath() {
        goals();
        System.arraycopy(player.goal, 0, player.at, 0, AXES);
        System.arraycopy(copy.goal, 0, copy.at, 0, AXES);
    }

    void tick() {
        age++;
        goals();
        player.move(pulse(age, LIGHT, 20));
        double quick = pulse(age, TORN - 4, 26);
        for (int tug : TUGS) {
            quick = Math.max(quick, pulse(age, tug - 2, 14));
        }
        copy.move(quick);
    }

    int age() {
        return age;
    }

    /** Which pull begins just now, from 1; 0: none. */
    int tug() {
        for (int i = 0; i < TUGS.length; i++) {
            if (age == TUGS[i]) {
                return i + 1;
            }
        }
        return 0;
    }

    /** Whether something happens so fast that it must not be smoothed. */
    boolean sharp() {
        for (int tug : TUGS) {
            if (age >= tug && age < tug + 4) {
                return true;
            }
        }
        return age >= LIGHT && age < LIGHT + 4 || age >= TORN && age < TORN + 5;
    }

    // ── light ────────────────────────────────────────────────────

    boolean dark() {
        return age < LIGHT || age >= BLACK;
    }

    /** The lamp does not like what happens here. */
    boolean flickers() {
        int since = age - OWN;
        return age >= LIGHT + 3 && age < LIGHT + 5 || since >= -8 && since < -6 || since >= -4 && since < 0
                || age >= TUGS[1] + 2 && age < TUGS[1] + 4 || age >= TORN && age < TORN + 2 || age >= TORN + 14 && age % 5 < 2;
    }

    // ── the camera ───────────────────────────────────────────────

    /** Only along where it looks, or the round light before it would slip away. */
    View view() {
        if (age < OWN) {
            float near = 0.13f * (float) ramp(age, LIGHT, OWN + 40);
            return View.of(0, new Vector3f(CAMERA).lerp(AIM, near), AIM);
        }
        double turned = swift(age, TURN, SEES);
        double breath = Math.sin(age * 0.17);
        double shock = snap(age, SEES + 2, 8);
        double jolt = 0;
        for (int tug : TUGS) {
            jolt += pulse(age, tug, 7);
        }
        jolt += 1.8 * pulse(age, TORN, 8);
        double away = pulse(age, FACES + 1, 50);
        // Leans away from what sits there.
        Vector3f eye = new Vector3f((float) (-0.07 * shock - 0.09 * away), (float) (1.53 + 0.01 * breath), (float) (0.1 + 0.13 * turned + 0.03 * shock));
        double yaw = -91 * turned + 7 * ramp(age, OWN, OWN + 10) * (1 - turned) + 0.7 * breath + 1.4 * jolt;
        double pitch = 7 - 3 * turned + 0.6 * Math.sin(age * 0.11) - 2.2 * jolt - 2 * away;
        double yawing = Math.toRadians(yaw);
        double pitching = Math.toRadians(pitch);
        Vector3f aim = new Vector3f((float) (-Math.sin(yawing) * Math.cos(pitching)), (float) -Math.sin(pitching), (float) (Math.cos(yawing) * Math.cos(pitching)));
        return new View(1, eye, aim.add(eye), true);
    }

    private static double swift(int age, int from, int to) {
        double part = Math.clamp((age - from) / (double) (to - from), 0, 1);
        return part * part * part * (part * (part * 6 - 15) + 10);
    }

    // ── the bodies ───────────────────────────────────────────────

    private void goals() {
        double breath = Math.sin(age * 0.13);
        sit(breath);
        struggle(breath);
    }

    /** The player: blinded, a hand before the eyes, then looks to both sides and up into the lamp. */
    private void sit(double breath) {
        double sleeps = 1 - snap(age, LIGHT + 1, 4);
        double blind = snap(age, LIGHT + 1, 4) * (1 - ramp(age, LIGHT + 20, LIGHT + 36));
        double shields = snap(age, LIGHT + 5, 8) * (1 - ramp(age, LIGHT + 26, LIGHT + 40));
        double right = ramp(age, LIGHT + 36, LIGHT + 45) * (1 - ramp(age, LIGHT + 53, LIGHT + 62));
        double left = ramp(age, LIGHT + 55, LIGHT + 64) * (1 - ramp(age, LIGHT + 72, LIGHT + 80));
        double up = ramp(age, LIGHT + 75, LIGHT + 83) * (1 - ramp(age, LIGHT + 90, LIGHT + 97));
        double listens = ramp(age, LIGHT + 94, LIGHT + 102);
        player.body(-6 + 1.2 * breath + 7 * sleeps - 7 * blind + 5 * (left + right), 9 * left - 9 * right, 0,
                5 + 24 * sleeps + 13 * blind + 4 * (left + right) - 34 * up + 0.8 * breath, 56 * left - 56 * right - 16 * blind + 20 * listens,
                5 * sleeps - 5 * (left - right) - 5 * listens);
        for (int side = -1; side <= 1; side += 2) {
            int hand = side < 0 ? RIGHT : LEFT;
            player.goal[hand] = side * 3;
            player.goal[hand + 1] = 12.7 + 0.15 * breath;
            player.goal[hand + 2] = 6.2;
        }
        player.hand(RIGHT, -0.6, 27.5, 9, shields);
        // Under the eyes the hands do not know where to go.
        double afraid = ramp(age, SEES, SEES + 12);
        player.hand(LEFT, 1.4, 14 + 0.3 * Math.sin(age * 1.1), 6.6, afraid);
        player.hand(RIGHT, -1.4, 14 + 0.3 * Math.sin(age * 1.2), 7, afraid);
    }

    private double loose() {
        return 1.1 * snap(age, TUGS[0] + 1, 4) + 1.4 * snap(age, TUGS[1] + 1, 4) + 0.9 * ramp(age, TUGS[2], TORN);
    }

    /** The double: a fist around the implant, the other hand holds on to the seat, later to the head. */
    private void struggle(double breath) {
        double pull = 0;
        for (int i = 0; i < TUGS.length; i++) {
            int end = i == 2 ? TORN + 1 : TUGS[i] + 12;
            pull = Math.max(pull, snap(age, TUGS[i], 4) * (1 - ramp(age, end - 5, end)));
        }
        double free = snap(age, TORN, 4);
        double faces = snap(age, FACES, 7);
        double trembles = (1 - free) * (0.5 + pull) * Math.sin(age * 1.9);
        copy.body(12 - 16 * pull + 2 * breath - 9 * free, -12 - 10 * pull - 16 * faces, 5 * pull - 9 * free + 7 * faces,
                16 - 26 * pull + trembles - 10 * free, -14 + 8 * pull + 22 * free - 74 * faces, 9 + 17 * pull + 2 * trembles - 28 * free + 26 * faces);
        double both = ramp(age, TUGS[1] + 14, TUGS[1] + 21);
        copy.goal[LEFT] = 8.4;
        copy.goal[LEFT + 1] = 12;
        copy.goal[LEFT + 2] = 6.5;
        Vector3f brow = copy.onHead(new Vector3f(3.4f, 5.6f, 5.2f));
        copy.hand(LEFT, brow.x, brow.y, brow.z, both * (1 - free));
        copy.hand(LEFT, 8.6, 13, 6, free);
        Vector3f fist = copy.onHead(new Vector3f(TEMPLE).add(-2.4f - (float) loose(), -0.6f, 0.6f));
        copy.goal[RIGHT] = fist.x - 0.7 * pull;
        copy.goal[RIGHT + 1] = fist.y + 0.3 * trembles;
        copy.goal[RIGHT + 2] = fist.z;
        copy.hand(RIGHT, -5.5, 17.5 + 0.5 * Math.sin(age * 1.4), 10.5, free);
    }

    /** All parts of the player. */
    Map<Part, Placed> place() {
        return player.place(0);
    }

    /** The double; it is there only when nobody looks from outside any more. */
    Map<Part, Placed> placeCopy() {
        double kicks = 0;
        for (int tug : TUGS) {
            kicks += pulse(age, tug, 13);
        }
        Map<Part, Placed> parts = copy.place(kicks + 0.8 * pulse(age, TORN, 10));
        parts.replaceAll((part, placed) -> new Placed(new Vector3f(placed.at()).add(APART, 0, 0), placed.turn()));
        return parts;
    }

    boolean copied() {
        return age >= OWN;
    }

    /** On the temple of the player. */
    Placed implant() {
        return new Placed(player.onHead(TEMPLE).mul(PIXEL), player.head());
    }

    /** That of the double, first in the temple and then in the hand, with its wires down. */
    Placed torn() {
        Vector3f in = copy.onHead(new Vector3f(TEMPLE).sub((float) loose(), 0, 0));
        Quaternionf turned = copy.head();
        float free = (float) snap(age, TORN, 4);
        if (free > 0) {
            Placed arm = copy.place(0).get(Part.RIGHT_FOREARM); // where the hand really is: it cannot reach everything
            Vector3f held = arm.turn().transform(new Vector3f(0, -7.2f, 0)).add(new Vector3f(arm.at()).div(PIXEL)).add(-0.6f, 0.9f, 0);
            in.lerp(held, free);
            turned.slerp(turn(10 * Math.sin(age * 0.5), -35, 62 + 9 * Math.sin(age * 0.7)), free);
        }
        return new Placed(in.mul(PIXEL).add(APART, 0, 0), turned);
    }

    /** What stays where it was. */
    Placed hole() {
        return new Placed(copy.onHead(new Vector3f(TEMPLE).add(0.2f, 0, 0)).mul(PIXEL).add(APART, 0, 0), copy.head());
    }

    // ── dust ─────────────────────────────────────────────────────

    /** Where a speck of dust floats in the light. */
    static Vector3f mote(int which, double age) {
        double x = (which * 0.7548777) % 1 * 2 - 1;
        double y = ((which * 0.5698403) % 1 + age * (0.0006 + which % 4 * 0.0003)) % 1;
        double z = (which * 0.3819660) % 1 * 2 - 1;
        return new Vector3f((float) (x * 2.2 + 0.1 * Math.sin(age * 0.02 + which)), (float) (2.9 - y * 2.7), (float) (0.6 + z * 1.9 + 0.1 * Math.cos(age * 0.017 + which)));
    }
}
