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

    /** What the client draws of an item model with these flags: the models and where they are moved to. */
    private static void drawn(JsonObject model, boolean[] flags, List<JsonObject> to) {
        switch (model.get("type").getAsString()) {
            case "minecraft:composite" -> model.getAsJsonArray("models").forEach(each -> drawn(each.getAsJsonObject(), flags, to));
            case "minecraft:condition" -> drawn(model.getAsJsonObject(flags[model.get("index").getAsInt()] ? "on_true" : "on_false"), flags, to);
            case "minecraft:model" -> to.add(model);
            default -> assertEquals("minecraft:empty", model.get("type").getAsString());
        }
    }

    /** Every pixel there is on the skin is drawn once and in its color, and no hole is filled. */
    @Test
    void upperLayerIsAsOnTheSkin() throws Exception {
        SkinCanvas canvas = new SkinCanvas(Files.readString(ASSETS.resolve("skin_map.json")));
        List<String> limbs = new ArrayList<>(Part.USUAL.stream().map(Part::model).toList());
        limbs.addAll(List.of("wide/right_arm", "wide/left_arm", "wide/right_forearm", "wide/left_forearm"));
        java.util.Random random = new java.util.Random(4);
        for (double full : new double[] {0, 0.03, 0.5, 0.97, 1}) {
            BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            for (int i = 0; i < 64 * 64; i++) {
                skin.setRGB(i % 64, i / 64, random.nextDouble() < full ? 0xFF000000 | i : 0);
            }
            for (String limb : limbs) {
                JsonObject entry = json("skin_map.json").getAsJsonObject(limb);
                int[] base = entry.getAsJsonArray("base").asList().stream().mapToInt(JsonElement::getAsInt).toArray();
                int[] upper = entry.getAsJsonArray("upper").asList().stream().mapToInt(JsonElement::getAsInt).toArray();
                SkinCanvas.Paint paint = canvas.paint(skin, limb);
                List<JsonObject> models = new ArrayList<>();
                drawn(json("items/npc/any/" + limb + ".json").getAsJsonObject("model"), paint.flags(), models);
                List<Integer> seen = new ArrayList<>();
                java.util.Set<String> places = new java.util.HashSet<>();
                int dots = 0;
                for (JsonObject model : models) {
                    JsonArray tints = model.getAsJsonArray("tints");
                    JsonArray elements = json(model.get("model").getAsString().replace("oculus:", "models/") + ".json").getAsJsonArray("elements");
                    assertEquals(tints.size(), elements.size(), limb);
                    JsonArray moved = model.has("transformation") ? model.getAsJsonObject("transformation").getAsJsonArray("translation") : null;
                    for (JsonElement each : elements) {
                        JsonObject dot = each.getAsJsonObject();
                        var face = dot.getAsJsonObject("faces").entrySet().iterator().next();
                        StringBuilder place = new StringBuilder(face.getKey());
                        for (int axis = 0; axis < 3; axis++) {
                            place.append(' ').append(Math.round(20 * (dot.getAsJsonArray("from").get(axis).getAsDouble()
                                    + (moved == null ? 0 : 16 * moved.get(axis).getAsDouble()))));
                        }
                        assertTrue(places.add(place.toString()), limb + ": two pixels at " + place);
                        seen.add(tints.get(face.getValue().getAsJsonObject().get("tintindex").getAsInt()).getAsJsonObject().get("index").getAsInt());
                        dots++;
                    }
                }
                List<Integer> wanted = new ArrayList<>();
                for (int i = 0; i < base.length + upper.length / 2; i++) {
                    int pixel = i < base.length ? base[i] : upper[2 * (i - base.length)];
                    if (i < base.length || skin.getRGB(pixel % 64, pixel / 64) != 0) {
                        wanted.add(i);
                        assertEquals(skin.getRGB(pixel % 64, pixel / 64) & 0xFFFFFF, paint.colors()[i]);
                    }
                }
                assertEquals(wanted, seen.stream().sorted().toList(), limb + " " + full);
                assertEquals(wanted.size(), dots);
            }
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
    void aSinglePixelIsDrawnAlone() throws Exception {
        SkinCanvas.Paint paint = new SkinCanvas(Files.readString(ASSETS.resolve("skin_map.json"))).paint(skin(), "head");
        List<JsonObject> models = new ArrayList<>();
        drawn(json("items/npc/any/head.json").getAsJsonObject("model"), paint.flags(), models);
        assertEquals(2, models.size());
        assertEquals("oculus:item/npc/any/head_north_1x1", models.getLast().get("model").getAsString());
        assertEquals(0xABCDEF, paint.colors()[models.getLast().getAsJsonArray("tints").get(0).getAsJsonObject().get("index").getAsInt()]);
    }

    private static final float PIXEL = Build.MERCHANT.scale / 16;

    /** A place on one of his parts, in pixels. */
    private static Vector3f on(java.util.Map<Part, NpcPose.Placed> parts, Part part, float x, float y, float z) {
        NpcPose.Placed placed = parts.get(part);
        return placed.turn().transform(new Vector3f(x, y, z)).add(new Vector3f(placed.at()).div(PIXEL));
    }

    private static MerchantPose merchant(double kneels, int ticks) {
        MerchantPose pose = new MerchantPose(5);
        for (int i = 0; i < ticks; i++) {
            pose.tick(Gesture.STAND, i, true, 0, 0, kneels);
        }
        return pose;
    }

    /** 12.6 pixels are the tips of his horns above the neck, see tools/Merchant.java. */
    @Test
    void merchantIsFourBlocksHigh() {
        assertEquals(4, on(merchant(0, 60).place(0), Part.HEAD, 0, 12.6f, 0).y * PIXEL, 0.12);
        double eyes = on(merchant(0, 60).place(0), Part.HEAD, 0, 3.4f, 0).y * PIXEL;
        assertEquals(Build.MERCHANT.eyes, eyes, 0.12);
        double low = on(merchant(1, 60).place(0), Part.HEAD, 0, 3.4f, 0).y * PIXEL;
        assertEquals(Build.MERCHANT.talking, low, 0.12);
        assertTrue(low > 1.9, "still above the player");
    }

    /** Whatever he does: joints stay together, claws on the ground, the right fist on the wood, and nothing jumps. */
    @Test
    void merchantHoldsHisCrookAndStandsOnTheGround() {
        for (Gesture gesture : Gesture.values()) {
            for (int kneels = 0; kneels < 2; kneels++) {
                MerchantPose pose = merchant(kneels, 60);
                java.util.Map<Part, NpcPose.Placed> before = pose.place(0);
                for (int age = 0; age < 130; age++) {
                    boolean over = gesture.ticks > 0 && age >= gesture.ticks;
                    pose.tick(over ? Gesture.STAND : gesture, over ? age - gesture.ticks : age, true, 20, 10, kneels);
                    java.util.Map<Part, NpcPose.Placed> now = pose.place(0);
                    String when = gesture + " " + kneels + " " + age;
                    assertEquals(Part.MERCHANT.size(), now.size());
                    for (Part part : Part.MERCHANT) {
                        assertTrue(now.get(part).at().isFinite() && now.get(part).turn().isFinite(), when + " " + part);
                        assertTrue(now.get(part).at().distance(before.get(part).at()) < (gesture == Gesture.KNOCK ? 0.7 : gesture == Gesture.STRIKE ? 3 : gesture == Gesture.TOSS ? 0.8 : 0.45), when + " jumps: " + part + now.get(part).at().distance(before.get(part).at()));
                        assertTrue(now.get(part).at().y > -0.02, when + " under the ground: " + part);
                    }
                    before = now;
                    for (boolean right : new boolean[] {true, false}) {
                        String side = right ? "RIGHT_" : "LEFT_";
                        assertEquals(0, on(now, Part.valueOf(side + "ARM"), 0, -9, 0).distance(on(now, Part.valueOf(side + "FOREARM"), 0, 0, 0)), 0.01, when);
                        assertEquals(0, on(now, Part.valueOf(side + "FOREARM"), 0, -10, 0).distance(on(now, Part.valueOf(side + "FIST"), 0, 0, 0)), 0.01, when);
                        assertEquals(0, on(now, Part.valueOf(side + "LEG"), 0, -12, 0).distance(on(now, Part.valueOf(side + "SHIN"), 0, 0, 0)), 0.01, when);
                        assertEquals(0, on(now, Part.valueOf(side + "SHIN"), 0, -11, 0).distance(on(now, Part.valueOf(side + "FOOT"), 0, 0, 0)), 0.01, when);
                        assertTrue(on(now, Part.valueOf(side + "FOOT"), 0, 0, 0).y < 5.2, when + " flies");
                    }
                    Vector3f fist = on(now, Part.RIGHT_FIST, 0, 0, 0);
                    Vector3f foot = on(now, Part.CROOK, 0, 0, 0);
                    Vector3f up = now.get(Part.CROOK).turn().transform(new Vector3f(0, 1, 0));
                    Vector3f away = fist.sub(foot);
                    assertTrue(away.sub(up.mul(away.dot(up))).length() < 0.6, when + " the crook has left his hand");
                }
            }
        }
    }

    /** Left alone he is never still for long, and can be heard. */
    @Test
    void merchantIsAlive() {
        MerchantPose pose = new MerchantPose(3);
        java.util.Set<MerchantPose.Cue> heard = java.util.EnumSet.noneOf(MerchantPose.Cue.class);
        float most = 0;
        for (int second = 0; second < 60; second++) {
            NpcPose.Placed head = pose.place(0).get(Part.HEAD);
            for (int i = 0; i < 20; i++) {
                pose.tick(Gesture.STAND, 0, false, 0, 0, 0);
            }
            assertTrue(pose.place(0).get(Part.HEAD).at().distance(head.at()) > 0.0005, "stands like a doll");
            most = Math.max(most, new org.joml.Quaternionf(head.turn()).difference(pose.place(0).get(Part.HEAD).turn()).angle());
            heard.addAll(pose.heard());
        }
        assertTrue(most > 1, "looks around");
        assertTrue(heard.containsAll(List.of(MerchantPose.Cue.STEP, MerchantPose.Cue.BREATH, MerchantPose.Cue.RUFFLE)), heard.toString());
        assertEquals(java.util.Arrays.stream(MerchantPose.Cue.values()).map(cue -> cue.name().toLowerCase()).collect(java.util.stream.Collectors.toSet()),
                java.util.Set.copyOf(derti.oculus.config.NpcSettings.MERCHANT));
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
        assertEquals(List.of("Кто ты?", "Что ты продаёшь?", "Ты опасен?", NpcCard.ABOUT_OTHERS, "Уйти"), start.answers().stream().map(NpcCard.Answer::text).toList());
        assertEquals(List.of(NpcCard.ABOUT_GERBI, NpcCard.ABOUT_MECHANIC, NpcCard.ABOUT_AMELIE, "Назад"),
                card.topic(NpcCard.OTHERS).answers().stream().map(NpcCard.Answer::text).toList());
        card.topics().values().stream().flatMap(topic -> topic.answers().stream()).forEach(answer -> answer.reply().forEach(line -> {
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
