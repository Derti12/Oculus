package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.snap;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What happens in the dark: the player opens their eyes, looks around, sees a light that becomes a mushroom, follows it
 * around themselves, and it stops before their face to talk. In the end it trembles, becomes the shadow of the mycelium, and that pushes them out
 * of the dream. No game classes.
 * <p>
 * Places are in blocks from the eyes of the player, who looks to the south (+Z); their left is +X.
 */
final class DreamPath {

    /** Ticks since the beginning. */
    static final int GLINT = 112;
    static final int NEAR = 176;
    static final int ROUND = NEAR + 44;
    static final int TALKS = ROUND + 26;
    /** Ticks since it was told to go: it is a shadow, stares, pushes; the player falls back, and everything is black. */
    static final int BECOMES = 46;
    static final int STARES = BECOMES + 14;
    static final int PUSHES = STARES + 22;
    static final int HITS = PUSHES + 5;
    static final int BLACK = HITS + 20;
    static final int OVER = BLACK + 7;

    /** How far away the shadow stands, and where the eyes of the player are above its feet. */
    private static final float STANDS = 1.5f;
    private static final float EYES = 1.5f;
    private static final int SHADE_TICKS = 3;
    private static final int SHADES = 4;

    /** Left of the middle, for the answers are on the right. */
    private static final Vector3f PLACE = new Vector3f(0.3f, 0.09f, 1.22f);
    private static final Vector3f AFAR = new Vector3f(2.6f, 1.5f, 8.6f);
    private static final Vector3f CLOSE = new Vector3f(0.75f, 0.22f, 1.75f);
    private static final float SIZE = 0.62f;
    private static final double ORBIT = 1.75;

    private int age;
    /** Ticks since it was told to go; 0: it was not. */
    private int gone;
    /** How loud it is just now, from 0 to 1. */
    private double voice;
    private double voiced;

    void tick() {
        age++;
        gone += gone > 0 ? 1 : 0;
        voiced += (voice - voiced) * 0.45;
        voice *= 0.6;
    }

    int age() {
        return age;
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

    // ── the player ───────────────────────────────────────────────

    /** From 0, shut, to 1: the lids. They open twice before the player is awake enough. */
    double open() {
        if (gone > 0) {
            return 1 - ramp(gone, BLACK - 5, BLACK - 1);
        }
        return 0.3 * ramp(age, 14, 22) * (1 - ramp(age, 26, 31)) + 0.55 * ramp(age, 36, 44) * (1 - ramp(age, 48, 52)) + ramp(age, 55, 70);
    }

    /** They float, until somebody talks to them. */
    Vector3f eye() {
        if (gone > 0) {
            double shakes = 0.012 * ramp(gone, 10, BECOMES) * (1 - ramp(gone, BECOMES, STARES));
            double falls = Math.max(0, gone - HITS) / (double) (BLACK - HITS);
            double back = 1 - Math.pow(1 - Math.min(1, falls), 2);
            return new Vector3f((float) (shakes * Math.sin(gone * 2.3)), (float) (shakes * Math.sin(gone * 1.7) - 1.1 * falls * falls), (float) (-2.4 * back));
        }
        double much = ramp(age, 56, 80) * (1 - ramp(age, ROUND, TALKS - 6));
        return new Vector3f((float) (0.07 * much * Math.sin(age * 0.043)), (float) (0.1 * much * Math.sin(age * 0.061)), (float) (0.05 * much * Math.sin(age * 0.037)));
    }

    /** As the game counts it: more is to the right. */
    float yaw() {
        double around = -44 * ramp(age, 68, 86) + 88 * ramp(age, 90, 110) - 44 * ramp(age, GLINT + 2, GLINT + 13);
        double light = age < GLINT ? 0 : ramp(age, GLINT + 2, GLINT + 13) * (1 - ramp(age, NEAR - 6, NEAR + 4)) * yaw(way(age));
        // After it over the shoulder as far as a neck can go, and back again: there it comes from the other side.
        double follows = 142 * swift(age, NEAR + 1, NEAR + 20) * (1 - swift(age, NEAR + 25, NEAR + 39)) - 17 * ramp(age, NEAR + 30, NEAR + 40) * (1 - ramp(age, ROUND + 2, TALKS - 5));
        return (float) (around + light + follows);
    }

    float pitch() {
        if (gone > 0) { // thrown back, up to where the shadow was
            return (float) (-5 * snap(gone, HITS, 3) - 40 * ramp(gone, HITS + 1, BLACK));
        }
        double around = -13 * ramp(age, 66, 80) * (1 - ramp(age, 84, 96)) + 17 * ramp(age, 88, 100) * (1 - ramp(age, 104, GLINT + 8));
        double light = age < GLINT ? 0 : ramp(age, GLINT + 2, GLINT + 13) * (1 - ramp(age, NEAR - 6, NEAR + 6)) * pitch(way(age));
        double behind = 9 * ramp(age, NEAR + 8, NEAR + 20) * (1 - ramp(age, NEAR + 24, NEAR + 34));
        return (float) (around + light + behind);
    }

    private static double swift(int age, int from, int to) {
        double part = Math.clamp((age - from) / (double) (to - from), 0, 1);
        return part * part * part * (part * (part * 6 - 15) + 10);
    }

    private static double yaw(Vector3f way) {
        return Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    private static double pitch(Vector3f way) {
        return Math.toDegrees(-Math.atan2(way.y, Math.hypot(way.x, way.z)));
    }

    // ── the mushroom ─────────────────────────────────────────────

    boolean shown() {
        return age >= GLINT && gone < BLACK;
    }

    Vector3f thing() {
        if (gone >= BECOMES) {
            Vector3f head = Grown.ALL.getFirst().place(shadow()).at(); // it stays there
            return trembling(BECOMES).lerp(head, (float) ramp(gone, BECOMES - 1, BECOMES + 6));
        }
        if (gone > 0) {
            return trembling(gone);
        }
        return way(age);
    }

    private static Vector3f trembling(int gone) {
        double wild = gone / (double) BECOMES;
        double wide = 0.075 * wild * wild;
        Vector3f back = new Vector3f(PLACE).lerp(new Vector3f(0, 0.16f, STANDS), (float) ramp(gone, 4, BECOMES));
        return back.add((float) (wide * Math.sin(gone * 2.1)), (float) (0.7 * wide * Math.sin(gone * 2.9)), 0);
    }

    private static Vector3f way(int age) {
        if (age < NEAR) {
            double part = Math.clamp((age - GLINT) / (double) (NEAR - GLINT), 0, 1);
            double eased = part * part * (2.6 - 1.6 * part); // slow at first, and it does not brake quite
            Vector3f at = new Vector3f(AFAR).lerp(CLOSE, (float) eased);
            double curl = Math.sin(part * Math.PI);
            return at.add((float) (1.5 * curl * Math.sin(part * 8)), (float) (0.55 * curl * Math.cos(part * 7)), 0);
        }
        if (age < ROUND) {
            double part = (age - NEAR) / (double) (ROUND - NEAR);
            double begin = yaw(CLOSE);
            double angle = Math.toRadians(begin + (360 - begin + yaw(PLACE)) * (1 - Math.pow(1 - part, 1.35)));
            double from = Math.hypot(CLOSE.x, CLOSE.z);
            double far = from + (ORBIT - from) * ramp(age, NEAR, NEAR + 10);
            far += (Math.hypot(PLACE.x, PLACE.z) + 0.25 - far) * ramp(age, ROUND - 16, ROUND);
            double up = CLOSE.y * (1 - part) + 0.42 * Math.sin(part * Math.PI * 2.4) * (1 - part) + PLACE.y * part;
            return new Vector3f((float) (-Math.sin(angle) * far), (float) up, (float) (Math.cos(angle) * far));
        }
        double much = ramp(age, ROUND, ROUND + 9);
        double swings = Math.exp(-(age - ROUND) * 0.13);
        Vector3f near = new Vector3f(PLACE).mul((float) (1 + 0.25 / Math.hypot(PLACE.x, PLACE.z) * (1 - much)));
        near.y = PLACE.y;
        return near.add((float) (0.018 * Math.sin(age * 0.05)), (float) (0.028 * Math.sin(age * 0.085) * much), (float) (-0.1 * swings * Math.sin((age - ROUND) * 0.36)));
    }

    /** Wide and high, compared with a block: it stretches when it flies and jumps with every word. */
    Vector3f size() {
        double far = age < NEAR ? 0.16 + 0.84 * Math.pow(Math.clamp((age - GLINT) / (double) (NEAR - GLINT), 0, 1), 2) : 1; // so it seems to come from very far
        if (gone >= BECOMES) {
            double shrinks = Grown.ALL.getFirst().size() + (1.3 * SIZE - Grown.ALL.getFirst().size()) * (1 - snap(gone, BECOMES, 6));
            return new Vector3f((float) shrinks);
        }
        double grows = 1 + 0.3 * Math.pow(gone / (double) BECOMES, 2);
        double throbs = 0.2 * gone / BECOMES * Math.sin(gone * 1.25);
        double squash = 0.11 * voiced + 0.02 * Math.sin(age * 0.17) + throbs;
        double wide = SIZE * far * grows * (1 + squash * 0.7);
        return new Vector3f((float) wide, (float) (SIZE * far * grows * (1 - squash)), (float) wide);
    }

    /** It is flat, so its face is always to the eyes; it rolls into its curves and shakes before it changes. */
    Quaternionf turn() {
        if (gone >= BECOMES) {
            return Grown.ALL.getFirst().place(shadow()).turn();
        }
        Vector3f at = thing();
        Vector3f before = gone > 0 ? at : way(Math.max(GLINT, age - 2));
        double yaw = yaw(at);
        Vector3f fast = new Vector3f(at).sub(before).mul(0.5f).rotateY((float) Math.toRadians(yaw));
        double trembles = gone > 0 ? 26.0 * gone / BECOMES * Math.sin(gone * 1.9) : 0;
        double idle = age > ROUND ? 1 : 0;
        double rolls = Math.clamp(fast.x * 190, -58, 58) + idle * (7 * Math.sin(age * 0.047) + 5 * voiced * Math.sin(age * 0.6)) + trembles;
        return new Quaternionf().rotationY((float) Math.toRadians(180 - yaw))
                .rotateX((float) Math.toRadians(-pitch(at) + idle * 6 * Math.sin(age * 0.063)))
                .rotateZ((float) Math.toRadians(rolls));
    }

    // ── the shadow ───────────────────────────────────────────────

    /** From 0, not there, to {@link #SHADES}. */
    int shade() {
        return gone < BECOMES ? 0 : Math.min(SHADES, 1 + (gone - BECOMES) / SHADE_TICKS);
    }

    /** It grows out of the ground under the mushroom, looks at the player, draws back and pushes with both hands. */
    Map<Part, Placed> shadow() {
        double rises = 1 - snap(gone, BECOMES, 9);
        double stares = ramp(gone, STARES - 4, STARES + 8);
        double draws = ramp(gone, PUSHES - 9, PUSHES - 1) * (1 - snap(gone, PUSHES, 4));
        double pushes = snap(gone, PUSHES, 5);
        double floats = Math.sin(gone * 0.12);
        Puppet puppet = new Puppet();
        puppet.hip.set(0, (float) (12 - 2.5 * rises - 0.8 * draws), (float) (-1.5 * draws + 2 * pushes));
        puppet.body = MerchantPose.turn(24 * rises + 3 * stares - 9 * draws + 20 * pushes, 0, 1.5 * floats);
        puppet.head = MerchantPose.turn(34 * rises + 4 * floats * (1 - pushes) - 5 * draws, 0, 17 * stares * (1 - pushes));
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? -1 : 1;
            Vector3f hangs = new Vector3f(side * 6.6f, (float) (12.2 - 2 * rises + 0.4 * floats), (float) (1.5 + 3 * rises));
            Vector3f ready = new Vector3f(side * 4.4f, 18.5f, 3.5f);
            Vector3f push = new Vector3f(side * 3.4f, 20.5f, 14.5f);
            puppet.hands[i].set(hangs.lerp(ready, (float) Math.max(draws, pushes)).lerp(push, (float) pushes));
            puppet.soles[i].set(side * 2.1f, i == 0 ? (float) (1.5 * draws) : 0, (float) (i == 0 ? 4.5 * pushes : -2.5 * pushes));
        }
        Map<Part, Placed> parts = puppet.place();
        Puppet.turn(parts, 180);
        Vector3f stands = new Vector3f(0, (float) (-EYES - 0.35 * rises), (float) (STANDS - 0.45 * pushes));
        parts.replaceAll((part, placed) -> new Placed(new Vector3f(placed.at()).add(stands), placed.turn()));
        return parts;
    }

    // ── dust ─────────────────────────────────────────────────────

    /** Where one of the sparks floats. Without them nobody would see that they turn in the dark. */
    static Vector3f spark(int which, double age) {
        double angle = which * 2.39996; // spreads them evenly
        double up = ((which * 0.7548777) % 1 * 2 - 1) * 0.8;
        double far = 2.6 + (which * 0.5698403) % 1 * 5.5;
        double slow = 0.0016 + (which % 5) * 0.0005;
        double round = Math.sqrt(1 - up * up) * far;
        return new Vector3f((float) (Math.cos(angle + age * slow) * round), (float) (up * far + 0.35 * Math.sin(age * 0.011 + which)), (float) (Math.sin(angle + age * slow) * round));
    }
}
