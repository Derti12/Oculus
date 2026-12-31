package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.snap;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What the player does when they open Oculus: raises the right hand, presses the temple, and looks over the window that
 * unfolds beside them, with the hand still there. No game classes.
 * <p>
 * Places are in blocks from the feet of the player, who looks to the south (+Z); the camera stands before them, so what
 * is at -X is on the left of the picture.
 */
final class PlusPath {

    /** Ticks since the beginning. */
    static final int TOUCHES = 12;
    static final int UNFOLDS = 13;
    static final int UNFOLDED = 20;
    /** The camera stands. */
    static final int STILL = 24;
    /** Ticks since it was told to go. */
    static final int FOLDS = 6;
    static final int OVER = 10;

    /** Where the camera stays: the picture shows the player on the right, and the window has the left half of it. */
    static final Vector3f EYE = new Vector3f(-0.85f, 1.45f, 1.4f);
    private static final Vector3f AIM = new Vector3f(EYE).sub(0, 0, 1);
    private static final Vector3f NEAR = new Vector3f(-0.62f, 1.72f, 0.72f);
    private static final Vector3f NEAR_AIM = new Vector3f(-0.12f, 1.62f, 0);

    /** Of the head, from its joint: where the hand touches it. */
    private static final Vector3f TEMPLE = new Vector3f(-5.7f, 5.6f, 2.7f);
    private static final int TAP = 5;

    private int age;
    private int gone;
    private int tapped = -100;
    private double across;
    private double down;
    private double looksAcross;
    private double looksDown;

    /**
     * @param toAcross where the arrow is on the window, from -1 to 1: the player looks at it
     * @param toDown   the same, downwards
     */
    void tick(double toAcross, double toDown) {
        age++;
        gone += gone > 0 ? 1 : 0;
        across = toAcross;
        down = toDown;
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

    /** A click: the finger presses once more. */
    void tap() {
        tapped = age;
    }

    /** From 0 to 1: the hand is at the temple. */
    double raised() {
        return snap(age, 2, TOUCHES - 2) * (1 - ramp(gone, 1, OVER));
    }

    /** How much of the black bars is there. */
    double bars() {
        return ramp(age, 2, TOUCHES + 2) * (1 - ramp(gone, 2, OVER));
    }

    View view() {
        double part = ramp(age, 5, STILL);
        return View.between(0, NEAR, EYE, NEAR_AIM, AIM, part);
    }

    Map<Part, Placed> body() {
        double raised = raised();
        double presses = pulse(age, TOUCHES - 2, 6) + pulse(age, tapped, TAP);
        double breath = Math.sin(age * 0.09);
        Puppet puppet = new Puppet();
        puppet.body = MerchantPose.turn(1.5 * breath * 0.4, -14 - 8 * raised, -1.5 * raised);
        // First down, as one who listens into themselves; then over the window and after the arrow.
        double sees = ramp(age, UNFOLDS, STILL + 2) * (1 - ramp(gone, 1, OVER));
        double turns = -20 - 22 * sees - 9 * sees * looksAcross * -1 + sees * 2.6 * Math.sin(age * 0.047);
        double nods = 13 * raised * (1 - sees) + sees * (1 + 8 * looksDown + 1.8 * Math.sin(age * 0.071)) + 1.5 * presses;
        puppet.head = MerchantPose.turn(nods, turns, sees * 1.6 * Math.sin(age * 0.039) + 3 * raised);

        Vector3f neck = puppet.body.transform(new Vector3f(0, 12, 0)).add(puppet.hip);
        Vector3f temple = puppet.head.transform(new Vector3f(TEMPLE).add((float) (0.75 * presses - 0.3), 0, 0)).add(neck);
        Vector3f hangs = beside(puppet.body, -1, breath);
        // Not through the chest, but in a bow before it.
        Vector3f bow = new Vector3f(hangs).lerp(temple, 0.5f).add(puppet.body.transform(new Vector3f(-2.5f, 0, 5)));
        puppet.hands[0].set(curve(hangs, bow, temple, (float) raised));
        puppet.hands[1].set(beside(puppet.body, 1, breath));
        puppet.soles[0].set(-2.4f, 0, 0.6f);
        puppet.soles[1].set(2.3f, 0, -0.6f);
        return puppet.place();
    }

    private static Vector3f beside(Quaternionf body, int side, double breath) {
        return body.transform(new Vector3f(side * 6.3f, (float) (0.5 + 0.15 * breath), 0.9f)).add(0, 12, 0);
    }

    private static Vector3f curve(Vector3f from, Vector3f by, Vector3f to, float part) {
        return new Vector3f(from).lerp(by, part).lerp(new Vector3f(by).lerp(to, part), part);
    }

    /** Where the hand touches the head. */
    static Vector3f temple() {
        return new Vector3f(-0.31f, 1.72f, 0.12f);
    }
}
