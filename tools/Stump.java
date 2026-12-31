import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Gerbi, a small stump on two feet: bark in uneven stripes, a broken rim, big eyes near the ground, heavy lids that are
 * brows as well, and one big leaf. As in the game itself a pixel of the texture is as big as a pixel of the model.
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
    private static final int[] LID = {50, 4};
    private static final int[] LEAF = {40, 12};
    private static final int[] LIMB = {0, 40};
    /** The four sides beside each other. */
    private static final int WIDE = 9;
    private static final int TALL = 13;
    private static final int HIGH = 11;
    /** His face, by hand: the numbers of the colors. The eyes are in the rows 7 to 9. */
    private static final String[] FRONT = {
            "302112031",
            "302112031",
            "102112031",
            "102132031",
            "103132021",
            "003130221",
            "013130221",
            "013120201",
            "013120203",
            "013220213",
            "213210213",
            "211210123",
            "211230120"};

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
            limb(2, 5, 0.5, side * 3 + 3).save((side > 0 ? "right" : "left") + "_arm");
            limb(3, 2, 0, side * 3 + 15).save((side > 0 ? "right" : "left") + "_leg");
        }
        pupils().save("pupils");
        lids().save("lids");
        leaf().save("leaf");
    }

    /** From its lower edge up. */
    private static Stump body() {
        Stump s = new Stump();
        double w = WIDE / 2.0;
        Face inside = new Face(INSIDE[0], INSIDE[1], WIDE, WIDE);
        s.boxes.add(new Box(new double[] {-w, 0, -w}, new double[] {w, HIGH, w}, null, side(0, 0, WIDE, 0, HIGH), side(2, 0, WIDE, 0, HIGH),
                side(1, 0, WIDE, 0, HIGH), side(3, 0, WIDE, 0, HIGH), inside, side(0, 0, WIDE, 0, WIDE)));
        // The rim, broken off at different heights.
        int[][] widths = {{1, 1, 2, 1, 2, 1, 1}, {2, 1, 2, 1, 3}, {1, 3, 2, 2, 1}, {2, 2, 1, 3, 1}};
        int[][] tops = {{2, 0, 1, 2, 1, 0, 2}, {2, 1, 2, 0, 1}, {2, 1, 2, 1, 2}, {2, 1, 2, 1, 2}};
        for (int i = 0; i < 4; i++) {
            int at = 0;
            for (int j = 0; j < widths[i].length; j++) {
                if (tops[i][j] > 0) {
                    s.rim(i, at, widths[i][j], HIGH, tops[i][j]);
                }
                at += widths[i][j];
            }
        }
        for (int side : new int[] {1, -1}) { // eyes at the outer edges
            Face white = new Face(EYE[0], EYE[1], 3, 3);
            double x = side > 0 ? 1.5 : -4.5;
            s.boxes.add(new Box(new double[] {x, 3, -4.65}, new double[] {x + 3, 6, -4.4}, null, white, white, white, white, white, white));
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
                a = new double[] {4.5 - at - wide, from, -4.5};
                b = new double[] {4.5 - at, from + high, -3.5};
            }
            case 1 -> {
                a = new double[] {3.5, from, 4.5 - at - wide};
                b = new double[] {4.5, from + high, 4.5 - at};
            }
            case 2 -> {
                a = new double[] {-4.5 + at, from, 3.5};
                b = new double[] {-4.5 + at + wide, from + high, 4.5};
            }
            default -> {
                a = new double[] {-4.5, from, -4.5 + at};
                b = new double[] {-3.5, from + high, -4.5 + at + wide};
            }
        }
        Face edge = side(i, at, 1, from, high);
        boxes.add(new Box(a, b, null, i == 0 ? out : i == 2 ? in : edge, i == 2 ? out : i == 0 ? in : edge, i == 1 ? out : i == 3 ? in : edge,
                i == 3 ? out : i == 1 ? in : edge, new Face(INSIDE[0] + 1, INSIDE[1] + 1, 1, 1), edge));
    }

    private static Face side(int i, double at, double wide, double from, double high) {
        return new Face(i * WIDE + at, TALL - from - high, wide, high);
    }

    /** @param above the joint */
    private static Stump limb(int wide, int high, double above, int u) {
        Stump s = new Stump();
        Face face = new Face(LIMB[0] + u, LIMB[1], wide, high);
        Face end = new Face(LIMB[0] + u, LIMB[1] + 6, wide, wide);
        double w = wide / 2.0;
        s.boxes.add(new Box(new double[] {-w, above - high, -w}, new double[] {w, above, w}, null, face, face, face, face, end, end));
        return s;
    }

    /** They stand out a little, so they can move over the white. From the middle between the eyes. */
    private static Stump pupils() {
        Stump s = new Stump();
        Face dark = new Face(DARK[0], DARK[1], 2, 2);
        for (int side : new int[] {1, -1}) {
            s.boxes.add(new Box(new double[] {side * 3 - 0.9, -0.9, -0.12}, new double[] {side * 3 + 0.9, 0.9, 0.1}, null, dark, dark, dark, dark, dark, dark));
        }
        return s;
    }

    private static Stump lids() {
        Stump s = new Stump();
        for (int side : new int[] {1, -1}) {
            Face bark = new Face(LID[0], LID[1], 3, 4);
            // Lower between the eyes: that is why he always looks angry.
            double[] tilt = {side * 3, 0, 0, 0, 0, side * 9};
            s.boxes.add(new Box(new double[] {side * 3 - 1.7, -1.9, -0.15}, new double[] {side * 3 + 1.7, 1.9, 0.15}, tilt, bark, bark, bark, bark, bark, bark));
        }
        return s;
    }

    /** It grows out of the hollow and leans to his left, the picture of it to the front. */
    private static Stump leaf() {
        Stump s = new Stump();
        double[] tilt = {0, 0, 0, 0, 0, 40};
        Face stem = new Face(LEAF[0] + 4, LEAF[1] + 6, 1, 3);
        s.boxes.add(new Box(new double[] {-0.5, -1, -0.5}, new double[] {0.5, 2, 0.5}, tilt, stem, stem, stem, stem, stem, stem));
        Face flat = new Face(LEAF[0], LEAF[1], 9, 10);
        Face mirrored = new Face(LEAF[0] + 9, LEAF[1], -9, 10);
        Face none = new Face(LEAF[0], LEAF[1], 0, 0);
        s.boxes.add(new Box(new double[] {-4.5, 1.5, -0.15}, new double[] {4.5, 11.5, 0.15}, tilt, flat, mirrored, none, none, none, none));
        return s;
    }

    // ── texture ──────────────────────────────────────────────────

    private static BufferedImage texture() {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(23);
        for (int y = 0; y < TALL; y++) {
            for (int x = 0; x < WIDE; x++) {
                set(image, x, y, BARK[FRONT[y].charAt(x) - '0']);
            }
        }
        for (int x = 0; x < WIDE; x++) { // he sleeps too little
            if (x < 3 || x > 5) {
                set(image, x, 10, 0x55301F);
            }
        }
        for (int x = WIDE; x < 4 * WIDE; x++) { // stripes that end at different heights, some of them two wide
            boolean broad = x % WIDE > 0 && random.nextInt(3) == 0;
            int tone = random.nextInt(BARK.length);
            for (int y = 0; y < TALL; ) {
                int next = random.nextInt(BARK.length);
                tone = next == tone ? (next + 1) % BARK.length : next;
                for (int end = Math.min(TALL, y + 3 + random.nextInt(5)); y < end; y++) {
                    image.setRGB(x, y, broad && y > 2 ? image.getRGB(x - 1, y) : 0xFF000000 | BARK[tone]);
                }
            }
        }
        for (int y = 0; y < WIDE; y++) { // rings
            for (int x = 0; x < WIDE; x++) {
                int ring = Math.max(Math.abs(x - 4), Math.abs(y - 4));
                set(image, INSIDE[0] + x, INSIDE[1] + y, ring % 2 == 0 ? 0xC48748 : 0x9C6237);
            }
        }
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 3; x++) {
                set(image, LID[0] + x, LID[1] + y, y == 3 ? 0x4A2A1D : x == 1 ? BARK[1] : BARK[0]);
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
                set(image, LIMB[0] + x, LIMB[1] + y, BARK[y >= 6 ? 0 : new int[] {1, 3, 2, 0, 2, 1}[(x + y / 3) % 6]]);
            }
        }
        String[] leaf = { // m light, g usual, d dark, v vein, w darkest vein
                "...mv.m..",
                ".mmgvgmm.",
                "mmgdvdgmm",
                "mdvgwgvdg",
                "ggdvwvdgg",
                "mmgdwdgmg",
                "mgvgwgvgm",
                ".gdvwvdg.",
                ".mggwggm.",
                "...gwg..."};
        for (int y = 0; y < leaf.length; y++) {
            for (int x = 0; x < WIDE; x++) {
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
