import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Broker, who takes implants out of heads and belongs to nobody, after three pictures the user has chosen: a tired
 * man with dark curls under a headband, wrapped in a heavy woven shawl up to his mouth. The shawl has a border with
 * triangles and a fringe, hangs to a point before him and covers his left arm; below it there are a linen shirt, a sash,
 * wide trousers and old boots. No steel and nothing that shines but one ring in his ear.
 *
 * <p>Few big pieces. Muted colors, folds as uneven stripes, two layers. The cloth is woven by numbers, see
 * {@link #cloth}, and every piece of it gets its own place on one picture.
 */
final class Broker {

    private static final String SKIN = "broker";
    private static final String GEAR = "broker_gear";
    private static final String CLOAK = "broker_cloak";
    private static final int CLOAK_SIZE = 128;

    // from dark to light
    private static final int[] WOOL = {0x2F1E1D, 0x422A25, 0x57382C, 0x6B4735, 0x80583F, 0x946A4B};
    /** For its big pieces. */
    private static final int[] CALM = {WOOL[1], WOOL[2], WOOL[3]};
    private static final int[] BAND = {0x33363C, 0x3F444A};
    private static final int[] OCHRE = {0x6E4D2C, 0x96703E, 0xB08750};
    private static final int THREAD = 0xA58F6C;
    private static final int[] HAIR = {0x15131C, 0x1F1C28, 0x2B2836, 0x393646, 0x4B4858};
    private static final int[] FACE = {0x3B2420, 0x52332A, 0x684334, 0x7D5440};
    private static final int BROWS = 0x271A1C;
    private static final int[] LINEN = {0x85735F, 0xA39078, 0xC0AD8F, 0xD6C7A8};
    private static final int[] SASH = {0x38171C, 0x4F2024, 0x692C2C, 0x823C35};
    private static final int[] PANTS = {0x1B1B24, 0x262731, 0x32333F, 0x40414D};
    private static final int[] LEATHER = {0x1F1613, 0x30211B, 0x433025, 0x553E2F, 0x6B503D};
    private static final int[] STEEL = {0x262D44, 0x3B4862, 0x56697F, 0x7690A0, 0x9DB5BA, 0xCBD9D6};

    private static final BufferedImage WOVEN = new BufferedImage(CLOAK_SIZE, CLOAK_SIZE, BufferedImage.TYPE_INT_ARGB);
    /** Where the next piece of cloth goes. */
    private static int nextX;
    private static int nextY;
    private static int rowHeight;
    private static int pieces;

    private Broker() {
    }

    static void write() throws IOException {
        PackGenerator.image("assets/oculus/textures/item/npc/" + SKIN + ".png", skin());
        PackGenerator.image("assets/oculus/textures/item/npc/" + GEAR + ".png", gear());
        heads(curls());
        save("body", Npc.box(4, 8, 6, 8, 12, 4, 16, 16, 0), Npc.box(4, 8, 6, 8, 12, 4, 16, 32, 0.25), torso());
        save("right_arm", Npc.limb(7, 4, 4, 6, 40, 16, 0, 0), Npc.limb(7, 4, 4, 6, 40, 32, 0, 0.27), cape(false));
        save("right_forearm", Npc.limb(7, 2, 4, 8, 40, 16, 4, 0), Npc.limb(7, 2, 4, 8, 40, 32, 4, 0.27), List.of());
        save("left_arm", Npc.limb(5, 4, 4, 6, 32, 48, 0, 0), Npc.limb(5, 4, 4, 6, 48, 48, 0, 0.27), cape(true));
        save("left_forearm", Npc.limb(5, 2, 4, 8, 32, 48, 4, 0), Npc.limb(5, 2, 4, 8, 48, 48, 4, 0.27), List.of());
        save("right_leg", Npc.limb(6, 2, 4, 6, 0, 16, 0, 0), Npc.limb(6, 2, 4, 6, 0, 32, 0, 0.45), List.of());
        save("right_shin", Npc.limb(6, 2, 4, 8, 0, 16, 4, 0), Npc.limb(6, 2, 4, 8, 0, 32, 4, 0.4), List.of());
        save("left_leg", Npc.limb(6, 2, 4, 6, 16, 48, 0, 0), Npc.limb(6, 2, 4, 6, 0, 48, 0, 0.44), List.of());
        save("left_shin", Npc.limb(6, 2, 4, 8, 16, 48, 4, 0), Npc.limb(6, 2, 4, 8, 0, 48, 4, 0.39), List.of());
        implant();
        marks();
        PackGenerator.image("assets/oculus/textures/item/npc/" + CLOAK + ".png", WOVEN);
    }

    /** The fold of the shawl over his mouth, for every shape of it, see Mimic.java: lower edge, upper edge, how far it stands off, how wide. */
    private static final Map<String, double[]> FOLDS = new LinkedHashMap<>();

    static {
        FOLDS.put("shut", new double[] {7.2, 9.95, 2.9, 4.7});
        FOLDS.put("small", new double[] {7.2, 9.8, 2.6, 4.6});
        FOLDS.put("half", new double[] {7, 9.6, 2.45, 4.65});
        FOLDS.put("wide", new double[] {7.1, 9.75, 2.7, 4.95});
        FOLDS.put("open", new double[] {6.4, 9, 2.2, 4.7});
    }

    /**
     * His mouth is under the shawl, so the cloth over it moves when he speaks; the eyes and the brows above it are all
     * that is seen of his face, and they have to say the rest.
     */
    private static void heads(List<String> curls) throws IOException {
        int[] cloth = place(10, 3);
        cloth(WOVEN, cloth[0], cloth[1], 10, 3, WOOL, false, 0.72, 9001);
        for (int x = 0; x < 10; x++) { // its hem, so that one sees it move
            set(WOVEN, cloth[0] + x, cloth[1], x % 3 == 1 ? THREAD : OCHRE[0]);
        }
        String upper = Npc.box(4, 8, 4, 8, 8, 8, 32, 0, 0.5) + ",\n" + String.join(",\n", curls);
        for (String eyes : EYES) {
            BufferedImage face = Npc.face(skin());
            eyes(face, eyes);
            PackGenerator.image("assets/oculus/textures/item/npc/face/broker_" + eyes + ".png", face);
        }
        for (Map.Entry<String, double[]> fold : FOLDS.entrySet()) {
            double[] at = fold.getValue();
            List<String> mask = new ArrayList<>();
            sides(mask, 8 - at[3], at[0], at[2], 8 + at[3], at[1], 7.5, cloth[0], cloth[1], 10, 3, 3, false, false, "");
            String head = ",\n" + upper + ",\n" + mask.getFirst();
            if (fold.getKey().equals("shut")) {
                model("head", Npc.box(4, 8, 4, 8, 8, 8, 0, 0, 0) + head);
            }
            model("talk_" + fold.getKey(), "\"face\": \"oculus:item/npc/face/broker_look\", ", Npc.faced(Npc.box(4, 8, 4, 8, 8, 8, 0, 0, 0)) + head);
            for (String eyes : EYES) {
                String name = "face_" + eyes + "_" + fold.getKey();
                if (name.equals("face_look_shut")) {
                    continue; // that is the head itself
                }
                PackGenerator.write("assets/oculus/models/item/npc/broker/" + name + ".json", """
                        {
                          "parent": "oculus:item/npc/broker/talk_%s",
                          "textures": { "face": "oculus:item/npc/face/broker_%s" }
                        }
                        """.formatted(fold.getKey(), eyes));
                item(name);
            }
        }
    }

    private static final List<String> EYES = List.of("look", "blink", "brow", "cross", "left", "right");

    /** Left and right are his own. */
    private static void eyes(BufferedImage face, String eyes) {
        int brow = 0xFF000000 | BROWS;
        int skin = 0xFF000000 | FACE[1];
        int white = 0xFFB9B2A2;
        int green = 0xFF2A3A3C;
        switch (eyes) {
            case "blink" -> Npc.dots(face, skin, 1, 5, 2, 5, 5, 5, 6, 5);
            case "brow" -> {
                Npc.dots(face, brow, 1, 3, 2, 3, 5, 3, 6, 3);
                Npc.dots(face, skin, 1, 4, 2, 4, 5, 4, 6, 4);
            }
            case "cross" -> { // only the inner ends of the brows come down; if they met, they would be one. The eyes are narrow
                Npc.dots(face, brow, 1, 3, 6, 3);
                Npc.dots(face, skin, 1, 4, 6, 4);
                Npc.dots(face, 0xFF8C8475, 1, 5, 6, 5);
            }
            case "left" -> {
                Npc.dots(face, white, 1, 5, 5, 5);
                Npc.dots(face, green, 2, 5, 6, 5);
            }
            case "right" -> {
                Npc.dots(face, green, 1, 5, 5, 5);
                Npc.dots(face, white, 2, 5, 6, 5);
            }
            default -> { }
        }
    }

    // ── what is more than a skin ─────────────────────────────────

    /** Curls that stand off: over the forehead, beside the face and down to the shoulders; the ends of the headband; a ring in the left ear. */
    private static List<String> curls() {
        List<String> all = new ArrayList<>();
        // Above the band: uneven tufts.
        double[][] tufts = {{3.3, 15.1, 3.2, 3.4, 1.1, 4}, {6.3, 15.2, 2.9, 3.4, 1.7, 3.8}, {9.3, 15.1, 3.3, 3.4, 1.2, 4}, {4.3, 15.4, 6.4, 3.6, 2, 3.6}, {7.6, 15.4, 6.2, 4.2, 1.5, 4},
                {3.4, 15.1, 9.6, 4, 1.3, 3.2}, {7.2, 15.2, 9.8, 3.2, 1.9, 2.9}, {10, 15.1, 9.3, 2.7, 1.1, 3.2}};
        for (double[] tuft : tufts) {
            cloth(all, tuft[0], tuft[1], tuft[2], tuft[0] + tuft[3], tuft[1] + tuft[4], tuft[2] + tuft[5], HAIR, pieces % 2 == 0 ? 0.64 : 0.46, true, "");
        }
        // Below it, over the forehead: longer on his right.
        // None of them over the brows, they have something to say.
        cloth(all, 10.9, 11.3, 2.8, 12.7, 14, 3.5, HAIR, 0.5, true, tilt(11, 14, 3, 0, 6));
        cloth(all, 8.3, 13, 2.6, 10.3, 14, 3.4, HAIR, 0.7, true, tilt(9, 14, 3, 0, 9));
        cloth(all, 5.9, 12.9, 2.8, 7.6, 14, 3.5, HAIR, 0.5, true, tilt(7, 14, 3, 0, -10));
        cloth(all, 3.4, 11.2, 2.8, 4.9, 14, 3.5, HAIR, 0.66, true, tilt(5, 14, 3, 0, -8));
        // Beside the face and behind: locks of different length. From the front to the back: z, depth, lower end, outwards.
        double[][] locks = {{3.8, 2.2, 9.2, 5}, {5.9, 2, 6.6, 9}, {7.8, 2.2, 8, 6}, {9.9, 2.4, 5.8, 10}};
        for (boolean left : new boolean[] {false, true}) {
            for (double[] lock : locks) {
                double x = left ? 2.8 : 12.2;
                double low = lock[2] + (left ? 1 : 0);
                cloth(all, x, low, lock[0], x + 1, 14.1, lock[0] + lock[1], HAIR, pieces % 2 == 0 ? 0.66 : 0.46, true, tilt(x + 0.5, 14, 8, 0, left ? -lock[3] : lock[3]));
            }
        }
        double[][] behind = {{3.4, 7.2, 2.4, -6}, {5.6, 5.4, 2.4, -3}, {7.9, 6.6, 2.2, 2}, {10, 5, 2.6, 6}};
        for (double[] lock : behind) {
            cloth(all, lock[0], lock[1], 12.3, lock[0] + lock[2], 14.1, 13.3, HAIR, pieces % 2 == 0 ? 0.66 : 0.46, true, tilt(lock[0] + 1, 14, 12.6, -8, lock[3]));
        }
        cloth(all, 9.4, 8.6, 13.4, 10.7, 13.4, 14, SASH, 0.6, true, tilt(10, 13, 13, -9, -9));
        cloth(all, 7.7, 9.4, 13.4, 8.9, 13.4, 14, SASH, 0.5, true, tilt(8, 13, 13, -7, 8));
        box(all, "gold", 1.9, 8, 4.6, 2.5, 9.5, 5.8);
        return all;
    }

    /** The shawl: a thick roll up to the mouth, a point before him and a longer one behind, and a loose end over the left shoulder; below it the sash. */
    private static List<String> torso() {
        List<String> all = new ArrayList<>();
        // The roll around the neck; the second one lies askew below it.
        cloth(all, 3, 18, 1.8, 13, 20.6, 3.1, WOOL, 0.5, false, tilt(8, 20, 3, 0, -3));
        cloth(all, 1.9, 18.6, 2.6, 3.1, 21.6, 13, WOOL, 0.55, false, "");
        cloth(all, 12.9, 18.6, 2.6, 14.1, 22, 13, WOOL, 0.55, false, "");
        cloth(all, 2.6, 18.6, 12.6, 13.4, 21.7, 13.8, WOOL, 0.55, false, "");
        cloth(all, 1.8, 17, 2.4, 14.2, 19.4, 5, WOOL, 0.5, false, tilt(8, 18, 4, 0, -8));
        cloth(all, 1.2, 17.4, 4.4, 14.8, 19.8, 12.6, WOOL, 0.6, false, "");
        // Two corners of a big square, one before him, one behind.
        shawl(all, 3, 8.6, 3.9, 13, 18.6, 4.7, 3, false, tilt(8, 13.6, 4.3, 0, 45));
        shawl(all, 2, 6.6, 11.3, 14, 18.6, 12, 3, true, tilt(8, 12.6, 11.6, 0, 45));
        // The loose end.
        shawl(all, 0.6, 2.4, 12, 6.2, 18.8, 12.6, 1, false, tilt(4, 18.8, 12, -5, -3));
        // The sash, its knot and its ends.
        cloth(all, 3.5, 8.3, 5.4, 12.5, 11, 10.6, SASH, 0.6, false, "");
        cloth(all, 10, 8.2, 4.8, 11.8, 10.2, 5.6, SASH, 0.8, false, tilt(11, 9, 5, 0, 12));
        cloth(all, 10.6, 2.6, 4.9, 12, 8.8, 5.4, SASH, 0.6, true, tilt(11, 8.8, 5, 3, 5));
        cloth(all, 9.3, 4.4, 4.9, 10.5, 8.8, 5.4, SASH, 0.45, true, tilt(10, 8.8, 5, 3, -5));
        box(all, "pouch", 3.2, 6.4, 4.6, 6, 9, 5.9);
        return all;
    }

    /** What lies over an arm: down to the elbow on the left, only over the shoulder on the right. */
    private static List<String> cape(boolean left) {
        List<String> all = new ArrayList<>();
        if (left) {
            shawl(all, 4.2, 1.6, 5.2, 9.6, 10.6, 10.8, 1, false, "");
        } else {
            shawl(all, 6.4, 4.8, 5.2, 11.8, 10.6, 10.8, 1, false, "");
        }
        return all;
    }

    private static String tilt(double x, double y, double z, double forward, double aside) {
        return String.format(Locale.ROOT, ", \"rotation\": { \"origin\": [%s, %s, %s], \"x\": %s, \"y\": 0, \"z\": %s }", x, y, z, forward, aside);
    }

    /** As dream/implant. The one without light is dead. */
    private static void implant() throws IOException {
        for (String name : List.of("implant", "implant_live")) {
            List<String> all = new ArrayList<>();
            box(all, name, 7.4, 6, 6, 8.6, 10, 10, "", 0);
            box(all, "steel", 8.6, 6.6, 6.6, 9, 9.4, 9.4, "", 0);
            box(all, name, 9, 7.2, 7.2, 9.3, 8.8, 8.8, "", name.equals("implant") ? 0 : 15);
            model(name, String.join(",\n", all));
        }
    }

    /**
     * What lies on the skin of the left temple, like dream/hole: +X is outside. "glow" is the light of the implant
     * through the skin. "stain" is what stays when it is out: a few pixels as big as those of a skin, no wound.
     */
    private static void marks() throws IOException {
        flat("stain", 0, new int[] {0x4A1518, 0x6E2222, 0x8A302A}, "................", "................", "................", "................", "................", "................",
                ".......01.......", ".......10.......", "........1.......", "........2.......");
        flat("glow", 1, new int[] {0x3FC4D8, 0x6FE4EE, 0xB6FAFA}, "................", "................", "................", "................", ".....0000.......",
                "....001100......", "....012210......", "....012210......", "....001100......", ".....0000.......");
    }

    /** @param rows digits are colors @param shines 1: half transparent and bright */
    private static void flat(String name, int shines, int[] colors, String... rows) throws IOException {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                if (rows[y].charAt(x) != '.') {
                    int digit = rows[y].charAt(x) - '0';
                    image.setRGB(x, y, (shines == 1 ? 0x34 + 0x26 * digit : 0xFF) << 24 | colors[digit]);
                }
            }
        }
        PackGenerator.image("assets/oculus/textures/item/npc/broker_" + name + ".png", image);
        PackGenerator.write("assets/oculus/models/item/npc/broker/" + name + ".json", """
                {
                  "textures": { "flat": "oculus:item/npc/broker_%s", "particle": "oculus:item/npc/broker_%s" },
                  "elements": [
                    { "from": [8, 0, 0], "to": [8, 16, 16], "shade": false%s, "faces": {
                      "east": { "uv": [0, 0, 16, 16], "texture": "#flat" },
                      "west": { "uv": [0, 0, 16, 16], "texture": "#flat" } } }
                  ]
                }
                """.formatted(name, name, shines == 1 ? ", \"light_emission\": 15" : ""));
        item(name);
    }


    /** A piece of cloth; its narrow sides have the color of the pixels beside them. */
    private static void cloth(List<String> to, double x0, double y0, double z0, double x1, double y1, double z1, int[] colors, double light, boolean hangs, String turn) {
        boolean lies = hangs && y1 - y0 < Math.min(x1 - x0, z1 - z0); // on top of the head
        int w = (int) Math.max(1, Math.round(Math.max(x1 - x0, z1 - z0)));
        int h = (int) Math.max(1, Math.round(lies ? z1 - z0 : y1 - y0));
        int[] at = place(w, h);
        cloth(WOVEN, at[0], at[1], w, h, colors, hangs, light, pieces++ * 17 + 101);
        sides(to, x0, y0, z0, x1, y1, z1, at[0], at[1], w, h, (int) Math.max(1, Math.round(y1 - y0)), lies, false, turn);
    }

    /**
     * A piece of the shawl.
     *
     * @param borders  1: a border and a fringe at the lower edge; 3: at the right edge, too, seen from the front
     * @param mirrored the other way round, for what is seen from behind
     */
    private static void shawl(List<String> to, double x0, double y0, double z0, double x1, double y1, double z1, int borders, boolean mirrored, String turn) {
        int w = (int) Math.round(Math.max(x1 - x0, z1 - z0));
        int h = (int) Math.round(y1 - y0);
        int[] at = place(w, h);
        cloth(WOVEN, at[0], at[1], w, h, CALM, false, 0.5, pieces++ * 17 + 101);
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                boolean low = borders == 1 || h - y <= w - x; // nearer to the lower edge than to the right one
                int far = low ? h - 1 - y : w - 1 - x;
                int along = low ? x : y;
                int px = at[0] + x;
                int py = at[1] + y;
                if (far == 0) { // the fringe
                    WOVEN.setRGB(px, py, along % 2 == 0 ? 0xFF000000 | OCHRE[1] : 0);
                } else if (far == 1 || far == 4) {
                    set(WOVEN, px, py, OCHRE[far == 1 ? 2 : 0]);
                } else if (far < 4) { // one row of stitches
                    set(WOVEN, px, py, far == 3 && along % 2 == 0 ? THREAD : BAND[along / 3 % 2]);
                }
            }
        }
        sides(to, x0, y0, z0, x1, y1, z1, at[0], at[1], w, h, h, false, mirrored, turn);
    }

    /** A free place on the picture. */
    private static int[] place(int w, int h) {
        if (nextX + w > CLOAK_SIZE) {
            nextX = 0;
            nextY += rowHeight + 1;
            rowHeight = 0;
        }
        int[] at = {nextX, nextY};
        nextX += w + 1;
        rowHeight = Math.max(rowHeight, h);
        return at;
    }

    private static void sides(List<String> to, double x0, double y0, double z0, double x1, double y1, double z1, int u, int v, int w, int deep, int h,
                              boolean lies, boolean mirrored, String turn) {
        boolean flat = x1 - x0 > z1 - z0;
        String wide = mirrored ? uv("cloak", u + w, v, -w, h) : uv("cloak", u, v, w, h);
        String left = uv("cloak", u, v, 1, h);
        String right = uv("cloak", u + w - 1, v, 1, h);
        String top = uv("cloak", u, v, w, lies ? deep : 1);
        String edge = uv("cloak", u, v + deep - 1, w, 1);
        boolean thick = Math.min(x1 - x0, z1 - z0) > 2; // it is seen from every side
        element(to, x0, y0, z0, x1, y1, z1, turn, 0, flat || thick ? wide : left, flat || thick ? wide : right, flat && !thick ? left : wide,
                flat && !thick ? right : wide, top, edge);
    }

    private static final List<String> MATERIALS = List.of("implant", "implant_live", "steel", "pouch", "gold");

    private static void box(List<String> to, String material, double x0, double y0, double z0, double x1, double y1, double z1) {
        box(to, material, x0, y0, z0, x1, y1, z1, "", 0);
    }

    /** Something hard: every side shows the patch of this material, 4x4. */
    private static void box(List<String> to, String material, double x0, double y0, double z0, double x1, double y1, double z1, String turn, int light) {
        String face = uv("gear", MATERIALS.indexOf(material) % 4 * 4, MATERIALS.indexOf(material) / 4 * 4, 4, 4);
        element(to, x0, y0, z0, x1, y1, z1, turn, light, face, face, face, face, face, face);
    }

    private static void element(List<String> to, double x0, double y0, double z0, double x1, double y1, double z1, String turn, int light,
                                String north, String south, String east, String west, String up, String down) {
        to.add(String.format(Locale.ROOT, "    { \"from\": [%.2f, %.2f, %.2f], \"to\": [%.2f, %.2f, %.2f]%s%s, \"faces\": { \"north\": %s, \"south\": %s, \"east\": %s, \"west\": %s, \"up\": %s, \"down\": %s } }",
                x0, y0, z0, x1, y1, z1, turn, light > 0 ? ", \"light_emission\": " + light : "", north, south, east, west, up, down));
    }

    private static String uv(String texture, int u, int v, int w, int h) {
        double k = texture.equals("gear") ? 1 : 16.0 / CLOAK_SIZE;
        return String.format(Locale.ROOT, "{ \"uv\": [%s, %s, %s, %s], \"texture\": \"#%s\" }", u * k, v * k, (u + w) * k, (v + h) * k, texture);
    }

    // ── cloth ────────────────────────────────────────────────────

    private static double noise(int x, int y, int seed) {
        long bits = (x * 374761393L + y * 668265263L + seed * 2147483647L) * 1274126177L;
        bits = (bits ^ bits >>> 13) * 1103515245L;
        return ((bits ^ bits >>> 16) & 0xFFFF) / 65535.0;
    }

    /** Smooth between the points of a grid. */
    private static double waves(double x, double y, int seed) {
        int left = (int) Math.floor(x);
        int top = (int) Math.floor(y);
        double dx = x - left;
        double dy = y - top;
        double above = noise(left, top, seed) * (1 - dx) + noise(left + 1, top, seed) * dx;
        double below = noise(left, top + 1, seed) * (1 - dx) + noise(left + 1, top + 1, seed) * dx;
        return above * (1 - dy) + below * dy;
    }

    /**
     * @param hangs stripes from top to bottom, two pixels wide at most, darker at the lower end; otherwise across, as on a sleeve
     * @param light how light it is on the whole, from 0 to 1
     */
    private static void cloth(BufferedImage image, int u, int v, int w, int h, int[] colors, boolean hangs, double light, int seed) {
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                double fold = hangs ? noise((x + seed % 2) / 2, 0, seed) : waves(x / 3.0, y / 1.6, seed);
                double streak = hangs ? noise(x, (y + 3 * x) / 4, seed + 1) : noise((x + y) / 2, y, seed + 1);
                double much = light + (hangs ? 0.85 : 0.95) * (fold - 0.5) + 0.36 * (streak - 0.5) - (hangs && h > 5 ? 0.22 * y / h : 0);
                set(image, u + x, v + y, colors[(int) Math.clamp(Math.round(much * (colors.length - 1)), 0, colors.length - 1)]);
            }
        }
    }

    private static void set(BufferedImage image, int x, int y, int color) {
        image.setRGB(x, y, 0xFF000000 | color);
    }


    // ── pictures ─────────────────────────────────────────────────

    /** a to e: hair; 0 to 3: skin; r, s: the headband; w, g: an eye; k: a brow; "." nothing. Only the front, the rest is all hair. */
    private static final String[] BROW = {"bcbbcbba", "abcbabcb", "bbabbcab", "b112211b", "1kk12kk1", "1wg22gw1", "12222221", "01222210"};
    private static final String[] FRINGE = {"dcdcddcd", "srsrrsrs", "cd.ddc.d", "d...c..c", "c......d", "d......c", "c......b", "b......b"};

    private static BufferedImage skin() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        cloth(image, 8, 0, 8, 8, HAIR, false, 0.3, 3);
        cloth(image, 16, 0, 8, 8, FACE, false, 0.2, 4);
        cloth(image, 0, 8, 32, 8, HAIR, true, 0.3, 5);
        letters(image, 8, 8, BROW);
        // The upper layer: curls with holes between them, and the headband all around.
        cloth(image, 40, 0, 8, 8, HAIR, true, 0.6, 11);
        cloth(image, 32, 8, 32, 8, HAIR, true, 0.58, 12);
        for (int x = 0; x < 32; x++) {
            set(image, 32 + x, 9, SASH[noise(x / 2, 1, 13) > 0.5 ? 2 : 1]);
            if (noise(x, 7, 14) > 0.55) {
                image.setRGB(32 + x, 15, 0);
            }
        }
        for (int i = 0; i < 64; i++) {
            image.setRGB(40 + i % 8, 8 + i / 8, 0);
        }
        letters(image, 40, 8, FRINGE);

        // A linen shirt, and over it a waistcoat of wool that ends below the sash.
        cloth(image, 16, 16, 24, 16, LINEN, false, 0.45, 21);
        cloth(image, 20, 32, 8, 4, WOOL, false, 0.3, 22);
        cloth(image, 16, 36, 24, 12, WOOL, true, 0.3, 23);
        for (int x = 16; x < 40; x++) {
            if (noise(x, 3, 24) > 0.6) {
                image.setRGB(x, 47, 0);
            }
        }
        arm(image, 40, 16, 40, 32, 31, true);
        arm(image, 32, 48, 48, 48, 41, false);
        leg(image, 0, 16, 0, 32, 51);
        leg(image, 16, 48, 0, 48, 61);
        return image;
    }

    private static void letters(BufferedImage image, int u, int v, String[] rows) {
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                char c = rows[y].charAt(x);
                if (c != '.') {
                    set(image, u + x, v + y, c == 'w' ? 0xB9B2A2 : c == 'g' ? 0x2A3A3C : c == 'k' ? BROWS : c == 'r' ? SASH[2] : c == 's' ? SASH[3] : c >= 'a' ? HAIR[c - 'a'] : FACE[c - '0']);
                }
            }
        }
    }

    /** A wide linen sleeve that ends below the elbow; on the right the wrist is wrapped in leather, the hand is bare. */
    private static void arm(BufferedImage image, int u, int v, int u2, int v2, int seed, boolean wrapped) {
        cloth(image, u + 4, v, 4, 4, LINEN, false, 0.5, seed);
        cloth(image, u + 8, v, 4, 4, FACE, false, 0.45, seed + 1);
        cloth(image, u, v + 4, 16, 6, LINEN, false, 0.4, seed + 2);
        cloth(image, u, v + 10, 16, 6, FACE, false, 0.62, seed + 3);
        cloth(image, u2, v2 + 4, 16, 6, LINEN, false, 0.66, seed + 4);
        for (int x = 0; x < 16; x++) {
            set(image, u2 + x, v2 + 9, LINEN[x % 5 == 2 ? 0 : 1]);
            if (noise(x, 2, seed) > 0.5) {
                set(image, u2 + x, v2 + 10, LINEN[1]);
            }
            if (wrapped) {
                for (int y = 11; y < 14; y++) {
                    set(image, u2 + x, v2 + y, LEATHER[(y + x / 4) % 2 == 0 ? 3 : 2]);
                }
            } else if (x % 16 < 15) {
                set(image, u2 + x, v2 + 13, SASH[2]); // a thread around the wrist
            }
        }
    }

    /** Wide trousers that are tied above old boots. */
    private static void leg(BufferedImage image, int u, int v, int u2, int v2, int seed) {
        cloth(image, u + 4, v, 4, 4, PANTS, false, 0.4, seed);
        cloth(image, u + 8, v, 4, 4, LEATHER, false, 0.1, seed + 1);
        cloth(image, u, v + 4, 16, 9, PANTS, true, 0.35, seed + 2);
        cloth(image, u, v + 13, 16, 3, LEATHER, false, 0.4, seed + 3);
        cloth(image, u2, v2 + 4, 16, 8, PANTS, true, 0.66, seed + 4);
        for (int x = 0; x < 16; x++) {
            set(image, u2 + x, v2 + 12, LINEN[x % 3 == 0 ? 0 : 1]);
            if (noise(x / 2, 9, seed) > 0.6) {
                set(image, u2 + x, v2 + 11, LINEN[0]);
            }
            set(image, u2 + x, v2 + 15, LEATHER[1]);
        }
    }

    /** 16x16: a patch of 4x4 of every material. */
    private static BufferedImage gear() {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        // A dead implant: a round plate with a lens in which there is no light.
        String[] implant = {"2453", "4xx3", "5xx3", "2331"};
        String[] pouch = {"3443", "2332", "1221", "1111"};
        for (int i = 0; i < 16; i++) {
            int x = i % 4;
            int y = i / 4;
            char pixel = implant[y].charAt(x);
            set(image, x, y, pixel == 'x' ? 0x2A2430 : STEEL[pixel - '0']);
            set(image, 4 + x, y, pixel == 'x' ? i == 5 ? 0xB6FAFA : 0x4FD3E4 : STEEL[pixel - '0']);
            set(image, 8 + x, y, STEEL[y == 0 ? 4 : y == 3 ? 2 : 3]);
            set(image, 12 + x, y, LEATHER[pouch[y].charAt(x) - '0']);
            set(image, x, 4 + y, y < 2 ? 0xE0B45E : 0xA87A3C);
        }
        return image;
    }

    private static void save(String name, Npc.Cube inner, Npc.Cube outer, List<String> more) throws IOException {
        StringBuilder elements = new StringBuilder(inner + ",\n" + outer);
        more.forEach(each -> elements.append(",\n").append(each));
        model(name, elements.toString());
    }

    private static void model(String name, String elements) throws IOException {
        model(name, "", elements);
    }

    /** @param face another texture, or nothing */
    private static void model(String name, String face, String elements) throws IOException {
        PackGenerator.write("assets/oculus/models/item/npc/broker/" + name + ".json", """
                {
                  "texture_size": [64, 64],
                  "textures": { %s"skin": "oculus:item/npc/%s", "gear": "oculus:item/npc/%s", "cloak": "oculus:item/npc/%s", "particle": "oculus:item/npc/%s" },
                  "elements": [
                %s
                  ]
                }
                """.formatted(face, SKIN, GEAR, CLOAK, CLOAK, elements));
        item(name);
    }

    private static void item(String name) throws IOException {
        PackGenerator.write("assets/oculus/items/npc/broker/" + name + ".json", """
                {
                  "model": { "type": "minecraft:model", "model": "oculus:item/npc/broker/%s" }
                }
                """.formatted(name));
    }
}
