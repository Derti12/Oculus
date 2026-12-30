package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class TossTest {

    private static final float PIXEL = NpcPose.SCALE / 16;
    private static final Vector3f EYES = new Vector3f(0, 2.5f, 2.2f);

    /** The fist of the merchant three blocks in front of the player, in a tick of the scene. */
    private static Vector3f fist(MerchantPose merchant, int tick) {
        int age = tick - Toss.NOTICES;
        boolean tosses = age >= 0 && age < Gesture.TOSS.ticks;
        merchant.tick(tosses ? Gesture.TOSS : Gesture.STAND, Math.max(0, age), true, 0, 8, 1);
        return new Vector3f(merchant.place(180).get(Part.LEFT_FIST).at()).add(0, 0.24f, 3);
    }

    private static Vector3f end(Placed limb, float pixels) {
        return limb.turn().transform(new Vector3f(0, -pixels * PIXEL, 0)).add(limb.at());
    }

    @Test
    void nothingJumpsAndNothingComesApart() {
        for (double far : new double[] {0, 1.5, 3}) {
            MerchantPose merchant = new MerchantPose(5);
            Toss toss = new Toss(far, EYES, far > 1 ? 1 : -1);
            Map<Part, Placed> before = toss.place(0);
            Vector3f thing = null;
            for (int tick = 1; tick <= Toss.END; tick++) {
                toss.tick(fist(merchant, tick));
                Map<Part, Placed> now = toss.place(0);
                assertEquals(Part.USUAL.size(), now.size());
                for (Part part : Part.USUAL) {
                    Placed placed = now.get(part);
                    assertTrue(placed.at().isFinite() && placed.turn().isFinite(), tick + " " + part);
                    assertTrue(placed.at().distance(before.get(part).at()) < 0.3, far + " " + tick + " jumps: " + part + placed.at().distance(before.get(part).at()));
                }
                for (String side : List.of("RIGHT_", "LEFT_")) {
                    assertEquals(0, end(now.get(Part.valueOf(side + "ARM")), 4).distance(now.get(Part.valueOf(side + "FOREARM")).at()), 0.002, side + tick);
                    assertEquals(0, end(now.get(Part.valueOf(side + "LEG")), 6).distance(now.get(Part.valueOf(side + "SHIN")).at()), 0.002, side + tick);
                    float sole = end(now.get(Part.valueOf(side + "SHIN")), 6).y;
                    assertTrue(sole > -0.06 && sole < 0.25, side + tick + " foot at " + sole);
                }
                if (thing != null && toss.shown()) {
                    assertTrue(toss.thing().distance(thing) < 0.45, tick + " the thing jumps " + toss.thing().distance(thing));
                }
                thing = toss.shown() ? toss.thing() : null;
                before = now;
            }
            assertEquals(Toss.END, toss.age());
        }
    }

    @Test
    void thePlayerComesFromFarAndHasItInBothHandsInTheEnd() {
        MerchantPose merchant = new MerchantPose(5);
        Toss toss = new Toss(3, EYES, 1);
        assertEquals(-3, toss.place(0).get(Part.BODY).at().z, 0.1);
        for (int tick = 1; tick <= Toss.END; tick++) {
            toss.tick(fist(merchant, tick));
            if (tick == Toss.NOTICES) {
                assertEquals(0, toss.place(0).get(Part.BODY).at().z, 0.05);
            }
            if (tick == Toss.FIRST || tick == Toss.SECOND || tick > Toss.OWN) {
                Map<Part, Placed> now = toss.place(0);
                double right = end(now.get(Part.RIGHT_FOREARM), 6).distance(toss.thing());
                double left = end(now.get(Part.LEFT_FOREARM), 6).distance(toss.thing());
                assertTrue(Math.min(right, left) < 0.45, tick + " it touches a hand: " + right + " " + left);
                assertTrue(tick <= Toss.OWN || Math.max(right, left) < 0.3, tick + " it is in both hands: " + right + " " + left);
            }
        }
        assertEquals(0, toss.thing().distance(new Vector3f(Toss.HELD).mul(PIXEL)), 0.16, "where the camera looks");
    }

    /** Only at a cut the picture may be another one at once. */
    @Test
    void theCameraNeverJumpsWithinAShot() {
        for (int side : new int[] {-1, 1}) {
            MerchantPose merchant = new MerchantPose(5);
            Toss toss = new Toss(3, EYES, side);
            View before = toss.view();
            for (int tick = 1; tick <= Toss.END; tick++) {
                toss.tick(fist(merchant, tick));
                View now = toss.view();
                assertTrue(now.eye().isFinite() && now.aim().isFinite() && now.eye().distance(now.aim()) > 0.3, "tick " + tick);
                if (now.shot() == before.shot()) {
                    assertTrue(now.eye().distance(before.eye()) < 0.3, tick + " eye " + now.eye().distance(before.eye()));
                    assertTrue(Math.abs(now.pitch() - before.pitch()) < 9 && Math.abs(now.yaw() - before.yaw()) < 9,
                            tick + " turns " + (now.pitch() - before.pitch()) + " " + (now.yaw() - before.yaw()));
                }
                before = now;
            }
        }
    }
}
