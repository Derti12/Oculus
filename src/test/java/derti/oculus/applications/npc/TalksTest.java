package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** NPCs that stand on a server already learn to talk about each other. */
class TalksTest {

    private static List<String> questions(NpcCard card) {
        return card.topic(NpcCard.START).answers().stream().map(NpcCard.Answer::text).toList();
    }

    /** @param gone may begin with the name of a topic */
    private static NpcCard without(NpcCard card, String... gone) {
        String id = card.topics().containsKey(gone[0]) ? gone[0] : NpcCard.START;
        NpcCard.Topic topic = card.topic(id);
        return card.withTopic(id, new NpcCard.Topic(topic.lines(),
                topic.answers().stream().filter(answer -> !List.of(gone).contains(answer.text())).toList()));
    }

    /** The question with what is said to it, wherever it is now. */
    private static NpcCard.Answer find(NpcCard card, String question) {
        return card.topics().values().stream().flatMap(topic -> topic.answers().stream()).filter(answer -> answer.text().equals(question)).findFirst().orElseThrow();
    }

    private static NpcCard asking(NpcCard card, String topic, String... questions) {
        return card.withTopic(topic, new NpcCard.Topic(card.topic(topic).lines(), Stream.of(questions).map(question -> find(card, question)).toList()));
    }

    /** With all questions at once, as the four of them were until 1.37.0. */
    private static NpcCard crowded(NpcCard card) {
        List<String> start = new ArrayList<>(questions(card));
        start.addAll(start.indexOf(NpcCard.ABOUT_OTHERS), card.topic(NpcCard.OTHERS).answers().stream().map(NpcCard.Answer::text).filter(text -> !text.equals("Назад")).toList());
        start.remove(NpcCard.ABOUT_OTHERS);
        return asking(card, NpcCard.START, start.toArray(String[]::new)).withoutTopic(NpcCard.OTHERS);
    }

    private static NpcCard crowdedAmelie() {
        NpcCard now = Amelie.card();
        NpcCard.Answer merchant = find(now, "Вы видели Торговца?");
        NpcCard before = now.withTopic("лес", new NpcCard.Topic(
                List.of(NpcCard.Line.of("По инструкции их следует избегать. Обычно я с инструкциями спорю. [pause:10]С этой – нет.")),
                List.of(merchant.withReply(merchant.reply().subList(1, merchant.reply().size())), find(now, "А пенька Герби?"), find(now, "Чем плох мицелий?"), find(now, "Понятно"))));
        List<NpcCard.Answer> start = new ArrayList<>(Stream.of("Чем вы занимаетесь?", "Что это у вас на плече?", "Расскажите о себе", "Вы знаете механика?",
                "Механик сказал, что зайдёт", "До свидания").map(question -> find(now, question)).toList());
        start.add(5, new NpcCard.Answer("Как вам лесные жители?", List.of(), "лес", ""));
        before = before.withTopic(NpcCard.START, new NpcCard.Topic(now.topic(NpcCard.START).lines(), start));
        return asking(before, "отдел связи", "Что за «Спарк Индастрис»?", "Трудная работа?", "Вы всех здесь знаете?", "Понятно").withoutTopic(NpcCard.OTHERS);
    }

    private static NpcCard crowdedBroker() {
        NpcCard now = Broker.card();
        NpcCard before = asking(now, NpcCard.START, "Кто вы?", "Снимите мой имплант", "Чем вы занимаетесь?", "Что думаете о «Спарк»?",
                "А о лесных жителях?", "На чьей вы стороне?", "До свидания");
        before = asking(before, "работа", "Почему вы помогаете людям?", "Чем вам платить?", "Это больно?", "Куда вы их деваете?", "А мицелий вы убираете?",
                "Может, поработаем вместе?", "Понятно");
        return without(without(before, "он сам", "Почему вы помогаете людям?"), "лес", "А мицелий вы убираете?").withoutTopic(NpcCard.OTHERS);
    }

    /** Word by word what they said: they get fewer questions at once. Where an admin has changed something, only those about the others move. */
    @Test
    void questionsAboutOthersGetAPlaceOfTheirOwn() {
        assertEquals(Talks.MERCHANT_CROWDED, Talks.signature(crowded(NpcCard.merchant())));
        assertEquals(Talks.GERBI_CROWDED, Talks.signature(crowded(NpcCard.gerbi())));
        assertEquals(Talks.AMELIE_CROWDED, Talks.signature(crowdedAmelie()));
        assertEquals(Talks.BROKER_CROWDED, Talks.signature(crowdedBroker()));
        assertEquals(NpcCard.merchant(), Talks.renew(crowded(NpcCard.merchant()), 8));
        assertEquals(NpcCard.gerbi(), Talks.renew(crowded(NpcCard.gerbi()), 8));
        assertEquals(Amelie.card(), Talks.renew(crowdedAmelie(), 8));
        assertEquals(Broker.card(), Talks.renew(crowdedBroker(), 8));
        for (NpcCard card : List.of(crowded(NpcCard.merchant()), crowdedAmelie(), crowdedBroker())) {
            assertSame(card, Talks.renew(card, Talks.VERSION), "it is done once");
        }

        NpcCard shop = Goods.mushroom(crowded(NpcCard.merchant()), "", 100);
        NpcCard sorted = Talks.renew(shop, 8);
        assertEquals(List.of("Кто ты?", "Что ты продаёшь?", "Ты опасен?", NpcCard.ABOUT_OTHERS, "Уйти"), questions(sorted));
        assertEquals(shop.topic(Goods.TOPIC), sorted.topic(Goods.TOPIC));
        assertEquals(NpcCard.merchant().topic(NpcCard.OTHERS), sorted.topic(NpcCard.OTHERS));
        NpcCard few = without(shop, NpcCard.ABOUT_GERBI, NpcCard.ABOUT_MECHANIC);
        assertSame(few, Talks.renew(few, 8), "there are not too many");
    }

    @Test
    void theirWordsAboutEachOtherAreReplaced() {
        NpcCard now = crowded(NpcCard.gerbi());
        NpcCard.Topic start = now.topic(NpcCard.START);
        List<NpcCard.Line> before = List.of(NpcCard.Line.of("Я? Этой курицы в маске? [pause:14]Тише ты. Он всё слышит."),
                NpcCard.Line.of("Однажды я опоздал. Он ничего не сказал. [pause:12]Только голову перевернул."));
        NpcCard old = now.withTopic(NpcCard.START, new NpcCard.Topic(start.lines(), start.answers().stream()
                .map(answer -> answer.text().equals("Ты боишься Торговца?") ? answer.withReply(before) : answer).toList()));
        assertEquals(NpcCard.gerbi(), Talks.renew(old, 2));
        assertSame(old, Talks.renew(old, Talks.VERSION));
        NpcCard own = without(now, NpcCard.ABOUT_MECHANIC);
        assertEquals(List.of(NpcCard.AFRAID, NpcCard.ABOUT_AMELIE, "Назад"),
                Talks.renew(own, 4).topic(NpcCard.OTHERS).answers().stream().map(NpcCard.Answer::text).toList(), "a removed question stays away");
    }

    @Test
    void theyGetNewQuestionsOnce() {
        NpcCard merchant = NpcCard.merchant();
        NpcCard old = without(crowded(merchant), NpcCard.ABOUT_GERBI, NpcCard.ABOUT_MECHANIC, NpcCard.ABOUT_AMELIE);
        assertEquals(merchant, Talks.renew(old, 0));
        assertSame(merchant, Talks.renew(merchant, 0));
        NpcCard gerbi = NpcCard.gerbi();
        NpcCard before = without(crowded(merchant), NpcCard.ABOUT_AMELIE);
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
        NpcCard nameless = without(crowdedAmelie(), "механик", "Как его зовут?");
        assertEquals(Talks.AMELIE_NAMELESS, Talks.signature(nameless));
        assertEquals(Amelie.card(), Talks.renew(nameless, 6));
        assertSame(nameless, Talks.renew(nameless, Talks.VERSION));
        NpcCard changed = Talks.renew(without(crowded(gerbi), NpcCard.ABOUT_MECHANIC, "Ты устал?"), 0);
        assertEquals("Мне пора", questions(changed).getLast());
        assertEquals(1, changed.topics().values().stream().flatMap(topic -> topic.answers().stream()).filter(answer -> answer.text().equals(NpcCard.ABOUT_MECHANIC)).count());
        assertFalse(questions(changed).contains("Ты устал?"), "what an admin has removed stays away");
        NpcCard other = NpcCard.named("Somebody");
        assertSame(other, Talks.renew(other, 0));
    }
}
