package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Topic;
import java.util.ArrayList;
import java.util.List;

/** What the merchant sells: a topic of its own that an admin can change like any other. */
public final class Goods {

    static final String TOPIC = "товар";
    static final String QUESTION = "Что ты продаёшь?";
    /** What he said there while he had nothing. */
    static final String NOTHING_YET = "Увы, пока я его лишён.";

    private Goods() {
    }

    /**
     * Puts the blue mushroom among the goods. Whatever an admin has changed in his dialogue stays.
     *
     * @param mushroom as {@link Memory#copy} writes an item
     * @return the same card when he sells it already or has no room for one more answer
     */
    public static NpcCard mushroom(NpcCard card, String mushroom, int price) {
        Topic start = card.topic(NpcCard.START);
        if (!card.topic(TOPIC).empty()) {
            return card;
        }
        List<Answer> answers = new ArrayList<>(start.answers());
        int asked = 0;
        while (asked < answers.size() && !answers.get(asked).text().equals(QUESTION)) {
            asked++;
        }
        if (asked == answers.size()) {
            if (answers.size() >= NpcCard.MAX_ANSWERS) {
                return card;
            }
            answers.add(new Answer(QUESTION, List.of(), TOPIC, ""));
        } else {
            Answer before = answers.get(asked);
            answers.set(asked, before.withReply(before.reply().stream().filter(line -> !line.text().startsWith(NOTHING_YET)).toList()).withThen(TOPIC));
        }
        String cost = price == 0 ? "" : " (" + price + " АР)";
        Terms deal = Terms.NONE.withTakes(new Terms.Goods("", 0, price)).withGives(new Terms.Goods(mushroom, 1, 0));
        Topic goods = new Topic(List.of(
                said("Сегодня у меня лишь одно. [pause:12]Зато живое.", "unveil"),
                said("Синий гриб. [pause:12]Растёт там, где забыли о солнце.", "vial")), List.of(
                new Answer("Беру гриб" + cost, List.of(
                        said("Мудро... [pause:14]или просто смело. Я давно их не различаю.", "bow"),
                        said("Съешьте его, когда останетесь одни. [pause:16]Одни вы будете в последний раз.", "loom")), NpcCard.END, "").withTerms(deal),
                new Answer("Что он делает?", List.of(
                        said("Поначалу ничего. [pause:14]Все так разочарованы...", "tilt"),
                        said("А потом начинаете слышать. [pause:12]Терпение, милейший.", "loom")), NpcCard.AGAIN, ""),
                new Answer("Он ядовит?", List.of(
                        said("Яд убивает. [pause:12]А этот хочет, чтобы вы жили долго.", "laugh"),
                        said("Но с железом в голове он не уживётся.", "tilt")), NpcCard.AGAIN, ""),
                new Answer("Не сейчас", List.of(said("Как угодно. [pause:10]Он умеет ждать лучше вас.", "wrap")), NpcCard.BACK, "")));
        return card.withTopic(NpcCard.START, new Topic(start.lines(), answers, start.spot())).withTopic(TOPIC, goods);
    }

    private static Line said(String text, String emotion) {
        return new Line(text, emotion, NpcCard.ZOOM_USUAL, false);
    }
}
