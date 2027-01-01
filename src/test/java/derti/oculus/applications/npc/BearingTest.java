package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.Mimic.Beat;
import derti.oculus.applications.npc.Mimic.Eyes;
import derti.oculus.applications.npc.Mimic.Mouth;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** How the mechanic, Amélie and the Broker move and talk: joints with weight, hands that follow the words, a mouth only while they speak. */
class BearingTest {

    private static final Path PACK = Path.of("resourcepack/assets/oculus");
    private static final String WORDS = "Честно, я почти ничего не знаю об этом. Он всё время молчит, а я что, нянька ему? Ладно, потом разберёмся.";
    private static final Beat SPEAKS = new Beat(0, 40, 1, false);
    private static final Beat SILENT = new Beat(0, 200, 0, false);

    /** One tick of a line that is written with the usual speed. @return letters said so far */
    private static double say(Mimic face, String text, double said) {
        face.tick();
        double now = Math.min(text.length(), said + 1.6);
        face.utter(text, (int) said, (int) now);
        return now;
    }

    @Test
    void mouthIsOnlyThereWhileHeSpeaks() {
        Mimic face = new Mimic(Bearing.MECHANIC, new Random(1));
        for (int tick = 0; tick < 2000; tick++) {
            face.tick();
            assertEquals(Mouth.SHUT, face.mouth(), "nobody has given him words");
        }
        double said = 0;
        List<Mouth> shapes = new ArrayList<>();
        while (said < WORDS.length()) {
            said = say(face, WORDS, said);
            shapes.add(face.mouth());
        }
        assertEquals(Mouth.values().length, shapes.stream().distinct().count(), "every shape is used: " + shapes);
        int since = Mimic.SHAPE;
        int opened = -Mimic.CALM;
        for (int i = 1; i < shapes.size(); i++) {
            since++;
            if (shapes.get(i) != shapes.get(i - 1)) {
                assertTrue(since >= Mimic.SHAPE, "flickers at " + i);
                since = 0;
                if (shapes.get(i) == Mouth.OPEN) {
                    assertTrue(i - opened >= Mimic.CALM, "shouts at " + i);
                    opened = i;
                }
            }
        }
        for (int tick = 0; tick < 300; tick++) {
            say(face, WORDS, said);
            assertTrue(tick < 4 || face.mouth() == Mouth.SHUT, "the line is over since " + tick);
        }
        assertTrue(face.beat().talks() == 0 && !face.beat().wordless(), "his hands come down while the line is read");
    }

    @Test
    void mouthFollowsTheLetters() {
        assertEquals(Mouth.OPEN, Mimic.shape("ма"));
        assertEquals(Mouth.HALF, Mimic.shape("то "));
        assertEquals(Mouth.WIDE, Mimic.shape("ни"));
        assertEquals(Mouth.SMALL, Mimic.shape("ну"));
        assertEquals(Mouth.SHUT, Mimic.shape("мб"));
        assertEquals(Mouth.SMALL, Mimic.shape("стр"));
        assertEquals(Mouth.SHUT, Mimic.shape(", "));
    }

    @Test
    void wholeLineAtOnceIsNotSpoken() {
        Mimic face = new Mimic(Bearing.MECHANIC, new Random(1));
        double said = say(face, WORDS, say(face, WORDS, say(face, WORDS, 0)));
        face.tick();
        face.utter(WORDS, (int) said, WORDS.length());
        assertEquals(Mouth.SHUT, face.mouth());
    }

    @Test
    void phrasesBeginAfterStopsAndQuestionsRaiseTheBrow() {
        Mimic face = new Mimic(Bearing.MECHANIC, new Random(1));
        int before = face.beat().number();
        int brows = 0;
        for (double said = 0; said < WORDS.length(); ) {
            said = say(face, WORDS, said);
            boolean brow = face.model(null).startsWith("face_brow");
            brows += brow ? 1 : 0;
            assertTrue(!brow || said > WORDS.indexOf("Он всё"), "only in the question");
        }
        int phrases = face.beat().number() - before;
        assertTrue(phrases >= 3 && phrases <= 5, phrases + " phrases");
        assertTrue(brows > 5, "a raised brow for " + brows);
    }

    /** They must be skins anybody could have drawn: the same face, a few other dots, nothing that stands out. */
    @Test
    void everyFaceIsInThePackAndDiffersOnlyInAFewDots() throws Exception {
        BufferedImage skin = ImageIO.read(Path.of("tools/npc/mechanic.png").toFile());
        int faces = 0;
        for (Eyes eyes : Bearing.MECHANIC.eyes) {
            for (Mouth mouth : Mouth.values()) {
                String model = Mimic.model(eyes, mouth);
                assertTrue(Files.exists(PACK.resolve("items/npc/" + model + ".json")), model);
                String json = Files.readString(PACK.resolve("models/item/npc/" + model + ".json"));
                if (model.equals("head")) {
                    continue;
                }
                assertEquals(2, json.split("\"from\"", -1).length - 1, "no lips or other parts on " + model);
                String picture = model.substring("face_".length());
                assertTrue(json.contains("oculus:item/npc/face/" + picture));
                BufferedImage face = ImageIO.read(PACK.resolve("textures/item/npc/face/" + picture + ".png").toFile());
                int changed = 0;
                for (int y = 0; y < 8; y++) {
                    for (int x = 0; x < 8; x++) {
                        if (face.getRGB(x, y) != skin.getRGB(8 + x, 8 + y)) {
                            changed++;
                            assertTrue(y >= 6 ? mouth != Mouth.SHUT && x >= 3 && x <= 5 : x == 5 || x == 6 || eyes == Eyes.CROSS && x == 4, model + " at " + x + " " + y);
                        }
                    }
                }
                assertTrue(changed > 0 && changed <= 8, model + ": " + changed);
                faces++;
            }
        }
        assertEquals(19, faces);
    }

    /** A model without elements of its own has those of its parent. */
    private static String elements(String folder, String model) throws Exception {
        String json = Files.readString(PACK.resolve("models/item/npc/" + folder + "/" + model + ".json"));
        int parent = json.indexOf("oculus:item/npc/" + folder + "/talk_");
        return json.contains("\"elements\"") ? json : elements(folder, json.substring(parent, json.indexOf('"', parent)).replace("oculus:item/npc/" + folder + "/", ""));
    }

    /** Amélie has a mouth of a few dots too, over the one of the Broker the cloth moves; whatever their eyes can do is there. */
    @Test
    void everyModelOfAHeadIsInThePack() throws Exception {
        for (Bearing who : List.of(Bearing.AMELIE, Bearing.BROKER)) {
            String folder = who == Bearing.AMELIE ? "amelie" : "broker";
            BufferedImage skin = ImageIO.read(PACK.resolve("textures/item/npc/" + folder + ".png").toFile());
            Set<String> pictures = new HashSet<>();
            Set<String> cloth = new HashSet<>();
            for (Eyes look : who.eyes) {
                for (Mouth shape : Mouth.values()) {
                    String model = Mimic.model(look, shape);
                    assertTrue(Files.exists(PACK.resolve("items/npc/" + folder + "/" + model + ".json")), who + " " + model);
                    String parts = elements(folder, model);
                    assertEquals(elements(folder, "head").split("\"from\"", -1).length, parts.split("\"from\"", -1).length, "nothing stands out of " + model);
                    if (look == Eyes.LOOK) {
                        cloth.add(parts.substring(parts.indexOf("\"elements\""))
                                .replace("\"uv\": [0, 0, 8, 8], \"texture\": \"#face\"", "\"uv\": [2.0, 2.0, 4.0, 4.0], \"texture\": \"#skin\""));
                    }
                    if (model.equals("head")) {
                        continue;
                    }
                    String picture = folder + "_" + (who == Bearing.BROKER ? look.name().toLowerCase(Locale.ROOT) : model.substring("face_".length()));
                    assertTrue(Files.readString(PACK.resolve("models/item/npc/" + folder + "/" + model + ".json")).contains("item/npc/face/" + picture + "\""), model);
                    BufferedImage other = ImageIO.read(PACK.resolve("textures/item/npc/face/" + picture + ".png").toFile());
                    pictures.add(picture);
                    int changed = 0;
                    for (int y = 0; y < 8; y++) {
                        for (int x = 0; x < 8; x++) {
                            // never the two dots between the eyes: there two brows would become one
                            boolean eyes = look != Eyes.LOOK && y >= 3 && y <= 5 && (x == 1 || x == 2 || x == 5 || x == 6);
                            boolean mouth = who == Bearing.AMELIE && shape != Mouth.SHUT && y >= 6 && x >= 3 && x <= 5;
                            boolean same = other.getRGB(x, y) == skin.getRGB(8 + x, 8 + y);
                            assertTrue(eyes || mouth || same, model + " at " + x + " " + y);
                            changed += same ? 0 : 1;
                        }
                    }
                    assertTrue(look == Eyes.LOOK || changed > 0, model + " is the usual face");
                }
            }
            assertEquals(who == Bearing.AMELIE ? 9 * 5 - 1 : 6, pictures.size());
            assertEquals(who == Bearing.AMELIE ? 1 : 5, cloth.size(), "the shawl moves with his words, and only his");
        }
    }

    /** Hair, brows and lashes of Amélie are brown, so her eyes are not: in the same colour they became one dark stripe. */
    @Test
    void herEyesAreNoBrows() throws Exception {
        BufferedImage skin = ImageIO.read(PACK.resolve("textures/item/npc/amelie.png").toFile());
        for (int x : new int[] {2, 5}) {
            int eye = skin.getRGB(8 + x, 8 + 5);
            int brow = skin.getRGB(8 + x, 8 + 4);
            assertTrue((eye >> 8 & 255) > (eye >> 16 & 255) + 20, "green");
            assertTrue((brow >> 8 & 255) < (brow >> 16 & 255), "brown");
        }
    }

    /** The mechanic is not the only one with a face: theirs change as often as his, and eyes that looked aside come back. */
    @Test
    void theirEyesPlayWhileTheyTalkAndWhileTheyAreSilent() {
        for (Bearing who : Bearing.values()) {
            Mimic face = new Mimic(who, new Random(7));
            Set<String> eyes = new HashSet<>();
            int aside = 0;
            for (int line = 0; line < 12; line++) {
                for (double said = 0; said < WORDS.length(); ) {
                    said = say(face, WORDS, said);
                    eyes.add(face.model(null).replaceAll("face_|_[a-z]+$", ""));
                }
            }
            for (int tick = 0; tick < 1200; tick++) {
                say(face, WORDS, WORDS.length());
                String now = face.model(null);
                aside += now.contains("left") || now.contains("right") ? 1 : 0;
            }
            assertTrue(eyes.size() >= (who == Bearing.MECHANIC ? 3 : 5), who + ": " + eyes);
            assertTrue(who == Bearing.MECHANIC ? aside == 0 : aside > 40 && aside < 400, who + " looks aside for " + aside);
        }
        assertEquals("face_cross_shut", new Mimic(Bearing.MECHANIC, new Random(1)).model(Eyes.CROSS));
        assertEquals("head", new Mimic(Bearing.BROKER, new Random(1)).model(Eyes.SMILE), "nobody sees him smile");
    }

    private static NpcPose pose(Gesture gesture, int age, double time, Beat beat) {
        return pose(Bearing.MECHANIC, gesture, age, time, beat);
    }

    private static NpcPose pose(Bearing who, Gesture gesture, int age, double time, Beat beat) {
        return TalkPose.of(who, gesture, age, time, 0, 0, beat, false);
    }

    private static NpcPose arms(double degrees) {
        NpcPose pose = new NpcPose();
        for (Part part : List.of(Part.RIGHT_ARM, Part.RIGHT_FOREARM, Part.RIGHT_LEG, Part.BODY)) {
            pose.mix(part, 1, degrees, 0, 0);
        }
        return pose;
    }

    @Test
    void jointsHaveWeight() {
        NpcPose now = new NpcPose();
        Motion motion = new Motion(Bearing.MECHANIC);
        for (int tick = 0; tick < 10; tick++) {
            motion.follow(now, arms(0));
        }
        float arm = 0;
        float forearm = 0;
        float leg = 0;
        float body = 0;
        for (int tick = 1; tick <= 60; tick++) {
            motion.follow(now, arms(-80));
            arm = Math.min(arm, now.of(Part.RIGHT_ARM)[0]);
            forearm = Math.min(forearm, now.of(Part.RIGHT_FOREARM)[0]);
            leg = Math.min(leg, now.of(Part.RIGHT_LEG)[0]);
            body = Math.min(body, now.of(Part.BODY)[0]);
            if (tick == 3) {
                assertTrue(now.of(Part.RIGHT_ARM)[0] < -15 && now.of(Part.RIGHT_FOREARM)[0] == 0, "the forearm comes later");
            }
        }
        assertTrue(arm < -84 && arm > -100, "a little too far: " + arm);
        assertTrue(forearm < -84 && forearm > -104, "a little too far: " + forearm);
        assertTrue(leg > -80.5, "no swinging on the feet: " + leg);
        assertTrue(body > -84, "the trunk is heavy: " + body);
        for (Part part : List.of(Part.RIGHT_ARM, Part.RIGHT_FOREARM, Part.RIGHT_LEG, Part.BODY)) {
            assertEquals(-80, now.of(part)[0], 0.3, part + " comes to rest");
        }
    }

    /** Ticks until an arm has come nearly where it goes, and how far it swings beyond. */
    private static double[] swing(Bearing who) {
        NpcPose now = new NpcPose();
        Motion motion = new Motion(who);
        for (int tick = 0; tick < 12; tick++) {
            motion.follow(now, arms(0));
        }
        double there = 0;
        double most = 0;
        for (int tick = 1; tick < 90; tick++) {
            motion.follow(now, arms(-80));
            there = there == 0 && now.of(Part.RIGHT_ARM)[0] < -72 ? tick : there;
            most = Math.max(most, -80 - now.of(Part.RIGHT_ARM)[0]);
        }
        assertEquals(-80, now.of(Part.RIGHT_ARM)[0], 0.3, who + " comes to rest");
        return new double[] {there, most};
    }

    @Test
    void sheIsQuickAndTheBrokerIsHeavy() {
        double[] amelie = swing(Bearing.AMELIE);
        double[] mechanic = swing(Bearing.MECHANIC);
        double[] broker = swing(Bearing.BROKER);
        assertTrue(amelie[0] < mechanic[0] && mechanic[0] < broker[0], amelie[0] + " " + mechanic[0] + " " + broker[0]);
        assertTrue(broker[1] > 0.5 && broker[1] < mechanic[1], "he swings less: " + broker[1] + " and " + mechanic[1]);
    }

    /** The left hand of the Broker stays at his sash most of the time; his eyes do not sink into the shawl. */
    @Test
    void theBrokerSeldomTalksWithBothHands() {
        int both = 0;
        for (Gesture gesture : List.of(Gesture.TALK, Gesture.OPEN, Gesture.POINT, Gesture.REFUSE, Gesture.SHRUG, Gesture.PEER, Gesture.CONFIDE)) {
            for (int phrase = 0; phrase < 6; phrase++) {
                for (int age = 1; age < 60; age++) {
                    Beat beat = new Beat(phrase, age, 1, false);
                    NpcPose talks = pose(Bearing.BROKER, gesture, age, 0, beat);
                    NpcPose stands = pose(Bearing.BROKER, Gesture.STAND, age, 0, beat);
                    boolean may = gesture == Gesture.OPEN || gesture == Gesture.SHRUG || gesture == Gesture.TALK && phrase == 5;
                    boolean takes = talks.hand(true).distance(stands.hand(true)) >= 1.5;
                    assertTrue(may || !takes, gesture + " takes the hand from the sash at " + age);
                    both += takes ? 1 : 0;
                    assertTrue(talks.of(Part.HEAD)[0] < 11, gesture + " hides his eyes at " + age + ": " + talks.of(Part.HEAD)[0]);
                }
            }
        }
        assertTrue(both > 400, "he never does: " + both);
    }

    /** She and the Broker do not repeat the hands of the mechanic. */
    @Test
    void everybodyTalksInHisOwnWay() {
        for (Bearing who : List.of(Bearing.AMELIE, Bearing.BROKER)) {
            for (int phrase = 0; phrase < 6; phrase++) {
                Beat beat = new Beat(phrase, 24, 1, false);
                NpcPose own = pose(who, Gesture.TALK, 30, 0, beat);
                NpcPose his = pose(Bearing.MECHANIC, Gesture.TALK, 30, 0, beat);
                assertTrue(Math.max(own.hand(false).distance(his.hand(false)), own.hand(true).distance(his.hand(true))) > 3, who + " in phrase " + phrase);
            }
        }
    }

    @Test
    void armsPullBackBeforeTheyGo() {
        NpcPose now = new NpcPose();
        Motion motion = new Motion(Bearing.MECHANIC);
        motion.follow(now, arms(0));
        motion.wind(now);
        float back = 0;
        for (int tick = 0; tick < 40; tick++) {
            motion.follow(now, arms(-80));
            back = Math.max(back, now.of(Part.RIGHT_ARM)[0]);
            assertTrue(now.of(Part.RIGHT_FOREARM)[0] <= 0.01, "an elbow bends only one way");
        }
        assertTrue(back > 1 && back < 12, "back: " + back);
        assertEquals(-80, now.of(Part.RIGHT_ARM)[0], 0.5);
    }

    private static Vector3f sole(NpcPose pose, boolean right) {
        Placed shin = pose.place(right ? Part.RIGHT_SHIN : Part.LEFT_SHIN, 0);
        return shin.turn().transform(new Vector3f(0, -6, 0)).mul(Puppet.PIXEL).add(shin.at());
    }

    /** A whole conversation with every gesture: nothing jumps, the soles stay where they are, elbows do not break. */
    @ParameterizedTest
    @EnumSource(Bearing.class)
    void conversationIsSmoothAndFeetStay(Bearing who) {
        List<Gesture> gestures = List.of(Gesture.TALK, Gesture.OPEN, Gesture.SHRUG, Gesture.CROSSED, Gesture.POINT, Gesture.REFUSE, Gesture.PEER,
                Gesture.CONFIDE, Gesture.CHEST, Gesture.THINK, Gesture.LAUGH, Gesture.HUSH, Gesture.NERVOUS, Gesture.STAND,
                Gesture.START, Blows.of(who, false));
        NpcPose now = new NpcPose();
        Motion motion = new Motion(who);
        Mimic face = new Mimic(who, new Random(2));
        Random random = new Random(3);
        double time = 0;
        for (int i = 0; i < 200; i++) {
            motion.follow(now, pose(who, Gesture.STAND, i, time++, SILENT));
        }
        Vector3f[] stood = {sole(now, false), sole(now, true)};
        for (int line = 0; line < 120; line++) {
            Gesture gesture = gestures.get(random.nextInt(gestures.size()));
            if (TalkPose.WINDS.contains(gesture)) {
                motion.wind(now);
            }
            double said = 0;
            int ticks = random.nextInt(8, 140);
            for (int age = 1; age <= ticks; age++) {
                said = say(face, WORDS, said);
                NpcPose before = now.walking(0, 0, 1, false);
                motion.follow(now, pose(who, gesture, age, time++, face.beat()));
                for (Part part : Part.USUAL) {
                    for (int axis = 0; axis < 3; axis++) {
                        float turned = Math.abs(now.of(part)[axis] - before.of(part)[axis]);
                        assertTrue(turned < Motion.FASTEST / who.slow + 0.01, part + " jumps by " + turned + " in " + gesture + " at " + age);
                    }
                }
                assertTrue(now.of(Part.RIGHT_FOREARM)[0] < 12 && now.of(Part.LEFT_FOREARM)[0] < 12, "elbow in " + gesture + " at " + age);
                for (int side = 0; side < 2; side++) {
                    Vector3f sole = sole(now, side == 1);
                    assertTrue(Math.abs(sole.y) < 0.03, "off the ground in " + gesture + ": " + sole.y);
                    assertTrue(sole.distance(stood[side]) < 0.12, "slides in " + gesture + ": " + sole.distance(stood[side]));
                }
            }
        }
    }

    @Test
    void handsSpeakOnlyWithTheWords() {
        for (Gesture gesture : List.of(Gesture.TALK, Gesture.OPEN, Gesture.POINT, Gesture.REFUSE, Gesture.SHRUG)) {
            int most = 0;
            for (int age = 1; age < 40; age++) {
                Vector3f hand = pose(gesture, age, 0, SPEAKS).hand(false).sub(pose(Gesture.STAND, age, 0, SPEAKS).hand(false));
                Vector3f other = pose(gesture, age, 0, SPEAKS).hand(true).sub(pose(Gesture.STAND, age, 0, SPEAKS).hand(true));
                most = Math.max(most, (int) Math.max(hand.length(), other.length()));
                for (boolean left : new boolean[] {false, true}) {
                    assertTrue(pose(gesture, age, 0, SILENT).hand(left).distance(pose(Gesture.STAND, age, 0, SILENT).hand(left)) < 0.01,
                            gesture + " without words at " + age);
                }
            }
            assertTrue(most >= 4, gesture + " is hardly seen: " + most);
            Beat shown = new Beat(0, 40, 0, true);
            assertTrue(pose(gesture, 40, 0, shown).hand(true).distance(pose(Gesture.STAND, 40, 0, shown).hand(true)) > 1
                    || pose(gesture, 40, 0, shown).hand(false).distance(pose(Gesture.STAND, 40, 0, shown).hand(false)) > 1, gesture + " when it is only looked at");
        }
        assertTrue(pose(Gesture.CROSSED, 60, 0, SILENT).hand(true).distance(pose(Gesture.STAND, 60, 0, SILENT).hand(true)) > 4, "crossed arms stay crossed");
    }

    /** He sweeps whatever phrase it is in which he begins. */
    @Test
    void everyPhraseMayBeginAGesture() {
        for (int phrase = 0; phrase < 6; phrase++) {
            float across = 0;
            float away = 0;
            for (int age = 1; age < 20; age++) {
                float x = pose(Gesture.REFUSE, age, 0, new Beat(phrase, age - 1, 1, false)).hand(false).x;
                across = Math.max(across, x);
                away = Math.min(away, x);
            }
            assertTrue(across > 4 && away < -4, "phrase " + phrase + ": from " + across + " to " + away);
        }
    }
}
