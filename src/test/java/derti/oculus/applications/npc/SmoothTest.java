package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.Mimic.Beat;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Nobody starts or stops with a jerk, and hands go with the phrases of what is said. */
class SmoothTest {

    private static final String SAYS = "Ах, мой маленький поставщик. Скрипит, как старая дверь. Жалуется двести лет подряд, и опоздал всего однажды. "
            + "Не говорите ему, что я доволен.";

    private interface Body {
        void tick(Gesture gesture, int age, Beat beat);

        Map<Part, Placed> place();
    }

    private static Body merchant() {
        MerchantPose pose = new MerchantPose(5);
        return new Body() {
            @Override
            public void tick(Gesture gesture, int age, Beat beat) {
                pose.tick(gesture, age, true, 0, 8, 1, beat);
            }

            @Override
            public Map<Part, Placed> place() {
                return pose.place(0);
            }
        };
    }

    private static Body stump() {
        StumpPose pose = new StumpPose(5);
        return new Body() {
            @Override
            public void tick(Gesture gesture, int age, Beat beat) {
                pose.tick(gesture, age, true, 0, 0, beat);
            }

            @Override
            public Map<Part, Placed> place() {
                return pose.place(0);
            }
        };
    }

    /** Ends of limbs while he says it and for some time after. @return the greatest change of speed, in blocks a tick */
    private static double roughest(Body body, Gesture gesture, int phrase) {
        Mimic mimic = new Mimic(null, new Random(5), phrase);
        Map<Part, Vector3f> last = null;
        Map<Part, Vector3f> before = null;
        double said = 0;
        double worst = 0;
        for (int tick = -60; tick < 260; tick++) {
            mimic.tick();
            int from = (int) said;
            said = tick < 0 ? 0 : Math.min(SAYS.length(), said + 1.6);
            mimic.utter(tick < 0 ? "" : SAYS, from, (int) said);
            body.tick(tick < 0 ? Gesture.STAND : gesture, Math.max(0, tick + 1), mimic.beat());
            Map<Part, Vector3f> now = new EnumMap<>(Part.class);
            body.place().forEach((part, placed) -> now.put(part, placed.turn().transform(new Vector3f(0, -0.3f, 0)).add(placed.at())));
            if (before != null && tick >= 0) {
                for (Part part : List.of(Part.BODY, Part.LEFT_ARM, Part.LEFT_FOREARM, Part.RIGHT_ARM, Part.RIGHT_FOREARM)) {
                    if (now.containsKey(part)) {
                        Vector3f gains = new Vector3f(now.get(part)).sub(last.get(part)).sub(new Vector3f(last.get(part)).sub(before.get(part)));
                        worst = Math.max(worst, gains.length());
                    }
                }
            }
            before = last;
            last = now;
        }
        return worst;
    }

    @ParameterizedTest
    @EnumSource(value = Gesture.class, names = {"STAND", "TALK", "OPEN", "SHRUG", "CHEST", "POINT", "REFUSE", "THINK", "CONFIDE", "HUSH", "LAUGH", "BOW"})
    void nobodyMovesWithAJerk(Gesture gesture) {
        double owl = roughest(merchant(), gesture, Mimic.PHRASE);
        assertTrue(owl < 0.085, "the merchant: " + owl);
        double stump = roughest(stump(), gesture, StumpPose.PHRASE);
        assertTrue(stump < 0.085, "the stump: " + stump);
    }

    /** His hand talks only while he does, and then it takes hold of the crook again. */
    @Test
    void theHandOfTheMerchantComesBackWhenHeIsSilent() {
        MerchantPose pose = new MerchantPose(5);
        for (int i = 0; i < 80; i++) {
            pose.tick(Gesture.STAND, i, true, 0, 8, 1, Beat.SILENT);
        }
        Vector3f rests = new Vector3f(pose.place(0).get(Part.LEFT_FIST).at());
        double farthest = 0;
        for (int i = 0; i < 60; i++) {
            pose.tick(Gesture.TALK, i, true, 0, 8, 1, new Beat(1 + i / 20, i % 20, 1, false));
            farthest = Math.max(farthest, pose.place(0).get(Part.LEFT_FIST).at().distance(rests));
        }
        assertTrue(farthest > 0.3, "it says something, too: " + farthest);
        for (int i = 0; i < 90; i++) {
            pose.tick(Gesture.TALK, 60 + i, true, 0, 8, 1, new Beat(3, 20 + i, Math.max(0, 1 - i / 10.0), false));
        }
        double far = pose.place(0).get(Part.LEFT_FIST).at().distance(rests);
        assertTrue(far < 0.14, "it is back: " + far);
    }

    @Test
    void springsBeginSoftlyAndHardlyGoTooFar() {
        Springs springs = new Springs(9).head(0).hand(6);
        springs.settle();
        for (int i = 0; i < 9; i++) {
            springs.goal[i] = 10;
        }
        double[] most = new double[9];
        double first = 0;
        for (int tick = 0; tick < 60; tick++) {
            springs.move(0);
            first = tick == 0 ? springs.at[3] : first;
            for (int i = 0; i < 9; i++) {
                most[i] = Math.max(most[i], springs.at[i]);
            }
            if (tick == 5) {
                assertTrue(springs.at[0] > springs.at[3] && springs.at[6] > springs.at[7], "the head is first, and up takes longer");
            }
        }
        assertTrue(first < 1, "no jerk: " + first);
        for (int i = 0; i < 9; i++) {
            assertEquals(10, springs.at[i], 0.05);
            assertTrue(most[i] < 11.2, i + " goes too far: " + most[i]);
        }
        springs.hold(4, -3);
        springs.goal[4] = -3;
        springs.move(0);
        assertEquals(-3, springs.at[4], 1e-9, "somebody holds it");
    }

    /** The farther a hand wants to go, the farther it goes, but the arm never becomes quite straight. */
    @Test
    void anElbowNeverSnaps() {
        float before = 5.95f;
        for (float far = 6; far < 30; far += 0.1f) {
            Vector3f hand = new Vector3f(0, -far, 0);
            MerchantPose.ease(new Vector3f(), hand, 10);
            float now = hand.length();
            assertTrue(now > before - 1e-4 && now - before < 0.11 && now < (far < 12 ? 9.999f : 10.001f), far + ": " + now);
            before = now;
        }
    }
}
