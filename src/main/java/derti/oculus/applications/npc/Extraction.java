package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.snap;

import derti.oculus.applications.npc.NpcPose.Placed;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The film in which an implant is taken out from under the skin: he leaves his blade in the ground, comes up to the
 * player, holds their head with one hand and cuts the skin where there is light under it. Then he grips the implant with
 * his tongs, pulls twice and once more, and it is out, its narrow side first. He looks at it until its light has died,
 * puts it away under his cloak and goes back. On the temple there is blood.
 */
final class Extraction extends Visit {

    /** Ticks since the beginning: his hands are at the head, he cuts, he has changed the knife for the tongs. */
    static final int TOUCHES = THERE + 14;
    static final int CUTS = TOUCHES + 12;
    static final int OPENED = CUTS + 20;
    static final int SWAPS = OPENED + 12;
    /** The tongs have closed, he pulls, it is out. */
    static final int GRIPS = SWAPS + 16;
    static final int[] TUGS = {GRIPS + 14, GRIPS + 38};
    static final int OUT = GRIPS + 66;
    /** It is before his eyes, its light is gone, he has put it away, he goes. */
    static final int LOOKS = OUT + 18;
    static final int DIES = LOOKS + 36;
    static final int HANGS = DIES + 18;
    static final int GOES = HANGS + 36;

    /** Of the implant beside the head, and of what lies on the skin. */
    static final float SIZE = NightmarePath.IMPLANT;
    static final float FLAT = 0.42f * NpcPose.SCALE;
    /** Where the middle of it is under the skin, and from there to the edge which the tongs hold, in pixels. */
    private static final float INSIDE = 2.1f;
    private static final float EDGE = 1.5f;
    /** Half of the length of the cut. */
    private static final float CUT = 2.1f;
    /** From the point of what he holds to his hand, when he stands before the left temple of the player. */
    private static final Vector3f HANDLE = new Vector3f(-2.6f, -3.4f, -4.6f);

    /** @param start of the one who does it */
    Extraction(Vector3f start, double side) {
        super(start, side, GOES);
    }

    @Override
    void tick() {
        super.tick();
        if (gripped() || cuts()) { // neither the jaws nor the edge slip
            Vector3f held = his(target());
            at[TIP] = held.x;
            at[TIP + 1] = held.y;
            at[TIP + 2] = held.z;
        }
    }

    private boolean gripped() {
        return age() >= GRIPS && age() < OUT;
    }

    boolean cuts() {
        return age() >= CUTS && age() <= OPENED;
    }

    /** How far the skin is open. */
    private double open() {
        return ramp(age(), CUTS, OPENED);
    }

    /** Where the point of what he holds has to be: on the skin, and later at the edge of the implant. */
    private Vector3f target() {
        return age() < SWAPS ? onHead(side * (TEMPLE_X + 0.5f), TEMPLE_Y + CUT - 2 * CUT * (float) open(), TEMPLE_Z)
                : onHead(side * (INSIDE + EDGE + (float) loose()), TEMPLE_Y, TEMPLE_Z);
    }

    /** Which pull begins just now, from 1; 0: none. */
    int tug() {
        return age() == TUGS[0] ? 1 : age() == TUGS[1] ? 2 : age() == OUT - 16 ? 3 : 0;
    }

    @Override
    double quick() {
        int age = age();
        return Math.max(Math.max(pulse(age, TUGS[0] - 2, 14), pulse(age, TUGS[1] - 2, 14)), pulse(age, OUT - 4, 20));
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
        return Math.max(pull, ramp(age(), OUT - 16, OUT) * (1 - snap(age(), OUT, 6)));
    }

    /** How far it has come out of the temple, in pixels. */
    private double loose() {
        return 1.3 * snap(age(), TUGS[0] + 1, 4) + 1.3 * snap(age(), TUGS[1] + 1, 4) + 1.9 * ramp(age(), OUT - 16, OUT);
    }

    @Override
    void goals(double breath) {
        int age = age();
        double held = ramp(age, TOUCHES - 5, TOUCHES + 6) * (1 - ramp(age, OUT + 1, OUT + 10));
        double nears = ramp(age, 4, THERE) * (1 - ramp(age, GOES, GOES + 16));
        double pull = pull();
        double hurts = ramp(age, CUTS, CUTS + 4) * (1 - ramp(age, OPENED, OPENED + 10));
        double trembles = held * (0.4 + pull + 0.5 * hurts) * Math.sin(age * 1.9);
        double freed = pulse(age, OUT, 24);
        double dizzy = ramp(age, OUT + 6, OUT + 24) * (1 - ramp(age, HANGS, GOES + 8));
        goal[HEAD_YAW] = -side * 20 * held + side * 14 * nears * (1 - held) + 9 * dizzy * Math.sin(age * 0.11);
        goal[HEAD_PITCH] = mix(-8 * nears, 5, held) + breath + trembles + 16 * freed + 9 * dizzy;
        goal[HEAD_ROLL] = side * (13 * held - 17 * pull + 12 * freed - 4 * dizzy);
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
        goal[HIS] = 1 + breath + 8 * works - 13 * pull - 7 * freed;
        goal[HIS + 1] = -side * 7 * pull;
        goal[HIS + 2] = 4 - 2 * works + 15 * looks + 12 * hangs;
        goal[HIS + 3] = side * 7 * works - side * 32 * looks * (1 - hangs);
        goal[HIS + 4] = side * 7 * works + side * 8 * looks * ramp(age, LOOKS + 12, LOOKS + 24) * (1 - hangs);

        // He is turned to the player, so the hand on this side is his right one when it is their left temple.
        int pulls = side > 0 ? HIS_RIGHT : HIS_LEFT;
        int holds = side > 0 ? HIS_LEFT : HIS_RIGHT;
        Vector3f handle = new Vector3f(side * HANDLE.x, HANDLE.y, HANDLE.z);
        double before = age < SWAPS ? 1 - ramp(age, CUTS - 9, CUTS - 1) : 1 - ramp(age, GRIPS - 7, GRIPS - 1);
        Vector3f jaws = his(target()).add(-side * 2.2f * (float) before, 0, 0);
        goal[TIP] = goal[pulls] - handle.x;
        goal[TIP + 1] = goal[pulls + 1] - handle.y;
        goal[TIP + 2] = goal[pulls + 2] - handle.z;
        reach(pulls, new Vector3f(jaws).add(handle), works);
        reach(TIP, jaws, works);
        reach(holds, his(onHead(-side * 2.6f, 0.4f, 5.6f)), works);
        double swaps = ramp(age, OPENED + 1, SWAPS - 2) * (1 - ramp(age, SWAPS, GRIPS - 6)); // to the belt
        reach(pulls, new Vector3f(-side * 6, 11.5f, 4.5f), swaps);
        reach(TIP, new Vector3f(-side * 4, 16.5f, 8), swaps);
        reach(pulls, new Vector3f(-side * 9, 19, 2.5f), freed); // flung back
        reach(TIP, new Vector3f(-side * 10, 25, 3.5f), freed);
        reach(pulls, new Vector3f(-side * 5.6f, 16, 6.4f), looks);
        reach(TIP, new Vector3f(-side * 5, 22.2f, 7.4f), looks);
        reach(pulls, new Vector3f(-side * 2.5f, 13.5f, 7), hangs);
        reach(TIP, pocket(), hangs);
    }

    /** Where he keeps them. */
    private Vector3f pocket() {
        return onChest(3.4f, 5.4f, 3.4f);
    }

    /** As long as it is in the head, or still hangs on it. */
    private Vector3f implanted() {
        return onHead(side * (INSIDE + (float) loose()), TEMPLE_Y, TEMPLE_Z);
    }

    private Quaternionf onTemple() {
        return head().rotateY(side > 0 ? (float) Math.PI : 0);
    }

    /** With its narrow side to the cut. */
    private Quaternionf narrow() {
        return onTemple().rotateY((float) Math.PI / 2);
    }

    Placed implant() {
        int age = age();
        if (age < OUT) {
            return new Placed(implanted(), narrow());
        }
        Quaternionf shown = facing().rotateY((float) Math.toRadians(90 - side * 30));
        return new Placed(outside(now(TIP)), narrow().slerp(shown, (float) ramp(age, OUT, LOOKS)));
    }

    float size() {
        return SIZE * (float) (1 - ramp(age(), HANGS - 5, HANGS + 1));
    }

    /** Whether there is still light in it: in his hand it flickers, and then it does not. */
    boolean alive() {
        int since = age() - LOOKS;
        return since < 6 || age() < DIES && (since % 11 < 6 - since / 9 || since > 30 && since < 33);
    }

    /** What he does it with, the knife or the tongs. */
    Placed tool() {
        Vector3f hand = now(side > 0 ? HIS_RIGHT : HIS_LEFT);
        Vector3f way = now(TIP).sub(hand);
        return new Placed(outside(hand), facing().mul(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way.normalize())));
    }

    /** From 0, somewhere under the cloak, to 1. */
    float knife() {
        return (float) (ramp(age(), THERE - 8, THERE + 4) * (1 - ramp(age(), SWAPS - 5, SWAPS)));
    }

    float tongs() {
        return (float) (ramp(age(), SWAPS, SWAPS + 5) * (1 - ramp(age(), HANGS + 4, HANGS + 14)));
    }

    /** His blade, in the ground beside the place he has come from; he takes it again. */
    Placed blade() {
        return new Placed(new Vector3f(start).add(0.62f, 20 * PIXEL, 0), new Quaternionf().rotateZ((float) Math.toRadians(13)).rotateY(0.5f));
    }

    /** Between the temple and the implant, later only on that; {@code null}: there is nothing to see. */
    Vector3f @org.jspecify.annotations.Nullable [] wires() {
        if (age() <= TUGS[0] || age() >= HANGS) {
            return null;
        }
        Vector3f end = implant().at();
        if (age() < OUT) {
            return new Vector3f[] {onHead(side * TEMPLE_X, TEMPLE_Y, TEMPLE_Z), end};
        }
        return new Vector3f[] {end, new Vector3f(end).add(0.02f, -0.11f, 0)};
    }

    /** Something flat on the skin of the temple. @param over which of them covers the others @param down from the middle, in pixels */
    private Placed onSkin(float over, double down) {
        return new Placed(onHead(side * (TEMPLE_X + 0.38f + over), TEMPLE_Y - (float) down, TEMPLE_Z), onTemple());
    }

    /** The light of the implant under the skin. */
    Placed glow() {
        return onSkin(0, 0);
    }

    float glows() {
        return age() >= OUT ? 0 : FLAT * (float) (1 + 0.08 * Math.sin(age() * 0.35));
    }

    /** It is cut from above, and every pull makes it wider. */
    Placed scar() {
        return onSkin(0.08f, -(1 - open()) * CUT);
    }

    Vector3f gapes() {
        double wide = 0.4 + 0.35 * snap(age(), TUGS[0], 4) + 0.35 * snap(age(), TUGS[1], 4) - 0.75 * ramp(age(), OUT + 2, OUT + 12);
        return new Vector3f(1, (float) Math.max(0.001, open()), (float) wide).mul(FLAT);
    }

    /** It runs down the cheek and stays there. */
    Placed blood() {
        return onSkin(0.04f, 0.6 - (1 - runs()) * 2.4);
    }

    Vector3f bleeds() {
        return new Vector3f(1, (float) Math.max(0.001, runs()), (float) (age() < CUTS + 4 ? 0.001 : 0.7 + 0.3 * runs())).mul(FLAT);
    }

    private double runs() {
        return 0.45 * ramp(age(), CUTS + 4, GRIPS) + 0.55 * ramp(age(), TUGS[0], OUT + 10);
    }

    @Override
    View view() {
        int age = age();
        float far = start.z;
        if (age < THERE) { // both from the side, and he comes
            return View.between(0, new Vector3f(side * (1.7f + far * 0.35f), 1.5f, far * 0.5f), new Vector3f(side * 2.1f, 1.5f, 0.6f),
                    new Vector3f(0, 1.25f, far * 0.5f), new Vector3f(0, 1.3f, 0.35f), NpcPose.smooth(age / (double) THERE));
        }
        if (age < CUTS - 8) { // the hood over the shoulder of the player
            return View.between(1, new Vector3f(side * 1.05f, 1.75f, -0.95f), new Vector3f(side * 0.98f, 1.75f, -0.75f),
                    new Vector3f(side * 0.3f, 1.5f, 0.6f), new Vector3f(side * 0.3f, 1.55f, 0.6f), (age - THERE) / (double) (CUTS - 8 - THERE));
        }
        if (age < OUT) { // the temple, very near
            float jolt = (float) (0.03 * (pulse(age, TUGS[0], 7) + pulse(age, TUGS[1], 7)) + 0.008 * ramp(age, OUT - 16, OUT) * Math.sin(age * 2.3));
            Vector3f temple = new Vector3f(side * (0.34f + jolt), 1.64f + jolt, 0.1f);
            return View.between(2, new Vector3f(side * 1.15f, 1.84f + jolt, -0.3f), new Vector3f(side * 0.92f, 1.78f + jolt, -0.22f), temple, temple,
                    (age - CUTS + 8) / (double) (OUT - CUTS + 8));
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
            return View.between(4, new Vector3f(side * 1.35f, 1.72f, -0.45f), new Vector3f(side * 1.25f, 1.68f, -0.28f),
                    new Vector3f(side * 0.5f, 1.46f, 0.7f), new Vector3f(side * 0.48f, 1.4f, 0.7f), (age - LOOKS) / (double) (HANGS + 6 - LOOKS));
        }
        return View.between(6, new Vector3f(side * 2.1f, 1.5f, 0.6f), new Vector3f(side * (1.7f + far * 0.35f), 1.5f, far * 0.5f),
                new Vector3f(0, 1.3f, 0.35f), new Vector3f(0, 1.25f, far * 0.5f), NpcPose.smooth(Math.min(1, (age - GOES) / (double) BACK)));
    }
}
