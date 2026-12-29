import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The merchant who is no human, four blocks high and thin: a bone mask with horns and burning eyes under a hood, a cloak of rags, a bag of a
 * medic and a crook with two vials. His limbs are the same as those of everybody else, so he can do whatever they do;
 * besides them his cloak and the vials hang on joints of their own (NpcPose.Build.MERCHANT).
 *
 * <p>Everything is in pixels from the joint of its part: x to his right, y up, z behind him.
 */
final class Merchant {

    /** Squares of 32 pixels on the texture. */
    private enum Stuff {
        DARK(0x2B2325), CLOTH(0x372C2D), LIGHT(0x483B3A), LEATHER(0x40302B),
        BONE(0xAEA28B), BANDAGE(0x9D917D), HOOF(0xDAD6D1), WOOD(0x46332C),
        CANVAS(0xAFA797), STRAP(0x94402F), METAL(0x66646B), AMBER(0xA56B1F),
        EYE(0xFFC22E), BLUE(0x33414F), GLASS(0x9FD0E4), PAD(0x352A2A);

        private final int rgb;

        Stuff(int rgb) {
            this.rgb = rgb;
        }
    }

    private static final double CLOAK = 1.5;
    private static final int TILE = 32;
    private static final int SIZE = 128;

    /** A box; turned about a point when {@code turn} is there: origin x, y, z and degrees about x, y, z. */
    private static final class Box {
        private final Stuff stuff;
        private final double[] from;
        private final double[] to;
        private double[] turn;
        private int glow;
        /** Place of the front side on the square of its stuff; {@code null}: anywhere. */
        private int[] front;

        Box(Stuff stuff, double[] from, double[] to) {
            this.stuff = stuff;
            this.from = from;
            this.to = to;
        }

        Box turn(double x, double y, double z, double rx, double ry, double rz) {
            turn = new double[] {x, y, z, rx, ry, rz};
            return this;
        }

        Box glow(int light) {
            glow = light;
            return this;
        }

        Box front(int u, int v, int w, int h) {
            front = new int[] {u, v, w, h};
            return this;
        }
    }

    private final List<Box> boxes = new ArrayList<>();
    private final Random random;
    /** The model is this much smaller than it is seen; repeated in NpcPose.Build.MERCHANT. */
    private double shrink = 1;

    private Merchant(int seed) {
        random = new Random(seed);
    }

    static void write() throws IOException {
        PackGenerator.image("assets/oculus/textures/item/npc/merchant.png", texture());
        head().save("head");
        body().save("body");
        for (int side : new int[] {1, -1}) {
            String name = side > 0 ? "right" : "left";
            arm(side).save(name + "_arm");
            forearm(side).save(name + "_forearm");
            leg().save(name + "_leg");
            shin().save(name + "_shin");
        }
        cloak().save("cloak");
        vial(1).save("vial_tip");
        vial(2).save("vial_ring");
    }

    // ── parts ────────────────────────────────────────────────────

    private static Merchant head() {
        Merchant m = new Merchant(1);
        m.box(Stuff.DARK, -2.7, -0.8, -2.6, 2.7, 6.4, 2.8);
        // hood, drawn out to a point behind
        m.box(Stuff.CLOTH, -3.6, 6, -3.4, 3.6, 7.3, 3.8);
        m.box(Stuff.DARK, -2.8, 7.1, -2.2, 2.8, 8, 3.6);
        m.box(Stuff.CLOTH, 2.7, -0.2, -3.2, 3.7, 6.4, 3.6);
        m.box(Stuff.CLOTH, -3.7, -0.2, -3.2, -2.7, 6.4, 3.6);
        m.box(Stuff.CLOTH, -3.7, -1.6, 2.8, 3.7, 6.8, 4.2);
        m.box(Stuff.DARK, -2.2, 4.6, 3.4, 2.2, 7.7, 6).turn(0, 7, 4, -24, 0, 0);
        m.box(Stuff.LIGHT, -3, 0.4, 3.8, 3, 4.4, 4.7).turn(0, 4, 4, -8, 0, 0);
        m.box(Stuff.DARK, -3.2, -2.4, -2.3, 3.2, 0.2, 3.2);
        // mask with a long beak
        m.box(Stuff.BONE, -0.75, 0.8, -4.3, 0.75, 5.2, -2.7);
        m.bar(Stuff.BONE, 1.1, 0, 2.7, -3.9, 0, -0.9, -5.6);
        m.bar(Stuff.HOOF, 0.7, 0, -0.7, -5.5, 0, -2.1, -5.6);
        for (int s : new int[] {1, -1}) {
            m.bar(Stuff.BONE, 1.1, s * 0.4, 4.9, -3.7, s * 3.4, 6.2, -3.4);
            m.bar(Stuff.BONE, 1.05, s * 0.6, 1.2, -3.7, s * 4, 2.4, -3.1);
            m.bar(Stuff.BONE, 0.9, s * 4, 2.4, -3.1, s * 4.2, 3.2, -0.6);
            m.box(Stuff.EYE, s > 0 ? 0.95 : -2.75, 2.7, -3.35, s > 0 ? 2.75 : -0.95, 4.2, -2.6).glow(15).front(s > 0 ? 0 : 3, 0, 2, 2);
            m.box(Stuff.DARK, s > 0 ? 0.8 : -3, 4.1, -3.6, s > 0 ? 3 : -0.8, 4.8, -2.6).turn(s * 2, 4.5, -3, 0, 0, s * 16);
            // the small horns and the great ones
            m.bar(Stuff.BONE, 1.05, s * 3.1, 6, -3.3, s * 5, 6.7, -3);
            m.bar(Stuff.BONE, 0.85, s * 4.9, 6.5, -3, s * 5.7, 8, -2.8);
            m.bar(Stuff.BONE, 1.25, s * 1.6, 5.6, -3.6, s * 3.4, 8.4, -3);
            m.bar(Stuff.BONE, 1.1, s * 3.3, 8.1, -3.1, s * 4.5, 11, -2.2);
            m.bar(Stuff.HOOF, 0.8, s * 4.4, 10.7, -2.3, s * 4.9, 12.6, -1.4);
        }
        return m;
    }

    private static Merchant body() {
        Merchant m = new Merchant(2);
        m.box(Stuff.DARK, -3.1, -2, -1.9, 3.1, 17, 1.9);
        m.box(Stuff.CLOTH, -4.8, 15.2, -2.6, 4.8, 17.7, 2.8);
        m.box(Stuff.LIGHT, -2.4, 16.6, -2.9, 2.4, 18.6, 2.6);
        m.box(Stuff.CLOTH, -1.8, 13.8, -2.5, 1.8, 16, -1.8);
        // the robe opens at the front
        for (int s : new int[] {1, -1}) {
            m.box(Stuff.CLOTH, s > 0 ? 0.4 : -3.8, -5.4, -2.6, s > 0 ? 3.8 : -0.4, 8, -1.4).turn(s * 2, 8, -2, -1.5, 0, s * 2);
            m.box(Stuff.DARK, s > 0 ? 2.7 : -3.9, -7, -1.8, s > 0 ? 3.9 : -2.7, 9, 1.8).turn(s * 3.4, 9, 0, 0, 0, s * 3);
            m.box(Stuff.LIGHT, s > 0 ? 1.4 : -3, -8.2, -2.9, s > 0 ? 3 : -1.4, 3, -1.9).turn(s * 2.2, 3, -2.2, -2, 0, s * 3);
            m.bar(Stuff.STRAP, 0.95, s * 2.5, 12.6, -3.7, s * 2.7, 17.6, -2.7);
            m.box(Stuff.STRAP, s > 0 ? 2.2 : -3.2, 17.3, -2.9, s > 0 ? 3.2 : -2.2, 18, 1);
        }
        m.box(Stuff.LEATHER, -3.4, 5.2, -2.7, 3.4, 6.6, 2.2);
        // the bag
        m.box(Stuff.CANVAS, -3.1, 8, -5.1, 3.1, 13.4, -2.5).front(0, 0, 7, 6);
        m.box(Stuff.CANVAS, -3.3, 12.5, -5.3, 3.3, 13.7, -2.4);
        return m;
    }

    private static Merchant arm(int s) {
        Merchant m = new Merchant(10 + s);
        m.box(Stuff.DARK, -1.4, -9.8, -1.5, 1.4, 1.6, 1.5);
        m.box(Stuff.CLOTH, -2, -3.4, -2.2, 2, 2, 2.2);
        m.box(Stuff.PAD, s > 0 ? -1.4 : -2.4, -1.4, -2.9, s > 0 ? 2.4 : 1.4, 2.5, -2).front(0, 0, 4, 4).turn(0, 1, -2.4, 0, 0, s * 9);
        // rags on the outer side
        m.rag(Stuff.CLOTH, s * 1.9, 1.6, -1.4, 1, 11.6, 1.6, s * 5);
        m.rag(Stuff.LIGHT, s * 2.1, 1.8, 0, 1, 13.2, 1.7, s * 6);
        m.rag(Stuff.CLOTH, s * 1.9, 1.6, 1.6, 1, 12, 1.6, s * 5);
        // phials in the loops of the sleeve
        m.box(Stuff.GLASS, -0.9, -6.4, -2.3, -0.1, -4.4, -1.4).glow(4);
        m.box(Stuff.GLASS, 0.4, -6.4, -2.3, 1.2, -4.4, -1.4).glow(4);
        return m;
    }

    private static Merchant forearm(int s) {
        Merchant m = new Merchant(20 + s);
        m.box(Stuff.DARK, -1.35, -5.6, -1.4, 1.35, 1.2, 1.4);
        m.box(Stuff.BANDAGE, -1.1, -9.2, -1.1, 1.1, -4.6, 1.1);
        // a narrow palm and long fingers
        m.box(Stuff.BONE, -1.3, -11.4, -1.4, 1.3, -8.8, 1.4);
        for (int i = 0; i < 3; i++) {
            double z = (i - 1) * 0.95;
            m.box(Stuff.BONE, -s * 0.5 - 0.35, -13.6, z - 0.35, -s * 0.5 + 0.35, -11, z + 0.35).turn(-s * 0.5, -11.2, z, (1 - i) * 5, 0, -s * 8);
            m.box(Stuff.HOOF, -s * 0.8 - 0.25, -15.2 + Math.abs(i - 1) * 0.7, z * 1.2 - 0.25, -s * 0.8 + 0.25, -13.2, z * 1.2 + 0.25)
                    .turn(-s * 0.8, -13.3, z, (1 - i) * 6, 0, -s * 14);
        }
        m.box(Stuff.BONE, -s * 0.6 - 0.35, -12, -2.1, -s * 0.6 + 0.35, -9.6, -1.4).turn(-s * 0.6, -9.8, -1.6, 14, 0, 0);
        m.rag(Stuff.CLOTH, s * 1.6, 0.8, -1.2, 0.9, 9, 1.5, s * 7);
        m.rag(Stuff.LIGHT, s * 1.7, 0.8, 0.2, 0.9, 11, 1.6, s * 9);
        m.rag(Stuff.CLOTH, s * 1.5, 0.8, 1.5, 0.9, 9.6, 1.5, s * 7);
        if (s > 0) { // the crook, repeated in NpcPose
            m.bar(Stuff.WOOD, 1.2, -1.2, -11.2, 4.4, 5.4, -7.4, -12.4);
            m.bar(Stuff.WOOD, 1.15, 5.2, -7.2, -12.1, 7.4, -10.8, -15.2);
            m.bar(Stuff.WOOD, 0.9, 5, -7.5, -11.8, 5.6, -5, -12.6);
            m.box(Stuff.METAL, 2.4, -9.7, -9, 4.2, -7.5, -7.2).turn(3.3, -8.6, -8.1, 0, -21, 0);
            m.box(Stuff.METAL, -0.9, -11.6, -1.7, 1.1, -9.8, 2.4).turn(0, -10.6, 0, -12, -21, 0);
        }
        return m;
    }

    private static Merchant leg() {
        Merchant m = new Merchant(30);
        m.box(Stuff.BLUE, -1.7, -6, -1.8, 1.7, 0.4, 1.8);
        m.box(Stuff.BANDAGE, -1.15, -10.8, -1.15, 1.15, -5.2, 1.15);
        return m;
    }

    private static Merchant shin() {
        Merchant m = new Merchant(31);
        m.box(Stuff.BANDAGE, -1.1, -4.6, -1.1, 1.1, 0.9, 1.1);
        m.box(Stuff.HOOF, -0.95, -10, -1, 0.95, -4.2, 1);
        m.box(Stuff.HOOF, -1.25, -10, -1.9, 1.25, -8.4, 1.2);
        return m;
    }

    /** Hangs from the shoulders; two layers of rags and a strap over them. Longer than a model may be, so it is drawn smaller. */
    private static Merchant cloak() {
        Merchant m = new Merchant(40);
        m.shrink = CLOAK;
        double[] lengths = {24, 28.4, 31.6, 29.2, 32.6, 27.8, 25};
        for (int i = -3; i <= 3; i++) {
            m.hang(i % 2 == 0 ? Stuff.DARK : Stuff.CLOTH, i * 1.6, 0.8, 0.4, 1.95, lengths[i + 3], -2.6, i * 1.7);
        }
        double[] upper = {18.4, 22.6, 17.6, 20.8, 19.2, 23};
        for (int i = 0; i < 6; i++) {
            m.hang(i % 2 == 0 ? Stuff.LIGHT : Stuff.CLOTH, (i - 2.5) * 1.8, 1, 1.4, 1.85, upper[i], -3, (i - 2.5) * 1.6);
        }
        for (int s : new int[] {1, -1}) { // round the sides
            m.box(Stuff.CLOTH, s * 5.3 - 0.5, -25.4 - s, -1.7, s * 5.3 + 0.5, 0.6, 0.8).turn(s * 5.3, 0.6, 0, -2.6, 0, s * 5);
            m.box(Stuff.DARK, s * 5 - 0.5, -21.6 + s, -3.6, s * 5 + 0.5, 0.6, -1.5).turn(s * 5, 0.6, -2, -2, 0, s * 4);
        }
        m.box(Stuff.CLOTH, -5, -0.8, -0.4, 5, 1.6, 2.2);
        m.bar(Stuff.LEATHER, 1.4, -4.2, 1.2, 2.2, 5.2, -13.4, 3.2);
        m.box(Stuff.LIGHT, 1.4, -2.6, 1.8, 4.4, 0.6, 3).turn(3, 0, 2.4, 0, 0, -6);
        return m;
    }

    private static Merchant vial(int seed) {
        Merchant m = new Merchant(50 + seed);
        m.box(Stuff.METAL, -0.25, -6.4, -0.25, 0.25, 0.2, 0.25);
        m.box(Stuff.METAL, -0.5, -7, -0.5, 0.5, -6.2, 0.5);
        m.box(Stuff.AMBER, -0.65, -9.8, -0.65, 0.65, -6.9, 0.65).glow(6);
        return m;
    }

    // ── shapes ───────────────────────────────────────────────────

    private Box box(Stuff stuff, double x0, double y0, double z0, double x1, double y1, double z1) {
        Box box = new Box(stuff, new double[] {x0, y0, z0}, new double[] {x1, y1, z1});
        boxes.add(box);
        return box;
    }

    /** A stick from one point to another. */
    private void bar(Stuff stuff, double thick, double x0, double y0, double z0, double x1, double y1, double z1) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double dz = z1 - z0;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double half = thick / 2;
        // The game turns about x first and about z last.
        box(stuff, x0 - half, y0, z0 - half, x0 + half, y0 + length, z0 + half)
                .turn(x0, y0, z0, Math.toDegrees(Math.asin(dz / length)), 0, Math.toDegrees(Math.atan2(-dx, dy)));
    }

    /** A flat piece of cloth on the side of an arm; its middle is at x, z. */
    private void rag(Stuff stuff, double x, double top, double z, double thick, double length, double wide, double out) {
        box(stuff, x - thick / 2, top - length, z - wide / 2, x + thick / 2, top, z + wide / 2).turn(x, top, z, 0, 0, out);
    }

    /** A strip of the cloak. @param back degrees its lower end is behind (negative) */
    private void hang(Stuff stuff, double x, double top, double z, double wide, double length, double back, double out) {
        box(stuff, x - wide / 2, top - length, z - 0.6, x + wide / 2, top, z + 0.6).turn(x, top, z, back, 0, out);
    }

    // ── texture ──────────────────────────────────────────────────

    private static BufferedImage texture() {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (Stuff stuff : Stuff.values()) {
            Random random = new Random(stuff.ordinal() * 71L + 5);
            double[] columns = random.doubles(TILE).toArray();
            double[] patches = random.doubles(TILE * TILE).toArray();
            int left = stuff.ordinal() % 4 * TILE;
            int top = stuff.ordinal() / 4 * TILE;
            for (int y = 0; y < TILE; y++) {
                for (int x = 0; x < TILE; x++) {
                    double noise = random.nextDouble() - 0.5;
                    double patch = patches[y / 3 * TILE + x / 2] - 0.5;
                    double tone = switch (stuff) {
                        case DARK, CLOTH, LIGHT, LEATHER, PAD -> 0.16 * noise + 0.2 * (columns[x] - 0.5) + 0.16 * patch;
                        case BANDAGE -> (y % 4 < 2 ? 0 : -0.42) + 0.12 * noise;
                        case EYE, GLASS -> 0;
                        default -> 0.14 * noise + 0.14 * patch;
                    };
                    image.setRGB(left + x, top + y, 0xFF000000 | tone(stuff.rgb, tone));
                }
            }
        }
        // the cross on the bag
        String[] cross = {".......", "...x...", "..xxx..", "..xxx..", "...x...", "......."};
        for (int y = 0; y < cross.length; y++) {
            for (int x = 0; x < cross[y].length(); x++) {
                boolean edge = y == 0 || y == cross.length - 1 || x == 0 || x == cross[y].length() - 1;
                put(image, Stuff.CANVAS, x, y, cross[y].charAt(x) == 'x' ? x + y < 6 ? 0xA32C2C : 0x872121 : tone(Stuff.CANVAS.rgb, edge ? -0.16 : 0.06));
            }
        }
        for (int x = 0; x < 2; x++) { // the brighter dot of an eye is at the nose
            put(image, Stuff.EYE, x, 0, x == 1 ? 0xFFF3B8 : 0xFFC22E);
            put(image, Stuff.EYE, x, 1, x == 1 ? 0xFFD75A : 0xD98A14);
            put(image, Stuff.EYE, 4 - x, 0, x == 1 ? 0xFFF3B8 : 0xFFC22E);
            put(image, Stuff.EYE, 4 - x, 1, x == 1 ? 0xFFD75A : 0xD98A14);
        }
        for (int y = 0; y < 4; y++) { // the frame of a shoulder pad
            for (int x = 0; x < 4; x++) {
                put(image, Stuff.PAD, x, y, x % 3 == 0 || y % 3 == 0 ? 0x5A4A46 : 0x211A1B);
            }
        }
        return image;
    }

    private static void put(BufferedImage image, Stuff stuff, int x, int y, int rgb) {
        image.setRGB(stuff.ordinal() % 4 * TILE + x, stuff.ordinal() / 4 * TILE + y, 0xFF000000 | rgb);
    }

    private static int tone(int rgb, double by) {
        return by < 0 ? PackGenerator.mix(rgb, 0, -by) : PackGenerator.mix(rgb, 0xFFFFFF, by * 0.6);
    }

    // ── files ────────────────────────────────────────────────────

    private void save(String name) throws IOException {
        StringBuilder json = new StringBuilder("{\n  \"textures\": { \"m\": \"oculus:item/npc/merchant\", \"particle\": \"oculus:item/npc/merchant\" },\n  \"elements\": [");
        for (int i = 0; i < boxes.size(); i++) {
            Box box = boxes.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("    { \"from\": ").append(point(box.from, shrink)).append(", \"to\": ").append(point(box.to, shrink));
            if (box.turn != null) {
                json.append(String.format(Locale.ROOT, ", \"rotation\": { \"origin\": %s, \"x\": %.3f, \"y\": %.3f, \"z\": %.3f }", point(box.turn, shrink),
                        box.turn[3], box.turn[4], box.turn[5]));
            }
            if (box.glow > 0) {
                json.append(", \"light_emission\": ").append(box.glow);
            }
            double w = box.to[0] - box.from[0];
            double h = box.to[1] - box.from[1];
            double d = box.to[2] - box.from[2];
            json.append(", \"faces\": { \"north\": ").append(box.front != null ? uv(box.stuff, box.front[0], box.front[1], box.front[2], box.front[3])
                    : side(box.stuff, w, h)).append(", \"south\": ").append(side(box.stuff, w, h)).append(", \"east\": ").append(side(box.stuff, d, h))
                    .append(", \"west\": ").append(side(box.stuff, d, h)).append(", \"up\": ").append(side(box.stuff, w, d))
                    .append(", \"down\": ").append(side(box.stuff, w, d)).append(" } }");
        }
        PackGenerator.write("assets/oculus/models/item/npc/merchant/" + name + ".json", json.append("\n  ]\n}\n").toString());
        PackGenerator.write("assets/oculus/items/npc/merchant/" + name + ".json", """
                {
                  "model": { "type": "minecraft:model", "model": "oculus:item/npc/merchant/%s" }
                }
                """.formatted(name));
    }

    /** Some piece of the stuff, a pixel for a pixel. What is painted in the upper left corner is left out. */
    private String side(Stuff stuff, double w, double h) {
        double wide = Math.max(1, Math.round(w));
        double high = Math.max(1, Math.round(h));
        boolean painted = stuff == Stuff.CANVAS || stuff == Stuff.EYE || stuff == Stuff.PAD;
        int u = 8 + random.nextInt((int) Math.max(1, TILE - 8 - wide));
        int v = stuff == Stuff.BANDAGE ? 0 : painted ? 8 + random.nextInt((int) Math.max(1, TILE - 8 - high))
                : random.nextInt((int) Math.max(1, TILE - high));
        return uv(stuff, u, v, wide, high);
    }

    private static String uv(Stuff stuff, double u, double v, double w, double h) {
        double left = stuff.ordinal() % 4 * TILE + u;
        double top = stuff.ordinal() / 4 * TILE + v;
        double k = 16.0 / SIZE;
        return String.format(Locale.ROOT, "{ \"uv\": [%s, %s, %s, %s], \"texture\": \"#m\" }", left * k, top * k, (left + w) * k, (top + h) * k);
    }

    private static String point(double[] at, double shrink) {
        for (int i = 0; i < 3; i++) {
            if (Math.abs(at[i] / shrink) > 24) {
                throw new IllegalStateException("the game allows no model that is so big: " + at[i]);
            }
        }
        return String.format(Locale.ROOT, "[%.3f, %.3f, %.3f]", at[0] / shrink + 8, at[1] / shrink + 8, at[2] / shrink + 8);
    }
}
