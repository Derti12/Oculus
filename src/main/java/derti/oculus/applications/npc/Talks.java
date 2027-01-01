package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Topic;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * New things to talk about for the merchant, Gerbi and Amélie who stand on a server already. It is done once, see
 * {@link #VERSION}: a question that an admin removes afterwards stays away.
 */
public final class Talks {

    /** Of the dialogues in npcs.yml. */
    public static final int VERSION = 9;
    /** The dialogue of Gerbi in 1.26.0, if nobody has changed a word of it. */
    static final int GERBI_BEFORE = -863178205;
    /** The same for Amélie in 1.28.0. */
    static final int AMELIE_BEFORE = 536027418;
    /** And for the Broker in 1.31.0. */
    static final int BROKER_BEFORE = 1958809320;
    /** Both in 1.32.0, before the mechanic had a name and the Broker put his knife away. */
    static final int AMELIE_NAMELESS = 107381322;
    static final int BROKER_CUTS = -176269844;
    /** And the Broker in 1.33.0, when he still was in armor. */
    static final int BROKER_ARMED = 801465588;
    /** All four in 1.37.0, when they had too many questions at once. */
    static final int MERCHANT_CROWDED = 342014245;
    static final int GERBI_CROWDED = -1099462349;
    static final int AMELIE_CROWDED = 1364838745;
    static final int BROKER_CROWDED = -2140353490;

    /** What they said in 1.27.0, by the question; whoever still says it word by word says the new things instead. */
    private static final List<List<String>> OLD = List.of(
            List.of("Мастер железных затычек... [pause:14]Чинит головы, не спросив, кто в них живёт.",
                    "Мы не враждуем. [pause:12]Просто его клиенты рано или поздно приходят ко мне."),
            List.of("Я? Этой курицы в маске? [pause:14]Тише ты. Он всё слышит.",
                    "Однажды я опоздал. Он ничего не сказал. [pause:12]Только голову перевернул."),
            List.of("Этот, с паяльником? [pause:10]Спросил, не пойду ли я на растопку.",
                    "Суёт железки в головы и ходит умный. [pause:12]А у самого стул шатается.",
                    "Я бы подпёр. [pause:10]Но он невежливо попросил."));

    private static final Set<String> OTHERS = Set.of(NpcCard.AFRAID, NpcCard.ABOUT_GERBI, NpcCard.ABOUT_MECHANIC, NpcCard.ABOUT_AMELIE);

    private Talks() {
    }

    /**
     * @param version of the file the card is from
     * @return the same card when there is nothing to change
     */
    public static NpcCard renew(NpcCard card, int version) {
        NpcCard now = version < 2 ? added(card) : version < 3 ? reworded(card) : card;
        now = version < 4 ? aboutAmelie(now) : now;
        if (version >= VERSION || card.look() == null) {
            return now;
        }
        int words = signature(card);
        if (card.look().stump() || card.isMerchant()) {
            int then = signature(now);
            return then == GERBI_CROWDED ? replaced(now, NpcCard.gerbi()) : then == MERCHANT_CROWDED ? replaced(now, NpcCard.merchant()) : sorted(now);
        }
        if (card.look().broker()) {
            NpcCard his = Set.of(BROKER_BEFORE, BROKER_CUTS, BROKER_ARMED, BROKER_CROWDED).contains(words) ? replaced(card, Broker.card()) : card;
            // His own window instead of the paper, unless somebody has chosen another one.
            return version < 6 && his.style() == TalkStyle.PAPER ? his.withStyle(TalkStyle.CLOAK) : his;
        }
        return card.look().amelie() && Set.of(AMELIE_BEFORE, AMELIE_NAMELESS, AMELIE_CROWDED).contains(words) ? replaced(card, Amelie.card()) : now;
    }

    /** What an admin has changed stays, only the questions about the others get a place of their own when there are too many. */
    private static NpcCard sorted(NpcCard card) {
        Topic start = card.topic(NpcCard.START);
        List<Answer> others = start.answers().stream().filter(answer -> OTHERS.contains(answer.text()) && answer.then().equals(NpcCard.AGAIN)
                && answer.action().isEmpty() && !answer.terms().trades()).toList();
        if (start.answers().size() <= Choices.MOST || others.size() < 2 || !card.topic(NpcCard.OTHERS).empty()) {
            return card;
        }
        List<Answer> answers = new ArrayList<>(start.answers());
        answers.removeAll(others);
        answers.add(Math.max(0, answers.size() - 1), NpcCard.others());
        List<Answer> moved = new ArrayList<>(others.stream().map(answer -> answer.withSpot(NpcCard.START, null)).toList());
        moved.add(NpcCard.returns());
        return card.withTopic(NpcCard.START, new Topic(start.lines(), answers, start.spot())).withTopic(NpcCard.OTHERS, new Topic(List.of(), moved));
    }

    /** With those of every topic, wherever a question is now. */
    private static List<Answer> answers(NpcCard card) {
        return card.topics().values().stream().flatMap(topic -> topic.answers().stream()).toList();
    }

    private static NpcCard aboutAmelie(NpcCard card) {
        boolean stump = card.look() != null && card.look().stump();
        return !stump && !card.isMerchant() ? card
                : with(card, answers(stump ? NpcCard.gerbi() : NpcCard.merchant()), NpcCard.ABOUT_AMELIE);
    }

    private static NpcCard reworded(NpcCard card) {
        boolean stump = card.look() != null && card.look().stump();
        if (!stump && !card.isMerchant()) {
            return card;
        }
        List<Answer> known = answers(stump ? NpcCard.gerbi() : NpcCard.merchant());
        Topic start = card.topic(NpcCard.START);
        List<Answer> answers = start.answers().stream().map(answer -> OLD.contains(answer.reply().stream().map(Line::text).toList())
                ? known.stream().filter(other -> other.text().equals(answer.text())).findFirst().map(other -> answer.withReply(other.reply())).orElse(answer)
                : answer).toList();
        return answers.equals(start.answers()) ? card : card.withTopic(NpcCard.START, new Topic(start.lines(), answers, start.spot()));
    }

    private static NpcCard added(NpcCard card) {
        if (card.look() != null && card.look().stump()) {
            NpcCard now = NpcCard.gerbi();
            if (signature(card) != GERBI_BEFORE) {
                return with(card, answers(now), NpcCard.ABOUT_MECHANIC);
            }
            return replaced(card, now);
        }
        if (card.isMerchant()) {
            return with(card, answers(NpcCard.merchant()), NpcCard.ABOUT_GERBI, NpcCard.ABOUT_MECHANIC);
        }
        return card;
    }

    /** All topics of the other one; the name, the clothes and the place stay. */
    private static NpcCard replaced(NpcCard card, NpcCard now) {
        NpcCard changed = card;
        for (Map.Entry<String, Topic> topic : now.topics().entrySet()) {
            changed = changed.withTopic(topic.getKey(), topic.getValue());
        }
        for (String gone : card.topicNames()) {
            changed = now.topics().containsKey(gone) ? changed : changed.withoutTopic(gone);
        }
        return changed;
    }

    /** Puts these questions before the last answer, with which the player goes. */
    private static NpcCard with(NpcCard card, List<Answer> known, String... questions) {
        Topic start = card.topic(NpcCard.START);
        List<Answer> there = answers(card);
        List<Answer> answers = new ArrayList<>(start.answers());
        for (String question : questions) {
            if (!answers.isEmpty() && answers.size() < NpcCard.MAX_ANSWERS && there.stream().noneMatch(answer -> answer.text().equals(question))) {
                known.stream().filter(answer -> answer.text().equals(question)).findFirst()
                        .ifPresent(answer -> answers.add(answers.size() - 1, answer));
            }
        }
        return answers.size() == start.answers().size() ? card : card.withTopic(NpcCard.START, new Topic(start.lines(), answers, start.spot()));
    }

    /** Of all words in it. */
    static int signature(NpcCard card) {
        StringBuilder words = new StringBuilder();
        card.topics().forEach((id, topic) -> {
            words.append(id).append('\n');
            topic.lines().forEach(line -> add(words, line));
            topic.answers().forEach(answer -> {
                words.append(answer.text()).append('\n');
                answer.reply().forEach(line -> add(words, line));
            });
        });
        return words.toString().hashCode();
    }

    private static void add(StringBuilder words, Line line) {
        words.append(line.text()).append('\n');
    }
}
