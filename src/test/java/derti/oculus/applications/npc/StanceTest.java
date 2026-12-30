package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.Stance.Temper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** How NPCs sit, lean and get up. */
class StanceTest {

    private static final double PIXEL = Seat.PIXEL;
    /** A wall right behind him, a bench, a roof. */
    private static final Seat WALL = new Seat(6, 0, 6, 0, false, true);
    private static final Seat BENCH = new Seat(-3.6, 0, 6, -8.53, false, true);
    private static final Seat ROOF = new Seat(-3.6, 0, -6.6, 0, true, true);

    private static List<Seat> seats(Stance stance) {
        return stance == Stance.WALL ? List.of(WALL) : stance == Stance.EDGE ? List.of(BENCH, ROOF) : List.of(Seat.NONE);
    }

    private static NpcPose pose(Stance stance, double risen, boolean rising, double clock, int act, double done, Gesture gesture, int age, Temper temper, Seat seat) {
        return StancePose.of(stance, new StancePose.Moment(risen, rising, clock, act, done, false, gesture, age, 0, 0, temper, seat));
    }

    /** The lowest corner of a sole, and its middle, in blocks from where he lives. */
    private static Vector3f[] sole(NpcPose pose, Part shin, double[] shift) {
        NpcPose.Placed placed = pose.place(shin, 0);
        Vector3f lowest = null;
        for (int corner = 0; corner < 4; corner++) {
            Vector3f at = point(placed, corner % 2 * 4 - 2, -6, corner / 2 * 4 - 2, shift);
            lowest = lowest == null || at.y < lowest.y ? at : lowest;
        }
        return new Vector3f[] {lowest, point(placed, 0, -6, 0, shift)};
    }

    private static Vector3f point(NpcPose.Placed placed, float x, float y, float z, double[] shift) {
        return placed.turn().transform(new Vector3f(x, y, z).mul((float) PIXEL)).add(placed.at()).add(0, (float) (shift[1] * PIXEL), (float) (shift[0] * PIXEL));
    }

    @Test
    void standingIsTheSameForAll() {
        NpcPose stands = NpcPose.of(Gesture.STAND, 0, 7, 10, 5);
        for (Stance stance : Stance.values()) {
            for (Seat seat : seats(stance)) {
                NpcPose risen = StancePose.of(stance, new StancePose.Moment(1, true, 7, -1, 0, false, Gesture.STAND, 0, 10, 5, Temper.USUAL, seat));
                for (Part part : Part.USUAL) {
                    assertEquals(0, stands.place(part, 0).at().distance(risen.place(part, 0).at()), 1e-5, stance + " " + part);
                }
            }
        }
    }

    /** From tick to tick no joint jumps, whatever he does; and he comes to stand where standing begins. */
    @Test
    void gettingUpIsSmooth() {
        for (Stance stance : Stance.values()) {
            for (Seat seat : seats(stance)) {
                if (stance.rise == 0) {
                    continue;
                }
                for (boolean rising : new boolean[] {true, false}) {
                    NpcPose before = null;
                    double[] was = null;
                    for (int tick = 0; tick <= stance.rise; tick++) {
                        double risen = tick / (double) stance.rise;
                        NpcPose now = pose(stance, risen, rising, 50, -1, 0, Gesture.STAND, 0, Temper.USUAL, seat);
                        double[] shift = StancePose.shift(risen, seat);
                        for (Part part : Part.USUAL) {
                            if (before != null) {
                                double moved = point(now.place(part, 0), 0, -4, 0, shift).distance(point(before.place(part, 0), 0, -4, 0, was));
                                assertTrue(moved < 0.24, stance + " " + part + " jumps " + moved + " at " + risen);
                            }
                        }
                        before = now;
                        was = shift;
                    }
                }
            }
        }
    }

    @Test
    void feetStayAboveTheGround() {
        for (Stance stance : Stance.values()) {
            for (Seat seat : seats(stance)) {
                double ground = stance == Stance.EDGE && !seat.climbs() ? seat.standY() * PIXEL : 0;
                for (int i = 0; i <= 60; i++) {
                    double[] shift = StancePose.shift(i / 60.0, seat);
                    NpcPose pose = pose(stance, i / 60.0, true, 30, -1, 0, Gesture.STAND, 0, Temper.USUAL, seat);
                    if (seat.climbs() && i < 24) {
                        continue; // his legs hang from the roof
                    }
                    for (Part shin : List.of(Part.RIGHT_SHIN, Part.LEFT_SHIN)) {
                        double low = sole(pose, shin, shift)[0].y - ground;
                        assertTrue(low > -0.1, stance + " " + shin + " " + low + " at " + i / 60.0);
                    }
                }
            }
        }
    }

    /** The leg he stands on does not slide while he pushes himself off. */
    @Test
    void plantedFeetDoNotSlide() {
        for (Stance stance : List.of(Stance.WALL, Stance.SQUAT)) {
            Seat seat = seats(stance).getFirst();
            Double stands = null;
            for (int i = 0; i <= 40; i++) {
                Vector3f middle = sole(pose(stance, i / 40.0, true, 30, -1, 0, Gesture.STAND, 0, Temper.USUAL, seat), Part.LEFT_SHIN,
                        StancePose.shift(i / 40.0, seat))[1];
                stands = stands == null ? (double) middle.z : stands;
                assertEquals(stands, middle.z, 0.06, stance + " slides at " + i / 40.0);
            }
        }
    }

    @Test
    void nobodyIsInTheWall() {
        double wall = (WALL.sitZ() - StancePose.WALL) * PIXEL;
        for (int act = -1; act < Stance.ACTS; act++) {
            for (int i = 0; i <= 20; i++) {
                NpcPose pose = pose(Stance.WALL, 0, false, i * 13, act, i / 20.0, Gesture.STAND, 0, Temper.CALM, WALL);
                double[] shift = StancePose.shift(0, WALL);
                for (float side : new float[] {-4, 4}) {
                    assertTrue(point(pose.place(Part.BODY, 0), side, 12, -2, shift).z > wall - 0.02, "the back, act " + act);
                    assertTrue(point(pose.place(Part.HEAD, 0), side, 6, -4, shift).z > wall - 0.09, "the head, act " + act);
                }
            }
        }
    }

    @Test
    void stancesLookLikeTheirNames() {
        NpcPose edge = pose(Stance.EDGE, 0, false, 0, -1, 0, Gesture.STAND, 0, Temper.USUAL, BENCH);
        assertTrue(sole(edge, Part.LEFT_SHIN, StancePose.shift(0, BENCH))[1].y < -0.2, "the legs hang");
        for (Stance low : List.of(Stance.EDGE, Stance.GROUND, Stance.MEDITATE)) {
            assertTrue(pose(low, 0, false, 0, -1, 0, Gesture.STAND, 0, Temper.USUAL, Seat.NONE).place(Part.BODY, 0).at().y < 0.13, low + " sits");
        }
        NpcPose guard = pose(Stance.GUARD, 0, false, 0, -1, 0, Gesture.STAND, 0, Temper.USUAL, Seat.NONE);
        for (Part arm : List.of(Part.RIGHT_FOREARM, Part.LEFT_FOREARM)) {
            Vector3f hand = point(guard.place(arm, 0), 0, -6, 0, new double[2]);
            assertTrue(hand.z < -0.1 && Math.abs(hand.x) < 0.2, "hands behind the back: " + hand);
        }
        for (Stance straight : List.of(Stance.GUARD, Stance.CROSSED)) {
            NpcPose pose = pose(straight, 0, false, 0, -1, 0, Gesture.STAND, 0, Temper.USUAL, Seat.NONE);
            assertTrue(pose.of(Part.RIGHT_SHIN)[0] < 12 && pose.of(Part.LEFT_SHIN)[0] < 12, straight + " on straight legs " + pose.of(Part.RIGHT_SHIN)[0]);
        }
        NpcPose lotus = pose(Stance.MEDITATE, 0, false, 0, -1, 0, Gesture.STAND, 0, Temper.USUAL, Seat.NONE);
        for (Part shin : List.of(Part.RIGHT_SHIN, Part.LEFT_SHIN)) {
            assertTrue(Math.abs(point(lotus.place(shin, 0), 0, -6, 0, new double[2]).x) < Math.abs(lotus.place(shin, 0).at().x), "the feet are inside");
        }
    }

    /** What he does out of boredom begins and ends in the stance itself, and nothing is not a number. */
    @Test
    void actsBeginAndEndInTheStance() {
        for (Stance stance : Stance.values()) {
            for (Temper temper : Temper.values()) {
                for (int act = 0; act < Stance.ACTS && stance != Stance.STAND; act++) {
                    NpcPose rest = pose(stance, 0, false, 40, -1, 0, Gesture.STAND, 0, Temper.USUAL, Seat.NONE);
                    NpcPose begins = pose(stance, 0, false, 40, act, 0, Gesture.STAND, 0, Temper.USUAL, Seat.NONE);
                    boolean moves = false;
                    for (Part part : Part.USUAL) {
                        assertTrue(rest.place(part, 0).at().distance(begins.place(part, 0).at()) < 0.02, stance + " " + act + " " + part);
                    }
                    for (int i = 1; i < 20; i++) {
                        NpcPose now = pose(stance, 0, false, 40, act, i / 20.0, Gesture.STAND, 0, temper, Seat.NONE);
                        for (Part part : Part.USUAL) {
                            assertTrue(now.place(part, 0).at().isFinite() && now.place(part, 0).turn().isFinite(), stance + " " + act);
                            moves |= Math.abs(now.place(part, 0).turn().dot(rest.place(part, 0).turn())) < 0.9995;
                        }
                    }
                    assertTrue(moves, stance + " " + act);
                }
            }
        }
    }

    @Test
    void idsAreUniqueAndFound() {
        Set<String> ids = new HashSet<>();
        for (Stance stance : Stance.values()) {
            assertTrue(ids.add(stance.id()));
            assertEquals(stance, Stance.of(stance.id()));
        }
        assertEquals(Stance.STAND, Stance.of("no such"));
        assertEquals(Temper.USUAL, Temper.of(null));
    }
}
