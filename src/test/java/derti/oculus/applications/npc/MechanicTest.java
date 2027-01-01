package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.MechanicFace.Beat;
import derti.oculus.applications.npc.MechanicFace.Mouth;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** How the mechanic moves and talks: joints with weight, hands that follow his words, and a mouth only while he speaks. */
class MechanicTest {

    private static final Path PACK = Path.of("resourcepack/assets/oculus");
    private static final String WORDS = "Честно, я почти ничего не знаю об этом. Он всё время молчит, а я что, нянька ему? Ладно, потом разберёмся.";
    private static final Beat SPEAKS = new Beat(0, 40, 1, false);
    private static final Beat SILENT = new Beat(0, 200, 0, false);

    /** One tick of a line that is written with the usual speed. @return letters said so far */
    private static double say(MechanicFace face, String text, double said) {
        face.tick();
        double now = Math.min(text.length(), said + 1.6);
        face.utter(text, (int) said, (int) now);
        return now;
    }

    @Test
    void mouthIsOnlyThereWhileHeSpeaks() {
        MechanicFace face = new MechanicFace(new Random(1));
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
        int since = MechanicFace.SHAPE;
        int opened = -MechanicFace.CALM;
        for (int i = 1; i < shapes.size(); i++) {
            since++;
            if (shapes.get(i) != shapes.get(i - 1)) {
                assertTrue(since >= MechanicFace.SHAPE, "flickers at " + i);
                since = 0;
                if (shapes.get(i) == Mouth.OPEN) {
                    assertTrue(i - opened >= MechanicFace.CALM, "shouts at " + i);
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
        assertEquals(Mouth.OPEN, MechanicFace.shape("ма"));
        assertEquals(Mouth.HALF, MechanicFace.shape("то "));
        assertEquals(Mouth.WIDE, MechanicFace.shape("ни"));
        assertEquals(Mouth.SMALL, MechanicFace.shape("ну"));
        assertEquals(Mouth.SHUT, MechanicFace.shape("мб"));
        assertEquals(Mouth.SMALL, MechanicFace.shape("стр"));
        assertEquals(Mouth.SHUT, MechanicFace.shape(", "));
    }

    @Test
    void wholeLineAtOnceIsNotSpoken() {
        MechanicFace face = new MechanicFace(new Random(1));
        double said = say(face, WORDS, say(face, WORDS, say(face, WORDS, 0)));
        face.tick();
        face.utter(WORDS, (int) said, WORDS.length());
        assertEquals(Mouth.SHUT, face.mouth());
    }

    @Test
    void phrasesBeginAfterStopsAndQuestionsRaiseTheBrow() {
        MechanicFace face = new MechanicFace(new Random(1));
        int before = face.beat().number();
        int brows = 0;
        for (double said = 0; said < WORDS.length(); ) {
            said = say(face, WORDS, said);
            boolean brow = face.model(false, false).startsWith("face_brow");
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
        for (String eyes : List.of("look", "blink", "brow")) {
            for (Mouth mouth : Mouth.values()) {
                String model = MechanicFace.model(eyes, mouth);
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
                            assertTrue(y >= 6 ? mouth != Mouth.SHUT && x >= 3 && x <= 5 : x == 5 || x == 6, model + " at " + x + " " + y);
                        }
                    }
                }
                assertTrue(changed > 0 && changed <= 8, model + ": " + changed);
                faces++;
            }
        }
        assertEquals(14, faces);
    }

    private static NpcPose pose(Gesture gesture, int age, double time, Beat beat) {
        return MechanicPose.of(gesture, age, time, 0, 0, beat);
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
        Motion motion = new Motion();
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

    @Test
    void armsPullBackBeforeTheyGo() {
        NpcPose now = new NpcPose();
        Motion motion = new Motion();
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

    /** A whole conversation with every gesture: nothing jumps, his soles stay where they are, elbows do not break. */
    @Test
    void conversationIsSmoothAndFeetStay() {
        List<Gesture> gestures = List.of(Gesture.TALK, Gesture.OPEN, Gesture.SHRUG, Gesture.CROSSED, Gesture.POINT, Gesture.REFUSE, Gesture.PEER,
                Gesture.CONFIDE, Gesture.CHEST, Gesture.THINK, Gesture.LAUGH, Gesture.HUSH, Gesture.NERVOUS, Gesture.STAND);
        NpcPose now = new NpcPose();
        Motion motion = new Motion();
        MechanicFace face = new MechanicFace(new Random(2));
        Random random = new Random(3);
        double time = 0;
        for (int i = 0; i < 200; i++) {
            motion.follow(now, pose(Gesture.STAND, i, time++, SILENT));
        }
        Vector3f[] stood = {sole(now, false), sole(now, true)};
        for (int line = 0; line < 120; line++) {
            Gesture gesture = gestures.get(random.nextInt(gestures.size()));
            if (MechanicPose.WINDS.contains(gesture)) {
                motion.wind(now);
            }
            double said = 0;
            int ticks = random.nextInt(8, 140);
            for (int age = 1; age <= ticks; age++) {
                said = say(face, WORDS, said);
                NpcPose before = now.walking(0, 0, 1, false);
                motion.follow(now, pose(gesture, age, time++, face.beat()));
                for (Part part : Part.USUAL) {
                    for (int axis = 0; axis < 3; axis++) {
                        float turned = Math.abs(now.of(part)[axis] - before.of(part)[axis]);
                        assertTrue(turned < Motion.FASTEST + 0.01, part + " jumps by " + turned + " in " + gesture + " at " + age);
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
