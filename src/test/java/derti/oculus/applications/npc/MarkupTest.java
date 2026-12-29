package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.api.NpcOption;
import derti.oculus.api.OculusNpcApi;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.config.NpcSettings;
import java.util.List;
import org.junit.jupiter.api.Test;

class MarkupTest {

    @Test
    void tagsStandAtTheirLetters() {
        Markup words = Markup.parse("Была партия. [whisper]Её отозвали.[pause:30] [shrug]Не помню.");
        assertEquals("Была партия. Её отозвали. Не помню.", words.text());
        assertEquals(List.of(new Markup.Cue(13, Gesture.CONFIDE, 0, 0), new Markup.Cue(25, null, 30, 0),
                new Markup.Cue(26, Gesture.SHRUG, 0, 0)), words.cues());
    }

    @Test
    void whateverIsNoTagStays() {
        assertEquals("[id] a[0] [", Markup.parse("[id] a[0] [").text());
        assertEquals("[shrug] ]", Markup.parse("[[shrug] ]").text());
        String written = "я [shrug] [[ [pause:5]";
        assertEquals(written, Markup.parse(OculusNpcApi.escape(written)).text());
        assertTrue(Markup.parse(OculusNpcApi.escape(written)).cues().isEmpty());
    }

    @Test
    void onlyTagsAreASilentGesture() {
        Markup words = Markup.parse(" [nod] ");
        assertEquals("", words.text());
        assertEquals(List.of(new Markup.Cue(0, Gesture.NOD, 0, 0)), words.cues());
        assertEquals(1, words.split(NpcSettings.pieces("", 2, NpcSettings.LINE)).size());
    }

    @Test
    void piecesKeepTheirTags() {
        String half = "слово ".repeat(14);
        Markup words = Markup.parse(half + "[laugh]смешно " + half + "конец[pause]");
        List<Markup> pieces = words.split(NpcSettings.pieces(words.text(), 1, NpcSettings.LINE));
        assertTrue(pieces.size() > 1);
        assertEquals(words.text(), String.join(" ", pieces.stream().map(Markup::text).toList()));
        assertEquals(2, pieces.stream().mapToInt(piece -> piece.cues().size()).sum());
        Markup funny = pieces.stream().filter(piece -> piece.cues().stream().anyMatch(cue -> cue.gesture() == Gesture.LAUGH)).findFirst().orElseThrow();
        assertTrue(funny.text().substring(funny.cues().getFirst().at()).startsWith("смешно"));
        assertEquals(pieces.getLast().text().length(), pieces.getLast().cues().getLast().at());
    }

    @Test
    void everyOfferedTagWorks() {
        for (NpcOption tag : Catalog.TAG_OPTIONS) {
            Markup words = Markup.parse("a[" + tag.id() + "]b");
            assertEquals("ab", words.text(), tag.id());
            assertEquals(1, words.cues().size(), tag.id());
        }
        Catalog.GESTURE_OPTIONS.forEach(option -> assertNotNull(Catalog.GESTURES.get(option.id())));
    }
}
