package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.snap;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The film in which an implant is torn out, like the one in {@link NightmarePath}: he comes up to the player, holds their head with one hand and takes hold of the wires at their temple with the other.
 * He pulls twice, sparks fly and the wires get longer; with the last pull the implant comes too and hangs on them from
 * his fist. He looks at it until its light has died, puts it away under his shawl and goes back.
 */
final class Extraction extends Visit {

    /** Ticks since the beginning: his hands are at the head, his fist closes. */
    static final int TOUCHES = THERE + 16;
    static final int GRIPS = TOUCHES + 14;
    /** He pulls at the wires; with the last pull, which begins at {@link #LAST}, it is out. */
    static final int[] TUGS = {GRIPS + 12, GRIPS + 34};
    private static final int LAST = GRIPS + 54;
    static final int OUT = LAST + 9;
    /** It is before his eyes, its light is gone, he has put it away, he goes. */
    static final int LOOKS = OUT + 18;
    static final int DIES = LOOKS + 36;
    static final int HANGS = DIES + 18;
    static final int GOES = HANGS + 36;

    /** Of the implant, its hole and its wires, and of what lies on the skin. */
    static final float SIZE = NightmarePath.IMPLANT;
    static final float FLAT = 0.42f * NpcPose.SCALE;
    /** Where the middle of it is under the skin, in pixels. */
    private static final float INSIDE = 2;
    /** From the fist down to the implant that hangs on them, in pixels. */
    private static final float WIRES = 4.4f;

    /** @param start of the one who does it */
    Extraction(Vector3f start, double side) {
        super(start, side, GOES, NpcPose.Build.BROKER.tall());
    }

    @Override
    void tick() {
        super.tick();
        if (age() >= GRIPS && age() < OUT) { // his fist does not slip
            hold(pulls(), his(target()));
        }
    }

    /** He is turned to the player, so the hand on this side is his right one when it is their left temple. */
    private int pulls() {
        return side > 0 ? HIS_RIGHT : HIS_LEFT;
    }

    /** Where his fist has to be: right before the temple, and then to the front and aside with the wires. */
    private Vector3f target() {
        float loose = (float) loose();
        return onHead(side * (TEMPLE_X + 2 + 0.8f * loose), TEMPLE_Y - 0.8f - 0.2f * loose, TEMPLE_Z + 1.4f + 0.75f * loose);
    }

    /** His fist, where its model ends. */
    Vector3f fist() {
        Placed forearm = visitor(0).get(side > 0 ? Part.RIGHT_FOREARM : Part.LEFT_FOREARM); // where it is, and not where he wants it
        return forearm.turn().transform(new Vector3f(0, -NpcPose.HAND * PIXEL * NpcPose.Build.BROKER.tall(), 0)).add(forearm.at());
    }

    /** Which pull begins just now, from 1; 0: none. */
    int tug() {
        return age() == TUGS[0] ? 1 : age() == TUGS[1] ? 2 : age() == LAST ? 3 : 0;
    }

    @Override
    double quick() {
        int age = age();
        return Math.max(Math.max(pulse(age, TUGS[0] - 2, 14), pulse(age, TUGS[1] - 2, 14)), pulse(age, LAST - 1, 26));
    }

    /** Whether something happens so fast that it must not be smoothed. */
    boolean sharp() {
        return quick() > 0.25;
    }

    /** How hard he pulls, from 0 to 1. */
    private double pull() {
        double pull = 0;
        for (int tug : TUGS) {
            pull = Math.max(pull, 0.75 * snap(age(), tug, 4) * (1 - ramp(age(), tug + 8, tug + 14)));
        }
        return Math.max(pull, ramp(age(), LAST, OUT) * (1 - snap(age(), OUT, 6)));
    }

    /** Before he pulls he leans in, from 0 to 1. */
    private double gathers() {
        return Math.max(Math.max(pulse(age(), TUGS[0] - 9, 11), pulse(age(), TUGS[1] - 9, 11)), pulse(age(), LAST - 9, 12));
    }

    /** How far the fist has pulled the wires out, in pixels. */
    private double loose() {
        return 1.9 * snap(age(), TUGS[0] + 1, 4) + 1.7 * snap(age(), TUGS[1] + 1, 4) + 1.6 * ramp(age(), LAST, OUT);
    }

    @Override
    void goals(double breath) {
        int age = age();
        double held = ramp(age, TOUCHES - 5, TOUCHES + 6) * (1 - ramp(age, OUT + 1, OUT + 10));
        double nears = ramp(age, 4, THERE) * (1 - ramp(age, GOES, GOES + 16));
        double pull = pull();
        double gathers = gathers();
        double trembles = held * (0.4 + pull) * Math.sin(age * 1.9);
        double freed = pulse(age, OUT, 24);
        double dizzy = ramp(age, OUT + 6, OUT + 24) * (1 - ramp(age, HANGS, GOES + 8));
        goal[HEAD_YAW] = -side * 20 * held + side * 14 * nears * (1 - held) + 9 * dizzy * Math.sin(age * 0.11);
        goal[HEAD_PITCH] = mix(-8 * nears, 5, held) + breath + trembles + 16 * freed + 9 * dizzy;
        goal[HEAD_ROLL] = side * (13 * held - 17 * pull + 5 * gathers + 12 * freed - 4 * dizzy);
        goal[PITCH] = breath - 3 * nears + 9 * freed + 5 * dizzy;
        goal[YAW] = -side * 5 * held;
        goal[KNEES] = 1.3 * freed + 0.3 * dizzy;
        // Fists, and when it is out a hand on the place where it was.
        reach(RIGHT, new Vector3f(-5.4f, 13.6f + (float) trembles * 0.5f, 3.6f), held);
        reach(LEFT, new Vector3f(5.4f, 13.6f - (float) trembles * 0.5f, 3.6f), held);
        reach(side > 0 ? LEFT : RIGHT, onHead(side * 5.6f, 3.6f, 2.6f).div(PIXEL), ramp(age, OUT + 3, OUT + 14) * (1 - ramp(age, HANGS, HANGS + 12)));

        double works = ramp(age, THERE - 2, TOUCHES) * (1 - ramp(age, OUT + 2, OUT + 12));
        double looks = ramp(age, OUT + 6, LOOKS + 4) * (1 - ramp(age, HANGS + 6, GOES));
        double hangs = ramp(age, DIES + 4, HANGS) * (1 - ramp(age, HANGS + 4, GOES));
        goal[HIS] = 1 + breath + 8 * works + 6 * gathers - 13 * pull - 7 * freed;
        goal[HIS + 1] = side * 4 * gathers - side * 7 * pull;
        goal[HIS + 2] = 4 - 2 * works + 15 * looks + 12 * hangs;
        goal[HIS + 3] = side * 7 * works - side * 32 * looks * (1 - hangs);
        goal[HIS + 4] = side * 7 * works + side * 8 * looks * ramp(age, LOOKS + 12, LOOKS + 24) * (1 - hangs);

        int pulls = pulls();
        int holds = side > 0 ? HIS_LEFT : HIS_RIGHT;
        double before = 1 - ramp(age, GRIPS - 8, GRIPS - 1);
        reach(pulls, his(target()).add(-side * 1.5f * (float) before, -0.6f * (float) before, 0), works);
        reach(holds, his(onHead(-side * 2.6f, 0.4f, 5.6f)), works);
        reach(pulls, new Vector3f(-side * 10, 21.5f, 5.5f), freed); // flung back
        reach(pulls, new Vector3f(-side * 8.5f, 27, 6.5f), looks);
        reach(pulls, pocket(), hangs);
    }

    /** Where he keeps them. */
    private Vector3f pocket() {
        return onChest(3.4f, 5.4f, 3.4f);
    }

    private Quaternionf onTemple() {
        return head().rotateY(side > 0 ? (float) Math.PI : 0);
    }

    /** In the head, and later on the wires, where it swings. */
    Placed implant() {
        int age = age();
        float out = (float) ramp(age, LAST + 1, OUT);
        Vector3f at = onHead(side * (INSIDE + 3.6f * out), TEMPLE_Y, TEMPLE_Z + 0.6f * out);
        float free = (float) snap(age, OUT - 1, 6);
        if (free <= 0) {
            return new Placed(at, onTemple());
        }
        int since = age - OUT;
        double swings = Math.exp(-since * 0.045) * Math.sin(since * 0.42);
        Vector3f hangs = fist().add(new Vector3f(side * 1.8f * (float) swings, -WIRES, 1.2f * (float) swings).mul(PIXEL));
        Quaternionf shown = facing().rotateY((float) Math.toRadians(90 - side * 30 + 20 * swings)).rotateX((float) Math.toRadians(24 * swings));
        return new Placed(at.lerp(hangs, free), onTemple().slerp(shown, free));
    }

    float size() {
        return SIZE * (float) (1 - ramp(age(), HANGS - 5, HANGS + 1));
    }

    /** Whether there is still light in it: in his hand it flickers, and then it does not. */
    boolean alive() {
        int since = age() - LOOKS;
        return since < 6 || age() < DIES && (since % 11 < 6 - since / 9 || since > 30 && since < 33);
    }


    /** From where to where the wires go; {@code null}: there is nothing to see. */
    Vector3f @org.jspecify.annotations.Nullable [] wires() {
        if (age() < GRIPS || size() <= 0) {
            return null;
        }
        Vector3f from = age() < OUT - 3 ? hole().at() : implant().at();
        Vector3f fist = fist();
        return new Vector3f[] {from, new Vector3f(fist).sub(from).normalize(1.3f * PIXEL).add(fist)}; // into the fist
    }

    /** Something flat on the skin of the temple. */
    private Placed onSkin(float over) {
        return new Placed(onHead(side * (TEMPLE_X + 0.38f + over), TEMPLE_Y, TEMPLE_Z), onTemple());
    }

    /** The light of the implant under the skin. */
    Placed glow() {
        return onSkin(0);
    }

    float glows() {
        return age() >= OUT ? 0 : FLAT * (float) (1 + 0.08 * Math.sin(age() * 0.35));
    }

    /** Where the wires come out. It closes again, and only {@link #stain} stays. */
    Placed hole() {
        return onSkin(0.06f);
    }

    float torn() {
        int age = age();
        double open = 0.3 * ramp(age, GRIPS, GRIPS + 4) + 0.2 * snap(age, TUGS[0], 4) + 0.15 * snap(age, TUGS[1], 4) + 0.35 * ramp(age, LAST, OUT);
        return SIZE * (float) (open * (1 - ramp(age, HANGS - 12, HANGS)));
    }

    /** A few dried pixels, see {@link Stage#stain}. */
    float stain() {
        return FLAT * (float) ramp(age(), HANGS - 14, HANGS - 4);
    }

    @Override
    View view() {
        int age = age();
        float far = start.z;
        if (age < THERE) { // both from the side, and he comes
            return View.between(0, new Vector3f(side * (1.7f + far * 0.35f), 1.5f, far * 0.5f), new Vector3f(side * 2.1f, 1.5f, 0.6f),
                    new Vector3f(0, 1.25f, far * 0.5f), new Vector3f(0, 1.3f, 0.35f), NpcPose.smooth(age / (double) THERE));
        }
        if (age < GRIPS - 10) { // the hood over the shoulder of the player
            return View.between(1, new Vector3f(side * 1.05f, 1.75f, -0.95f), new Vector3f(side * 0.98f, 1.75f, -0.75f),
                    new Vector3f(side * 0.3f, 1.5f, 0.6f), new Vector3f(side * 0.3f, 1.55f, 0.6f), (age - THERE) / (double) (GRIPS - 10 - THERE));
        }
        if (age < OUT) { // the temple, very near
            float jolt = (float) (0.03 * (pulse(age, TUGS[0], 7) + pulse(age, TUGS[1], 7)) + 0.008 * ramp(age, LAST, OUT) * Math.sin(age * 2.3));
            Vector3f temple = new Vector3f(side * (0.42f + jolt), 1.62f + jolt, 0.15f);
            return View.between(2, new Vector3f(side * 0.98f, 1.9f + jolt, -0.62f), new Vector3f(side * 0.86f, 1.82f + jolt, -0.5f), temple, temple,
                    (age - GRIPS + 10) / (double) (OUT - GRIPS + 10));
        }
        if (age < LOOKS) { // both, and what flies back
            float jolt = (float) (0.06 * pulse(age, OUT, 9));
            return View.between(3, new Vector3f(side * 1.9f, 1.5f + jolt, -0.55f), new Vector3f(side * 2, 1.5f, -0.6f),
                    new Vector3f(side * 0.15f, 1.35f - jolt, 0.35f), new Vector3f(side * 0.15f, 1.35f, 0.4f), (age - OUT) / (double) (LOOKS - OUT));
        }
        if (age >= HANGS + 6 && age < GOES + 6) { // what is left on the temple
            Vector3f temple = new Vector3f(side * 0.26f, 1.6f, 0.05f);
            return View.between(5, new Vector3f(side * 1.05f, 1.66f, -0.25f), new Vector3f(side * 0.95f, 1.64f, -0.1f), temple, temple,
                    (age - HANGS - 6) / (double) (GOES - HANGS));
        }
        if (age < GOES) { // the last light in it, and he behind it
            return View.between(4, new Vector3f(side * 1.5f, 1.66f, -0.62f), new Vector3f(side * 1.4f, 1.64f, -0.46f),
                    new Vector3f(side * 0.74f, 1.64f, 0.5f), new Vector3f(side * 0.74f, 1.62f, 0.5f), (age - LOOKS) / (double) (HANGS + 6 - LOOKS));
        }
        return View.between(6, new Vector3f(side * 2.1f, 1.5f, 0.6f), new Vector3f(side * (1.7f + far * 0.35f), 1.5f, far * 0.5f),
                new Vector3f(0, 1.3f, 0.35f), new Vector3f(0, 1.25f, far * 0.5f), NpcPose.smooth(Math.min(1, (age - GOES) / (double) BACK)));
    }
}
