package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.Held.Kind;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import derti.oculus.applications.npc.Stance.Temper;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** What NPCs hold, use and put away. */
class HeldTest {

    private static NpcPose pose(Stance stance, Kind kind, double grip, double done) {
        NpcPose pose = StancePose.of(stance, new StancePose.Moment(0, false, 40, -1, 0, false, Gesture.STAND, 0, 0, 0, Temper.USUAL, Seat.NONE));
        HeldPose.apply(pose, kind, grip, done, 40, 1);
        return pose;
    }

    private static Vector3f point(Placed placed, float x, float y, float z) {
        return placed.turn().transform(new Vector3f(x, y, z).mul((float) Seat.PIXEL)).add(placed.at());
    }

    @Test
    void drinksAndEatsWithTheMouth() {
        for (Kind kind : new Kind[] {Kind.BOTTLE, Kind.BREAD}) {
            for (Stance stance : Stance.values()) {
                NpcPose pose = pose(stance, kind, 1, 0.5);
                Vector3f mouth = point(pose.place(Part.HEAD, 0), 0, 2, 4);
                Vector3f middle = point(HeldPose.item(pose, 0), 0, 3, 0);
                assertTrue(mouth.distance(middle) < 0.32, kind + " " + stance + " " + mouth.distance(middle));
                assertTrue(middle.y - pose(stance, kind, 1, -1).place(Part.RIGHT_FOREARM, 0).at().y > 0.1, "he lifts it");
            }
        }
    }

    @Test
    void theLanternHangsAboveTheGround() {
        for (Stance stance : Stance.values()) {
            for (int i = -1; i <= 10; i++) {
                float size = HeldPose.lampSize(1);
                Placed lamp = HeldPose.lamp(pose(stance, Kind.LANTERN, 1, i / 10.0), 0, 40, HeldPose.size(1));
                Vector3f bottom = lamp.turn().transform(new Vector3f(0.5f, 1 / 16f, 0.5f).mul(size)).add(lamp.at());
                assertTrue(stance == Stance.EDGE || bottom.y > 0, stance + " " + bottom.y);
                assertTrue(lamp.turn().transform(new Vector3f(0, 1, 0)).y > 0.98, "it hangs straight");
            }
        }
    }

    /** From tick to tick no hand jumps while he takes it out and uses it, and with nothing in his hand he is as before. */
    @Test
    void handsMoveSmoothly() {
        for (Kind kind : Kind.values()) {
            for (Stance stance : Stance.values()) {
                Vector3f before = null;
                for (int tick = 0; tick <= HeldPose.REACH + kind.use; tick++) {
                    double grip = Math.min(1, tick / (double) HeldPose.REACH);
                    double done = tick <= HeldPose.REACH ? -1 : (tick - HeldPose.REACH) / (double) kind.use;
                    Vector3f hand = point(pose(stance, kind, grip, done).place(Part.RIGHT_FOREARM, 0), 0, -6, 0);
                    assertTrue(hand.isFinite());
                    assertTrue(before == null || before.distance(hand) < 0.25, kind + " " + stance + " at " + tick + ": " + (before == null ? 0 : before.distance(hand)));
                    before = hand;
                }
                assertEquals(0, pose(stance, kind, 0, -1).place(Part.RIGHT_FOREARM, 0).at()
                        .distance(pose(stance, Kind.NONE, 0, -1).place(Part.RIGHT_FOREARM, 0).at()), 1e-6);
            }
        }
        assertEquals(0, HeldPose.size(0));
        assertEquals(1, HeldPose.size(1));
    }

    @Test
    void anOwnItemIsKeptAndOnlyOfferedWhenThereIsOne() {
        assertEquals(Kind.NONE, new Held(Kind.OWN, "").kind());
        assertEquals(Kind.OWN, Held.own("abc").with(Kind.BOOK).with(Kind.OWN).kind());
        assertTrue(Held.NOTHING.options().stream().noneMatch(option -> option.id().equals("own")));
        assertTrue(Held.own("abc").options().stream().anyMatch(option -> option.id().equals("own")));
        for (Kind kind : Kind.values()) {
            assertEquals(kind, Kind.of(kind.id()));
        }
        assertEquals(Kind.NONE, Kind.of("no such"));
    }
}
