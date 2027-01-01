package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import java.util.Set;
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
    void theirWordsAboutEachOtherAreReplaced() {
        NpcCard now = NpcCard.gerbi();
        NpcCard.Topic start = now.topic(NpcCard.START);
        List<NpcCard.Line> before = List.of(NpcCard.Line.of("Я? Этой курицы в маске? [pause:14]Тише ты. Он всё слышит."),
                NpcCard.Line.of("Однажды я опоздал. Он ничего не сказал. [pause:12]Только голову перевернул."));
        NpcCard old = now.withTopic(NpcCard.START, new NpcCard.Topic(start.lines(), start.answers().stream()
                .map(answer -> answer.text().equals("Ты боишься Торговца?") ? answer.withReply(before) : answer).toList()));
        assertEquals(now, Talks.renew(old, 2));
        assertSame(old, Talks.renew(old, Talks.VERSION));
        NpcCard own = without(now, NpcCard.ABOUT_MECHANIC);
        assertSame(own, Talks.renew(own, 2), "a removed question stays away");
    }

    @Test
    void theyGetNewQuestionsOnce() {
        NpcCard merchant = NpcCard.merchant();
        NpcCard old = without(merchant, NpcCard.ABOUT_GERBI, NpcCard.ABOUT_MECHANIC, NpcCard.ABOUT_AMELIE);
        assertEquals(questions(merchant), questions(Talks.renew(old, 0)));
        assertSame(merchant, Talks.renew(merchant, 0));
        NpcCard gerbi = NpcCard.gerbi();
        NpcCard before = without(merchant, NpcCard.ABOUT_AMELIE);
        assertEquals(merchant, Talks.renew(before, 3));
        assertSame(before, Talks.renew(before, Talks.VERSION));
        assertFalse(Talks.signature(gerbi) == Talks.GERBI_BEFORE);

        NpcCard paper = Broker.card().withStyle(TalkStyle.PAPER);
        assertEquals(TalkStyle.CLOAK, Talks.renew(paper, 5).style());
        assertSame(paper, Talks.renew(paper, Talks.VERSION), "an admin wants it so");
        NpcCard slab = Broker.card().withStyle(TalkStyle.GRIM);
        assertSame(slab, Talks.renew(slab, 5));
        NpcCard amelie = without(Amelie.card(), "Чем вы занимаетесь?");
        assertSame(amelie, Talks.renew(amelie, 4), "her words were changed by an admin");
        assertFalse(Set.of(Talks.AMELIE_BEFORE, Talks.AMELIE_NAMELESS).contains(Talks.signature(Amelie.card())));
        assertFalse(Set.of(Talks.BROKER_BEFORE, Talks.BROKER_CUTS, Talks.BROKER_ARMED).contains(Talks.signature(Broker.card())));
        // Exactly what she said in 1.32.0.
        NpcCard.Topic mechanic = Amelie.card().topic("механик");
        NpcCard nameless = Amelie.card().withTopic("механик", new NpcCard.Topic(mechanic.lines(),
                mechanic.answers().stream().filter(answer -> !answer.text().equals("Как его зовут?")).toList()));
        assertEquals(Talks.AMELIE_NAMELESS, Talks.signature(nameless));
        assertEquals(Amelie.card(), Talks.renew(nameless, 6));
        assertSame(nameless, Talks.renew(nameless, Talks.VERSION));
        NpcCard changed = Talks.renew(without(gerbi, NpcCard.ABOUT_MECHANIC, "Ты устал?"), 0);
        assertEquals("Мне пора", questions(changed).getLast());
        assertEquals(1, questions(changed).stream().filter(NpcCard.ABOUT_MECHANIC::equals).count());
        assertFalse(questions(changed).contains("Ты устал?"), "what an admin has removed stays away");
        NpcCard other = NpcCard.named("Somebody");
        assertSame(other, Talks.renew(other, 0));
    }
}
