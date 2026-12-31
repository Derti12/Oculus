import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Gerbi, a small stump on two feet: bark in uneven stripes, a broken rim, wide eyes near the ground and one big leaf.
 * His joints are those of StumpPose, which moves him.
 *
 * <p>Everything is in pixels from the joint of its part: x to his right, y up, z behind him.
 */
final class Stump {

    private static final int SIZE = 64;
    private static final int[] BARK = {0x6A3C2B, 0x7B4A2A, 0x89592B, 0x9A6B39};
    private static final int WHITE = 0xF9DECE;
    private static final int SHADE = 0xE9C8B6;
    private static final int PUPIL = 0x4A2824;

    // Places on the texture: u, v.
    private static final int[] INSIDE = {40, 0};
    private static final int[] EYE = {50, 0};
    private static final int[] DARK = {54, 0};
    private static final int[] LEAF = {40, 12};
    private static final int[] LIMB = {0, 40};
    /** The four sides beside each other, ten wide and sixteen high. */
    private static final int TALL = 16;

    private record Face(double u, double v, double w, double h) {
    }

    private record Box(double[] from, double[] to, double[] turn, Face front, Face back, Face right, Face left, Face top, Face bottom) {
    }

    private final List<Box> boxes = new ArrayList<>();

    private Stump() {
    }

    static void write() throws IOException {
        PackGenerator.image("assets/oculus/textures/item/npc/stump.png", texture());
        body().save("body");
        for (int side : new int[] {1, -1}) {
            limb(-1.1, -5.5, -1.3, 1.1, 0.6, 1.3, side * 3 + 3).save((side > 0 ? "right" : "left") + "_arm");
            limb(-1.5, -2.4, -1.6, 1.5, 0.4, 1.4, side * 3 + 15).save((side > 0 ? "right" : "left") + "_leg");
        }
        pupils().save("pupils");
        lids().save("lids");
        leaf().save("leaf");
    }

    /** From its lower edge up. */
    private static Stump body() {
        Stump s = new Stump();
        Face inside = new Face(INSIDE[0], INSIDE[1], 10, 10);
        int high = 12;
        s.boxes.add(new Box(new double[] {-5, 0, -5}, new double[] {5, high, 5}, null, side(0, 0, 10, 0, high), side(2, 0, 10, 0, high),
                side(1, 0, 10, 0, high), side(3, 0, 10, 0, high), inside, side(0, 0, 10, 0, 10)));
        // The rim, broken off at different heights.
        int[][] widths = {{2, 1, 1, 3, 2, 1}, {1, 2, 3, 2, 2}, {3, 1, 2, 2, 2}, {2, 2, 1, 3, 2}};
        double[][] tops = {{1.5, 0.4, 1.9, 1.2, 0.3, 1.6}, {1.6, 0.6, 1.4, 2.4, 1.1}, {2.2, 0.9, 2.8, 1.5, 1.9}, {1.9, 0.5, 2.3, 1, 1.5}};
        for (int i = 0; i < 4; i++) {
            int at = 0;
            for (int j = 0; j < widths[i].length; j++) {
                s.rim(i, at, widths[i][j], high, tops[i][j]);
                at += widths[i][j];
            }
        }
        for (int side : new int[] {1, -1}) { // eyes at the outer edges, as if he was frightened
            Face white = new Face(EYE[0], EYE[1], 3, 3);
            double x = side > 0 ? 1.9 : -4.9;
            s.boxes.add(new Box(new double[] {x, 2.6, -5.25}, new double[] {x + 3, 5.6, -4.9}, null, white, white, white, white, white, white));
        }
        return s;
    }

    /** One piece of the rim of a side: 0 front, 1 his right, 2 back, 3 his left. */
    private void rim(int i, int at, int wide, int from, double high) {
        Face out = side(i, at, wide, from, high);
        Face in = new Face(INSIDE[0], INSIDE[1], wide, Math.max(1, high));
        double[] a;
        double[] b;
        // On each side "at" is counted as the texture is, from its left to its right for somebody who looks at it.
        switch (i) {
            case 0 -> {
                a = new double[] {5 - at - wide, from, -5};
                b = new double[] {5 - at, from + high, -4};
            }
            case 1 -> {
                a = new double[] {4, from, 5 - at - wide};
                b = new double[] {5, from + high, 5 - at};
            }
            case 2 -> {
                a = new double[] {-5 + at, from, 4};
                b = new double[] {-5 + at + wide, from + high, 5};
            }
            default -> {
                a = new double[] {-5, from, -5 + at};
                b = new double[] {-4, from + high, -5 + at + wide};
            }
        }
        Face edge = side(i, at, 1, from, high);
        boxes.add(new Box(a, b, null, i == 0 ? out : i == 2 ? in : edge, i == 2 ? out : i == 0 ? in : edge, i == 1 ? out : i == 3 ? in : edge,
                i == 3 ? out : i == 1 ? in : edge, new Face(INSIDE[0] + 1, INSIDE[1] + 1, 1, 1), edge));
    }

    private static Face side(int i, double at, double wide, double from, double high) {
        return new Face(i * 10 + at, TALL - from - high, wide, high);
    }

    private static Stump limb(double x0, double y0, double z0, double x1, double y1, double z1, int u) {
        Stump s = new Stump();
        Face face = new Face(LIMB[0] + u, LIMB[1], 3, Math.min(6, y1 - y0));
        Face end = new Face(LIMB[0] + u, LIMB[1] + 7, 2, 2);
        s.boxes.add(new Box(new double[] {x0, y0, z0}, new double[] {x1, y1, z1}, null, face, face, face, face, end, end));
        return s;
    }

    /** They stand out a little, so they can move over the white. From the middle between the eyes. */
    private static Stump pupils() {
        Stump s = new Stump();
        Face dark = new Face(DARK[0], DARK[1], 2, 2);
        for (int side : new int[] {1, -1}) {
            s.boxes.add(new Box(new double[] {side * 3.4 - 0.9, -0.9, -0.12}, new double[] {side * 3.4 + 0.9, 0.9, 0.1}, null, dark, dark, dark, dark, dark, dark));
        }
        return s;
    }

    private static Stump lids() {
        Stump s = new Stump();
        for (int side : new int[] {1, -1}) {
            Face bark = side(0, side > 0 ? 1 : 6, 3, 8, 3);
            s.boxes.add(new Box(new double[] {side * 3.4 - 1.6, -1.6, -0.2}, new double[] {side * 3.4 + 1.6, 1.6, 0.2}, null, bark, bark, bark, bark, bark, bark));
        }
        return s;
    }

    /** It grows out of the hollow and leans to his left, the picture of it to the front. */
    private static Stump leaf() {
        Stump s = new Stump();
        Face stem = new Face(LEAF[0] + 5, LEAF[1] + 5, 1, 3);
        double[] tilt = {0, 0, 0, 0, 0, 38};
        s.boxes.add(new Box(new double[] {-0.5, -1.5, -0.5}, new double[] {0.5, 3, 0.5}, tilt, stem, stem, stem, stem, stem, stem));
        Face flat = new Face(LEAF[0], LEAF[1], 12, 12);
        Face mirrored = new Face(LEAF[0] + 12, LEAF[1], -12, 12);
        // The picture is drawn along its diagonal, so the plate stands on a corner.
        Face none = new Face(LEAF[0] + 5, LEAF[1] + 5, 0, 0);
        s.boxes.add(new Box(new double[] {-5.5, 1.2, -0.15}, new double[] {5.5, 12.2, 0.15}, tilt, flat, mirrored, none, none, none, none));
        return s;
    }

    // ── texture ──────────────────────────────────────────────────

    private static BufferedImage texture() {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(23);
        for (int x = 0; x < 40; x++) { // stripes of bark that end at different heights
            int tone = random.nextInt(BARK.length);
            for (int y = 0; y < TALL; ) {
                int next = random.nextInt(BARK.length);
                tone = next == tone ? (next + 1) % BARK.length : next;
                for (int end = Math.min(TALL, y + 2 + random.nextInt(5)); y < end; y++) {
                    set(image, x, y, BARK[tone]);
                }
            }
        }
        for (int y = 0; y < 10; y++) { // rings
            for (int x = 0; x < 10; x++) {
                int ring = (int) Math.round(Math.max(Math.abs(x - 4.5), Math.abs(y - 4.5)));
                set(image, INSIDE[0] + x, INSIDE[1] + y, ring >= 5 ? 0xC48748 : ring % 2 == 0 ? 0x8E5B34 : 0xA96F3E);
            }
        }
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                set(image, EYE[0] + x, EYE[1] + y, y == 2 ? SHADE : WHITE);
            }
        }
        for (int y = 0; y < 2; y++) {
            for (int x = 0; x < 2; x++) {
                set(image, DARK[0] + x, DARK[1] + y, PUPIL);
            }
        }
        for (int x = 0; x < 40; x++) {
            for (int y = 0; y < 9; y++) {
                set(image, LIMB[0] + x, LIMB[1] + y, BARK[Math.floorMod(x * 7 + y / 2 * 5 + x * y / 3, BARK.length)]);
            }
        }
        String[] leaf = { // m light, g usual, d dark, v vein, w darkest vein
                "....gmm.gm..",
                "..mmgdmmgvm.",
                ".mmgdmmgvgd.",
                ".gdmmgdvgmgm",
                "gdmvgdwdmmgm",
                "mmgvdwvvvgmm",
                "mgdgvwgdgmgm",
                "gdmvwdgmmgd.",
                "mgvwvvvgmdg.",
                "gdvdgmgdgm..",
                ".vgdmmgdm...",
                "v..gmgm....."};
        for (int y = 0; y < 12; y++) {
            for (int x = 0; x < 12; x++) {
                int rgb = switch (leaf[y].charAt(x)) {
                    case 'm' -> 0x7F9124;
                    case 'g' -> 0x637D16;
                    case 'd' -> 0x4E6A1D;
                    case 'v' -> 0x3B5A2B;
                    case 'w' -> 0x2B4A25;
                    default -> 0;
                };
                if (rgb != 0) {
                    set(image, LEAF[0] + x, LEAF[1] + y, rgb);
                }
            }
        }
        return image;
    }

    private static void set(BufferedImage image, int x, int y, int rgb) {
        image.setRGB(x, y, 0xFF000000 | rgb);
    }

    // ── files ────────────────────────────────────────────────────

    private void save(String name) throws IOException {
        StringBuilder json = new StringBuilder("{\n  \"textures\": { \"m\": \"oculus:item/npc/stump\", \"particle\": \"oculus:item/npc/stump\" },\n  \"elements\": [");
        for (int i = 0; i < boxes.size(); i++) {
            Box box = boxes.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("    { \"from\": ").append(point(box.from)).append(", \"to\": ").append(point(box.to));
            if (box.turn != null) {
                json.append(String.format(Locale.ROOT, ", \"rotation\": { \"origin\": %s, \"x\": %.3f, \"y\": %.3f, \"z\": %.3f }", point(box.turn),
                        box.turn[3], box.turn[4], box.turn[5]));
            }
            json.append(", \"faces\": {");
            String[] names = {"north", "south", "east", "west", "up", "down"};
            Face[] faces = {box.front, box.back, box.right, box.left, box.top, box.bottom};
            boolean first = true;
            for (int j = 0; j < 6; j++) {
                if (faces[j].w == 0) {
                    continue;
                }
                double k = 16.0 / SIZE;
                Face f = faces[j];
                json.append(first ? "" : ",").append(String.format(Locale.ROOT, " \"%s\": { \"uv\": [%s, %s, %s, %s], \"texture\": \"#m\" }", names[j],
                        f.u * k, f.v * k, (f.u + f.w) * k, (f.v + f.h) * k));
                first = false;
            }
            json.append(" } }");
        }
        PackGenerator.write("assets/oculus/models/item/npc/stump/" + name + ".json", json.append("\n  ]\n}\n").toString());
        PackGenerator.write("assets/oculus/items/npc/stump/" + name + ".json", """
                {
                  "model": { "type": "minecraft:model", "model": "oculus:item/npc/stump/%s" }
                }
                """.formatted(name));
    }

    private static String point(double[] at) {
        return String.format(Locale.ROOT, "[%.3f, %.3f, %.3f]", at[0] + 8, at[1] + 8, at[2] + 8);
    }
}
