package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.Terms.Condition;
import derti.oculus.applications.npc.Terms.Goods;
import derti.oculus.applications.npc.Terms.Kind;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** When an answer is there and what is remembered. */
class TermsTest {

    private record Known(boolean met, Set<String> talked, Set<String> marks, int count, long money, boolean implant, boolean overgrown) implements Terms.Facts {

        @Override
        public boolean talked(String npc) {
            return talked.contains(npc);
        }

        @Override
        public boolean marked(String mark) {
            return marks.contains(mark);
        }

        @Override
        public int items(String item) {
            return item.equals("iron") ? count : 0;
        }
    }

    private static final Known STRANGER = new Known(false, Set.of(), Set.of(), 0, 0, false, false);
    private static final Known FRIEND = new Known(true, Set.of("npc-1"), Set.of("принёс деталь"), 3, 50, true, false);

    private static Condition when(Kind kind, String value, int amount) {
        return new Condition(kind, false, value, amount);
    }

    @Test
    void everyConditionAndItsOpposite() {
        for (Condition each : List.of(when(Kind.MET, "", 0), when(Kind.TALKED, "npc-1", 0), when(Kind.MARK, " Принёс  деталь ", 0),
                when(Kind.ITEM, "iron", 3), when(Kind.MONEY, "", 50), when(Kind.IMPLANT, "", 0))) {
            Condition opposite = new Condition(each.kind(), true, each.value(), each.amount());
            assertTrue(each.holds(FRIEND) && !each.holds(STRANGER), each.toString());
            assertTrue(!opposite.holds(FRIEND) && opposite.holds(STRANGER), opposite.toString());
        }
        assertFalse(when(Kind.ITEM, "iron", 4).holds(FRIEND));
        assertFalse(when(Kind.MONEY, "", 51).holds(FRIEND));
    }

    @Test
    void allOfThemMustBeTrue() {
        assertTrue(Terms.hold(List.of(), STRANGER));
        assertTrue(Terms.hold(List.of(when(Kind.MET, "", 0), when(Kind.IMPLANT, "", 0)), FRIEND));
        assertFalse(Terms.hold(List.of(when(Kind.MET, "", 0), when(Kind.ITEM, "gold", 1)), FRIEND));
    }

    @Test
    void onceADayAndNeverAgain() {
        long hour = 3_600_000L;
        Terms once = Terms.NONE.withMemory(Terms.ONCE, "", "");
        Terms daily = Terms.NONE.withMemory(Terms.DAY, "", "");
        assertTrue(once.again(null, 0) && daily.again(null, 0) && Terms.NONE.again(0L, 1));
        assertFalse(once.again(0L, 1000 * 24 * hour));
        assertFalse(daily.again(0L, 23 * hour));
        assertTrue(daily.again(0L, 24 * hour));
        assertFalse(once.key().isEmpty());
        assertEquals(once.key(), once.withMemory(Terms.DAY, "x", "").key(), "it is still the same answer");
    }

    @Test
    void theFileKeepsEverything() {
        Terms terms = new Terms(List.of(when(Kind.MONEY, "", 7), new Condition(Kind.TALKED, true, "npc-2", 0)), new Goods("iron", 3, 5),
                new Goods("", 9, 2), Terms.ONCE, "k1", "Метка v.1", "старая");
        Map<String, Object> file = new LinkedHashMap<>();
        terms.write(file);
        assertEquals(terms, Terms.read(file));
        Map<String, Object> nothing = new LinkedHashMap<>();
        Terms.NONE.write(nothing);
        assertTrue(nothing.isEmpty());
        assertEquals(Terms.NONE, Terms.read(Map.of()));
    }

    @Test
    void anUnknownConditionIsNeverTrue() {
        List<Condition> when = Terms.readWhen(Map.of("when", List.of(Map.of("if", "weather", "not", true))));
        assertFalse(Terms.hold(when, FRIEND));
        assertFalse(Terms.hold(when, STRANGER));
    }
}
