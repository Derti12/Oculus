package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Place;
import derti.oculus.applications.npc.NpcCard.Point;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.TalkCamera.Shot;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;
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

    /** Only a plate is something to show, an empty one is none. */
    @Test
    void platesBelongToLines() {
        NpcCard.Plate plate = NpcCard.Plate.EMPTY.withTitle("ЗАДАНИЕ").withSeconds(999).withSign("task");
        Line line = Line.of("").withPlate(plate);
        assertEquals(NpcCard.Plate.SECONDS_MAX, line.plate().seconds());
        assertFalse(line.empty());
        assertEquals(plate, line.withText("a").withEmotion("nod").withZoom(80).withPlayer(true).plate());
        assertNull(line.withPlate(plate.withTitle(" ")).plate());
        assertTrue(Line.of(" ").empty());
        assertEquals(1, Catalog.sign("task"));
        assertEquals(0, Catalog.sign("nonsense"));
    }

    /** Questions about an answer are a topic of their own, with a way back that stays the last one. */
    @Test
    void answersLeadToMoreQuestions() {
        NpcCard card = NpcCard.named("Борис").editAnswers(NpcCard.START, all -> all.addAll(List.of(Answer.of("Расскажи о городе"), Answer.of("Расскажи о городе"))));
        card = card.withQuestion(NpcCard.START, 0, "Кто им правит?").withQuestion(NpcCard.START, 0, "Где он?").withQuestion(NpcCard.START, 1, "А ночью?");
        String first = card.topic(NpcCard.START).answers().get(0).then();
        String second = card.topic(NpcCard.START).answers().get(1).then();
        assertEquals("Расскажи о городе", first);
        assertEquals("Расскажи о городе 2", second);
        assertEquals(List.of("Кто им правит?", "Где он?", "Спросить о другом"), card.topic(first).answers().stream().map(Answer::text).toList());
        assertEquals(NpcCard.BACK, card.topic(first).answers().getLast().then());
        assertEquals(new Place(NpcCard.START, 1), card.parent(second));
        assertNull(card.parent(NpcCard.START));
        card = card.withQuestion(first, 1, "");
        assertEquals(new Place(first, 1), card.parent("Где он?"));
        assertEquals(card, card.withQuestion(NpcCard.START, 7, "?"));
        assertNull(NpcCard.topicName("back"));
    }

    @Test
    void stepsAreNoWords() {
        Line walk = Line.of(NpcCard.Step.walk(new Point(1, 2, 3, 0, 0), 99));
        assertTrue(walk.walks());
        assertFalse(walk.empty());
        assertEquals(NpcCard.Route.SPEED_MAX, walk.step().speed());
        Line pause = Line.of(NpcCard.Step.pause(999)).withEmotion("nod");
        assertFalse(pause.walks() || pause.empty());
        assertEquals(NpcCard.Step.SECONDS_MAX, pause.step().seconds());
    }

    /** When nothing is left to say, he only goes away. */
    @Test
    void nothingGoesOnWhenNothingIsLeft() {
        NpcCard card = NpcCard.named("Борис").editAnswers(NpcCard.START, all -> all.add(Answer.of("?"))).withTopic("empty", NpcCard.Topic.EMPTY);
        Answer answer = Answer.of("?");
        assertFalse(rest(card, List.of(), NpcCard.START, null, false).pointless());
        assertFalse(rest(card, List.of(Line.of("a")), "empty", null, true).pointless());
        assertTrue(rest(card, List.of(), NpcCard.START, null, true).pointless());
        assertTrue(rest(card, List.of(), "empty", null, false).pointless());
        assertFalse(rest(card, List.of(), NpcCard.START, answer, false).pointless());
        assertTrue(rest(card, List.of(), NpcCard.START, answer.withThen(NpcCard.END), false).pointless());
        assertFalse(rest(card, List.of(), NpcCard.START, answer.withThen(NpcCard.END).withAction("implant"), false).pointless());
        assertTrue(rest(card, List.of(), NpcCard.START, answer.withThen("empty"), false).pointless());
    }

    private static Errand.Rest rest(NpcCard card, List<Line> lines, String topic, Answer answer, boolean rehearsal) {
        return new Errand.Rest(card, lines, topic, answer, List.of(), rehearsal);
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

    @Test
    void linksToSkins() throws Exception {
        assertTrue(SkinLink.is("https://example.com/skin.png"));
        assertFalse(SkinLink.is("ftp://example.com/skin.png"));
        assertFalse(SkinLink.is("Notch"));
        assertEquals("https://s.namemc.com/i/0123456789abcdef.png", SkinLink.direct("https://ru.namemc.com/skin/0123456789abcdef"));
        assertEquals("https://example.com/a.png?b=1", SkinLink.direct("https://example.com/a.png?b=1"));
        for (String inside : List.of("127.0.0.1", "10.1.2.3", "192.168.0.1", "172.16.0.1", "169.254.169.254", "100.64.0.1", "0.0.0.0", "::1", "fd00::1", "fe80::1")) {
            assertFalse(SkinLink.open(InetAddress.getByName(inside)), inside);
        }
        assertTrue(SkinLink.open(InetAddress.getByName("8.8.8.8")));
    }

    @Test
    void armsAreSeenInThePicture() throws Exception {
        BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        assertTrue(SkinLink.slim(png(skin)));
        for (int y = 20; y < 32; y++) {
            skin.setRGB(54, y, 0xFF112233);
            skin.setRGB(55, y, 0xFF112233);
        }
        assertFalse(SkinLink.slim(png(skin)));
        assertThrows(IOException.class, () -> SkinLibrary.prepare(png(new BufferedImage(5000, 5000, BufferedImage.TYPE_BYTE_BINARY))));
        assertThrows(IOException.class, () -> SkinLibrary.prepare("<html>".getBytes()));
    }

    private static byte[] png(BufferedImage picture) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(picture, "png", out);
        return out.toByteArray();
    }
}