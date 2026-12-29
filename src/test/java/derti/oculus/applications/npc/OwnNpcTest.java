package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Place;
import derti.oculus.applications.npc.NpcCard.Point;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.TalkCamera.Shot;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OwnNpcTest {

    /** A new gesture must not be forgotten: only those for the work of the mechanic are not for others. */
    @Test
    void everyGestureCanBeChosen() {
        Set<Gesture> left = EnumSet.allOf(Gesture.class);
        left.removeAll(Catalog.GESTURES.values());
        assertEquals(EnumSet.of(Gesture.WORK, Gesture.STOW), left);
    }

    @Test
    void theCameraChangesButNotTooOften() {
        Director director = new Director(new Random(7));
        List<Shot> shots = new ArrayList<>();
        for (int i = 0; i < 2000; i++) {
            shots.add(director.next(i % 3 == 0 ? Gesture.WAVE : Gesture.STAND, i % 2 == 0 ? "Да." : "Это реплика подлиннее, её читают дольше."));
        }
        assertEquals(Shot.WIDE, shots.getFirst());
        assertEquals(EnumSet.of(Shot.WIDE, Shot.NPC, Shot.CLOSE, Shot.SHOULDER), EnumSet.copyOf(shots));
        for (int i = 2; i < shots.size(); i++) {
            assertFalse(shots.get(i) == shots.get(i - 1) && shots.get(i) == shots.get(i - 2), "three times " + shots.get(i));
            assertFalse(i % 3 == 0 && shots.get(i) == Shot.CLOSE, "a wave that the picture cuts off");
        }
    }

    @Test
    void linesAndAnswersAreEdited() {
        Place start = new Place(NpcCard.START, -1);
        NpcCard card = NpcCard.named("Борис");
        assertFalse(card.speaks());
        card = card.editLines(start, all -> all.addAll(List.of(Line.of("a"), Line.of("b"))))
                .editLines(start, all -> NpcCard.shift(all, 1, -1)).editLines(start, all -> NpcCard.shift(all, 0, -1))
                .editLine(start, 0, line -> line.withEmotion("nod").withZoom(999)).editLine(start, 7, line -> line.withText("!"));
        assertTrue(card.speaks());
        assertEquals(List.of(new Line("b", "nod", NpcCard.ZOOM_MAX, false), Line.of("a")), card.lines(start));

        Place reply = new Place(NpcCard.START, 0);
        card = card.withTopic("work", card.topic("work")).editAnswers(NpcCard.START, all -> all.add(Answer.of("?").withThen("work")))
                .editLines(reply, all -> all.add(Line.of("c")));
        assertEquals(List.of(Line.of("c")), card.lines(reply));
        assertEquals(List.of(), card.lines(new Place(NpcCard.START, 3)));
        assertEquals("work", card.topic(NpcCard.START).answers().getFirst().then());
        assertEquals(List.of(NpcCard.START, "work"), card.topicNames());
        assertEquals(NpcCard.END, card.withoutTopic("work").topic(NpcCard.START).answers().getFirst().then());
    }

    @Test
    void topicsAreNotCalledLikeTheWaysOut() {
        assertNull(NpcCard.topicName(" end "));
        assertNull(NpcCard.topicName(""));
        assertEquals("О работе", NpcCard.topicName("  О   работе "));
    }

    @Test
    void aRecordedWayKeepsCornersAndStops() {
        List<Point> walked = new ArrayList<>();
        for (int i = 0; i <= 10; i++) {
            walked.add(new Point(i, 64, 0.05 * (i % 2), 0, i == 5 ? 4 : 0));
        }
        for (int i = 1; i <= 10; i++) {
            walked.add(new Point(10, 64, i, 0, i == 10 ? 9 : 0));
        }
        assertEquals(List.of(walked.get(0), walked.get(5), walked.get(10), walked.getLast().withStay(0)), RouteRecorder.simplify(walked));
    }
}
