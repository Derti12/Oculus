package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcPose.Build;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import derti.oculus.config.NpcSettings;
import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.configuration.file.YamlConfiguration;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Gerbi on the shoulders of a player, and the mechanic at their temple. */
class PerchTest {

    private static final float PIXEL = Puppet.PIXEL;

    private static Perch perch(Vector3f home, long seed) {
        return new Perch(home, 160, seed % 2 == 0 ? 1 : -1, new Random(seed));
    }

    private static void whole(Map<Part, Placed> now, Map<Part, Placed> before, double most, String when) {
        now.forEach((part, placed) -> {
            assertTrue(placed.at().isFinite() && placed.turn().isFinite(), when + " " + part);
            double way = placed.at().distance(before.get(part).at());
            assertTrue(way < most, when + " jumps: " + part + " " + way);
        });
    }

    /** Nothing of the bark and the arms is inside of the head and the hat on it. */
    private static void outside(Map<Part, Placed> stump, Placed head, double most, String when) {
        double[][] boxes = {{-4.5, 0, -4.5, 4.5, 13, 4.5}, {-1, -4.5, -1, 1, 0.5, 1}, {-1, -4.5, -1, 1, 0.5, 1}};
        Part[] parts = {Part.BODY, Part.RIGHT_ARM, Part.LEFT_ARM};
        for (int i = 0; i < parts.length; i++) {
            Placed placed = stump.get(parts[i]);
            double[] box = boxes[i];
            for (int n = 0; n < 9 * 9 * 9; n++) {
                Vector3f point = new Vector3f((float) (box[0] + (box[3] - box[0]) * (n % 9) / 8), (float) (box[1] + (box[4] - box[1]) * (n / 9 % 9) / 8),
                        (float) (box[2] + (box[5] - box[2]) * (n / 81) / 8)).mul(StumpPose.PIXEL);
                Vector3f in = head.turn().transformInverse(placed.turn().transform(point).add(placed.at()).sub(head.at())).div(PIXEL);
                double deep = Math.min(Math.min(4.5 - Math.abs(in.x), 4.5 - Math.abs(in.z)), Math.min(in.y + 0.5, 8.5 - in.y));
                assertTrue(deep < most, when + ": " + parts[i] + " is " + deep + " pixels inside of the head");
            }
        }
    }

    @Test
    void heRunsUpSitsHangsAndGoesHome() {
        for (Vector3f home : List.of(new Vector3f(0, 0, 0.9f), new Vector3f(1, 0, 3), new Vector3f(-0.4f, 1, 4), new Vector3f(0.2f, -1, 2))) {
            Set<String> places = new HashSet<>();
            for (long seed = 0; seed < 6; seed++) {
                Perch perch = perch(home, seed);
                Map<Part, Placed> stump = perch.stump(0);
                Map<Part, Placed> player = perch.player(0);
                assertEquals(Part.STUMP.size(), stump.size());
                int parts = 0;
                while (!perch.over()) {
                    int age = perch.age();
                    if (age >= Perch.TALKS && age % 60 == 0 && perch.since() == 0) {
                        if (++parts > 12) {
                            perch.part();
                        } else {
                            perch.onward();
                            perch.act(Gesture.values()[(int) (parts * 7 + seed) % Gesture.values().length].by(Build.STUMP));
                        }
                    }
                    perch.tick();
                    String when = home + " " + seed + " " + perch.age() + "/" + perch.since();
                    whole(perch.stump(0), stump, 0.8, when);
                    whole(perch.player(0), player, 0.3, when);
                    stump = perch.stump(0);
                    player = perch.player(0);
                    outside(stump, player.get(Part.HEAD), perch.since() == 0 && age > Perch.TALKS && age % 60 > 25 ? 0.3 : 1.1, when);
                    if (perch.since() == 0 && age > Perch.TALKS && age % 60 == 55) { // he has arrived
                        Vector3f spot = perch.spot().div(PIXEL);
                        places.add(perch.hangs() ? "hangs" : perch.perched() > 0 ? "left" : "right");
                        if (perch.hangs()) {
                            Vector3f hand = player.get(Part.RIGHT_FOREARM).turn().transform(new Vector3f(0, -6 * PIXEL, 0)).add(player.get(Part.RIGHT_FOREARM).at());
                            assertTrue(hand.x < -0.75 && hand.y > 1.1, when + " the arm is not held out: " + hand);
                            assertTrue(spot.y < 14 && spot.y > 8, when + " " + spot);
                        } else {
                            assertEquals(perch.perched() * Perch.SHOULDER_X, spot.x, 1.6, when);
                            assertEquals(24, spot.y, 1.2, when);
                        }
                    }
                }
                assertTrue(perch.spot().distance(home) < 0.02, "not at home: " + perch.spot());
            }
            assertEquals(Set.of("left", "right", "hangs"), places);
        }
    }

    @Test
    void theStumpIsNoHigherThanOneBlock() {
        StumpPose pose = new StumpPose(3);
        for (Gesture gesture : Gesture.values()) {
            for (int age = 0; age < 100; age++) {
                pose.tick(gesture, age, true, 20, 10);
                pose.place(30).forEach((part, placed) -> {
                    assertTrue(placed.at().isFinite() && placed.turn().isFinite(), gesture + " " + part);
                    assertTrue(placed.at().y > -0.02 && placed.at().y < 0.85, gesture + " " + part + " " + placed.at());
                });
            }
        }
        assertTrue(12 * StumpPose.PIXEL + 12 * StumpPose.PIXEL < 1);
        assertEquals(Arrays.stream(Perch.Cue.values()).map(cue -> cue.name().toLowerCase(Locale.ROOT)).collect(Collectors.toSet()),
                NpcSettings.STUMP.stream().filter(id -> !id.equals("mutter")).collect(Collectors.toSet()));
    }

    @Test
    void theMechanicReachesTheTemple() {
        for (int side : new int[] {1, -1}) {
            for (float far : new float[] {1.8f, 2.4f, 4}) {
                Checkup checkup = new Checkup(new Vector3f(0, 0, far), side);
                Map<Part, Placed> mechanic = checkup.mechanic(0);
                Map<Part, Placed> player = checkup.player(0);
                double nearest = 9;
                while (!checkup.over()) {
                    checkup.tick();
                    String when = side + " " + far + " " + checkup.age();
                    whole(checkup.mechanic(0), mechanic, 0.4, when);
                    whole(checkup.player(0), player, 0.12, when);
                    mechanic = checkup.mechanic(0);
                    player = checkup.player(0);
                    if (checkup.age() == Checkup.SEES + 10) {
                        Placed arm = mechanic.get(side > 0 ? Part.RIGHT_FOREARM : Part.LEFT_FOREARM);
                        nearest = arm.turn().transform(new Vector3f(0, -6 * PIXEL, 0)).add(arm.at()).distance(checkup.temple());
                    }
                }
                assertTrue(nearest < 0.26, side + " " + far + ": his hand is " + nearest + " from the temple");
                assertTrue(mechanic.get(Part.BODY).at().z > far - 0.05, "he is back");
            }
        }
    }

    @Test
    void gerbiHasSomethingToSay() {
        NpcCard card = NpcCard.gerbi();
        assertTrue(card.speaks() && !card.mechanic() && !card.isMerchant() && card.look() != null && card.look().stump());
        card.topics().forEach((id, topic) -> {
            assertFalse(topic.answers().isEmpty(), id);
            topic.answers().forEach(answer -> {
                assertTrue(answer.text().length() <= NpcCard.ANSWER_LENGTH, answer.text());
                if (!Set.of(NpcCard.AGAIN, NpcCard.BACK, NpcCard.END).contains(answer.then())) {
                    assertFalse(card.topic(answer.then()).empty(), answer.then());
                }
                answer.reply().forEach(PerchTest::known);
            });
            topic.lines().forEach(PerchTest::known);
        });
    }

    private static void known(NpcCard.Line line) {
        assertTrue(Catalog.GESTURES.containsKey(line.emotion()), line.emotion());
        assertFalse(Markup.parse(line.text()).text().contains("["), line.text());
    }

    @Test
    void thoughtsAndWordsOfTheMerchantCanBeRead() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
        List<?> thoughts = config.getList("npc.thoughts");
        assertTrue(thoughts != null && thoughts.size() >= 3);
        for (Object each : thoughts) {
            List<?> some = (List<?>) each;
            assertTrue(!some.isEmpty() && some.size() <= NpcSettings.THOUGHTS);
            some.forEach(text -> assertTrue(Thoughts.fits(text.toString()), text.toString()));
        }
        for (String id : List.of("silent", "silent-2", "silent-3", "silent-why", "silent-bye")) {
            for (String text : config.getStringList("npc.speech." + id)) {
                Markup words = Markup.parse(text);
                assertFalse(words.text().contains("["), text);
                assertTrue(words.cues().getFirst().gesture() != null, text);
            }
        }
    }
}
