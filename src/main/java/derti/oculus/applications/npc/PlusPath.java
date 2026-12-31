package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.snap;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What the player does when they open Oculus: raises the right hand, presses the temple, and looks over the window, with
 * the hand still there. While it is the window of the mycelium, they hold their head with both hands. No game classes.
 * <p>
 * Places are in blocks from the feet of the player, who looks to the south (+Z); the camera stands before them, so what
 * is at -X is on the left of the picture.
 */
final class PlusPath {

    /** Ticks since the beginning. */
    static final int TOUCHES = 12;
    static final int OPENS = 15;
    /** The camera stands. */
    static final int STILL = 18;
    /** Ticks since it was told to go. */
    static final int OVER = 10;

    /** From how far the player is seen, the best first. */
    enum Shot {
        /** From head to feet. */
        WHOLE(2.05f, 1.25f, 0.95f, 0.1f, 0.6f, 1.1f, 1.7f),
        NEARER(1.4f, 1.4f, 1.25f, 1.1f, 1.7f),
        /** For narrow rooms. */
        CLOSE(0.95f, 1.45f, 1.4f, 1.1f, 1.7f);

        /** The window is in the middle of the screen, so the player is this far from there. Tangent of the angle. */
        private static final double ASIDE = 0.88;
        /** The player is seen from their right, by so many degrees. */
        private static final double FROM = 26;

        private final Vector3f eye;
        private final Vector3f aim;
        private final List<Vector3f> seen;

        /**
         * @param depth  blocks to the player along the way the camera looks
         * @param height of the camera
         * @param middle height of what is in the middle of the picture
         * @param seen   heights of parts of the body that must not be hidden
         */
        Shot(float depth, float height, float middle, float... seen) {
            double far = depth * Math.hypot(1, ASIDE);
            double from = Math.toRadians(FROM);
            eye = new Vector3f((float) (-Math.sin(from) * far), height, (float) (Math.cos(from) * far));
            double turned = from - Math.atan(ASIDE);
            aim = new Vector3f((float) Math.sin(turned), (middle - height) / depth, (float) -Math.cos(turned)).add(eye);
            List<Vector3f> parts = new java.util.ArrayList<>();
            for (float each : seen) {
                parts.add(new Vector3f(0, each, 0));
            }
            this.seen = List.copyOf(parts);
        }

        Vector3f eye() {
            return eye;
        }

        List<Vector3f> seen() {
            return seen;
        }
    }

    private static final Vector3f NEAR = new Vector3f(-0.62f, 1.72f, 0.72f);
    private static final Vector3f NEAR_AIM = new Vector3f(-0.12f, 1.62f, 0);

    /** Of the head, from its joint: where the hand touches it. */
    private static final Vector3f TEMPLE = new Vector3f(-5.7f, 5.6f, 2.7f);
    /** The same for a head that is held; its left side. */
    private static final Vector3f HELD = new Vector3f(5.5f, 6.6f, 1.4f);
    private static final int TAP = 5;
    /** Ticks for the hands to get to the head or back. */
    private static final int GRAB = 11;

    private final Shot shot;
    private final boolean window;
    private int age;
    private int gone;
    private int tapped = -100;
    private int grabbed;
    private double across;
    private double down;
    private double looksAcross;
    private double looksDown;

    PlusPath(Shot shot) {
        this(shot, true);
    }

    /** @param window it is beside them, and they look over it; otherwise they only listen into themselves */
    PlusPath(Shot shot, boolean window) {
        this.shot = shot;
        this.window = window;
    }

    /** @param mycelium its window is open */
    void tick(boolean mycelium) {
        age++;
        gone += gone > 0 ? 1 : 0;
        grabbed = Math.clamp(grabbed + (mycelium && gone == 0 ? 1 : -1), 0, GRAB);
        looksAcross += (across - looksAcross) * 0.16;
        looksDown += (down - looksDown) * 0.16;
    }

    int age() {
        return age;
    }

    int gone() {
        return gone;
    }

    void go() {
        gone = Math.max(1, gone);
    }

    /**
     * A click: the finger presses once more.
     *
     * @param toAcross where on the window, from -1 to 1: the player looks there
     * @param toDown   the same, downwards
     */
    void tap(double toAcross, double toDown) {
        tapped = age;
        across = toAcross;
        down = toDown;
    }

    /** From 0 to 1: the hand is at the temple. */
    double raised() {
        return snap(age, 2, TOUCHES - 2) * (1 - ramp(gone, 1, OVER));
    }

    /** From 0 to 1: both hands hold the head. */
    double held() {
        return NpcPose.smooth(grabbed / (double) GRAB);
    }

    /** How much of the black bars is there. */
    double bars() {
        return ramp(age, 2, TOUCHES + 2) * (1 - ramp(gone, 2, OVER));
    }

    View view() {
        return View.between(0, NEAR, shot.eye, NEAR_AIM, shot.aim, ramp(age, 3, STILL));
    }

    Map<Part, Placed> body() {
        double raised = raised();
        double held = held();
        double presses = (1 - held) * (pulse(age, TOUCHES - 2, 6) + pulse(age, tapped, TAP));
        double breath = Math.sin(age * (0.09 + 0.05 * held));
        double shakes = held * Math.sin(age * 0.9) * (0.6 + 0.4 * Math.sin(age * 0.13));
        Puppet puppet = new Puppet();
        puppet.hip.add(0, (float) (held * (-1.1 + 0.25 * breath)), (float) (-1.6 * held));
        puppet.body = MerchantPose.turn(0.6 * breath + held * (17 + 2 * breath), -14 - 8 * raised - 2 * held, -1.5 * raised * (1 - held));
        // First down, as one who listens into themselves; then over the window and to what was clicked.
        double sees = !window ? 0 : ramp(age, OPENS, STILL + 2) * (1 - ramp(gone, 1, OVER)) * (1 - held);
        double turns = -20 - 22 * sees + 9 * sees * looksAcross + sees * 2.6 * Math.sin(age * 0.047) + held * (-5 + 5 * Math.sin(age * 0.11));
        double nods = 13 * raised * (1 - sees) * (1 - held) + sees * (1 + 8 * looksDown + 1.8 * Math.sin(age * 0.071)) + 1.5 * presses
                + held * (39 + 3 * breath);
        double tilts = sees * 1.6 * Math.sin(age * 0.039) + 3 * raised * (1 - held) + held * 6 * Math.sin(age * 0.083) + 1.3 * shakes;
        puppet.head = MerchantPose.turn(nods, turns + 1.6 * shakes, tilts);
        puppet.spread = (float) held;

        Vector3f neck = puppet.body.transform(new Vector3f(0, 12, 0)).add(puppet.hip);
        Vector3f temple = puppet.head.transform(new Vector3f(TEMPLE).add((float) (0.75 * presses - 0.3), 0, 0).lerp(holds(-1), (float) held)).add(neck);
        Vector3f hangs = beside(puppet, -1, breath);
        // Not through the chest, but in a bow before it.
        puppet.hands[0].set(curve(hangs, bow(puppet, -1, hangs, temple), temple, (float) raised));
        Vector3f left = beside(puppet, 1, breath);
        Vector3f other = puppet.head.transform(holds(1)).add(neck);
        puppet.hands[1].set(curve(left, bow(puppet, 1, left, other), other, (float) held));
        puppet.soles[0].set(-2.4f, 0, 0.6f);
        puppet.soles[1].set(2.3f, 0, -0.6f);
        return puppet.place();
    }

    private static Vector3f holds(int side) {
        return new Vector3f(HELD).mul(side, 1, 1);
    }

    private static Vector3f bow(Puppet puppet, int side, Vector3f from, Vector3f to) {
        return new Vector3f(from).lerp(to, 0.5f).add(puppet.body.transform(new Vector3f(side * 2.5f, 0, 5)));
    }

    private static Vector3f beside(Puppet puppet, int side, double breath) {
        return puppet.body.transform(new Vector3f(side * 6.3f, (float) (0.5 + 0.15 * breath), 0.9f)).add(puppet.hip);
    }

    private static Vector3f curve(Vector3f from, Vector3f by, Vector3f to, float part) {
        return new Vector3f(from).lerp(by, part).lerp(new Vector3f(by).lerp(to, part), part);
    }

    /** Where the hand touches the head. */
    static Vector3f temple() {
        return new Vector3f(-0.31f, 1.72f, 0.12f);
    }
}
