package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcPose.Part;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PlusPathTest {

    private static Vector3f end(PlusPath path, Part part, float length) {
        NpcPose.Placed limb = path.body().get(part);
        return limb.turn().transform(new Vector3f(0, -length * NpcPose.SCALE / 16, 0)).add(limb.at());
    }

    private static Vector3f onHead(PlusPath path, float x, float y, float z) {
        NpcPose.Placed head = path.body().get(Part.HEAD);
        return head.turn().transform(new Vector3f(x, y, z).mul(NpcPose.SCALE / 16)).add(head.at());
    }

    private static PlusPath open() {
        PlusPath path = new PlusPath(PlusPath.Shot.WHOLE);
        while (path.age() < PlusPath.STILL) {
            path.tick(false);
        }
        return path;
    }

    @Test
    void theHandStaysAtTheTempleWhileTheWindowIsOpen() {
        PlusPath path = open();
        for (int i = 0; i < 200; i++) {
            float far = end(path, Part.RIGHT_FOREARM, NpcPose.HAND).distance(onHead(path, -5.7f, 5.6f, 2.7f));
            assertTrue(far < 0.08, path.age() + ": " + far);
            if (i % 30 == 0) {
                path.tap(i % 60 == 0 ? 1 : -1, i % 90 == 0 ? 1 : -1);
            }
            path.tick(false);
        }
        path.go();
        for (int i = 0; i < PlusPath.OVER; i++) {
            path.tick(false);
        }
        assertTrue(end(path, Part.RIGHT_FOREARM, NpcPose.HAND).y < 1, "it hangs again");
        assertEquals(0, path.bars(), 1e-6);
    }

    @Test
    void bothHandsHoldTheHeadInTheWindowOfTheMycelium() {
        PlusPath path = open();
        Vector3f before = end(path, Part.LEFT_FOREARM, NpcPose.HAND);
        for (int i = 0; i < 120; i++) {
            path.tick(true);
        }
        for (int i = 0; i < 60; i++) {
            path.tick(true);
            assertTrue(end(path, Part.RIGHT_FOREARM, NpcPose.HAND).distance(onHead(path, -5.5f, 6.6f, 1.4f)) < 0.05);
            assertTrue(end(path, Part.LEFT_FOREARM, NpcPose.HAND).distance(onHead(path, 5.5f, 6.6f, 1.4f)) < 0.05);
        }
        for (int i = 0; i < 40; i++) {
            path.tick(false);
        }
        assertEquals(0, path.held(), 1e-6);
        assertTrue(end(path, Part.LEFT_FOREARM, NpcPose.HAND).distance(before) < 0.05, "as it was");
    }

    /** Whatever the player does, the feet stay on the ground, and the best shot shows them. */
    @Test
    void theLegsAreThereAndInThePicture() {
        PlusPath path = new PlusPath(PlusPath.Shot.WHOLE);
        for (int i = 0; i < 400; i++) {
            path.tick(i / 60 % 2 == 1);
            for (Part part : new Part[] {Part.LEFT_SHIN, Part.RIGHT_SHIN}) {
                Vector3f sole = end(path, part, 6);
                assertTrue(sole.isFinite() && Math.abs(sole.y) < 0.03, i + " " + part + ": " + sole);
            }
        }
        View view = path.view();
        Vector3f ahead = new Vector3f(view.aim()).sub(view.eye()).normalize();
        Vector3f up = new Vector3f(ahead).cross(new Vector3f(0, 1, 0)).normalize().cross(ahead);
        for (float height : new float[] {0, 1.9f}) {
            Vector3f way = new Vector3f(0, height, 0).sub(view.eye());
            double tangent = Math.abs(way.dot(up) / way.dot(ahead));
            assertTrue(tangent < Math.tan(Math.toRadians(35)) * 0.86, height + ": " + tangent); // the black bars take the rest
        }
    }

    /** Others see no window, so the player does not look at one: they stand there with the hand at the temple. */
    @Test
    void whoLooksOnSeesOnlyThePose() {
        PlusPath path = new PlusPath(PlusPath.Shot.WHOLE, false);
        for (int i = 0; i < 200; i++) {
            path.tick(false);
            Vector3f hand = end(path, Part.RIGHT_FOREARM, NpcPose.HAND);
            if (i > PlusPath.TOUCHES + 8) {
                assertTrue(hand.distance(onHead(path, -6, 5.6f, 2.7f)) < 0.05, i + ": " + hand);
                Vector3f ahead = path.body().get(Part.HEAD).turn().transform(new Vector3f(0, 0, 1));
                assertTrue(Math.toDegrees(Math.abs(Math.atan2(ahead.x, ahead.z))) < 25, "looks aside: " + ahead);
            }
        }
        path.go();
        for (int i = 0; i < PlusPath.OVER; i++) {
            path.tick(false);
        }
        assertEquals(0, path.raised(), 1e-6);
    }
}
