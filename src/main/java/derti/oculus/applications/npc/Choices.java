package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcCard.Answer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Which answers the player sees at once: never more than {@link #MOST}. What does not fit is behind one that turns the
 * page, and what they have asked already comes last. No game classes.
 */
final class Choices {

    static final int MOST = 5;
    /** Instead of a number: the answer that turns the page. */
    static final int MORE = -1;

    private Choices() {
    }

    /**
     * @param count   all answers there are
     * @param heard   whether the player knows already what is said to it
     * @param leaving the one with which they go away or back, it is always there and the last; -1: there is none
     * @param page    from 0; after the last one comes the first one again
     * @return numbers of the answers, and {@link #MORE}
     */
    static List<Integer> page(int count, IntPredicate heard, int leaving, int page) {
        List<Integer> all = IntStream.range(0, count).boxed().toList();
        if (count <= MOST) { // nobody has to look for an answer that was somewhere else a moment ago
            return all;
        }
        List<Integer> rest = all.stream().filter(each -> each != leaving).sorted(Comparator.comparing(heard::test)).toList();
        int room = MOST - (leaving < 0 ? 1 : 2);
        int pages = Math.ceilDiv(rest.size(), room);
        int first = Math.floorMod(page, pages) * room;
        List<Integer> shown = new ArrayList<>(rest.subList(first, Math.min(first + room, rest.size())));
        shown.add(MORE);
        if (leaving >= 0) {
            shown.add(leaving);
        }
        return shown;
    }

    /** @return number of the answer with which the player goes away or back; -1: there is none */
    static int leaving(List<Answer> answers) {
        for (int i = answers.size() - 1; i >= 0; i--) {
            Answer answer = answers.get(i);
            if ((answer.then().equals(NpcCard.END) || answer.then().equals(NpcCard.BACK)) && !does(answer)) {
                return i;
            }
        }
        return -1;
    }

    /** Whether the player has heard all there is behind an answer. What is done or sold can be had again and again. */
    static boolean known(NpcCard card, String topic, Answer answer, Set<String> heard, Predicate<Answer> open) {
        return known(card, topic, answer, heard, open, new HashSet<>(Set.of(topic)));
    }

    private static boolean known(NpcCard card, String topic, Answer answer, Set<String> heard, Predicate<Answer> open, Set<String> seen) {
        if (does(answer) || !heard.contains(key(topic, answer))) {
            return false;
        }
        if (!NpcCard.leads(answer) || !seen.add(answer.then())) {
            return true;
        }
        List<Answer> behind = card.topic(answer.then()).answers().stream().filter(each -> !each.text().isBlank()).filter(open).toList();
        int leaving = leaving(behind);
        return IntStream.range(0, behind.size()).allMatch(i -> i == leaving || known(card, answer.then(), behind.get(i), heard, open, seen));
    }

    static String key(String topic, Answer answer) {
        return topic + '\n' + answer.text();
    }

    /**
     * The one that is chosen when the answers appear: a question that is still new. Who only clicks goes on with them and
     * then away, but never buys anything by that.
     *
     * @param shown see {@link #page}
     * @param asks  whether it is only a question, and nothing is done or paid
     * @return its place among those that are shown
     */
    static int first(List<Integer> shown, int leaving, IntPredicate asks, IntPredicate heard) {
        List<Integer> questions = shown.stream().filter(each -> each != MORE && each != leaving && asks.test(each)).toList();
        return questions.stream().filter(each -> !heard.test(each)).findFirst().map(shown::indexOf)
                .orElse(questions.isEmpty() ? 0 : Math.max(0, shown.indexOf(leaving)));
    }

    /** Whether it is more than a question. */
    static boolean does(Answer answer) {
        return !answer.action().isEmpty() || answer.terms().trades();
    }
}
