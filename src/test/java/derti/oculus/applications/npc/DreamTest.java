package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class DreamTest {

    private static final float PIXEL = NpcPose.SCALE / 16;

    private static Vector3f sight(DreamPath path) {
        double yaw = Math.toRadians(path.yaw());
        double pitch = Math.toRadians(path.pitch());
        return new Vector3f((float) (-Math.sin(yaw) * Math.cos(pitch)), (float) -Math.sin(pitch), (float) (Math.cos(yaw) * Math.cos(pitch)));
    }

    @Test
    void theMushroomComesFliesAroundAndStopsBeforeTheFace() {
        DreamPath path = new DreamPath();
        assertEquals(0, path.open(), 0.001, "dark at first");
        Vector3f before = null;
        float yaw = 0;
        boolean behind = false;
        double farthest = 0;
        for (int tick = 1; tick <= DreamPath.TALKS + 400; tick++) {
            path.tick();
            assertTrue(Math.abs(path.yaw() - yaw) < 22, tick + " the head turns too fast: " + (path.yaw() - yaw));
            yaw = path.yaw();
            farthest = Math.max(farthest, Math.abs(yaw));
            if (!path.shown()) {
                continue;
            }
            Vector3f thing = path.thing();
            assertTrue(thing.isFinite() && path.turn().isFinite() && path.size().isFinite());
            assertTrue(thing.length() > 0.9, tick + " it is in the face: " + thing.length());
            if (before != null) {
                assertTrue(thing.distance(before) < 0.65, tick + " it jumps " + thing.distance(before));
            }
            behind |= thing.z < -1;
            before = thing;
            if (tick == DreamPath.GLINT + 30 || tick == DreamPath.NEAR + 6 || tick == DreamPath.ROUND + 4) {
                assertTrue(Math.toDegrees(thing.normalize(new Vector3f()).angle(sight(path))) < 34, tick + " the player sees it");
            }
        }
        assertTrue(behind, "it was behind the player");
        assertTrue(farthest > 120, "who looked over the shoulder");
        assertTrue(path.talks());
        assertEquals(0, path.yaw(), 0.001, "the answers hang before a camera that stands still");
        assertEquals(0, path.pitch(), 0.001);
        assertEquals(0, path.eye().length(), 0.001);
        assertTrue(path.thing().x > 0.2, "it is on the left, the answers are on the right");
    }

    @Test
    void itFliesIntoTheHead() {
        DreamPath path = new DreamPath();
        for (int tick = 0; tick < DreamPath.TALKS + 60; tick++) {
            path.tick();
        }
        path.go();
        assertFalse(path.talks());
        while (path.gone() < DreamPath.BLACK - 2) {
            path.tick();
        }
        assertTrue(path.thing().length() < 0.75);
        while (path.gone() < DreamPath.OVER) {
            path.tick();
        }
        assertEquals(0, path.open(), 0.001);
        assertFalse(path.shown());
    }

    private static Vector3f end(Placed limb, float pixels) {
        return limb.turn().transform(new Vector3f(0, -pixels * PIXEL, 0)).add(limb.at());
    }

    @Test
    void thePlayerSitsUpHoldsTheChestAndStandsBesideTheBed() {
        for (double top : new double[] {0, 0.5625}) {
            for (int side : new int[] {-1, 1}) {
                Waking waking = new Waking(top, side);
                Map<Part, Placed> before = waking.place(0);
                assertTrue(before.get(Part.HEAD).at().z < -0.3, "the head is on the pillow");
                int breaths = 0;
                for (int tick = 1; tick <= Waking.END; tick++) {
                    waking.tick();
                    breaths += waking.inhales() ? 1 : 0;
                    Map<Part, Placed> now = waking.place(0);
                    for (Part part : Part.USUAL) {
                        assertTrue(now.get(part).at().isFinite() && now.get(part).turn().isFinite(), tick + " " + part);
                        assertTrue(now.get(part).at().distance(before.get(part).at()) < 0.45, tick + " jumps: " + part);
                    }
                    for (String which : List.of("RIGHT_", "LEFT_")) {
                        assertEquals(0, end(now.get(Part.valueOf(which + "ARM")), 4).distance(now.get(Part.valueOf(which + "FOREARM")).at()), 0.002);
                        assertEquals(0, end(now.get(Part.valueOf(which + "LEG")), 6).distance(now.get(Part.valueOf(which + "SHIN")).at()), 0.002);
                        assertTrue(end(now.get(Part.valueOf(which + "SHIN")), 6).y > -0.06, tick + " a foot is in the floor");
                    }
                    if (tick > Waking.STARTS + 10) {
                        Placed body = now.get(Part.BODY);
                        Vector3f heart = body.turn().transform(new Vector3f(0, 7.5f * PIXEL, 2 * PIXEL)).add(body.at());
                        assertTrue(end(now.get(Part.RIGHT_FOREARM), 6).distance(heart) < 0.25, tick + " the hand is at the chest");
                    }
                    before = now;
                }
                assertTrue(breaths >= 5, "breathes heavily: " + breaths);
                assertEquals(side * 14 * PIXEL, before.get(Part.BODY).at().x, 0.05);
                assertEquals(1.55, before.get(Part.HEAD).at().y, 0.25);
            }
        }
    }
}
