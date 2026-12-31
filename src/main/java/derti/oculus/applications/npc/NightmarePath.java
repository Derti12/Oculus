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
 * pull at something in their temple. It is the implant; the double gives it to the player, who throws it away over the
 * seats before them. The double is glad to be rid of it and talks. In the end it stands up, applauds the stage, turns to
 * the player, reaches for their temple and begins to pull out the wires there. No game classes.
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
    /** The double pulls wires out of its temple; with the last pull the implant comes too. */
    static final int[] TUGS = {SEES + 12, SEES + 32, SEES + 52};
    static final int TORN = TUGS[2] + 8;
    /** It looks at the player, reaches over and lays the implant into their palm. */
    static final int FACES = TORN + 14;
    static final int REACHES = FACES + 8;
    static final int GIVES = REACHES + 20;
    /** The player sees what it is and flings it to the front; it falls somewhere in the dark. */
    static final int THROWS = GIVES + 26;
    static final int FLIES = THROWS + 3;
    static final int LANDS = FLIES + 17;
    /** The double claps its hands, the player looks at it again, and then it talks. */
    static final int LAUGHS = LANDS + 4;
    static final int BACK = LAUGHS + 8;
    static final int TALKS = BACK + 30;
    /** Ticks since everything was said: the double stands up, claps to the stage, turns around. */
    static final int RISES = 4;
    static final int CLAPS = 28;
    static final int CLAP = 7;
    static final int TURNS = CLAPS + 8 * CLAP + 6;
    /** It comes, its hand is at the temple of the player, and it pulls; with the first pull a squeal begins, with the last one the player wakes. */
    static final int COMES = TURNS + 20;
    static final int COMES_TICKS = 16;
    static final int TOUCHES = COMES + 26;
    static final int[] PULLS = {TOUCHES + 10, TOUCHES + 27};
    static final int SQUEALS = PULLS[0] + 5;
    static final int BLACK = PULLS[1] + 9;
    static final int OVER = BLACK + 8;

    /** How the camera looks while they talk, in steps the client is told; the double is left of the answers. */
    static final float TALK_YAW = -57 * 360f / 256;
    static final float TALK_PITCH = 3 * 360f / 256;
    private static final Vector3f TALK_EYE = new Vector3f(-0.16f, 1.38f, 0.26f);
    private static final Vector3f FALLS = new Vector3f(0.5f, -0.55f, 4.7f);

    /** Of a seat with its armrests. */
    static final float APART = 1.19f;
    private static final float ROW = 1.3f;
    private static final float STEP = 0.3f;
    /** Of the implant, its hole and its wires. */
    static final float IMPLANT = 0.75f * NpcPose.SCALE;
    private static final float PIXEL = Puppet.PIXEL;
    private static final float HIP = 6.2f;
    /** How far before the seat somebody stands. */
    private static final float BEFORE = 7;
    /** Pixels the double comes nearer to the player, and degrees it turns then: the head is not right beside its seat. */
    private static final float NEARER = 8.6f;
    private static final float TOWARDS = -20;
    /** From the eyes of the player, in blocks: their right temple, out of the picture, and where a pull ends. */
    private static final Vector3f OWN_TEMPLE = new Vector3f(0.03f, 0.02f, 0.25f);
    private static final Vector3f PULLED = new Vector3f(0.34f, -0.06f, 0.3f);
    /** On the right temple, in pixels from the neck. */
    private static final Vector3f TEMPLE = new Vector3f(-4.55f, 4.6f, 0.9f);
    /** So long are the wires the implant hangs on. */
    private static final float WIRES = 4;
    /** The open hand of the player, who sits right of the double. */
    private static final Vector3f PALM = new Vector3f(8.6f, HIP + 6.4f, 8.6f);

    private static final Vector3f CAMERA = new Vector3f(0, 1.98f, 2.75f);
    private static final Vector3f AIM = new Vector3f(0, 0.94f, 0);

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
        /** From 0, sitting, to 1, standing. */
        private double stands;
        /** From 0 to 1: two steps, first with the right foot. */
        private double walks;

        /** How far a foot is on its way. */
        private double gone(int foot) {
            return NpcPose.smooth(Math.clamp(2 * walks - foot, 0, 1));
        }

        private Vector3f hip() {
            return new Vector3f(0, (float) (HIP + (11.8 - HIP) * stands), (float) (BEFORE * stands));
        }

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
            return turn(at[LEAN], at[TWIST], at[ROLL]).transform(new Vector3f(0, 12, 0)).add(hip());
        }

        private Quaternionf head() {
            return turn(at[HEAD_PITCH], at[HEAD_YAW], at[HEAD_ROLL]);
        }

        private Vector3f onHead(Vector3f place) {
            return head().transform(new Vector3f(place)).add(neck());
        }

        private Map<Part, Placed> place(double feet) {
            Puppet puppet = new Puppet();
            puppet.hip.set(hip());
            puppet.body = turn(at[LEAN], at[TWIST], at[ROLL]);
            puppet.head = head();
            puppet.knees = new Vector3f(0, 1, 0.8f).normalize();
            puppet.hip.y -= (float) (0.9 * Math.sin(Math.PI * walks));
            for (int i = 0; i < 2; i++) {
                int hand = i == 0 ? RIGHT : LEFT;
                puppet.hands[i].set((float) at[hand], (float) at[hand + 1], (float) at[hand + 2]);
                double kicks = feet * (i == 0 ? 1 : -0.7);
                puppet.soles[i].set((i == 0 ? -1 : 1) * 2.2f, (float) (Math.max(0, 1.6 * kicks) + 1.5 * Math.sin(Math.PI * gone(i))),
                        (float) (6.1 + 1.8 * kicks + 0.9 * stands + NEARER * (gone(i) - NpcPose.smooth(walks))));
            }
            return puppet.place();
        }
    }

    private final Sitter player = new Sitter();
    private final Sitter copy = new Sitter();
    private int age;
    /** Ticks since everything was said; 0: not yet. */
    private int gone;
    /** Where the hand of the player let the implant go. */
    private Placed thrown = new Placed(new Vector3f(), new Quaternionf());
    /** How loud the double is just now, from 0 to 1. */
    private double voice;
    private double voiced;

    NightmarePath() {
        goals();
        System.arraycopy(player.goal, 0, player.at, 0, AXES);
        System.arraycopy(copy.goal, 0, copy.at, 0, AXES);
    }

    void tick() {
        age++;
        gone += gone > 0 ? 1 : 0;
        voiced += (voice - voiced) * 0.4;
        voice *= 0.6;
        goals();
        player.move(Math.max(pulse(age, LIGHT, 20), pulse(age, THROWS - 8, 24)));
        double quick = pulse(age, TORN - 4, 26);
        for (int tug : TUGS) {
            quick = Math.max(quick, pulse(age, tug - 2, 14));
        }
        copy.move(Math.max(quick, Math.max(pulse(age, LAUGHS - 2, 30), Math.max(ramp(gone, CLAPS - 6, CLAPS) * (1 - ramp(gone, TURNS - 6, TURNS)), pulls()))));
        if (age == FLIES) {
            thrown = held();
        }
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

    /** Whether the camera looks as it does while they talk. */
    boolean still() {
        return age >= TALKS - 4 && gone == 0;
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

    /** Which pull at the wires of the player begins just now, from 1; 0: none. */
    int pull() {
        return gone == PULLS[0] ? 1 : gone == PULLS[1] ? 2 : 0;
    }

    /** How hard the double pulls at them, from 0 to 1. */
    private double pulls() {
        return Math.max(pulse(gone, PULLS[0] - 1, 12), snap(gone, PULLS[1], 5));
    }

    /** Whether something happens so fast that it must not be smoothed. */
    boolean sharp() {
        if (gone >= PULLS[0]) {
            return true;
        }
        for (int tug : TUGS) {
            if (age >= tug && age < tug + 4) {
                return true;
            }
        }
        return age >= LIGHT && age < LIGHT + 4 || age >= TORN && age < TORN + 5 || age >= THROWS - 1 && age <= LANDS;
    }

    // ── light ────────────────────────────────────────────────────

    boolean dark() {
        return age < LIGHT || gone >= BLACK;
    }

    /** The lamp does not like what happens here. */
    boolean flickers() {
        int since = age - OWN;
        return age >= LIGHT + 3 && age < LIGHT + 5 || since >= -8 && since < -6 || since >= -4 && since < 0
                || age >= TUGS[1] + 2 && age < TUGS[1] + 4 || age >= TORN && age < TORN + 2 || gone >= SQUEALS && gone % 6 < 2;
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
        double away = pulse(age, FACES + 1, 30);
        double given = ramp(age, REACHES, GIVES);
        double down = ramp(age, GIVES + 4, GIVES + 16);
        // Leans away from what sits there.
        Vector3f eye = new Vector3f((float) (-0.07 * shock - 0.09 * away), (float) (1.35 + 0.01 * breath), (float) (0.1 + 0.13 * turned + 0.03 * shock));
        double yaw = -91 * turned + 17 * given + 9 * down + 7 * ramp(age, OWN, OWN + 10) * (1 - turned) + 0.7 * breath + 1.4 * jolt;
        double pitch = 7 - 3 * turned + 0.6 * Math.sin(age * 0.11) - 2.2 * jolt - 2 * away + 13 * given + 12 * down;
        // After what flies away, and then there is somebody who claps.
        double front = swift(age, THROWS - 5, THROWS + 7);
        double back = swift(age, BACK, BACK + 14);
        double settled = ramp(age, BACK, TALKS - 6);
        yaw += (-5 - 6 * ramp(age, LANDS, BACK) - yaw) * front;
        pitch += (6 + 5 * ramp(age, FLIES + 5, LANDS) - pitch) * front;
        yaw += (TALK_YAW + 6 * (1 - settled) - yaw) * back;
        pitch += (TALK_PITCH - pitch) * back;
        eye.lerp(TALK_EYE, (float) settled);
        // Up along the one who stands there, and a little away when it turns around.
        double up = ramp(gone, RISES + 2, RISES + 24);
        double seen = ramp(gone, TURNS + 6, TURNS + 18);
        yaw += (-83 - 3 * seen - yaw) * up;
        pitch += (-7 - 3 * seen - pitch) * up;
        eye.add((float) (-0.07 * up - 0.06 * seen), (float) (0.012 * up * breath), 0);
        // It goes for something the player cannot see, and the head goes along with it.
        double nears = ramp(gone, COMES + 2, TOUCHES);
        double pulled = pulse(gone, PULLS[0], 11) + 1.5 * snap(gone, PULLS[1], 6);
        yaw += 5 * nears + 7 * pulled + nears * 0.5 * Math.sin(gone * 1.3);
        pitch += 3 * nears + 2.5 * pulled;
        eye.add((float) (-0.05 * nears + 0.05 * pulled), 0, (float) (0.05 * pulled));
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
        rejoice(breath);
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
            player.goal[hand + 1] = HIP + 3.3 + 0.15 * breath;
            player.goal[hand + 2] = 5.6;
        }
        player.hand(RIGHT, -0.6, HIP + 18.2, 9, shields);
        // Under the eyes the hands do not know where to go.
        double afraid = ramp(age, SEES, SEES + 12);
        player.hand(LEFT, 1.4, HIP + 4.4 + 0.3 * Math.sin(age * 1.1), 6.6, afraid);
        player.hand(RIGHT, -1.4, HIP + 4.4 + 0.3 * Math.sin(age * 1.2), 7, afraid);
        // One of them opens by itself.
        double opens = ramp(age, FACES + 4, REACHES + 12);
        double weight = pulse(age, GIVES, 10);
        double horror = ramp(age, GIVES + 8, THROWS - 6);
        player.hand(LEFT, PALM.x - 1.5 * horror, PALM.y + (0.2 + 0.35 * horror) * Math.sin(age * (0.9 + horror)) - 1.1 * weight + 1.2 * horror, PALM.z, opens);
        player.hand(LEFT, 9, HIP + 15.5, 2.5, ramp(age, THROWS - 7, THROWS));
        player.hand(LEFT, 4.5, HIP + 13.5, 13.5, snap(age, THROWS, 3));
        player.hand(LEFT, 1.6, HIP + 6 + 0.2 * Math.sin(age * 1.1), 6.4, ramp(age, FLIES + 5, FLIES + 18));
        // Too late they defend themselves.
        player.hand(RIGHT, 1, HIP + 15.5 + 0.4 * Math.sin(age * 1.7), 9.5, ramp(gone, PULLS[0] + 2, PULLS[0] + 12));
    }

    /** How far the fist has pulled the wires out, in pixels. */
    private double loose() {
        return 1.8 * snap(age, TUGS[0] + 1, 4) + 1.9 * snap(age, TUGS[1] + 1, 4) + 1.6 * ramp(age, TUGS[2], TORN);
    }

    /** The double: a fist around the wires, the other hand holds on to the seat, later to the head. Then it gives. */
    private void struggle(double breath) {
        double pull = 0;
        for (int i = 0; i < TUGS.length; i++) {
            int end = i == 2 ? TORN + 1 : TUGS[i] + 12;
            pull = Math.max(pull, snap(age, TUGS[i], 4) * (1 - ramp(age, end - 5, end)));
        }
        double free = snap(age, TORN, 5);
        double faces = snap(age, FACES, 7);
        double gives = ramp(age, REACHES, GIVES - 3) * (1 - ramp(age, GIVES + 6, GIVES + 20));
        double trembles = (1 - free) * (0.5 + pull) * Math.sin(age * 1.9);
        copy.body(12 - 16 * pull + 2 * breath - 10 * free + 8 * gives, -12 - 8 * pull + 6 * free - 16 * faces - 8 * gives, 5 * pull - 6 * free + 7 * gives,
                14 - 22 * pull + trembles + 4 * free - 10 * faces + 8 * gives, -14 + 8 * pull + 6 * free - 60 * faces, 9 + 15 * pull + 2 * trembles - 12 * free + 10 * faces);
        double both = ramp(age, TUGS[1] + 11, TUGS[1] + 18);
        copy.goal[LEFT] = 6.5;
        copy.goal[LEFT + 1] = HIP + 3.4;
        copy.goal[LEFT + 2] = 5.8;
        Vector3f brow = copy.onHead(new Vector3f(3.4f, 5.6f, 5.2f));
        copy.hand(LEFT, brow.x, brow.y, brow.z, both * (1 - free));
        // To the front, so that the player sees what is between the fist and the head.
        double loose = loose();
        Vector3f fist = copy.onHead(new Vector3f(TEMPLE).add((float) (-1.6 - 0.5 * loose), (float) (-0.8 - 0.3 * loose), (float) (1.8 + loose)));
        copy.goal[RIGHT] = fist.x - 0.4 * pull;
        copy.goal[RIGHT + 1] = fist.y + 0.3 * trembles;
        copy.goal[RIGHT + 2] = fist.z;
        // It looks at the thing for a moment.
        copy.hand(RIGHT, -4.2, HIP + 11.8 + 0.2 * Math.sin(age * 0.8), 10, free);
        double over = ramp(age, REACHES, GIVES - 4);
        copy.hand(RIGHT, PALM.x - APART / PIXEL, PALM.y + WIRES + 3.6 - 1.4 * ramp(age, GIVES - 6, GIVES), PALM.z, over);
        copy.hand(RIGHT, -5, HIP + 5, 7, ramp(age, GIVES + 6, GIVES + 22));
    }

    /** Without the thing in its head: it looks after it, claps, bounces, turns to the player and tells them everything. */
    private void rejoice(double breath) {
        double after = ramp(age, THROWS, FLIES + 5) * (1 - ramp(age, LAUGHS, LAUGHS + 8));
        copy.body(4 * after + copy.goal[LEAN] * (1 - after), copy.goal[TWIST] * (1 - after), copy.goal[ROLL] * (1 - after),
                copy.goal[HEAD_PITCH] * (1 - after) + 4 * after, copy.goal[HEAD_YAW] * (1 - after) - 6 * after, copy.goal[HEAD_ROLL] * (1 - after));
        double glad = ramp(age, LAUGHS - 4, LAUGHS + 6);
        if (glad == 0) {
            return;
        }
        double claps = ramp(age, LAUGHS - 2, LAUGHS + 3) * (1 - ramp(age, BACK + 16, BACK + 24));
        double bounces = claps * Math.abs(Math.sin((age - LAUGHS) * 0.55));
        double sways = Math.sin(age * 0.06);
        double[] wanted = {2 + 2 * breath - 7 * bounces + 3 * voiced, -38 + 5 * sways, 4 * sways,
                3 + 1.5 * breath - 8 * bounces + 9 * voiced, -54 + 7 * sways - 14 * voiced, 13 * Math.sin(age * 0.045) + 5};
        for (int i = LEAN; i <= HEAD_ROLL; i++) {
            copy.goal[i] += (wanted[i] - copy.goal[i]) * glad;
        }
        // The hands before the chest, which is turned to the player.
        double apart = 0.8 + 3.4 * Math.abs(Math.cos((age - LAUGHS) * 0.55));
        copy.hand(RIGHT, -6.5 - 0.6 * apart, HIP + 11.5, 7 - apart, claps);
        copy.hand(LEFT, -6.5 + 0.6 * apart, HIP + 11.5, 7 + apart, claps);
        double talks = ramp(age, BACK + 18, TALKS);
        copy.hand(LEFT, 0.5, HIP + 4.2, 7, talks);
        copy.hand(RIGHT, -8.5 + sways, HIP + 7.2 + 0.5 * breath + 2.6 * voiced, 6.5, talks);
        // Now and then it feels for what is not there any more.
        Vector3f temple = copy.onHead(new Vector3f(TEMPLE).add(-1.8f, -1.5f, 1.2f));
        double feels = ramp(age % 170, 60, 74) * (1 - ramp(age % 170, 104, 120)) * talks * (1 - ramp(gone, 1, 8));
        copy.hand(RIGHT, temple.x, temple.y, temple.z, feels);
        if (gone > 0) {
            applaud(breath);
        }
    }

    /** It stands up and claps to the stage, where nobody is. */
    private void applaud(double breath) {
        copy.stands = ramp(gone, RISES + 5, RISES + 21);
        double ahead = ramp(gone, 1, RISES + 8);
        double bows = pulse(gone, RISES, 20);
        double claps = ramp(gone, CLAPS - 7, CLAPS) * (1 - ramp(gone, TURNS - 7, TURNS));
        double beat = Math.abs(Math.cos(Math.PI * (gone - CLAPS) / CLAP));
        double leads = pulse(gone, TURNS - 5, 22);
        double stares = ramp(gone, TURNS + 6, TURNS + 18);
        double[] wanted = {38 * bows + 2 * breath - 3 * claps * beat, -10 * leads, 0,
                12 * bows - 4 * claps + 3 * claps * beat + 11 * stares, -34 * leads, 16 * stares};
        for (int i = LEAN; i <= HEAD_ROLL; i++) {
            copy.goal[i] += (wanted[i] - copy.goal[i]) * ahead;
        }
        Vector3f hip = copy.hip();
        for (int side = -1; side <= 1; side += 2) {
            int hand = side < 0 ? RIGHT : LEFT;
            copy.hand(hand, side * (3.5 + 3 * copy.stands), hip.y + 3.5 - 2.9 * copy.stands, hip.z + 6.5 - 5.5 * copy.stands, ahead);
            copy.hand(hand, side * (1.4 + 4.6 * beat), hip.y + 10.5, hip.z + 8.5, claps);
        }
        plunder();
    }

    /** It comes nearer, bends down, feels along the temple of the player with its left hand and pulls. */
    private void plunder() {
        copy.walks = Math.clamp((gone - COMES) / (double) COMES_TICKS, 0, 1);
        double bends = ramp(gone, COMES + 4, TOUCHES - 4);
        double pulls = pulls();
        copy.goal[LEAN] += (25 - 9 * pulls - copy.goal[LEAN]) * bends;
        copy.goal[TWIST] += -9 * bends + 13 * pulls;
        copy.goal[HEAD_PITCH] += (9 - copy.goal[HEAD_PITCH]) * bends;
        copy.goal[HEAD_ROLL] += -6 * bends + 9 * pulls;
        Vector3f eye = view().eye();
        double feels = gone < PULLS[0] ? ramp(gone, TOUCHES - 2, TOUCHES + 4) : 0;
        Vector3f temple = own(new Vector3f(OWN_TEMPLE).add(eye).add(0.05f + 0.02f * (float) (feels * Math.sin(gone * 0.9)), 0, 0.02f));
        Vector3f before = own(new Vector3f(PULLED).add(eye).add(0.12f, 0.05f, 0.02f)); // so that the player sees it come
        Vector3f fist = own(new Vector3f(PULLED).add(eye).add(0.1f * (float) ramp(gone, PULLS[1], PULLS[1] + 8), 0, 0));
        double reaches = ramp(gone, COMES + 6, COMES + 18);
        copy.hand(LEFT, before.x, before.y, before.z, reaches);
        copy.hand(LEFT, temple.x, temple.y, temple.z, ramp(gone, COMES + 17, TOUCHES - 1));
        copy.hand(LEFT, fist.x, fist.y, fist.z, pulls);
        Vector3f shoulder = own(new Vector3f(eye).add(0.12f, -0.36f, -0.3f)); // and the other one holds them
        copy.hand(RIGHT, shoulder.x, shoulder.y, shoulder.z, ramp(gone, COMES + 12, TOUCHES));
    }

    /** Whether its hands meet just now, at the end; they are a little behind what they want. */
    boolean claps() {
        int since = gone - CLAPS;
        return since > 0 && gone < TURNS - 6 && since % CLAP == 5;
    }

    /** How the double is turned on its feet, and where these are. */
    private Quaternionf turned() {
        double come = NpcPose.smooth(copy.walks);
        return new Quaternionf().rotationY((float) Math.toRadians(-84 * swift(gone, TURNS, TURNS + 15) + TOWARDS * come));
    }

    private Vector3f feet() {
        Vector3f way = turned().transform(new Vector3f(0, 0, NEARER * PIXEL * (float) NpcPose.smooth(copy.walks)));
        return new Vector3f(APART, 0, (float) (BEFORE * copy.stands) * PIXEL).add(way);
    }

    /** From where the double sits or stands to the places of the scene. */
    private Placed moved(Placed placed) {
        Quaternionf turned = turned();
        Vector3f at = turned.transform(new Vector3f(placed.at()).sub(0, 0, (float) (BEFORE * copy.stands) * PIXEL)).add(feet());
        return new Placed(at, turned.mul(placed.turn()));
    }

    /** The other way: a place of the scene in the pixels of the double. */
    private Vector3f own(Vector3f place) {
        return turned().conjugate().transform(new Vector3f(place).sub(feet())).div(PIXEL).add(0, 0, (float) (BEFORE * copy.stands));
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
        parts.replaceAll((part, placed) -> moved(placed));
        return parts;
    }

    boolean copied() {
        return age >= OWN;
    }

    /** Of a forearm, in pixels from where somebody sits. */
    private static Vector3f hand(Sitter whose, Part forearm, float far) {
        Placed arm = whose.place(0).get(forearm); // where it really is: it cannot reach everything
        return arm.turn().transform(new Vector3f(0, -far, 0)).add(new Vector3f(arm.at()).div(PIXEL));
    }

    private Vector3f fist() {
        return hand(copy, Part.RIGHT_FOREARM, 6.2f);
    }

    /** The implant: in the head, on its wires, in the palm of the player, in the air. */
    Placed implant() {
        if (age < FLIES) {
            return held();
        }
        float part = Math.min(1, (age - FLIES) / (float) (LANDS - FLIES));
        Vector3f at = new Vector3f(thrown.at()).lerp(FALLS, part).add(0, 2.4f * part * (1 - part), 0);
        return new Placed(at, new Quaternionf(thrown.turn()).rotateX(part * 14).rotateY(part * 9));
    }

    /** Whether it is somewhere where it can be seen. */
    boolean there() {
        return age < LANDS;
    }

    private Placed held() {
        float out = (float) ramp(age, TUGS[2] + 1, TORN);
        Vector3f at = copy.onHead(new Vector3f(TEMPLE).add(2.2f - 3.4f * out, 0, 0.6f * out));
        Quaternionf turned = copy.head();
        float free = (float) snap(age, TORN, 5);
        double swings = Math.exp(-(age - TORN) * 0.05) * Math.sin((age - TORN) * 0.45);
        if (free > 0) {
            Vector3f hangs = fist().add((float) (1.6 * swings), -WIRES, (float) (0.8 * swings));
            at.lerp(hangs, free);
            turned.slerp(turn(0, 25 * swings, -90 + 14 * swings), free);
        }
        at.add(APART / PIXEL, 0, 0);
        float given = (float) ramp(age, GIVES - 5, GIVES);
        if (given > 0) {
            at.lerp(hand(player, Part.LEFT_FOREARM, 4.6f).add(0, 2.5f, 0), given);
            turned.slerp(turn(0, 20, -90), given);
        }
        return new Placed(at.mul(PIXEL), turned);
    }

    /** Of the player, who cannot see it. */
    Vector3f temple() {
        return new Vector3f(OWN_TEMPLE).add(view().eye());
    }

    /** Whether wires can be seen: those of the double, and in the end those of the player. */
    boolean wired() {
        return gone > 0 ? gone >= PULLS[0] : age >= TUGS[0] && there();
    }

    /** From where to where the wires go. */
    Vector3f[] wires() {
        if (gone > 0) {
            Placed arm = placeCopy().get(Part.LEFT_FOREARM);
            return new Vector3f[] {temple(), arm.turn().transform(new Vector3f(0, -6.4f * PIXEL, 0)).add(arm.at())};
        }
        Vector3f from = age < TORN - 3 ? hole().at() : implant().at();
        Vector3f to = fist().add(APART / PIXEL, 0, 0).mul(PIXEL);
        float falls = (float) ramp(age, GIVES + 1, GIVES + 7);
        if (age >= FLIES) { // they fly behind it
            return new Vector3f[] {from, implant().turn().transform(new Vector3f(-0.17f, 0.03f, 0)).add(from)};
        }
        return new Vector3f[] {from, to.lerp(new Vector3f(from).add(0.13f, -0.05f, 0.13f), falls)}; // over the edge of the hand
    }

    /** How wide the hole in the temple is, compared with the implant. */
    float torn() {
        return (float) (age < TUGS[0] ? 0 : 0.45 + 0.55 * ramp(age, TUGS[2], TORN));
    }

    Placed hole() {
        return moved(new Placed(copy.onHead(TEMPLE).mul(PIXEL), copy.head()));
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
