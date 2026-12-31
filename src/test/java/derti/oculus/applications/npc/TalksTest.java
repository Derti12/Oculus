package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import org.junit.jupiter.api.Test;

/** NPCs that stand on a server already learn to talk about each other. */
class TalksTest {

    private static List<String> questions(NpcCard card) {
        return card.topic(NpcCard.START).answers().stream().map(NpcCard.Answer::text).toList();
    }

    private static NpcCard without(NpcCard card, String... gone) {
        NpcCard.Topic start = card.topic(NpcCard.START);
        return card.withTopic(NpcCard.START, new NpcCard.Topic(start.lines(),
                start.answers().stream().filter(answer -> !List.of(gone).contains(answer.text())).toList()));
    }

    @Test
    void theyGetNewQuestionsOnce() {
        NpcCard merchant = NpcCard.merchant();
        NpcCard old = without(merchant, NpcCard.ABOUT_GERBI, NpcCard.ABOUT_MECHANIC);
        assertEquals(questions(merchant), questions(Talks.renew(old)));
        assertSame(merchant, Talks.renew(merchant));
        NpcCard gerbi = NpcCard.gerbi();
        assertFalse(Talks.signature(gerbi) == Talks.GERBI_BEFORE);
        NpcCard changed = Talks.renew(without(gerbi, NpcCard.ABOUT_MECHANIC, "Ты устал?"));
        assertEquals("Мне пора", questions(changed).getLast());
        assertEquals(1, questions(changed).stream().filter(NpcCard.ABOUT_MECHANIC::equals).count());
        assertFalse(questions(changed).contains("Ты устал?"), "what an admin has removed stays away");
        NpcCard other = NpcCard.named("Somebody");
        assertSame(other, Talks.renew(other));
    }
}
