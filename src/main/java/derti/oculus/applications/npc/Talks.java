package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Topic;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * New things to talk about for the merchant and Gerbi who stand on a server already. It is done once, see
 * {@link #VERSION}: a question that an admin removes afterwards stays away.
 */
public final class Talks {

    /** Of the dialogues in npcs.yml. */
    public static final int VERSION = 2;
    /** The dialogue of Gerbi in 1.26.0, if nobody has changed a word of it. */
    static final int GERBI_BEFORE = -863178205;

    private Talks() {
    }

    /** @return the same card when there is nothing to add */
    public static NpcCard renew(NpcCard card) {
        if (card.look() != null && card.look().stump()) {
            NpcCard now = NpcCard.gerbi();
            if (signature(card) != GERBI_BEFORE) {
                return with(card, now.topic(NpcCard.START).answers(), NpcCard.ABOUT_MECHANIC);
            }
            NpcCard changed = card;
            for (Map.Entry<String, Topic> topic : now.topics().entrySet()) {
                changed = changed.withTopic(topic.getKey(), topic.getValue());
            }
            return changed;
        }
        if (card.isMerchant()) {
            return with(card, NpcCard.merchant().topic(NpcCard.START).answers(), NpcCard.ABOUT_GERBI, NpcCard.ABOUT_MECHANIC);
        }
        return card;
    }

    /** Puts these questions before the last answer, with which the player goes. */
    private static NpcCard with(NpcCard card, List<Answer> known, String... questions) {
        Topic start = card.topic(NpcCard.START);
        List<Answer> answers = new ArrayList<>(start.answers());
        for (String question : questions) {
            if (!answers.isEmpty() && answers.size() < NpcCard.MAX_ANSWERS && answers.stream().noneMatch(answer -> answer.text().equals(question))) {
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
