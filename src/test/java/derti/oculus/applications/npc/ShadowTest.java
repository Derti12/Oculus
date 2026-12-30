package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.config.MyceliumSettings.Scene;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ShadowTest {

    private static final Scene FIRST = new Scene("first", List.of(), true, List.of("a"));
    private static final Scene CAVE = new Scene("cave", List.of("cave"), false, List.of("b"));
    private static final Scene DEATH = new Scene("death", List.of("death"), false, List.of("c"));

    @Test
    void newScenesComeInTheirOrderAndWhatHasJustHappenedFirst() {
        assertEquals(FIRST, ShadowManager.choose(List.of(FIRST, CAVE), Set.of(), null, 0));
        assertEquals(CAVE, ShadowManager.choose(List.of(FIRST, CAVE), Set.of("first"), "first", 0));
        assertEquals(DEATH, ShadowManager.choose(List.of(FIRST, CAVE, DEATH), Set.of(), null, 0));
    }

    @Test
    void onlyThoseThatMayAreRepeatedAndNotTwiceInARow() {
        Set<String> seen = Set.of("first", "cave", "death");
        for (int random = 0; random < 6; random++) {
            assertEquals(DEATH, ShadowManager.choose(List.of(FIRST, CAVE, DEATH), seen, "cave", random));
        }
        assertEquals(CAVE, ShadowManager.choose(List.of(CAVE), seen, "cave", 3), "better than nothing");
        assertNull(ShadowManager.choose(List.of(FIRST), seen, null, 1));
    }

    @Test
    void allConditionsMustHold() {
        assertTrue(ShadowManager.fits(List.of(), word -> false));
        assertTrue(ShadowManager.fits(List.of("night", "!cave"), "night"::equals));
        assertFalse(ShadowManager.fits(List.of("night", "cave"), "night"::equals));
        assertFalse(ShadowManager.fits(List.of("!night"), "night"::equals));
    }
}
