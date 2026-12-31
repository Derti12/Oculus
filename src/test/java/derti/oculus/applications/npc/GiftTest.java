package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class GiftTest {

    private static final float PIXEL = NpcPose.SCALE / 16;
    private static final float APART = (float) NpcPose.Build.MERCHANT.frame.near();
    private static final Vector3f EYES = new Vector3f(0, 2.5f, APART - 0.75f);
    /** The player thinks for so long. */
    private static final int THINKS = 70;

    /** Both of them, as {@link GiftScene} lets them play. */
    private static final class Play {
        private final MerchantPose merchant = new MerchantPose(5);
        private final Gift gift;
        private final boolean takes;
        private Gesture gesture = Gesture.LOOK_AROUND;
        private int age;

        private Play(boolean takes, int side) {
            this.takes = takes;
            gift = new Gift(EYES, side);
        }

        private void perform(Gesture next) {
            gesture = next;
            age = 0;
        }

        private void tick() {
            age++;
            if (gesture.ticks > 0 && age >= gesture.ticks) {
                perform(Gesture.STAND);
            }
            merchant.tick(gesture, age, true, 0, 8, 1);
            gift.tick(fist());
            if (gift.age() == Gift.REACHES) {
                perform(Gesture.OFFER);
            } else if (gift.age() == Gift.ASKS + THINKS) {
                gift.decide(takes);
            } else if (takes && gift.since() == Gift.LETS_GO) {
                perform(Gesture.STAND);
            } else if (takes && gift.since() == Gift.GLAD) {
                perform(Gesture.GLAD);
            } else if (!takes && gift.since() == Gift.SQUINTS) {
                perform(Gesture.WITHDRAW);
            }
        }

        private Vector3f fist() {
            return new Vector3f(merchant.place(180).get(Part.LEFT_FIST).at()).add(0, 0.24f, APART);
        }
    }

    private static Vector3f end(Placed limb, float pixels) {
        return limb.turn().transform(new Vector3f(0, -pixels * PIXEL, 0)).add(limb.at());
    }

    @Test
    void nothingJumpsAndNothingComesApart() {
        for (boolean takes : new boolean[] {true, false}) {
            Play play = new Play(takes, 1);
            Gift gift = play.gift;
            Map<Part, Placed> before = gift.place(0);
            Vector3f thing = null;
            while (!gift.over()) {
                play.tick();
                int tick = gift.age();
                Map<Part, Placed> now = gift.place(0);
                assertEquals(Part.USUAL.size(), now.size());
                for (Part part : Part.USUAL) {
                    Placed placed = now.get(part);
                    assertTrue(placed.at().isFinite() && placed.turn().isFinite(), tick + " " + part);
                    assertTrue(placed.at().distance(before.get(part).at()) < 0.3, tick + " jumps: " + part + placed.at().distance(before.get(part).at()));
                }
                for (String side : List.of("RIGHT_", "LEFT_")) {
                    assertEquals(0, end(now.get(Part.valueOf(side + "ARM")), 4).distance(now.get(Part.valueOf(side + "FOREARM")).at()), 0.002, side + tick);
                    assertEquals(0, end(now.get(Part.valueOf(side + "LEG")), 6).distance(now.get(Part.valueOf(side + "SHIN")).at()), 0.002, side + tick);
                    float sole = end(now.get(Part.valueOf(side + "SHIN")), 6).y;
                    assertTrue(sole > -0.06 && sole < 0.25, side + tick + " foot at " + sole);
                }
                assertTrue(thing == null || !gift.shown() || gift.thing().distance(thing) < 0.45, tick + " the thing jumps");
                thing = gift.shown() ? gift.thing() : null;
                before = now;
            }
        }
    }

    @Test
    void whoTakesItHasItInBothHands() {
        Play play = new Play(true, 1);
        while (!play.gift.over()) {
            play.tick();
            if (play.gift.since() > Gift.GRABS + 3) {
                Map<Part, Placed> now = play.gift.place(0);
                for (Part arm : List.of(Part.RIGHT_FOREARM, Part.LEFT_FOREARM)) {
                    double far = end(now.get(arm), 6).distance(play.gift.thing());
                    assertTrue(far < 0.33, play.gift.since() + " " + arm + " " + far);
                }
            }
        }
        assertTrue(play.gift.shown() && play.gift.taken());
    }

    @Test
    void whoDoesNotTakeItSeesHimHideIt() {
        Play play = new Play(false, 1);
        while (!play.gift.over()) {
            play.tick();
            if (play.gift.since() == Gift.HIDDEN) {
                assertTrue(play.fist().z > APART - 0.4, "it is behind him: " + play.fist());
            }
        }
        assertFalse(play.gift.shown() || play.gift.taken());
    }

    /** It is held out within reach, and while the player thinks nothing goes on without them. */
    @Test
    void heWaitsForTheAnswerAndTheCameraStands() {
        Play play = new Play(true, 1);
        View asked = null;
        for (int tick = 1; tick < Gift.ASKS + THINKS; tick++) {
            play.tick();
            Gift gift = play.gift;
            assertEquals(tick >= Gift.ASKS, gift.asks());
            assertFalse(gift.over());
            if (gift.still()) {
                View view = gift.view();
                assertEquals(Gift.ASK_YAW, view.yaw(), 0.3, "tick " + tick);
                assertEquals(Gift.ASK_PITCH, view.pitch(), 0.3, "tick " + tick);
                assertTrue(asked == null || view.eye().distance(asked.eye()) < 0.02, "tick " + tick);
                asked = view;
                Vector3f way = gift.thing().sub(view.eye());
                double left = view.yaw() - Math.toDegrees(-Math.atan2(way.x, way.z));
                assertTrue(left > 8 && left < 45, tick + " it is left of the answers and in the picture: " + left);
                assertTrue(way.length() < 1.3, tick + " it is within reach: " + way.length());
            }
        }
    }

    /** Only at a cut the picture may be another one at once. */
    @Test
    void theCameraNeverJumpsWithinAShot() {
        for (int side : new int[] {-1, 1}) {
            for (boolean takes : new boolean[] {true, false}) {
                Play play = new Play(takes, side);
                View before = play.gift.view();
                while (!play.gift.over()) {
                    play.tick();
                    View now = play.gift.view();
                    int tick = play.gift.age();
                    assertEquals(tick >= Gift.OWN, now.own());
                    assertTrue(now.eye().isFinite() && now.aim().isFinite() && now.eye().distance(now.aim()) > 0.3, "tick " + tick);
                    if (now.shot() == before.shot()) {
                        assertTrue(now.eye().distance(before.eye()) < 0.12, tick + " eye " + now.eye().distance(before.eye()));
                        assertTrue(Math.abs(now.pitch() - before.pitch()) < 9 && Math.abs(now.yaw() - before.yaw()) < 9,
                                tick + " turns " + (now.pitch() - before.pitch()) + " " + (now.yaw() - before.yaw()));
                    }
                    before = now;
                }
            }
        }
    }

    @Test
    void theWarningFitsItsPlate() {
        assertTrue(Warning.fits("Еда содержит иные мутации", false));
        assertTrue(Warning.fits("Оно дышит. И смотрит в ответ.", true));
    }
}
