package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import derti.oculus.applications.npc.NpcPose.Build;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Skins without another pack, and the merchant. */
class SkinCanvasTest {

    private static final Path ASSETS = Path.of("resourcepack/assets/oculus");

    private static JsonObject json(String path) throws Exception {
        return JsonParser.parseString(Files.readString(ASSETS.resolve(path))).getAsJsonObject();
    }

    /** Every pixel has a color of its own; the upper layer is there only on the front of the head. */
    private static BufferedImage skin() {
        BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 64 * 64; i++) {
            skin.setRGB(i % 64, i / 64, 0xFF000000 | i);
        }
        for (int y = 0; y < 16; y++) {
            for (int x = 32; x < 64; x++) {
                skin.setRGB(x, y, 0);
            }
        }
        skin.setRGB(40, 8, 0xFFABCDEF); // upper left corner of the front
        return skin;
    }

    @Test
    void colorsFitTheModels() throws Exception {
        SkinCanvas canvas = new SkinCanvas(Files.readString(ASSETS.resolve("skin_map.json")));
        List<String> limbs = new ArrayList<>(Part.USUAL.stream().map(Part::model).toList());
        limbs.addAll(List.of("wide/right_arm", "wide/left_arm", "wide/right_forearm", "wide/left_forearm"));
        for (String limb : limbs) {
            SkinCanvas.Paint paint = canvas.paint(skin(), limb);
            JsonArray models = json("items/npc/any/" + limb + ".json").getAsJsonObject("model").getAsJsonArray("models");
            assertEquals(models.size() - 1, paint.flags().length, limb);
            int next = 0;
            for (JsonElement each : models) {
                JsonObject model = each.getAsJsonObject();
                model = model.has("on_true") ? model.getAsJsonObject("on_true") : model;
                JsonArray tints = model.getAsJsonArray("tints");
                for (JsonElement tint : tints) {
                    assertEquals(next++, tint.getAsJsonObject().get("index").getAsInt(), limb);
                }
                String file = model.get("model").getAsString().replace("oculus:", "models/") + ".json";
                assertEquals(tints.size(), json(file).getAsJsonArray("elements").size(), file);
            }
            assertEquals(next, paint.colors().length, limb);
        }
    }

    /** The same place of the body has the same pixel as on the mechanic, whose picture the client puts there itself. */
    @Test
    void pixelsLieWhereTheGamePutsThem() throws Exception {
        SkinCanvas canvas = new SkinCanvas(Files.readString(ASSETS.resolve("skin_map.json")));
        int[] colors = canvas.paint(skin(), "head").colors();
        boolean found = false;
        for (JsonElement each : json("models/item/npc/any/head.json").getAsJsonArray("elements")) {
            JsonObject dot = each.getAsJsonObject();
            JsonObject face = dot.getAsJsonObject("faces").getAsJsonObject("north");
            JsonArray to = dot.getAsJsonArray("to");
            if (face != null && to.get(0).getAsDouble() == 12 && to.get(1).getAsDouble() == 16) { // from the front it is on the left
                assertEquals(8 * 64 + 8, colors[face.get("tintindex").getAsInt()]);
                found = true;
            }
        }
        assertTrue(found);
    }

    @Test
    void emptyTilesAreLeftOut() throws Exception {
        SkinCanvas.Paint paint = new SkinCanvas(Files.readString(ASSETS.resolve("skin_map.json"))).paint(skin(), "head");
        int shown = 0;
        for (boolean flag : paint.flags()) {
            shown += flag ? 1 : 0;
        }
        assertEquals(1, shown);
        assertTrue(java.util.Arrays.stream(paint.colors()).anyMatch(color -> color == 0xABCDEF));
        assertTrue(java.util.Arrays.stream(paint.colors()).filter(color -> color == 8 * 64 + 9).count() == 2, "a hole has the color under it");
    }

    @Test
    void merchantKneelsOnTheGround() {
        NpcPose pose = new NpcPose(Build.MERCHANT);
        for (Gesture gesture : Gesture.values()) {
            for (int i = 0; i < 40; i++) {
                pose.approach(NpcPose.of(gesture, 20, 20, 0, 0));
            }
            NpcPose kneels = pose.kneeling(1, false);
            float pixel = Build.MERCHANT.scale / 16;
            Vector3f sole = kneels.place(Part.LEFT_SHIN, 0).turn().transform(new Vector3f(0, -10 * pixel, 0)).add(kneels.place(Part.LEFT_SHIN, 0).at());
            assertEquals(0, sole.y, 0.02, gesture + ": the foot in front of him");
            assertEquals(1.1 * pixel, kneels.place(Part.RIGHT_SHIN, 0).at().y, 0.02, gesture + ": the knee");
            assertTrue(kneels.place(Part.HEAD, 0).at().y < pose.place(Part.HEAD, 0).at().y - 0.3, gesture + ": lower than he stands");
            assertTrue(kneels.place(Part.HEAD, 0).at().z > 0.1, gesture + ": bent to the player");
        }
    }

    /** 12.6 pixels are the tips of his horns above the neck, see tools/Merchant.java. */
    @Test
    void merchantIsFourBlocksHigh() {
        float pixel = Build.MERCHANT.scale / 16;
        NpcPose stands = NpcPose.of(Gesture.STAND, 0, 0, 0, 0);
        NpcPose pose = new NpcPose(Build.MERCHANT);
        for (int i = 0; i < 60; i++) {
            pose.approach(stands);
        }
        assertEquals(4, pose.place(Part.HEAD, 0).at().y + 12.6 * pixel, 0.03);
        assertTrue(pose.kneeling(1, true).place(Part.HEAD, 0).at().y > 1.9, "still above the player");
    }

    /** His arms are longer, but no joint may come apart. */
    @Test
    void merchantsHandsStayOnHisArms() {
        for (Gesture gesture : Gesture.values()) {
            NpcPose pose = new NpcPose(Build.MERCHANT);
            for (int age = 0; age < 120; age++) {
                pose.approach(NpcPose.of(gesture, age, age, 0, 0));
                for (boolean right : new boolean[] {true, false}) {
                    NpcPose.Placed upper = pose.place(right ? Part.RIGHT_ARM : Part.LEFT_ARM, 0);
                    NpcPose.Placed fore = pose.place(right ? Part.RIGHT_FOREARM : Part.LEFT_FOREARM, 0);
                    assertTrue(fore.at().isFinite() && fore.turn().isFinite(), gesture + " " + age);
                    Vector3f elbow = upper.turn().transform(new Vector3f(0, -9 * Build.MERCHANT.scale / 16, 0)).add(upper.at());
                    assertEquals(0, elbow.distance(fore.at()), 0.001, gesture + " " + age);
                }
            }
        }
    }

    @Test
    void humansDoSomethingLikeTheGesturesOfTheMerchant() {
        for (Gesture gesture : Gesture.values()) {
            assertEquals(gesture, gesture.by(Build.MERCHANT));
            assertEquals(null, gesture.by(Build.HUMAN).human, gesture.name());
        }
    }

    @Test
    void merchantHasSomethingToSay() {
        NpcCard card = NpcCard.merchant();
        assertTrue(card.speaks() && !card.mechanic() && card.look() != null && card.look().merchant());
        NpcCard.Topic start = card.topic(NpcCard.START);
        assertEquals(List.of("Кто ты?", "Что ты продаёшь?", "Ты опасен?", "Уйти"), start.answers().stream().map(NpcCard.Answer::text).toList());
        start.answers().forEach(answer -> answer.reply().forEach(line -> {
            assertTrue(Catalog.GESTURES.containsKey(line.emotion()), line.emotion());
            String said = Markup.parse(line.text()).text();
            assertFalse(said.contains("["), line.text());
            assertTrue(derti.oculus.config.Text.wrap(said, card.style().letters).size() <= card.style().rows, said);
        }));
        assertEquals(TalkStyle.GRIM, card.style());
        java.util.Map<String, Object> file = new java.util.LinkedHashMap<>();
        card.write(file);
        assertEquals(card, NpcCard.read(file));
    }
}
