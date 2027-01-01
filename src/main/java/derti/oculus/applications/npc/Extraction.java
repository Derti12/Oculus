package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.pulse;
import static derti.oculus.applications.npc.MerchantPose.ramp;
import static derti.oculus.applications.npc.MerchantPose.snap;

import derti.oculus.applications.npc.NpcPose.Placed;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The film in which an implant is taken out: he comes up to the player, holds their head with one hand and grips the
 * implant with his tongs, pulls twice and once more, and it is out. Then he looks at it until its light has died, hangs
 * it on the strap across his chest and goes back.
 */
final class Extraction extends Visit {

    /** Ticks since the beginning: his hands are at the head, the tongs have closed, he pulls, it is out. */
    static final int TOUCHES = THERE + 14;
    static final int GRIPS = TOUCHES + 20;
    static final int[] TUGS = {GRIPS + 14, GRIPS + 38};
    static final int OUT = GRIPS + 66;
    /** It is before his eyes, its light is gone, it hangs on his strap, he goes. */
    static final int LOOKS = OUT + 18;
    static final int DIES = LOOKS + 36;
    static final int HANGS = DIES + 18;
    static final int GOES = HANGS + 24;

    /** Of the implant beside the head. */
    static final float SIZE = NightmarePath.IMPLANT;
    private static final float HUNG = 0.62f;
    private static final float OUTSIDE = 4.55f;
    /** From the jaws of his tongs to his hand, when he stands before the left temple of the player. */
    private static final Vector3f HANDLE = new Vector3f(-2.6f, -3.4f, -4.6f);

    /** @param start of the one who does it */
    Extraction(Vector3f start, double side) {
        super(start, side, GOES);
    }

    @Override
    void tick() {
        super.tick();
        if (gripped()) { // the jaws do not slip
            Vector3f held = his(implanted());
            at[TIP] = held.x;
            at[TIP + 1] = held.y;
            at[TIP + 2] = held.z;
        }
    }

    private boolean gripped() {
        return age() >= GRIPS && age() < OUT;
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
        return 0.9 * snap(age(), TUGS[0] + 1, 4) + 1.1 * snap(age(), TUGS[1] + 1, 4) + 1.4 * ramp(age(), OUT - 16, OUT);
    }

    @Override
    void goals(double breath) {
        int age = age();
        double held = ramp(age, TOUCHES - 5, TOUCHES + 6) * (1 - ramp(age, OUT + 1, OUT + 10));
        double nears = ramp(age, 4, THERE) * (1 - ramp(age, GOES, GOES + 16));
        double pull = pull();
        double trembles = held * (0.4 + pull) * Math.sin(age * 1.9);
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
        reach(side > 0 ? LEFT : RIGHT, onHead(side * 5.6f, 3.6f, 2.6f).div(PIXEL), ramp(age, OUT + 3, OUT + 14) * (1 - ramp(age, HANGS + 4, GOES + 6)));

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
        Vector3f jaws = his(implanted()).add(-side * 2.2f * (1 - (float) ramp(age, GRIPS - 9, GRIPS - 1)), 0, 0);
        goal[TIP] = goal[pulls] - handle.x;
        goal[TIP + 1] = goal[pulls + 1] - handle.y;
        goal[TIP + 2] = goal[pulls + 2] - handle.z;
        reach(pulls, new Vector3f(jaws).add(handle), works);
        reach(TIP, jaws, works);
        reach(holds, his(onHead(-side * 2.6f, 0.4f, 5.6f)), works);
        reach(pulls, new Vector3f(-side * 9, 19, 2.5f), freed); // flung back
        reach(TIP, new Vector3f(-side * 10, 25, 3.5f), freed);
        reach(pulls, new Vector3f(-side * 5.6f, 16, 6.4f), looks);
        reach(TIP, new Vector3f(-side * 5, 22.2f, 7.4f), looks);
        reach(pulls, new Vector3f(-side * 4.5f, 16, 9), hangs);
        reach(TIP, strap(), hangs);
    }

    /** Where he keeps them. */
    private Vector3f strap() {
        return onChest(-side * 0.6f, 6.4f, 3.3f);
    }

    /** As long as it is in the head, or still hangs on it. */
    private Vector3f implanted() {
        return onHead(side * (OUTSIDE + (float) loose()), TEMPLE_Y, TEMPLE_Z);
    }

    private Quaternionf onTemple() {
        return head().rotateY(side > 0 ? (float) Math.PI : 0);
    }

    Placed implant() {
        int age = age();
        if (age < OUT) {
            return new Placed(implanted(), onTemple());
        }
        if (age >= HANGS) {
            return new Placed(outside(strap()), facing().mul(bowed()).rotateY((float) Math.PI / 2));
        }
        Quaternionf shown = facing().rotateY((float) Math.toRadians(90 - side * 30));
        return new Placed(outside(now(TIP)), onTemple().slerp(shown, (float) ramp(age, OUT, LOOKS)));
    }

    float size() {
        return SIZE * (float) mix(1, HUNG, ramp(age(), DIES + 8, HANGS)) * (age() < GOES + BACK - 2 ? 1 : 0);
    }

    /** Whether there is still light in it: in his hand it flickers, and then it does not. */
    boolean alive() {
        int since = age() - LOOKS;
        return since < 6 || age() < DIES && (since % 11 < 6 - since / 9 || since > 30 && since < 33);
    }

    /** What he does it with. */
    Placed tongs() {
        Vector3f hand = now(side > 0 ? HIS_RIGHT : HIS_LEFT);
        Vector3f way = now(TIP).sub(hand);
        return new Placed(outside(hand), facing().mul(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way.normalize())));
    }

    /** From 0, somewhere under the cloak, to 1. */
    float drawn() {
        return (float) (ramp(age(), THERE - 8, THERE + 4) * (1 - ramp(age(), HANGS + 6, GOES)));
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

    /** What is left in the temple. */
    Placed hole() {
        return new Placed(onHead(side * OUTSIDE, TEMPLE_Y, TEMPLE_Z), onTemple());
    }

    float torn() {
        return SIZE * (float) (0.7 * ramp(age(), TUGS[0], OUT) * (1 - ramp(age(), HANGS, GOES)));
    }

    @Override
    View view() {
        int age = age();
        float far = start.z;
        if (age < THERE) { // both from the side, and he comes
            return View.between(0, new Vector3f(side * (1.7f + far * 0.35f), 1.5f, far * 0.5f), new Vector3f(side * 2.1f, 1.5f, 0.6f),
                    new Vector3f(0, 1.25f, far * 0.5f), new Vector3f(0, 1.3f, 0.35f), NpcPose.smooth(age / (double) THERE));
        }
        if (age < GRIPS - 6) { // the hood over the shoulder of the player
            return View.between(1, new Vector3f(side * 1.05f, 1.75f, -0.95f), new Vector3f(side * 0.98f, 1.75f, -0.75f),
                    new Vector3f(side * 0.3f, 1.5f, 0.6f), new Vector3f(side * 0.3f, 1.55f, 0.6f), (age - THERE) / (double) (GRIPS - 6 - THERE));
        }
        if (age < OUT) { // the temple, very near
            float jolt = (float) (0.03 * (pulse(age, TUGS[0], 7) + pulse(age, TUGS[1], 7)) + 0.008 * ramp(age, OUT - 16, OUT) * Math.sin(age * 2.3));
            Vector3f temple = new Vector3f(side * (0.34f + jolt), 1.64f + jolt, 0.1f);
            return View.between(2, new Vector3f(side * 1.15f, 1.84f + jolt, -0.3f), new Vector3f(side * 0.92f, 1.78f + jolt, -0.22f), temple, temple,
                    (age - GRIPS + 6) / (double) (OUT - GRIPS + 6));
        }
        if (age < LOOKS) { // both, and what flies back
            float jolt = (float) (0.06 * pulse(age, OUT, 9));
            return View.between(3, new Vector3f(side * 1.9f, 1.5f + jolt, -0.55f), new Vector3f(side * 2, 1.5f, -0.6f),
                    new Vector3f(side * 0.15f, 1.35f - jolt, 0.35f), new Vector3f(side * 0.15f, 1.35f, 0.4f), (age - OUT) / (double) (LOOKS - OUT));
        }
        if (age < GOES) { // the last light in it, and he behind it
            return View.between(4, new Vector3f(side * 1.35f, 1.72f, -0.45f), new Vector3f(side * 1.25f, 1.68f, -0.28f),
                    new Vector3f(side * 0.5f, 1.46f, 0.7f), new Vector3f(side * 0.48f, 1.4f, 0.7f), (age - LOOKS) / (double) (GOES - LOOKS));
        }
        return View.between(5, new Vector3f(side * 2.1f, 1.5f, 0.6f), new Vector3f(side * (1.7f + far * 0.35f), 1.5f, far * 0.5f),
                new Vector3f(0, 1.3f, 0.35f), new Vector3f(0, 1.25f, far * 0.5f), NpcPose.smooth(Math.min(1, (age - GOES) / (double) BACK)));
    }
}
