package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcPose.Part;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PlusPathTest {

    private static Vector3f hand(PlusPath path) {
        NpcPose.Placed arm = path.body().get(Part.RIGHT_FOREARM);
        return arm.turn().transform(new Vector3f(0, -NpcPose.HAND * NpcPose.SCALE / 16, 0)).add(arm.at());
    }

    @Test
    void theHandStaysAtTheTempleWhileTheWindowIsOpen() {
        PlusPath path = new PlusPath();
        while (path.age() < PlusPath.TOUCHES) {
            path.tick(0, 0);
        }
        for (int i = 0; i < 200; i++) {
            // Of the head, wherever it turns to.
            NpcPose.Placed head = path.body().get(Part.HEAD);
            Vector3f there = head.turn().transform(new Vector3f(-5.7f, 5.6f, 2.7f).mul(NpcPose.SCALE / 16)).add(head.at());
            float far = hand(path).distance(there);
            assertTrue(far < 0.08, path.age() + ": " + far);
            path.tick(i < 100 ? 1 : -1, i % 50 < 25 ? 1 : -1);
        }
        path.go();
        for (int i = 0; i < PlusPath.OVER; i++) {
            path.tick(0, 0);
        }
        assertTrue(hand(path).y < 1, "it hangs again");
        assertEquals(0, path.bars(), 1e-6);
    }

    /** The window must hang exactly across the camera, or its layers would shift. */
    @Test
    void theCameraEndsStraight() {
        PlusPath path = new PlusPath();
        while (path.age() < PlusPath.STILL) {
            path.tick(0, 0);
        }
        View view = path.view();
        assertEquals(0, view.eye().distance(PlusPath.EYE), 1e-4);
        assertEquals(view.eye().x, view.aim().x, 1e-4);
        assertEquals(view.eye().y, view.aim().y, 1e-4);
        assertEquals(1, path.bars(), 1e-6);
    }
}
