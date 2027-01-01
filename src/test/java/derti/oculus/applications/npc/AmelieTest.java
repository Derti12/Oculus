package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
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
import java.util.UUID;
import java.util.stream.Stream;
import org.bukkit.configuration.file.YamlConfiguration;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Amélie Rocher: what she says, what her box says, and what goes on between her and the mechanic. */
class AmelieTest {

    private record Guest(boolean met, Set<String> marks, boolean overgrown) implements Terms.Facts {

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
        public boolean implant() {
            return false;
        }
    }

    private static List<String> questions(String topic, Guest guest) {
        return Amelie.card().topic(topic).answers().stream().filter(answer -> Terms.hold(answer.terms().when(), guest)).map(NpcCard.Answer::text).toList();
    }

    private static YamlConfiguration config() {
        return YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
    }

    private static List<List<String>> messages() {
        return config().getList("npc.amelie.messages").stream().map(each -> ((List<?>) each).stream().map(String::valueOf).toList()).toList();
    }

    @Test
    void herWordsCanBeDrawnAndLeadSomewhere() throws Exception {
        NpcCard card = Amelie.card();
        Set<Integer> letters = new HashSet<>(Set.of((int) ' '));
        JsonObject font = JsonParser.parseString(Files.readString(Path.of("resourcepack/assets/oculus/font/talk/panel_1.json"))).getAsJsonObject();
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
        messages().forEach(message -> message.forEach(text -> {
            texts.add(Radio.Word.of(text).text());
            texts.add(Radio.Word.of(text).speaker());
        }));
        texts.addAll(config().getStringList("npc.amelie.murmurs"));
        texts.addAll(config().getStringList("npc.amelie.lingering"));
        for (String text : texts) {
            String said = Markup.parse(text.replace("<player>", "Player_0123456789")).text();
            assertFalse(said.contains("["), text);
            assertTrue(said.chars().allMatch(letters::contains), text);
            assertTrue(NpcSettings.pieces(said, card.style().rows, card.style().letters).size() <= 1, text);
        }
        Map<String, Object> file = new LinkedHashMap<>();
        card.write(file);
        assertEquals(card, NpcCard.read(file));
        for (Story story : Story.values()) {
            assertEquals(story.card(), story.card());
        }
    }

    @Test
    void sheGreetsEverybodyOnceAndKeepsAwayFromTheMycelium() {
        List<NpcCard.Line> lines = Amelie.card().topic(NpcCard.START).lines();
        for (boolean met : new boolean[] {false, true}) {
            for (boolean grown : new boolean[] {false, true}) {
                List<NpcCard.Line> said = lines.stream().filter(line -> Terms.hold(line.when(), new Guest(met, Set.of(), grown))).toList();
                assertEquals(met ? 2 : 3, said.size());
                assertEquals(grown, said.getFirst().text().contains("Mon Dieu"));
            }
        }
    }

    @Test
    void sheIsALittleDisappointedWhenItIsNotTheMechanic() {
        List<NpcCard.Line> said = Amelie.card().topic(NpcCard.START).lines().stream()
                .filter(line -> Terms.hold(line.when(), new Guest(true, Set.of(Amelie.GLAD), false))).toList();
        assertEquals(1, said.size());
        assertTrue(said.getFirst().text().contains("кое-кто другой"));
    }

    @Test
    void thePlayerCarriesWordsBetweenThem() {
        String ask = "Передать ему что-нибудь?";
        String tell = "Механик сказал, что зайдёт";
        Guest stranger = new Guest(false, Set.of(), false);
        assertTrue(questions("механик", stranger).contains(ask));
        assertFalse(questions(NpcCard.START, stranger).contains(tell));
        Guest sent = new Guest(true, Set.of(Amelie.ASKS), false);
        assertFalse(questions("механик", sent).contains(ask));
        assertFalse(questions(NpcCard.START, sent).contains(tell), "the mechanic does not know yet");
        assertTrue(questions(NpcCard.START, new Guest(true, Set.of(Amelie.ASKS, Amelie.COMES), false)).contains(tell));
        assertFalse(questions(NpcCard.START, new Guest(true, Set.of(Amelie.ASKS, Amelie.COMES, Amelie.GLAD), false)).contains(tell));
        for (String mark : List.of(Amelie.ASKS, Amelie.COMES, Amelie.GLAD)) {
            assertEquals(mark, Terms.mark(mark));
        }
    }

    @Test
    void theBoxIsRareAndDoesNotRepeatItself() {
        List<List<String>> messages = messages();
        assertTrue(messages.size() >= 12 && new HashSet<>(messages).size() == messages.size());
        messages.forEach(each -> assertTrue(each.size() <= NpcSettings.MESSAGE && Radio.Word.of(each.getFirst()).strange(), each.toString()));
        assertEquals(new Radio.Word("Голос", "[slow]Кто здесь?"), Radio.Word.of("Голос | [slow]Кто здесь?"));
        assertEquals(new Radio.Word("", "Хм?"), Radio.Word.of("Хм?"));
        NpcSettings.Radio settings = new NpcSettings.Radio(10, 4, 70, 50, messages, List.of(), List.of(), Map.of());
        Radio radio = new Radio();
        Random random = new Random(4);
        UUID player = new UUID(1, 2);
        Set<List<Radio.Word>> heard = new HashSet<>();
        int times = 0;
        int asked = 0;
        long last = -60 * 60_000L;
        for (long now = 0; times < messages.size(); now += 10_000, asked++) {
            List<Radio.Word> words = radio.after(player, settings, now, random);
            if (!words.isEmpty()) {
                times++;
                assertTrue(heard.add(words), "all of them before one comes again");
                assertTrue(now - last >= 4 * 60_000L);
                last = now;
            }
        }
        assertTrue(asked > 15 * times, asked + " answers");
        NpcSettings.Radio off = new NpcSettings.Radio(0, 0, 70, 0, messages, List.of(), List.of(), Map.of());
        for (int i = 0; i < 500; i++) {
            assertTrue(new Radio().after(player, off, i, random).isEmpty());
        }
    }

    @Test
    void sheStandsInHerOwnWayAndHerBootsStayWhereTheyAre() {
        Vector3f[] before = new Vector3f[2];
        for (int time = 0; time <= 2 * AmeliePose.ROUND; time++) {
            NpcPose pose = stands(time, true);
            for (int side = 0; side < 2; side++) {
                NpcPose.Placed shin = pose.place(side == 0 ? Part.RIGHT_SHIN : Part.LEFT_SHIN, 0);
                Vector3f sole = shin.turn().transform(new Vector3f(0, -6, 0)).mul(NpcPose.SCALE / 16).add(shin.at());
                assertEquals(0, sole.y, 0.012, "on the ground at " + time);
                assertTrue(before[side] == null || before[side].distance(sole) < 0.01, "slides at " + time);
                before[side] = sole;
            }
        }
        int watch = (AmeliePose.WATCH[0] + AmeliePose.WATCH[1]) / 2;
        assertTrue(stands(watch, true).of(Part.HEAD)[0] > 25, "looks at her watch");
        assertTrue(stands(watch, false).of(Part.HEAD)[0] < 10, "but not while somebody talks to her");
        int glasses = (AmeliePose.GLASSES[0] + AmeliePose.GLASSES[1]) / 2;
        assertTrue(stands(glasses, true).hand(false).y > 3 && stands(0, true).hand(false).y < -4);
    }

    private static NpcPose stands(int time, boolean alone) {
        return AmeliePose.stand(NpcPose.of(Gesture.STAND, 0, time, 0, 0), time, alone);
    }

    @Test
    void herRightHandReachesTheBox() {
        for (Gesture gesture : List.of(Gesture.TUNE, Gesture.MUTE)) {
            NpcPose pose = NpcPose.of(gesture, gesture.ticks * 2 / 3, 0, 0, 0);
            float across = pose.place(Part.RIGHT_FOREARM, 0).at().distance(pose.place(Part.LEFT_ARM, 0).at());
            assertTrue(across < 0.45, gesture + " " + across);
        }
        NpcPose wave = NpcPose.of(Gesture.WAVE, 20, 0, 0, 0);
        assertTrue(wave.place(Part.LEFT_FOREARM, 0).at().y > 1.3);
        assertTrue(wave.otherHand().place(Part.RIGHT_FOREARM, 0).at().y > 1.3 && wave.otherHand().place(Part.LEFT_FOREARM, 0).at().y < 1.1);
    }
}
