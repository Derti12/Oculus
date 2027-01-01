package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.ramp;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The film in which the mechanic examines the player: he comes up to them, turns their head with one hand and feels
 * their temple with the other, takes a closer look, thinks about what he has seen and goes back to his place. What he
 * has found he says after that.
 */
final class Checkup extends Visit {

    /** Ticks since the beginning: his hands are at their head, there is something to see. */
    static final int TOUCHES = THERE + 14;
    static final int SEES = TOUCHES + 24;
    /** The camera looks at his face; he goes back. */
    static final int THINKS = SEES + 46;
    static final int GOES = THINKS + 34;

    /** @param start of the mechanic */
    Checkup(Vector3f start, double side) {
        super(start, side, GOES);
    }

    /** Of something flat that grows out of the temple. */
    Quaternionf temples() {
        return head().rotateY((float) Math.toRadians(side * 112)).rotateZ((float) Math.toRadians(-side * 24));
    }

    /** How much of it can be seen, from 0 to 1. */
    double seen() {
        return ramp(age(), SEES - 4, SEES + 14) * (1 - ramp(age(), GOES - 10, GOES + 6));
    }

    @Override
    void goals(double breath) {
        int age = age();
        double held = ramp(age, TOUCHES - 5, TOUCHES + 6) * (1 - ramp(age, THINKS + 4, THINKS + 16));
        double nears = ramp(age, 4, THERE);
        double winces = MerchantPose.pulse(age, SEES + 8, 12);
        // His hand turns the head, so the temple is before his eyes.
        goal[HEAD_YAW] = -side * 20 * held + side * 14 * nears * (1 - held);
        goal[HEAD_PITCH] = mix(-8 * nears, 5, held) + breath;
        goal[HEAD_ROLL] = side * 13 * held - side * 6 * winces;
        goal[PITCH] = breath - 3 * nears;
        goal[YAW] = -side * 5 * held;

        double works = ramp(age, THERE - 2, TOUCHES) * (1 - ramp(age, THINKS, THINKS + 12));
        double closer = ramp(age, SEES - 6, SEES + 8) * (1 - ramp(age, THINKS - 6, THINKS + 4));
        double thinks = ramp(age, THINKS + 2, THINKS + 14) * (1 - ramp(age, GOES - 4, GOES + 6));
        goal[HIS] = 1 + breath + 8 * works + 3 * closer - 3 * thinks;
        goal[HIS + 1] = 0;
        goal[HIS + 2] = 4 - 2 * works + 5 * closer + 9 * thinks + 7 * Math.max(0, Math.sin((age - THINKS - 14) * 0.45)) * thinks;
        goal[HIS + 3] = side * 7 * works + side * 9 * Math.sin(age * 0.17) * closer;
        goal[HIS + 4] = side * 9 * closer;
        // He is turned to the player, so the hand on this side is his right one when it is their left temple.
        int feels = side > 0 ? HIS_RIGHT : HIS_LEFT;
        int holds = side > 0 ? HIS_LEFT : HIS_RIGHT;
        double searches = 0.5 * Math.sin(age * 0.5) * ramp(age, TOUCHES, TOUCHES + 6);
        reach(feels, his(onHead(side * (TEMPLE_X + 2.2f), TEMPLE_Y - 0.6f + (float) searches, TEMPLE_Z + 3.2f)), works);
        reach(holds, his(onHead(-side * 2.6f, 0.4f, 5.6f)), works);
        int nearer = side > 0 ? HIS_RIGHT : HIS_LEFT;
        reach(nearer, new Vector3f(side > 0 ? -1.6f : 1.6f, 23.4f, 6.4f), thinks); // to his chin
    }

    // ── the camera ───────────────────────────────────────────────

    @Override
    View view() {
        int age = age();
        float far = start.z;
        if (age < THERE) { // both from the side, and he comes
            double gone = age / (double) THERE;
            return View.between(0, new Vector3f(side * (1.7f + far * 0.35f), 1.5f, far * 0.5f), new Vector3f(side * 2.1f, 1.5f, 0.6f),
                    new Vector3f(0, 1.25f, far * 0.5f), new Vector3f(0, 1.3f, 0.35f), NpcPose.smooth(gone));
        }
        if (age < SEES - 8) {
            double gone = (age - THERE) / (double) (SEES - 8 - THERE);
            return View.between(1, new Vector3f(-side * 1.5f, 1.65f, 1.05f), new Vector3f(-side * 1.25f, 1.68f, 0.95f),
                    new Vector3f(side * 0.12f, 1.45f, 0.3f), new Vector3f(side * 0.14f, 1.5f, 0.3f), gone);
        }
        if (age < THINKS) { // the temple, very near
            double gone = (age - SEES + 8) / (double) (THINKS - SEES + 8);
            Vector3f temple = new Vector3f(side * 0.27f, 1.66f, 0.05f);
            return View.between(2, new Vector3f(side * 1.1f, 1.8f, -0.4f), new Vector3f(side * 0.88f, 1.76f, -0.3f), temple, temple, gone);
        }
        double gone = Math.min(1, (age - THINKS) / (double) (GOES + 8 - THINKS));
        return View.between(3, new Vector3f(side * 0.85f, 1.7f, -0.6f), new Vector3f(side * 0.95f, 1.7f, -0.85f),
                new Vector3f(side * 0.3f, 1.55f, 0.75f), new Vector3f(side * 0.15f, 1.45f, 0.95f), gone);
    }
}
