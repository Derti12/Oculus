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

    /** Their eyes open upon their own body, then they see one hand and the other, and then the light. */
    @Test
    void thePlayerSeesTheirOwnBodyFirst() {
        DreamPath path = new DreamPath();
        Map<Part, Placed> before = null;
        for (int tick = 1; tick <= DreamPath.TALKS + 60; tick++) {
            path.tick();
            Map<Part, Placed> body = path.body();
            for (Part part : Part.USUAL) {
                assertTrue(body.get(part).at().isFinite() && body.get(part).turn().isFinite(), tick + " " + part);
                assertTrue(before == null || body.get(part).at().distance(before.get(part).at()) < 0.2, tick + " jumps: " + part);
            }
            before = body;
            Vector3f sees = tick == 44 || tick == 70 ? end(body.get(Part.BODY), 0) : tick == 96 ? end(body.get(Part.RIGHT_FOREARM), 5)
                    : tick == 116 ? end(body.get(Part.LEFT_FOREARM), 5) : null;
            if (sees != null) {
                assertTrue(Math.toDegrees(sees.sub(path.eye()).angle(sight(path))) < 30, tick + " it is before their eyes");
            }
            assertTrue(tick < DreamPath.TALKS || end(body.get(Part.LEFT_FOREARM), 6).y < -0.6, tick + " the hands are not before the answers");
        }
    }

    /** It trembles more and more, is the shadow, and its hands reach the player at the moment they fall back. */
    @Test
    void theMushroomBecomesTheShadowAndPushes() {
        DreamPath path = new DreamPath();
        for (int tick = 0; tick < DreamPath.TALKS + 60; tick++) {
            path.tick();
        }
        path.go();
        assertFalse(path.talks());
        Vector3f before = path.thing();
        float back = 0;
        while (path.gone() < DreamPath.OVER) {
            path.tick();
            int gone = path.gone();
            assertEquals(gone >= DreamPath.BECOMES, path.shade() > 0, gone + " it is a shadow");
            assertTrue(path.thing().distance(before) < (gone < DreamPath.PUSHES ? 0.45 : 0.65), gone + " the mushroom jumps " + path.thing().distance(before));
            before = path.thing();
            assertTrue(path.eye().z <= back + 0.02, gone + " the player falls only back");
            assertTrue(gone < DreamPath.LANDS || path.eye().z < -2.3, gone + " the eyes close when they do not move any more");
            assertTrue(gone > DreamPath.LANDS || path.open() == 1, gone + " open: " + path.open());
            back = path.eye().z;
            if (gone < DreamPath.BECOMES) {
                continue;
            }
            Map<Part, Placed> shadow = path.shadow();
            for (Part part : Part.USUAL) {
                assertTrue(shadow.get(part).at().isFinite() && shadow.get(part).turn().isFinite(), gone + " " + part);
            }
            Vector3f hand = end(shadow.get(Part.RIGHT_FOREARM), 6);
            if (gone == DreamPath.STARES) {
                assertTrue(hand.z > 1, "it only looks");
                assertTrue(Math.abs(shadow.get(Part.HEAD).at().y) < 0.6, "eye to eye");
            } else if (gone == DreamPath.HITS) {
                assertTrue(hand.z < 0.6 && hand.y > -0.6, "the hands reach the player: " + hand);
            }
        }
        assertTrue(back < -2, "pushed far back");
        assertEquals(0, path.open(), 0.001);
        assertFalse(path.shown());
    }

    /** The nightmare: the picture is calm where it must be, and the implant goes from the temple into the
     * palm of the player and over the seats before them. */
    @Test
    void theDoubleGivesItsImplantToThePlayer() {
        NightmarePath path = new NightmarePath();
        assertTrue(path.dark());
        View last = null;
        Vector3f implant = null;
        Map<Part, Placed> before = null;
        int tugs = 0;
        int claps = 0;
        int pulls = 0;
        for (int tick = 1; path.gone() < NightmarePath.OVER; tick++) {
            path.tick();
            if (tick == NightmarePath.TALKS + 200) {
                assertTrue(path.talks());
                path.go();
            }
            View view = path.view();
            assertEquals(tick < NightmarePath.LIGHT || path.gone() >= NightmarePath.BLACK, path.dark());
            assertEquals(tick >= NightmarePath.OWN, view.own());
            if (last != null && last.shot() == view.shot()) {
                assertTrue(Math.abs(view.yaw() - last.yaw()) < 16, tick + " the head turns too fast");
                assertTrue(view.eye().distance(last.eye()) < 0.06, tick + " the camera jumps");
                if (!view.own()) { // the round light hangs before the camera
                    assertEquals(last.yaw(), view.yaw(), 0.01);
                    assertEquals(last.pitch(), view.pitch(), 0.01);
                }
            }
            claps += path.claps() ? 1 : 0;
            pulls += path.pull() > 0 ? 1 : 0;
            if (path.gone() == NightmarePath.TOUCHES + 5) {
                double far = end(path.placeCopy().get(Part.LEFT_FOREARM), 6).distance(path.temple());
                assertTrue(far < 0.2, "its hand is at the temple of the player: " + far);
            }
            if (path.gone() == NightmarePath.CLAPS + 10 || path.gone() == NightmarePath.SQUEALS) { // it stands and looks at the stage, then at the player
                Placed head = path.placeCopy().get(Part.HEAD);
                assertTrue(head.at().y > 1.3, "it stands: " + head.at().y);
                Vector3f looks = head.turn().transform(new Vector3f(0, 0, 1));
                Vector3f wanted = path.gone() < NightmarePath.TURNS ? new Vector3f(0, 0, 1) : view.eye().sub(head.at(), new Vector3f());
                assertTrue(Math.toDegrees(looks.angle(wanted)) < 25, path.gone() + " looks " + looks);
            }
            last = view;
            tugs += path.tug() > 0 ? 1 : 0;
            Map<Part, Placed> now = path.placeCopy();
            for (Part part : Part.USUAL) {
                assertTrue(path.place().get(part).at().isFinite() && now.get(part).at().isFinite() && now.get(part).turn().isFinite(), tick + " " + part);
                assertTrue(before == null || now.get(part).at().distance(before.get(part).at()) < 0.4, tick + " jumps: " + part);
            }
            before = now;
            Vector3f at = path.implant().at();
            assertTrue(implant == null || at.distance(implant) < 0.55, tick + " the implant jumps " + (implant == null ? 0 : at.distance(implant)));
            implant = at;
            Vector3f[] wires = path.wires();
            assertTrue(wires[0].isFinite() && wires[1].isFinite() && wires[0].distance(wires[1]) > 0.01, tick + " the wires have a length");
            if (tick < NightmarePath.TUGS[2]) {
                assertTrue(at.distance(path.hole().at()) < 0.15, tick + " it is still in the head");
            } else if (tick > NightmarePath.TORN + 6 && tick < NightmarePath.GIVES - 6) {
                assertTrue(at.distance(end(now.get(Part.RIGHT_FOREARM), 6)) < 0.4, tick + " it hangs from the hand");
            } else if (tick >= NightmarePath.LANDS) {
                assertTrue(at.z > 4 && !path.there(), tick + " it is gone, somewhere before the other seats");
            } else if (tick >= NightmarePath.GIVES && tick < NightmarePath.THROWS - 6) {
                Vector3f palm = end(path.place().get(Part.LEFT_FOREARM), 5);
                assertTrue(at.distance(palm) < 0.22 && at.y > palm.y, tick + " it lies in the palm: " + at.distance(palm));
            }
            if (tick >= NightmarePath.SEES && tick < NightmarePath.THROWS - 5 || tick >= NightmarePath.TALKS) {
                Vector3f way = new Vector3f(view.aim()).sub(view.eye());
                Vector3f looksAt = tick < NightmarePath.TORN ? path.hole().at() : tick < NightmarePath.THROWS ? at
                        : end(now.get(Part.HEAD), -4);
                assertTrue(Math.toDegrees(way.angle(looksAt.sub(view.eye(), new Vector3f()))) < 34, tick + " the player sees it");
            }
            if (path.still()) { // the answers hang before a camera that does not move, and the double is left of them
                assertEquals(NightmarePath.TALK_YAW, view.yaw(), 0.01);
                assertEquals(NightmarePath.TALK_PITCH, view.pitch(), 0.01);
                assertTrue(Math.toDegrees(Math.atan2(-(now.get(Part.HEAD).at().x - view.eye().x), now.get(Part.HEAD).at().z - view.eye().z)) < view.yaw() - 8, tick + " left");
            }
        }
        assertEquals(3, tugs);
        assertEquals(NightmarePath.PULLS.length, pulls);
        assertTrue(NightmarePath.SQUEALS > NightmarePath.PULLS[0] && NightmarePath.BLACK > NightmarePath.PULLS[1], "they wake while it pulls");
        assertTrue(claps >= 6, "it claps to the stage: " + claps);
        assertTrue(NightmarePath.TALKS < 20 * 19, "short enough to be seen again");
    }

    @Test
    void nobodySitsBesideThePlayerAtFirst() {
        List<NightmarePath.Chair> chairs = NightmarePath.chairs();
        assertTrue(chairs.stream().anyMatch(chair -> chair.at().distance(new Vector3f()) < 0.001), "the player has a seat");
        assertTrue(chairs.stream().anyMatch(chair -> chair.at().distance(new Vector3f(NightmarePath.APART, 0, 0)) < 0.001), "the double too");
        assertFalse(new NightmarePath().copied());
    }

    private static Vector3f end(Placed limb, float pixels) {
        return limb.turn().transform(new Vector3f(0, -pixels * PIXEL, 0)).add(limb.at());
    }

    /** On the cushion, whose top is 3.7 of 16 parts of a block, with the feet on the floor and the shins before it. */
    @Test
    void thePlayerSitsOnTheSeat() {
        NightmarePath path = new NightmarePath();
        for (int tick = 0; tick < NightmarePath.TALKS + 60; tick++) {
            path.tick();
            Map<Part, Placed> body = path.place();
            assertEquals(3.7 / 16, body.get(Part.BODY).at().y - 2 * PIXEL, 0.03);
            for (String side : List.of("RIGHT_", "LEFT_")) {
                Placed shin = body.get(Part.valueOf(side + "SHIN"));
                assertEquals(0, end(shin, 6).y, 0.03, tick + " the sole is on the floor");
                assertTrue(shin.at().z - 2 * PIXEL > 3.4 / 16 && end(shin, 6).z - 2 * PIXEL > 3.4 / 16, tick + " a shin is in the seat");
            }
        }
    }
}
