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

    /** The nightmare: the picture is calm where it must be, and the implant goes from the temple into the hand. */
    @Test
    void theDoubleTearsTheImplantOut() {
        NightmarePath path = new NightmarePath();
        assertTrue(path.dark());
        View last = null;
        Vector3f implant = null;
        Map<Part, Placed> before = null;
        int tugs = 0;
        for (int tick = 1; tick <= NightmarePath.OVER; tick++) {
            path.tick();
            View view = path.view();
            assertEquals(tick < NightmarePath.LIGHT || tick >= NightmarePath.BLACK, path.dark());
            assertEquals(tick >= NightmarePath.OWN, view.own());
            if (last != null && last.shot() == view.shot()) {
                assertTrue(Math.abs(view.yaw() - last.yaw()) < 14, tick + " the head turns too fast");
                assertTrue(view.eye().distance(last.eye()) < 0.06, tick + " the camera jumps");
                if (!view.own()) { // the round light hangs before the camera
                    assertEquals(last.yaw(), view.yaw(), 0.01);
                    assertEquals(last.pitch(), view.pitch(), 0.01);
                }
            }
            last = view;
            tugs += path.tug() > 0 ? 1 : 0;
            Map<Part, Placed> now = path.placeCopy();
            for (Part part : Part.USUAL) {
                assertTrue(path.place().get(part).at().isFinite() && now.get(part).at().isFinite() && now.get(part).turn().isFinite(), tick + " " + part);
                assertTrue(before == null || now.get(part).at().distance(before.get(part).at()) < 0.4, tick + " jumps: " + part);
            }
            before = now;
            Vector3f at = path.torn().at();
            assertTrue(implant == null || at.distance(implant) < 0.45, tick + " the implant jumps " + (implant == null ? 0 : at.distance(implant)));
            implant = at;
            Vector3f fist = now.get(Part.RIGHT_FOREARM).turn().transform(new Vector3f(0, -6 * PIXEL, 0)).add(now.get(Part.RIGHT_FOREARM).at());
            if (tick > NightmarePath.SEES) {
                assertTrue(at.distance(fist) < 0.32, tick + " it is not in the hand: " + at.distance(fist));
            }
            if (tick < NightmarePath.TUGS[0]) {
                assertTrue(at.distance(path.hole().at()) < 0.06, tick + " it is still in the head");
            }
            if (tick >= NightmarePath.SEES && tick < NightmarePath.BLACK) {
                Vector3f way = new Vector3f(view.aim()).sub(view.eye());
                assertTrue(Math.toDegrees(way.angle(path.hole().at().sub(view.eye()))) < 30, tick + " the player sees it");
            }
        }
        assertEquals(3, tugs);
        assertTrue(implant.distance(path.hole().at()) > 0.4, "it is out");
        assertTrue(NightmarePath.OVER < 20 * 16, "short enough to be seen again");
    }

    @Test
    void nobodySitsBesideThePlayerAtFirst() {
        List<NightmarePath.Chair> chairs = NightmarePath.chairs();
        assertTrue(chairs.stream().anyMatch(chair -> chair.at().distance(new Vector3f()) < 0.001), "the player has a seat");
        assertTrue(chairs.stream().anyMatch(chair -> chair.at().distance(new Vector3f(NightmarePath.APART, 0, 0)) < 0.001), "the double too");
        assertFalse(new NightmarePath().copied());
    }
}
