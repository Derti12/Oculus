package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import derti.oculus.applications.npc.Pockets.Find;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The mechanic goes through his pockets while nobody talks to him. */
class PocketsTest {

    private static final Vector3f BACK = new Vector3f(0, 0, -1);

    /** An hour of it: now and then, sometimes with something and sometimes without, never the same thing twice in a row. */
    @Test
    void sometimesHeFindsSomething() {
        Pockets pockets = new Pockets(new Random(7));
        Set<Find> seen = EnumSet.noneOf(Find.class);
        List<Integer> begins = new ArrayList<>();
        int empty = 0;
        int busy = 0;
        Find last = null;
        int hour = 20 * 60 * 60;
        for (int tick = 0; tick < hour; tick++) {
            boolean before = pockets.busy();
            pockets.tick(true, 1);
            busy += pockets.busy() ? 1 : 0;
            if (pockets.busy() && !before) {
                begins.add(tick);
                if (pockets.find() == null) {
                    empty++;
                } else {
                    assertNotEquals(last, pockets.find());
                    seen.add(pockets.find());
                }
                last = pockets.find();
            }
        }
        assertEquals(Find.values().length, seen.size(), "everything comes out some time");
        double none = empty / (double) begins.size();
        assertTrue(none > 0.2 && none < 0.5, "empty pockets: " + none);
        assertTrue(busy < hour * 0.35, "most of the time he just stands there: " + busy / (double) hour);
        for (int i = 1; i < begins.size(); i++) {
            assertTrue(begins.get(i) - begins.get(i - 1) > 18 * 20, "too soon");
        }
    }

    @Test
    void whatHeFindsIsSeenOnlyInHisHand() {
        for (Find find : Find.values()) {
            Pockets pockets = new Pockets(new Random(1) {
                @Override
                public int nextInt(int bound) {
                    return bound - 1; // with both hands
                }
            });
            pockets.begin(find);
            assertEquals(find.rubbish, pockets.throwsIt(), find.name());
            boolean flew = false;
            while (pockets.busy()) {
                pockets.tick(true, 1);
                int age = pockets.age();
                assertTrue(age < 0 || age > Pockets.SHOWS || pockets.out() == 0, "still in the pocket");
                assertTrue(age < Pockets.LOOKS || age > Pockets.KNOWS || pockets.out() == 1, "he looks at it");
                if (pockets.throwsIt() && age == Pockets.THROWN) {
                    pockets.fly(new Vector3f(-0.3f, 1.6f, 0), BACK, 0);
                    flew = true;
                }
                assertTrue(pockets.flying() == null || pockets.out() == 0, "it cannot be in both places");
            }
            assertEquals(find.rubbish, flew, find.name());
            assertEquals(0, pockets.out(), find.name());
        }
    }

    @Test
    void itFliesOverHisShoulderAndLiesThereForAWhile() {
        for (float ground : new float[] {0, -1, 0.5f}) {
            Pockets pockets = new Pockets(new Random(1));
            pockets.begin(Find.FISH);
            pockets.fly(new Vector3f(-0.3f, 1.6f, 0), BACK, ground);
            float highest = 0;
            Vector3f lies = null;
            int ticks = 0;
            for (Placed now = pockets.flying(); now != null; now = pockets.flying()) {
                highest = Math.max(highest, now.at().y);
                assertTrue(now.at().y >= ground, "under the ground");
                lies = now.at();
                pockets.tick(false, 1);
                assertTrue(++ticks < 200, "never comes to an end");
            }
            assertTrue(highest > 1.9, "over the shoulder: " + highest);
            assertNotNull(lies);
            assertEquals(ground + 0.05, lies.y, 0.01);
            assertTrue(lies.z < -1.2 && lies.z > -2.9, "behind him: " + lies.z);
            assertTrue(ticks > 40, "gone at once");
        }
    }

    @Test
    void whoeverTalksToHimHasHisAttention() {
        Pockets pockets = new Pockets(new Random(1));
        pockets.begin(Find.NUT);
        for (int tick = 0; tick < 110; tick++) {
            pockets.tick(true, 1);
        }
        assertTrue(pockets.out() > 0.9);
        for (int tick = 0; tick < 4; tick++) {
            pockets.tick(false, 1);
            assertFalse(pockets.busy());
        }
        assertEquals(0, pockets.out());
        assertNull(pockets.flying());
        for (int tick = 0; tick < 60; tick++) {
            pockets.tick(true, 1);
            assertFalse(pockets.busy(), "not at once after the conversation");
        }
    }

    private static Vector3f sole(NpcPose pose, boolean right) {
        Placed shin = pose.place(right ? Part.RIGHT_SHIN : Part.LEFT_SHIN, 0);
        return shin.turn().transform(new Vector3f(0, -6, 0)).mul(Puppet.PIXEL).add(shin.at());
    }

    /** In pixels from the ground under him. */
    private static Vector3f hand(NpcPose pose, boolean left) {
        Placed forearm = pose.place(left ? Part.LEFT_FOREARM : Part.RIGHT_FOREARM, 0);
        return forearm.turn().transform(new Vector3f(0, -NpcPose.HAND, 0)).mul(Puppet.PIXEL).add(forearm.at()).div(Puppet.PIXEL);
    }

    /** Each hand comes to its pocket, he looks at what he has found, and all of it is as calm as the way he stands. */
    @Test
    void handsReachThePocketsAndNothingJumps() {
        List<Find> finds = new ArrayList<>(List.of(Find.values()));
        finds.add(null);
        for (Find find : finds) {
            NpcPose now = new NpcPose();
            Motion motion = new Motion(Bearing.MECHANIC);
            double time = 0;
            Mimic.Beat silent = new Mimic.Beat(0, 200, 0, false);
            for (int i = 0; i < 200; i++) {
                motion.follow(now, TalkPose.of(Bearing.MECHANIC, Gesture.STAND, i, time++, 0, 0, silent, true));
            }
            Vector3f[] stood = {sole(now, false), sole(now, true)};
            boolean throwsIt = find != null && find.rubbish;
            float left = 99;
            float right = 99;
            float highest = -99;
            for (int age = 0; age < 200; age++) {
                NpcPose before = now.walking(0, 0, 1, false);
                NpcPose stands = NpcPose.of(Gesture.STAND, 0, time, 0, 0);
                motion.follow(now, age < 170 ? MechanicPose.searches(stands, time, age, find, throwsIt)
                        : TalkPose.of(Bearing.MECHANIC, Gesture.STAND, 0, time, 0, 0, silent, true));
                time++;
                for (Part part : Part.USUAL) {
                    for (int axis = 0; axis < 3; axis++) {
                        assertTrue(Math.abs(now.of(part)[axis] - before.of(part)[axis]) < 20, part + " jumps with " + find + " at " + age);
                    }
                }
                for (int side = 0; side < 2; side++) {
                    assertTrue(sole(now, side == 1).distance(stood[side]) < 0.12, "slides with " + find + " at " + age);
                }
                if (age > 12 && age < Pockets.LEFT[1]) {
                    left = Math.min(left, hand(now, true).distance(4.3f, 12.5f, 1));
                }
                if (age > Pockets.RIGHT[0] + 12 && age < Pockets.RIGHT[1]) {
                    right = Math.min(right, hand(now, false).distance(-4.3f, 12.5f, 1));
                }
                if (age > Pockets.KNOWS) {
                    highest = Math.max(highest, hand(now, false).y);
                }
            }
            assertTrue(left < 0.8 && right < 0.8, "hands at the pockets: " + left + " and " + right);
            assertEquals(throwsIt, highest > 24, find + " over the shoulder: " + highest);
        }
    }
}
