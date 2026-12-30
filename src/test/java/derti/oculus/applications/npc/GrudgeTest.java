package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.Grudge.Answer;
import derti.oculus.applications.npc.NpcPose.Build;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import java.util.UUID;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** What the merchant does when somebody hits him. */
class GrudgeTest {

    private static final UUID ONE = new UUID(0, 1);
    private static final UUID TWO = new UUID(0, 2);
    private static final int CALM = 100;

    private final Grudge grudge = new Grudge();

    private int overIn(int ticks) {
        for (int i = 1; i <= ticks; i++) {
            if (grudge.tick()) {
                return i;
            }
        }
        return -1;
    }

    private Answer hit(UUID who) {
        overIn(10);
        return grudge.blow(who, 2, CALM);
    }

    @Test
    void givesBackEveryBlowAfterTheSecond() {
        assertEquals(Answer.SCORN, hit(ONE));
        assertEquals(Answer.THREAT, hit(ONE));
        assertFalse(grudge.angry());
        for (int i = 0; i < 20; i++) {
            assertEquals(Answer.STRIKE, hit(i % 2 == 0 ? ONE : TWO));
        }
        assertTrue(grudge.angry());
    }

    @Test
    void calmsDownAndBeginsAnew() {
        for (int i = 0; i < 3; i++) {
            hit(ONE);
        }
        assertEquals(CALM, overIn(CALM + 5));
        assertFalse(grudge.angry() || grudge.sore());
        assertEquals(Answer.SCORN, hit(ONE));
        assertEquals(-1, overIn(CALM + 5), "he was not angry, so there is nothing to calm down from");
        assertFalse(grudge.sore());
    }

    @Test
    void clicksWithoutAPauseAreOneBlow() {
        assertEquals(Answer.SCORN, hit(ONE));
        assertNull(grudge.blow(ONE, 2, CALM));
        assertEquals(Answer.THREAT, grudge.blow(TWO, 2, CALM), "somebody else");
    }

    @Test
    void enduresAsMuchAsTheConfigSays() {
        assertEquals(Answer.STRIKE, grudge.blow(ONE, 0, CALM));
        grudge.forget();
        assertEquals(Answer.THREAT, grudge.blow(ONE, 1, CALM));
    }

    /** When it lands, the head of the crook is in front of him where a player stands. */
    @Test
    void theCrookComesDownOnThePlayer() {
        for (int kneels = 0; kneels < 2; kneels++) {
            MerchantPose pose = new MerchantPose(5);
            double highest = 0;
            for (int age = 0; age <= MerchantPose.LANDS; age++) {
                pose.tick(Gesture.STRIKE, age, true, 0, 10, kneels);
                highest = Math.max(highest, top(pose).y);
            }
            Vector3f top = top(pose);
            assertTrue(highest > 3.8, "not lifted: " + highest);
            assertTrue(top.z > 2 && top.z < 4.5 && Math.abs(top.x) < 1.2 && top.y < 2.3 && top.y > 0.3, "lands at " + top);
        }
    }

    private static Vector3f top(MerchantPose pose) {
        NpcPose.Placed crook = pose.place(0).get(Part.CROOK);
        return crook.turn().transform(new Vector3f(0, 40, 0)).mul(Build.MERCHANT.scale / 16).add(crook.at());
    }
}
