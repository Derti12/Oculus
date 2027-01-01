package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import derti.oculus.config.NpcSettings;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;
import org.bukkit.configuration.file.YamlConfiguration;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The Broker: what he says and when, how he stands, how he takes an implant out; and the music of the box of Amélie. */
class BrokerTest {

    private record Guest(boolean met, Set<String> marks, boolean implant) implements Terms.Facts {

        @Override
        public boolean talked(String npc) {
            return false;
        }

        @Override
        public boolean marked(String mark) {
            return marks.contains(mark);
        }

        @Override
        public int items(String item) {
            return 0;
        }

        @Override
        public long money() {
            return 0;
        }

        @Override
        public boolean overgrown() {
            return false;
        }
    }

    private static List<String> questions(Guest guest) {
        return Stream.concat(Broker.card().topic(NpcCard.START).answers().stream(), Broker.card().topic("он сам").answers().stream()).filter(answer -> Terms.hold(answer.terms().when(), guest)).map(NpcCard.Answer::text).toList();
    }

    @Test
    void hisWordsCanBeDrawnAndLeadSomewhere() throws Exception {
        NpcCard card = Broker.card();
        Set<Integer> letters = new HashSet<>(Set.of((int) ' '));
        JsonObject font = JsonParser.parseString(Files.readString(Path.of("resourcepack/assets/oculus/font/talk/paper_1.json"))).getAsJsonObject();
        for (JsonElement provider : font.getAsJsonArray("providers")) {
            if (provider.getAsJsonObject().has("chars")) {
                provider.getAsJsonObject().getAsJsonArray("chars").forEach(row -> row.getAsString().chars().forEach(letters::add));
            }
        }
        List<String> texts = new ArrayList<>(List.of(card.name()));
        card.topics().forEach((id, topic) -> {
            assertTrue(topic.answers().size() <= NpcCard.MAX_ANSWERS, id);
            topic.answers().forEach(answer -> {
                assertTrue(answer.text().length() <= NpcCard.ANSWER_LENGTH, answer.text());
                assertTrue(!NpcCard.leads(answer) || !card.topic(answer.then()).empty(), answer.then());
                texts.add(answer.text());
            });
            Stream.concat(topic.lines().stream(), topic.answers().stream().flatMap(answer -> answer.reply().stream())).forEach(line -> {
                assertTrue(Catalog.GESTURES.containsKey(line.emotion()), line.emotion());
                texts.add(line.text());
            });
        });
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
        String finds = String.join(", ", yaml.getMapList("npc.removal.finds").stream().map(each -> each.get("name") + " – " + each.get("amount")).toList());
        NpcSettings.SPEECH.stream().filter(id -> id.startsWith("remov")).forEach(id -> texts.addAll(yaml.getStringList("npc.speech." + id)));
        for (String text : texts) {
            String said = Markup.parse(text.replace("<price>", "24 АР").replace("<finds>", finds)).text();
            assertFalse(said.contains("[") || said.contains("<"), text);
            said.chars().filter(letter -> !letters.contains(letter)).forEach(letter -> assertEquals("", Character.toString(letter), text));
            assertTrue(NpcSettings.pieces(said, card.style().rows, card.style().letters).size() <= (text.contains("<finds>") ? 2 : 1), text);
        }
        Map<String, Object> file = new LinkedHashMap<>();
        card.write(file);
        assertEquals(card, NpcCard.read(file));
    }

    @Test
    void hePutsNobodyOffAndOffersNothingToThoseWithoutAnImplant() {
        for (boolean met : new boolean[] {false, true}) {
            for (boolean implant : new boolean[] {false, true}) {
                for (Set<String> marks : List.of(Set.<String>of(), Set.of(Broker.FREED), Set.of(Broker.ASKED), Set.of(Broker.ASKED, Broker.NAMED, Broker.FREED),
                        Set.of(Broker.ASKED, Broker.NAMED, Broker.FREED, Broker.BOX))) {
                    Guest guest = new Guest(met, marks, implant);
                    long said = Broker.card().topic(NpcCard.START).lines().stream().filter(line -> Terms.hold(line.when(), guest)).count();
                    assertEquals(met || marks.contains(Broker.FREED) ? 1 : 2, said, guest.toString());

                    assertEquals(implant, questions(guest).contains("Снимите мой имплант"));
                }
            }
        }
    }

    @Test
    void hisPastComesInPiecesAndNotAtOnce() {
        String first = "Кем вы были раньше?";
        String second = "Почему вас зовут Брокер?";
        String third = "Кому вы носили коробки?";
        List<String> past = List.of(first, second, third, "Что стало с тем, в коробке?");
        assertEquals(List.of(first), asks(past, new Guest(false, Set.of(), true)));
        assertEquals(List.of(), asks(past, new Guest(false, Set.of(Broker.ASKED), true)), "not in the same visit");
        assertEquals(List.of(second), asks(past, new Guest(true, Set.of(Broker.ASKED), true)));
        assertEquals(List.of(), asks(past, new Guest(true, Set.of(Broker.ASKED, Broker.NAMED), true)), "only to whom he has freed");
        assertEquals(List.of(third), asks(past, new Guest(true, Set.of(Broker.ASKED, Broker.NAMED, Broker.FREED), false)));
        assertEquals(List.of(past.getLast()), asks(past, new Guest(true, Set.of(Broker.ASKED, Broker.NAMED, Broker.FREED, Broker.BOX), false)));
        for (String mark : List.of(Broker.ASKED, Broker.NAMED, Broker.FREED, Broker.BOX)) {
            assertEquals(mark, Terms.mark(mark));
        }
    }

    private static List<String> asks(List<String> past, Guest guest) {
        return questions(guest).stream().filter(past::contains).toList();
    }

    @Test
    void heStandsInHisOwnWayAndHisBootsStayWhereTheyAre() {
        Vector3f[] before = new Vector3f[2];
        for (int time = 0; time <= 2 * BrokerPose.ROUND; time++) {
            NpcPose pose = stands(time, true);
            for (int side = 0; side < 2; side++) {
                Placed shin = pose.place(side == 0 ? Part.RIGHT_SHIN : Part.LEFT_SHIN, 0);
                Vector3f sole = shin.turn().transform(new Vector3f(0, -6, 0)).mul(Puppet.PIXEL).add(shin.at());
                assertEquals(0, sole.y, 0.015, "on the ground at " + time);
                assertTrue(before[side] == null || before[side].distance(sole) < 0.01, "slides at " + time);
                before[side] = sole;
            }
        }
        int behind = (BrokerPose.BEHIND[0] + BrokerPose.BEHIND[1]) / 2;
        assertTrue(Math.abs(stands(behind, true).of(Part.HEAD)[1]) > 50);
        assertTrue(Math.abs(stands(behind, false).of(Part.HEAD)[1]) < 25, "he looks at whom he talks to");
        int hood = (BrokerPose.HOOD[0] + BrokerPose.HOOD[1]) / 2;
        assertTrue(stands(hood, true).hand(true).y > 4, "a hand at the hood");
    }

    private static Vector3f point(NpcPose pose) {
        Placed forearm = pose.place(Part.RIGHT_FOREARM, 0);
        return forearm.turn().transform(new Vector3f(0, -23, 0)).mul(Puppet.PIXEL).add(forearm.at()).mul(NpcPose.Build.BROKER.tall());
    }

    /** The blade is never in the ground, and when he talks its point never comes near the one he talks to. */
    @Test
    void hisBladeStaysOutOfTheGroundAndAwayFromTheGuest() {
        for (int time = 0; time < BrokerPose.ROUND; time++) {
            assertTrue(point(stands(time, true)).y > 0.01, "alone at " + time);
            Vector3f point = point(stands(time, false));
            assertTrue(point.y > 0.01 && point.y < 0.45 && point.z < 0.9 && point.x < -0.8, time + " " + point);
        }
        for (Gesture gesture : Set.copyOf(Catalog.GESTURES.values())) {
            for (int age = 0; age < 60; age += 3) {
                Vector3f point = point(BrokerPose.armed(NpcPose.of(gesture, age, age, 0, 0), 0));
                assertTrue(point.y > -0.05 && (point.z < 1.05 || point.x < -0.9), gesture + " " + age + " " + point);
            }
        }
        for (double phase = 0; phase < 1; phase += 0.05) {
            Vector3f point = point(BrokerPose.armed(NpcPose.of(Gesture.STAND, 0, 0, 0, 0).walking(phase, 1, 3, true), 1));
            assertTrue(point.y > -0.05 && point.z < 0, phase + " " + point);
        }
    }

    private static NpcPose stands(int time, boolean alone) {
        return BrokerPose.stand(NpcPose.of(Gesture.STAND, 0, time, 0, 0), time, alone);
    }

    @Test
    void heTakesItOutAndNothingFallsApart() {
        for (int side = -1; side <= 1; side += 2) {
            for (float far : new float[] {1.6f, 3}) {
                Extraction film = new Extraction(new Vector3f(0.2f, 0, far), side);
                Map<Part, Placed> his = film.visitor(0);
                Map<Part, Placed> player = film.player(0);
                Placed implant = film.implant();
                int tugs = 0;
                while (!film.over()) {
                    film.tick();
                    int age = film.age();
                    String when = side + " " + far + " " + age;
                    whole(film.visitor(0), his, 0.5, when);
                    whole(film.player(0), player, 0.3, when);
                    assertTrue(film.implant().at().distance(implant.at()) < 0.35, "the implant jumps " + when);
                    float deep = film.implant().at().distance(film.onHead(0, Visit.TEMPLE_Y, Visit.TEMPLE_Z)) / Puppet.PIXEL;
                    assertTrue(age > Extraction.TUGS[1] + 14 || deep + 1.3 < 4, "only the wires come with the first pulls " + when + " " + deep);
                    assertTrue(age != Extraction.OUT - 1 || deep > 4.5, "it is outside " + when + " " + deep);
                    assertEquals(age >= Extraction.GRIPS && age <= Extraction.HANGS, film.wires() != null, "wires " + when);
                    assertTrue(age < Extraction.TUGS[0] + 4 || age > Extraction.OUT || film.torn() > 0.3 * Extraction.SIZE, "a hole " + when);
                    assertTrue(age > Extraction.OUT || film.stain() == 0, "no blood while he pulls " + when);
                    his = film.visitor(0);
                    player = film.player(0);
                    implant = film.implant();
                    tugs += film.tug() > 0 ? 1 : 0;
                    if (age >= Extraction.GRIPS && age < Extraction.HANGS) {
                        Placed forearm = his.get(side > 0 ? Part.RIGHT_FOREARM : Part.LEFT_FOREARM);
                        Vector3f fist = forearm.turn().transform(new Vector3f(0, -6, 0)).mul(Puppet.PIXEL * NpcPose.Build.BROKER.tall()).add(forearm.at());
                        Vector3f end = film.wires()[1];
                        assertTrue(fist.distance(end) < 0.12, "the fist holds nothing " + when + " " + fist.distance(end));
                    }
                    if (age > Extraction.OUT + 8 && age < Extraction.DIES) {
                        assertTrue(film.fist().y - film.implant().at().y > 0.15, "it hangs from the fist " + when);
                    }
                    View view = film.view();
                    assertTrue(view.eye().distance(view.aim()) > 0.4 && view.eye().isFinite(), when);
                }
                assertEquals(3, tugs);
                assertFalse(film.alive());
                assertEquals(0, film.size(), 1e-6, "he has kept it");
                assertEquals(0, film.torn(), 1e-6);
                assertEquals(Extraction.FLAT, film.stain(), 1e-6, "what is left on the temple");
                assertTrue(film.visitor(0).get(Part.BODY).at().distance(film.start.x, his.get(Part.BODY).at().y, far) < 0.12, "he is back");
            }
        }
    }

    private static void whole(Map<Part, Placed> now, Map<Part, Placed> before, double most, String when) {
        assertEquals(Part.USUAL.size(), now.size());
        now.forEach((part, placed) -> {
            assertTrue(placed.at().isFinite() && placed.turn().isFinite(), when + part);
            assertTrue(placed.at().distance(before.get(part).at()) < most, when + " " + part + " jumps " + placed.at().distance(before.get(part).at()));
            assertTrue(placed.at().y > -0.05, when + part);
        });
    }

    /** Always in this order: it plays, she is startled, she does something, it is quiet, and one last note. */
    @Test
    void theBoxPlaysUntilSheNotices() {
        Jingle jingle = new Jingle(new Random(3));
        int times = 0;
        int slaps = 0;
        int knobs = 0;
        boolean before = false;
        int noticed = -1;
        int sent = 0;
        for (int i = 0; i < 20 * 60 * 60; i++) {
            Jingle.Act act = jingle.tick(50, true);
            if (act == Jingle.Act.NOTICE) {
                noticed = i;
                assertTrue(jingle.plays());
            } else if (act != Jingle.Act.NONE) {
                assertTrue(noticed > 0 && i >= noticed + Jingle.STARTLED);
                knobs += act == Jingle.Act.TUNE ? 1 : 0;
                slaps += act == Jingle.Act.MUTE ? 1 : 0;
            }
            sent += jingle.sends() ? 1 : 0;
            if (before && !jingle.busy()) {
                times++;
                assertTrue(sent > 6, "only " + sent);
                sent = 0;
            }
            before = jingle.busy();
        }
        assertTrue(times > 35 && times < 90, times + " in an hour");
        assertTrue(slaps > times / 2 && knobs > times / 4 && slaps + knobs > times, "sometimes the knob makes it worse");
        for (int i = 0; i < 9000; i++) {
            assertEquals(Jingle.Act.NONE, jingle.tick(0, true));
            assertFalse(jingle.busy() || jingle.sends());
        }
    }
}
