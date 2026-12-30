package derti.oculus.applications.npc;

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
 * The film in which the merchant throws the player what they have bought. The player comes nearer and waits; the thing
 * jumps out of their hands, onto the head, off the other hand, and is caught right above the ground; then they look at
 * it, and up to him, who has bent down to them. This is what the player does, the way of the thing and where the
 * camera is. Every tick once, on springs like {@link MerchantPose}. No game classes.
 * <p>
 * Places are in blocks from where the player stands in the end; without {@code yaw} the merchant is in the south (+Z).
 */
final class Toss {

    /** Ticks since the beginning. The merchant notices the player and gives what his gesture is about. */
    static final int NOTICES = 84;
    static final int SHOWN = NOTICES + MerchantPose.TAKES;
    static final int THROWN = NOTICES + MerchantPose.THROWS;
    /** It touches the right hand, the head, the left hand, and is held at last. */
    static final int FIRST = THROWN + 24;
    static final int HEAD = FIRST + 11;
    static final int SECOND = HEAD + 13;
    static final int CAUGHT = SECOND + 9;
    /** From here on through the eyes of the player: at the hands, then up to the merchant. */
    static final int OWN = CAUGHT + 34;
    static final int GAZE = OWN + 58;
    static final int GAZE_TICKS = 30;
    static final int END = GAZE + GAZE_TICKS + 30;
    /** He bends down to the player, who does not see it yet. */
    static final int LOOMS = OWN + 14;

    /** When the picture changes, besides {@link #OWN}. */
    private static final int WAITS_AT = 46;
    private static final int FACE_AT = NOTICES + 3;
    private static final int WING_AT = NOTICES + 25;
    private static final int SHOWS_AT = SHOWN + 14;
    private static final int THROW_AT = THROWN - 13;
    private static final int CATCH_AT = FIRST - 3;

    /** Of the thing, compared with a block. */
    static final float SIZE = 0.5f;
    private static final float PIXEL = Puppet.PIXEL;
    /** Blocks per second of somebody who does not quite want to come. */
    private static final double PACE = 1.45;
    /** Where it touches the body and where it is held, in pixels from the feet. */
    private static final Vector3f HIT = new Vector3f(-3.5f, 23, 9.5f);
    private static final Vector3f HIT_HEAD = new Vector3f(0.5f, 33, 3.5f);
    private static final Vector3f HIT_AGAIN = new Vector3f(4.5f, 17, 9.5f);
    private static final Vector3f CLASPED = new Vector3f(0, 9.5f, 9);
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
    /** On which side the cameras are: 1 to the left of the player. */
    private final float side;
    private final double[] at = new double[AXES];
    private final double[] speed = new double[AXES];
    private final double[] goal = new double[AXES];
    private int age;
    /** Where the hand of the merchant let go of it. */
    private Vector3f from = new Vector3f(0, 1.6f, 2);
    private Vector3f thing = new Vector3f(0, 1.6f, 2);
    /** Slower than {@link #thing}: the camera does not tremble with the fist. */
    private final Vector3f calm = new Vector3f(0, 1.6f, 2);
    private double spin;

    /**
     * @param far  blocks the player comes from
     * @param eyes of the merchant
     */
    Toss(double far, Vector3f eyes, double side) {
        this.far = far;
        this.eyes = eyes;
        this.side = side < 0 ? -1 : 1;
        walk = (int) Math.min(NOTICES - 16, Math.round(far / PACE * 20));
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
        calm.lerp(thing, age < SHOWN ? 1 : 0.22f);
        goals();
        boolean quick = age > THROWN && age < CAUGHT + 6;
        for (int i = 0; i < AXES; i++) {
            speed[i] += (goal[i] - at[i]) * (i >= RIGHT && quick ? 0.42 : 0.16) - speed[i] * (i >= RIGHT && quick ? 0.72 : 0.6);
            at[i] += speed[i];
        }
        if (age > CAUGHT) { // it is where the hands are, not the other way round
            thing = between();
        }
        spin += age <= THROWN ? 0 : age <= FIRST ? 17 : age <= HEAD ? -31 : age <= SECOND ? 24 : age <= CAUGHT ? -29 : 0;
    }

    // ── the thing ────────────────────────────────────────────────

    /** Whether it can be seen yet. */
    boolean shown() {
        return age >= SHOWN;
    }

    /** How big it is now: it breathes a little in the hands. */
    float size() {
        double much = ramp(age, OWN, OWN + 16);
        return (float) (SIZE * (1 + much * 0.045 * Math.sin((age - OWN) * 0.21)));
    }

    Vector3f thing() {
        return new Vector3f(thing);
    }

    /** Of a picture that is upright and looks to the south: to the camera, and round and round in the air. */
    Quaternionf facing() {
        double settles = ramp(age, CAUGHT - 2, CAUGHT + 8);
        double leans = age < OWN ? 0 : 1;
        double rest = Math.round(spin / 360) * 360;
        double across = -48 - 84 * ramp(age, THROWN, FIRST); // to those who look at the merchant, and past those beside, to those who look at the player
        double sways = leans * (14 * Math.sin((age - OWN) * 0.06)); // as if it looked around in the hands
        return new Quaternionf().rotationY((float) Math.toRadians(-side * across * (1 - leans) + sways + 180 * leans))
                .rotateX((float) Math.toRadians(-34 * leans))
                .rotateZ((float) Math.toRadians(spin + (rest - spin) * settles));
    }

    private Vector3f way() {
        if (age <= FIRST) {
            return arc(from, pixels(HIT), 0.75f, (age - THROWN) / (float) (FIRST - THROWN));
        }
        if (age <= HEAD) {
            return arc(pixels(HIT), pixels(HIT_HEAD), 0.4f, (age - FIRST) / (float) (HEAD - FIRST));
        }
        if (age <= SECOND) {
            return arc(pixels(HIT_HEAD), pixels(HIT_AGAIN), 0.42f, (age - HEAD) / (float) (SECOND - HEAD));
        }
        return arc(pixels(HIT_AGAIN), pixels(CLASPED), 0.16f, Math.min(1, (age - SECOND) / (float) (CAUGHT - SECOND)));
    }

    private static Vector3f arc(Vector3f from, Vector3f to, float high, float part) {
        return new Vector3f(from).lerp(to, part).add(0, 4 * high * part * (1 - part), 0);
    }

    private static Vector3f pixels(Vector3f place) {
        return new Vector3f(place).mul(PIXEL);
    }

    /** Right in front of the fists. */
    private Vector3f between() {
        return new Vector3f((float) (at[RIGHT] + at[LEFT]) / 2, (float) (at[RIGHT + 1] + at[LEFT + 1]) / 2 + 2.6f,
                (float) (at[RIGHT + 2] + at[LEFT + 2]) / 2 + 0.8f).mul(PIXEL);
    }

    // ── the camera ───────────────────────────────────────────────

    /** Where it is now; walls are not its business. */
    View view() {
        Vector3f his = new Vector3f(eyes);
        float apart = his.z;
        if (age < WAITS_AT) { // along with the player, low
            double gone = NpcPose.smooth(age / (double) WAITS_AT);
            float behind = (float) (-far * (1 - gone));
            return View.between(0, new Vector3f(side * 3.1f, 0.55f, behind - 0.9f), new Vector3f(side * 2.9f, 0.7f, -0.8f),
                    new Vector3f(0, 1.15f, behind + 1.5f), new Vector3f(0, 1.6f, apart * 0.55f), gone);
        }
        if (age < FACE_AT) { // up to him, past the shoulder of the player
            double gone = (age - WAITS_AT) / (double) (FACE_AT - WAITS_AT);
            return View.between(1, new Vector3f(side * 0.95f, 1.2f, -1.7f), new Vector3f(side * 0.85f, 1.3f, -1.25f),
                    new Vector3f(-side * 0.05f, 2.25f, apart), new Vector3f(-side * 0.05f, 2.35f, apart), gone);
        }
        if (age < WING_AT) { // his eyes
            double gone = (age - FACE_AT) / (double) (WING_AT - FACE_AT);
            return View.between(2, new Vector3f(side * 0.25f, his.y - 0.22f, apart - 1.75f), new Vector3f(side * 0.18f, his.y - 0.12f, apart - 1.2f),
                    his, his, NpcPose.smooth(gone));
        }
        if (age < SHOWS_AT) { // what is under the wing; it is his left one, whatever side the cameras are on
            double gone = NpcPose.smooth((age - WING_AT) / (double) (SHOWS_AT - WING_AT));
            return View.between(3, new Vector3f(-1.5f, 1.25f, apart - 1.75f), new Vector3f(-1.15f, 1.4f, apart - 1.3f),
                    new Vector3f(-0.45f, 1.75f, apart + 0.4f), new Vector3f(-0.35f, 1.8f, apart + 0.1f), gone);
        }
        if (age < THROW_AT) { // he and the thing
            double gone = (age - SHOWS_AT) / (double) (THROW_AT - SHOWS_AT);
            Vector3f middle = new Vector3f(his).lerp(calm, 0.42f);
            return View.between(4, new Vector3f(side * 0.5f, 1.5f, apart - 2f), new Vector3f(side * 0.4f, 1.55f, apart - 1.7f), middle, middle, gone);
        }
        if (age < CATCH_AT) { // along with it
            Vector3f aim = new Vector3f(calm.x * 0.6f, calm.y * 0.55f + 0.8f, calm.z * 0.8f + 0.2f);
            return View.of(5, new Vector3f(side * 2.5f, 1.5f, apart * 0.45f + calm.z * 0.25f), aim);
        }
        if (age < OWN) { // the player, who drops it almost
            double low = ramp(age, SECOND - 2, CAUGHT + 4) * (1 - 0.45 * ramp(age, CAUGHT + 10, OWN));
            double near = ramp(age, CAUGHT, OWN);
            return View.of(6, new Vector3f(side * (float) (1.55 - 0.35 * near), (float) (1.5 - 0.55 * low), (float) (1.95 - 0.45 * near)),
                    new Vector3f(0, (float) (1.42 - 0.5 * low), 0.12f));
        }
        double up = NpcPose.smooth(Math.clamp((age - GAZE) / (double) GAZE_TICKS, 0, 1));
        double breath = Math.sin(age * 0.105);
        Vector3f eye = new Vector3f(0, 1.6f + 0.012f * (float) breath, 0.12f);
        Vector3f held = pixels(HELD).add(0, 0.12f, 0.05f);
        Vector3f face = new Vector3f(his.x, his.y - 0.02f, his.z);
        // Along an arc: the way between two aims would go through the floor of angles too fast at one end.
        double pitch = mix(pitch(eye, held), pitch(eye, face), up) + 0.5 * breath;
        Vector3f aim = new Vector3f(eye).add(0, (float) -Math.sin(Math.toRadians(pitch)), (float) Math.cos(Math.toRadians(pitch)));
        return new View(7, eye, aim, true);
    }

    private static double pitch(Vector3f eye, Vector3f aim) {
        return Math.toDegrees(-Math.atan2(aim.y - eye.y, aim.z - eye.z));
    }

    // ── the player ───────────────────────────────────────────────

    private void goals() {
        double breath = Math.sin(age * 0.09);
        double wakes = ramp(age, THROWN - 14, THROWN + 4);
        double shrinks = ramp(age, NOTICES - 2, NOTICES + 8) * (1 - ramp(age, THROWN - 20, THROWN - 6)); // his eyes
        double hit = ramp(age, FIRST, FIRST + 3) * (1 - ramp(age, HEAD - 3, HEAD));
        double bump = ramp(age, HEAD, HEAD + 2) * (1 - ramp(age, HEAD + 6, SECOND - 1));
        double again = ramp(age, SECOND - 5, SECOND + 3) * (1 - ramp(age, CAUGHT + 12, CAUGHT + 28));
        double calmer = ramp(age, CAUGHT + 8, CAUGHT + 26);
        double sigh = ramp(age, CAUGHT + 20, CAUGHT + 26) * (1 - ramp(age, CAUGHT + 26, CAUGHT + 40));
        goal[HIP_X] = 1.8 * again - 1.2 * hit;
        goal[HIP_Y] = -0.15 - 1.2 * wakes * (1 - calmer) - 0.8 * hit - 2.2 * bump - 5.6 * again;
        goal[HIP_Z] = -3 * hit - 2.2 * bump + 1.2 * again - 1.4 * shrinks;
        goal[PITCH] = breath * 0.6 - 3 * wakes * (1 - calmer) - 9 * hit - 14 * bump + 34 * again - 7 * sigh - 7 * shrinks;
        goal[YAW] = 14 * hit - 14 * again;
        goal[ROLL] = -7 * hit + 5 * bump + 9 * again;
        boolean follows = age > THROWN - 4;
        Vector3f way = new Vector3f(follows ? thing : eyes).sub(0, 1.6f, 0);
        goal[HEAD_YAW] = Math.clamp(Math.toDegrees(Math.atan2(way.x, Math.max(0.2, way.z))), -40, 40);
        goal[HEAD_PITCH] = Math.clamp(-Math.toDegrees(Math.atan2(way.y, Math.max(0.35, Math.hypot(way.x, way.z)))), -50, 46) * (1 - bump) - 38 * bump;
        goal[HEAD_ROLL] = -10 * hit + 16 * bump + 8 * again;
        for (int which = -1; which <= 1; which += 2) {
            int hand = which < 0 ? RIGHT : LEFT;
            double x = mix(which * 6.4, which * 4.4, wakes);
            double y = mix(12.4 + 0.2 * breath + 2 * shrinks, 21, wakes);
            double z = mix(1 + 2.5 * shrinks, 7.5, wakes);
            if (age > FIRST - 5 && age <= CAUGHT) { // after it, each hand a little too late and too far
                double wild = 1.8 * Math.sin(age * 1.4 + which);
                x = thing.x / PIXEL + which * (2.6 + 0.8 * hit + 2.6 * bump) + wild;
                y = Math.min(27, thing.y / PIXEL - 1.5) - which * wild;
                z = Math.min(9.5, thing.z / PIXEL + (thing.y / PIXEL > 26 ? 4 : -0.5));
            } else if (age > CAUGHT) {
                x = which * 1.9;
                y = mix(CLASPED.y, HELD.y, calmer) - 2.6 + 0.15 * breath;
                z = mix(CLASPED.z, HELD.z, calmer) - 0.8;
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
        Puppet.turn(parts, yaw);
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
        Puppet puppet = new Puppet();
        puppet.hip.set((float) at[HIP_X], 12 + (float) Math.min(0, at[HIP_Y]), (float) at[HIP_Z]);
        puppet.body = turn(at[PITCH], at[YAW], at[ROLL]);
        puppet.head = turn(at[HEAD_PITCH], at[HEAD_YAW], at[HEAD_ROLL]);
        double step = ramp(age, FIRST - 1, FIRST + 5) * (1 - ramp(age, CAUGHT + 18, CAUGHT + 25)); // one foot goes back so as not to fall
        double lifted = Math.sin(Math.PI * ramp(age, FIRST - 1, FIRST + 5)) + Math.sin(Math.PI * ramp(age, CAUGHT + 18, CAUGHT + 25));
        puppet.soles[0].set(-2 - (float) step, (float) (1.6 * lifted), (float) (-5 * step));
        for (int i = 0; i < 2; i++) {
            int hand = i == 0 ? RIGHT : LEFT;
            puppet.hands[i].set((float) at[hand], (float) at[hand + 1], (float) at[hand + 2]);
        }
        return puppet.place();
    }
}
