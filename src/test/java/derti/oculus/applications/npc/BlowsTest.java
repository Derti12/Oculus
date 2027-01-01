package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.Mimic.Beat;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** What people do after a blow: everybody something else, and nobody just throws up his arms. */
class BlowsTest {

    private static final List<@Nullable Bearing> PEOPLE = new ArrayList<>(Arrays.asList(Bearing.values()));

    static {
        PEOPLE.add(null);
    }

    private static NpcPose pose(@Nullable Bearing who, Gesture gesture, int age) {
        return who == null ? NpcPose.of(gesture, age, 0, 0, 0) : TalkPose.of(who, gesture, age, 0, 0, 0, new Beat(0, 200, 0, false), true);
    }

    @Test
    void everybodyHasHisOwn() {
        Set<Gesture> gestures = new HashSet<>();
        for (Bearing who : PEOPLE) {
            gestures.add(Blows.of(who, false));
            assertEquals(Gesture.FLINCH, Blows.of(who, true), "there is no time for more on the way");
        }
        assertEquals(PEOPLE.size(), gestures.size());
        for (Gesture gesture : gestures) {
            assertTrue(Blows.is(gesture) && gesture.looks && StancePose.seated(gesture), gesture + "");
            assertTrue(Blows.again(gesture) < gesture.ticks - 30 && Blows.turns(gesture) < 20, gesture + " after a second blow");
            assertTrue(Catalog.GESTURES.containsValue(gesture), gesture + " can be used in a talk, too");
        }
    }

    /** That was the complaint: both hands in the air, whoever it was. */
    @Test
    void nobodyThrowsUpHisArms() {
        for (Bearing who : PEOPLE) {
            for (Gesture gesture : List.of(Blows.of(who, false), Gesture.START)) {
                double moves = 0;
                for (int age = 0; age <= gesture.ticks; age++) {
                    NpcPose now = pose(who, gesture, age);
                    NpcPose stands = pose(who, Gesture.STAND, age);
                    double lower = Math.min(now.hand(false).y, now.hand(true).y);
                    assertTrue(lower < -2.5, who + " raises both hands in " + gesture + " at " + age + ": " + lower);
                    moves = Math.max(moves, Math.max(now.hand(false).distance(stands.hand(false)), now.hand(true).distance(stands.hand(true))));
                    assertTrue(now.of(Part.RIGHT_FOREARM)[0] < 1 && now.of(Part.LEFT_FOREARM)[0] < 1, "an elbow bends only one way");
                }
                assertTrue(moves > (gesture == Gesture.START ? 3 : 5), who + " hardly moves in " + gesture + ": " + moves);
                for (Part part : Part.USUAL) {
                    for (int axis = 0; axis < 3; axis++) {
                        assertEquals(pose(who, Gesture.STAND, gesture.ticks).of(part)[axis], pose(who, gesture, gesture.ticks).of(part)[axis], 1.5,
                                who + " ends " + gesture + " as he stands: " + part);
                    }
                }
            }
        }
    }

    @Test
    void hisFaceTellsWhatHeThinks() {
        for (Bearing who : Bearing.values()) {
            Gesture own = Blows.of(who, false);
            Set<Mimic.Eyes> eyes = new HashSet<>();
            for (int age = 0; age < own.ticks; age++) {
                Mimic.Eyes now = TalkPose.eyes(who, own, age);
                if (now != null) {
                    assertTrue(who.eyes.contains(now), who + " has no " + now);
                    eyes.add(now);
                }
            }
            assertTrue(eyes.size() >= 2 && eyes.contains(Mimic.Eyes.CROSS), who + ": " + eyes);
        }
    }

    private static Vector3f head(Jolt jolt) {
        return jolt.over(new NpcPose(), 1).place(Part.HEAD, 0).at().sub(new NpcPose().place(Part.HEAD, 0).at());
    }

    @Test
    void blowThrowsHimTheWayItCame() {
        for (double[] way : new double[][] {{-1, 0}, {1, 0}, {0, 1}, {0, -1}}) {
            Jolt jolt = new Jolt();
            assertTrue(jolt.still());
            jolt.hit(way[0], way[1], 1, 0);
            Vector3f far = new Vector3f();
            for (int tick = 0; tick < 60; tick++) {
                jolt.tick();
                Vector3f now = head(jolt);
                far = now.length() > far.length() ? now : far;
            }
            assertTrue(far.z * way[0] + far.x * way[1] > 0.1, "pushed " + way[0] + " " + way[1] + " and went to " + far);
            assertTrue(jolt.still() && head(jolt).length() < 0.01, "he stands again");
        }
    }

    @Test
    void blowComesFromWhereThePlayerStands() {
        // He looks to the south (+Z), so the east (+X) is at his left.
        assertWay(0, 0, -2, -1, 0, "from before him");
        assertWay(0, 0, 2, 1, 0, "from behind");
        assertWay(0, 3, 0, 0, 1, "from his right");
        assertWay(90, 2, 0, -1, 0, "he looks to the west, and somebody stands there");
        assertWay(-90, 0, 2, 0, -1, "he looks to the east, the north is at his left");
        assertWay(40, 0, 0, -1, 0, "in the same place");
    }

    private static void assertWay(float yaw, double x, double z, double ahead, double left, String from) {
        double[] way = Jolt.way(yaw, x, z);
        assertEquals(ahead, way[0], 0.001, from);
        assertEquals(left, way[1], 0.001, from);
    }

    @Test
    void nobodyIsThrownOffHisFeet() {
        for (double much : new double[] {Bearing.BROKER.light, 1, Bearing.AMELIE.light}) {
            Jolt jolt = new Jolt();
            double most = 0;
            float[] before = new float[3];
            for (int tick = 0; tick < 200; tick++) {
                if (tick % 6 == 0) {
                    jolt.hit(-1, 0, much, Bearing.AMELIE.hop);
                }
                jolt.tick();
                NpcPose now = jolt.over(new NpcPose(), 1);
                float[] body = now.of(Part.BODY);
                most = Math.max(most, Math.abs(body[0]));
                assertTrue(Math.abs(body[0] - before[0]) < 16, "a jump of " + (body[0] - before[0]));
                assertTrue(now.lift() >= 0 && now.lift() <= Bearing.AMELIE.hop + 0.01, "off the ground by " + now.lift());
                before = body.clone();
            }
            assertTrue(most <= 20.01, much + ": " + most);
        }
        assertNotEquals(Bearing.BROKER.light, Bearing.AMELIE.light);
        NpcPose stands = new NpcPose();
        Jolt jolt = new Jolt();
        jolt.hit(0, 1, 1, 1);
        jolt.tick();
        jolt.over(stands, 1);
        assertEquals(0, stands.of(Part.BODY)[2], "the pose itself is not touched");
    }
}
