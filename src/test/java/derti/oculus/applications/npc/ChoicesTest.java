package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcCard.Answer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** The player never has to read more than five answers at once, and finds all of them. */
class ChoicesTest {

    private static List<Answer> answers(NpcCard card, String topic) {
        return card.topic(topic).answers();
    }

    @Test
    void neverTooManyAndNoneIsLost() {
        for (int count = 1; count <= 12; count++) {
            for (int leaving : new int[] {-1, count - 1, 0}) {
                int all = count;
                Set<Integer> found = new TreeSet<>();
                for (int page = 0; page < 6; page++) {
                    List<Integer> shown = Choices.page(all, index -> index % 2 == 0, leaving, page);
                    assertTrue(shown.size() <= Choices.MOST, count + ": " + shown);
                    assertEquals(shown.size(), new HashSet<>(shown).size());
                    assertEquals(count > Choices.MOST, shown.contains(Choices.MORE));
                    if (leaving >= 0) {
                        assertTrue(shown.contains(leaving), "the player can always go");
                        assertTrue(count <= Choices.MOST || shown.getLast() == leaving);
                    }
                    found.addAll(shown);
                }
                found.remove(Choices.MORE);
                assertEquals(count, found.size(), "all of them are somewhere");
            }
        }
    }

    @Test
    void whatWasAskedComesLast() {
        Set<Integer> heard = Set.of(0, 1);
        assertEquals(List.of(2, 3, 4, Choices.MORE, 6), Choices.page(7, heard::contains, 6, 0));
        assertEquals(List.of(5, 0, 1, Choices.MORE, 6), Choices.page(7, heard::contains, 6, 1));
        assertEquals(Choices.page(7, heard::contains, 6, 0), Choices.page(7, heard::contains, 6, 2), "round and round");
        assertEquals(List.of(0, 1, 2, 3, 4), Choices.page(5, heard::contains, 4, 0), "a few stay where they are");
    }

    /** Whoever only clicks asks everything once and goes, and never pays. */
    @Test
    void clickingNeverBuys() {
        List<Integer> shown = List.of(0, 1, 2, 3);
        assertEquals(1, Choices.first(shown, 3, index -> index != 0, index -> false), "a question and not the goods");
        assertEquals(2, Choices.first(shown, 3, index -> index != 0, index -> index == 1));
        assertEquals(3, Choices.first(shown, 3, index -> index != 0, index -> true), "nothing is left to ask");
        assertEquals(0, Choices.first(shown, 3, index -> false, index -> false), "they have come to choose what to pay with");
        assertEquals(0, Choices.first(List.of(4, 5, Choices.MORE, 3), 3, index -> true, index -> false));
    }

    @Test
    void aTopicIsDimWhenAllOfItWasHeard() {
        NpcCard card = NpcCard.merchant();
        Answer others = answers(card, NpcCard.START).stream().filter(answer -> answer.then().equals(NpcCard.OTHERS)).findFirst().orElseThrow();
        Set<String> heard = new HashSet<>();
        assertFalse(Choices.known(card, NpcCard.START, others, heard, answer -> true));
        heard.add(Choices.key(NpcCard.START, others));
        assertFalse(Choices.known(card, NpcCard.START, others, heard, answer -> true), "there is more behind it");
        List<Answer> behind = answers(card, NpcCard.OTHERS);
        behind.subList(0, behind.size() - 1).forEach(answer -> heard.add(Choices.key(NpcCard.OTHERS, answer)));
        assertTrue(Choices.known(card, NpcCard.START, others, heard, answer -> true));

        NpcCard shop = Goods.mushroom(card, "", 100);
        Answer buys = answers(shop, Goods.TOPIC).getFirst();
        heard.add(Choices.key(Goods.TOPIC, buys));
        assertFalse(Choices.known(shop, Goods.TOPIC, buys, heard, answer -> true), "it can be bought again");
        assertEquals(answers(shop, Goods.TOPIC).size() - 1, Choices.leaving(answers(shop, Goods.TOPIC)));
    }

    /** Also somebody whose topics lead round in a circle. */
    @Test
    void circlesEnd() {
        NpcCard card = NpcCard.named("x").withTopic("a", new NpcCard.Topic(List.of(), List.of(new Answer("b", List.of(), "b", ""))))
                .withTopic("b", new NpcCard.Topic(List.of(), List.of(new Answer("a", List.of(), "a", ""))));
        Answer first = answers(card, "a").getFirst();
        assertTrue(Choices.known(card, "a", first, Set.of("a\nb", "b\na"), answer -> true));
    }

    /** Everybody who comes with the plugin: a few answers at once, every topic can be left, and nothing leads nowhere. */
    @Test
    void nobodyAsksForTooMuchReading() {
        for (NpcCard card : List.of(NpcCard.merchant(), NpcCard.gerbi(), Goods.mushroom(NpcCard.merchant(), "", 5), Amelie.card(), Broker.card())) {
            for (Map.Entry<String, NpcCard.Topic> topic : card.topics().entrySet()) {
                String where = card.name() + ", " + topic.getKey();
                // Of some there is only one at a time: what the Broker tells about himself, and the news of Amélie.
                List<Answer> usual = new ArrayList<>(topic.getValue().answers());
                usual.removeIf(answer -> !answer.terms().when().isEmpty() && !answer.terms().trades());
                int alone = topic.getValue().answers().size() == usual.size() ? 0 : 1;
                assertTrue(usual.size() + alone <= Choices.MOST, where + ": " + (usual.size() + alone));
                assertTrue(Choices.leaving(topic.getValue().answers()) >= 0, where + " has no way out");
                topic.getValue().answers().stream().filter(NpcCard::leads)
                        .forEach(answer -> assertFalse(card.topic(answer.then()).empty(), where + ": " + answer.text()));
                topic.getValue().answers().forEach(answer -> assertTrue(answer.text().length() <= NpcCard.ANSWER_LENGTH, answer.text()));
            }
            Set<String> reached = new HashSet<>(Set.of(NpcCard.START));
            for (int i = 0; i < 5; i++) {
                Set.copyOf(reached).forEach(topic -> answers(card, topic).stream().filter(NpcCard::leads).forEach(answer -> reached.add(answer.then())));
            }
            assertEquals(card.topics().keySet(), reached, card.name() + ": there is a topic nobody can ask for");
        }
        Workshop.ASIDE.forEach((id, options) -> {
            assertTrue(options.size() <= Choices.MOST, id);
            assertEquals("back", options.getLast());
        });
    }
}
