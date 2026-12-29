import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The merchant who is no human, four blocks high and thin: a bone mask with horns and burning eyes under a hood, a cloak of rags, a bag of a
 * medic and a crook with two vials.
 * Half of him is an owl: a beak, feathers, wings instead of a cloak and the legs of a bird. His joints are those of
 * MerchantPose, which moves him.
 *
 * <p>Everything is in pixels from the joint of its part: x to his right, y up, z behind him.
 */
final class Merchant {

    /** Squares of 32 pixels on the texture. */
    private enum Stuff {
        DARK(0x2B2325), CLOTH(0x372C2D), LIGHT(0x483B3A), LEATHER(0x40302B),
        BONE(0xAEA28B), BANDAGE(0x9D917D), HOOF(0xDAD6D1), WOOD(0x46332C),
        CANVAS(0xAFA797), STRAP(0x94402F), METAL(0x66646B), AMBER(0xA56B1F),
        EYE(0xFFC22E), FEATHER(0x4B3D37), GLASS(0x9FD0E4), PAD(0x352A2A),
        PLUME(0x6B5A4E), SCALE(0x857150), CLAW(0x26211F);

        private final int rgb;

        Stuff(int rgb) {
            this.rgb = rgb;
        }
    }

    private static final double CLOAK = 1.5;
    private static final double CROOK = 2;
    private static final int TILE = 32;
    private static final int SIZE = 256;
    private static final int COLUMNS = SIZE / 32;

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
            fist(side).save(name + "_fist");
            wing(side).save(name + "_wing");
            leg(side).save(name + "_leg");
            shin().save(name + "_shin");
            foot(side).save(name + "_foot");
        }
        lids().save("lids");
        cloak().save("cloak");
        crook().save("crook");
        vial(1).save("vial_tip");
        vial(2).save("vial_ring");
    }

    // ── parts ────────────────────────────────────────────────────

    private static Merchant head() {
        Merchant m = new Merchant(1);
        m.box(Stuff.DARK, -2.7, -1.5, -2.6, 2.7, 6.4, 2.8);
        m.box(Stuff.FEATHER, -2.1, -4.5, -1.8, 2.1, -0.6, 2.2); // neck
        // hood
        m.box(Stuff.CLOTH, -3.6, 5, -3.7, 3.6, 7.5, 3.8);
        m.box(Stuff.DARK, -2.8, 7.3, -2.2, 2.8, 8.2, 3.6);
        m.box(Stuff.CLOTH, 2.8, -0.2, -2.9, 3.8, 6.4, 3.6);
        m.box(Stuff.CLOTH, -3.8, -0.2, -2.9, -2.8, 6.4, 3.6);
        m.box(Stuff.CLOTH, -3.7, -1.6, 2.8, 3.7, 6.8, 4.2);
        m.box(Stuff.DARK, -2.2, 4.4, 3.4, 2.2, 7.7, 5.6).turn(0, 7, 4, -30, 0, 0);
        m.box(Stuff.FEATHER, -3, 0.2, 3.9, 3, 4.6, 4.8).turn(0, 4.6, 4, -10, 0, 0);
        // a beak with a hook, and feathers round the face
        m.bar(Stuff.BONE, 1.5, 0, 3.4, -3.3, 0, 1.6, -5.1);
        m.bar(Stuff.BONE, 1.1, 0, 1.9, -5, 0, 0.3, -5.3);
        m.bar(Stuff.CLAW, 0.7, 0, 0.5, -5.2, 0, -0.7, -4.7);
        m.box(Stuff.PLUME, -1, -1.6, -3.5, 1, 1.4, -2.5).turn(0, 1.4, -3, 10, 0, 0);
        for (int s : new int[] {1, -1}) {
            m.box(Stuff.EYE, s > 0 ? 0.65 : -3.05, 2.2, -3.3, s > 0 ? 3.05 : -0.65, 4.6, -2.5).glow(15).front(0, 0, 4, 4);
            for (int i = 0; i < 5; i++) { // from the brow round to the chin
                double angle = Math.toRadians(35 - i * 32);
                double x = s * (1.9 + 2.1 * Math.cos(angle));
                double y = 3 + 2.6 * Math.sin(angle);
                m.box(Stuff.PLUME, x - 0.75, y - 0.2, -3.2 + i * 0.06, x + 0.75, y + 1.9, -2.6 + i * 0.06)
                        .turn(x, y, -3, 0, 0, -s * (90 - Math.toDegrees(angle)));
            }
            // the mask: brows that frown, the small horns and the great ones
            m.bar(Stuff.BONE, 1.1, s * 0.2, 4.2, -4, s * 3.6, 5.9, -3.7);
            m.bar(Stuff.BONE, 0.85, s * 0.5, 2.2, -3.9, s * 3.9, 1.4, -3.1);
            m.bar(Stuff.BONE, 1.05, s * 3.3, 5.7, -3.6, s * 5.1, 6.6, -3);
            m.bar(Stuff.BONE, 0.85, s * 4.9, 6.4, -3, s * 5.7, 8, -2.8);
            m.bar(Stuff.BONE, 1.25, s * 1.6, 5.8, -3.8, s * 3.4, 8.4, -3);
            m.bar(Stuff.BONE, 1.1, s * 3.3, 8.1, -3.1, s * 4.5, 11, -2.2);
            m.bar(Stuff.HOOF, 0.8, s * 4.4, 10.7, -2.3, s * 4.9, 12.6, -1.4);
        }
        return m;
    }

    /** Over the eyes when they are closed; otherwise they wait in the hood, see NpcPose. */
    private static Merchant lids() {
        Merchant m = new Merchant(3);
        for (int s : new int[] {1, -1}) {
            m.box(Stuff.FEATHER, s > 0 ? 0.6 : -3.1, 2.1, -3.45, s > 0 ? 3.1 : -0.6, 4.7, -2.6);
        }
        return m;
    }

    private static Merchant body() {
        Merchant m = new Merchant(2);
        m.box(Stuff.DARK, -3.1, -2, -1.9, 3.1, 17, 1.9);
        m.box(Stuff.CLOTH, -4.8, 15.2, -2.6, 4.8, 17.7, 2.8);
        m.box(Stuff.CLOTH, -1.8, 13.8, -2.5, 1.8, 16, -1.8);
        for (int i = 0; i < 12; i++) { // a ruff of feathers
            double angle = Math.PI * 2 * (i + 0.5) / 12;
            double x = 3.3 * Math.sin(angle);
            double z = -2.7 * Math.cos(angle);
            m.box(i % 2 == 0 ? Stuff.PLUME : Stuff.FEATHER, x - 1, 15.4 - i % 2 * 0.7, z - 0.35, x + 1, 19.2, z + 0.35)
                    .turn(x, 19.2, z, 26 * Math.cos(angle), 0, 26 * Math.sin(angle));
        }
        // the robe opens at the front
        for (int s : new int[] {1, -1}) {
            m.box(Stuff.CLOTH, s > 0 ? 0.4 : -3.8, -5.4, -2.6, s > 0 ? 3.8 : -0.4, 8, -1.4).turn(s * 2, 8, -2, -1.5, 0, s * 2);
            m.box(Stuff.DARK, s > 0 ? 2.7 : -3.9, -7, -1.8, s > 0 ? 3.9 : -2.7, 9, 1.8).turn(s * 3.4, 9, 0, 0, 0, s * 3);
            m.box(Stuff.LIGHT, s > 0 ? 1.4 : -3, -8.2, -2.9, s > 0 ? 3 : -1.4, 3, -1.9).turn(s * 2.2, 3, -2.2, -2, 0, s * 3);
            m.bar(Stuff.STRAP, 0.95, s * 2.5, 12.6, -3.7, s * 2.7, 17.6, -2.9);
            m.box(Stuff.STRAP, s > 0 ? 2.2 : -3.2, 17.3, -2.9, s > 0 ? 3.2 : -2.2, 18, 1);
        }
        m.box(Stuff.LEATHER, -3.4, 5.2, -2.7, 3.4, 6.6, 2.2);
        // the tail
        for (int i = -1; i <= 1; i++) {
            m.box(i == 0 ? Stuff.PLUME : Stuff.FEATHER, i * 1.9 - 1.1, -9.5 + Math.abs(i), 1.4, i * 1.9 + 1.1, 3, 2.1).turn(i * 1.9, 3, 1.8, -20, 0, i * 9);
        }
        // the bag
        m.box(Stuff.CANVAS, -3.1, 8, -5.1, 3.1, 13.4, -2.5).front(0, 0, 7, 6);
        m.box(Stuff.CANVAS, -3.3, 12.5, -5.3, 3.3, 13.7, -2.4);
        return m;
    }

    private static Merchant arm(int s) {
        Merchant m = new Merchant(10 + s);
        m.box(Stuff.DARK, -1.4, -9.6, -1.5, 1.4, 1.6, 1.5);
        m.box(Stuff.CLOTH, -2, -5, -2.1, 2, 2, 2.1);
        m.box(Stuff.PAD, s > 0 ? -1.4 : -2.4, -1.4, -2.9, s > 0 ? 2.4 : 1.4, 2.5, -2).front(0, 0, 4, 4).turn(0, 1, -2.4, 0, 0, s * 9);
        // short feathers on the outer side
        for (int i = 0; i < 3; i++) {
            m.rag(i == 1 ? Stuff.PLUME : Stuff.FEATHER, s * 2, 1.9 - i % 2 * 1.2, -1.4 + i * 1.4, 0.8, 7.4 + i % 2, 1.6, s * 9);
        }
        // phials in the loops of the sleeve
        m.box(Stuff.GLASS, -0.9, -6.4, -2.4, -0.1, -4.4, -1.4).glow(4);
        m.box(Stuff.GLASS, 0.4, -6.4, -2.4, 1.2, -4.4, -1.4).glow(4);
        return m;
    }

    /** Down to the fist, which is 10 below. */
    private static Merchant forearm(int s) {
        Merchant m = new Merchant(20 + s);
        m.box(Stuff.DARK, -1.5, -4.6, -1.5, 1.5, 1.3, 1.5);
        m.box(Stuff.CLOTH, -1.8, -5.6, -1.8, 1.8, -2.6, 1.8);
        m.box(Stuff.BANDAGE, -1.05, -8.8, -1.05, 1.05, -5, 1.05);
        for (int i = 0; i < 3; i++) { // they hang from behind the arm
            m.box(i == 1 ? Stuff.PLUME : Stuff.FEATHER, i * 1.1 - 1.9, -7.4 + i % 2 * 1.2, 1.3, i * 1.1 - 0.3, 0.8, 1.9).turn(0, 0.8, 1.6, -10, 0, (i - 1) * 4);
        }
        return m;
    }

    /** Closed round a stick that goes up through its middle; the arm comes from behind. */
    private static Merchant fist(int s) {
        Merchant m = new Merchant(25 + s);
        m.box(Stuff.BANDAGE, -1.45, -1.55, 0.3, 1.45, 1.55, 2.1);
        m.box(Stuff.BONE, s > 0 ? 0.6 : -1.7, -1.75, -1.1, s > 0 ? 1.7 : -0.6, 1.75, 1.3); // the back of the hand
        for (int i = 0; i < 4; i++) { // fingers, one above the other
            double y = -1.8 + i * 0.92;
            double out = i == 0 || i == 3 ? 0 : 0.18;
            m.box(Stuff.BONE, -1.55, y, -1.75 - out, 1.75, y + 0.82, -0.65);
            m.box(Stuff.BONE, s > 0 ? -1.75 : 0.75, y, -1.6 - out, s > 0 ? -0.75 : 1.75, y + 0.82, 0.35);
            m.box(Stuff.CLAW, s > 0 ? -1.6 : 1, y + 0.2, 0.3, s > 0 ? -1 : 1.6, y + 0.62, 0.8);
        }
        m.box(Stuff.BONE, s > 0 ? -1.3 : -0.9, 1.6, -1.5, s > 0 ? 0.9 : 1.3, 2.4, 0.5).turn(0, 2, 0, 0, s * 24, 0); // thumb
        return m;
    }

    /** From the hip back to the heel: trousers of feathers. */
    private static Merchant leg(int s) {
        Merchant m = new Merchant(30);
        m.box(Stuff.DARK, -1.6, -8.5, -1.6, 1.6, 1, 1.6);
        m.box(Stuff.FEATHER, -2.3, -5.4, -2.4, 2.3, 0.8, 2.4);
        m.box(Stuff.FEATHER, -1.8, -8.8, -1.9, 1.8, -4.6, 1.9);
        m.box(Stuff.SCALE, -0.95, -12.4, -0.95, 0.95, -8, 0.95);
        for (int i = -1; i <= 1; i++) {
            m.box(Stuff.PLUME, i * 1.3 - 0.75, -9.8 + Math.abs(i) * 1.1, -2.6, i * 1.3 + 0.75, -2.4, -2).turn(i * 1.3, -2.4, -2.3, 3, 0, 0);
            m.box(Stuff.PLUME, i * 1.3 - 0.75, -11 + Math.abs(i) * 1.3, 1.9, i * 1.3 + 0.75, -3, 2.5).turn(i * 1.3, -3, 2.2, -5, 0, 0);
            m.rag(i == 0 ? Stuff.PLUME : Stuff.FEATHER, s * 2.3, -1.6, i * 1.4, 0.6, 7.4 - Math.abs(i), 1.5, s * 3);
        }
        return m;
    }

    /** From the heel down to the claws. */
    private static Merchant shin() {
        Merchant m = new Merchant(31);
        m.box(Stuff.SCALE, -1.15, -1, -1.1, 1.15, 1.1, 1.2);
        m.box(Stuff.SCALE, -0.8, -11, -0.8, 0.8, -0.6, 0.8);
        m.box(Stuff.BANDAGE, -1, -7.4, -1, 1, -4, 1);
        m.box(Stuff.SCALE, -1, -11.4, -1, 1, -9.8, 1);
        return m;
    }

    /** The joint is 1.3 above the ground. Three toes to the front and one to the back, each with a claw. */
    private static Merchant foot(int s) {
        Merchant m = new Merchant(34);
        m.box(Stuff.SCALE, -1.1, -1.1, -1.2, 1.1, 0.7, 1.1);
        double[] turns = {-34, 0, 34};
        for (int i = 0; i < 4; i++) {
            double angle = Math.toRadians(i < 3 ? turns[i] : 180 - s * 14);
            double long1 = i == 3 ? 1.9 : i == 1 ? 3.1 : 2.6;
            double long2 = i == 3 ? 3.2 : i == 1 ? 5.9 : 5;
            double x = Math.sin(angle);
            double z = -Math.cos(angle);
            m.bar(Stuff.SCALE, 1.15, x * 0.5, -0.4, z * 0.5, x * long1, 0, z * long1);
            m.bar(Stuff.SCALE, 0.95, x * (long1 - 0.2), 0, z * (long1 - 0.2), x * long2, -0.8, z * long2);
            m.bar(Stuff.CLAW, 0.6, x * (long2 - 0.3), -0.6, z * (long2 - 0.3), x * (long2 + 1.1), -0.45, z * (long2 + 1.1));
            m.bar(Stuff.CLAW, 0.42, x * (long2 + 0.9), -0.4, z * (long2 + 0.9), x * (long2 + 1.8), -1.1, z * (long2 + 1.8));
        }
        return m;
    }

    /** Hangs from the shoulders between the wings. Longer than a model may be, so it is drawn smaller. */
    private static Merchant cloak() {
        Merchant m = new Merchant(40);
        m.shrink = CLOAK;
        double[] lengths = {25.4, 28.6, 26.8, 29.4, 25};
        for (int i = -2; i <= 2; i++) {
            m.hang(i % 2 == 0 ? Stuff.DARK : Stuff.CLOTH, i * 1.7, 0.8, 0.4, 1.95, lengths[i + 2], -2.6, i * 1.7);
        }
        double[] upper = {17.4, 21, 16.6, 19.4};
        for (int i = 0; i < 4; i++) {
            m.hang(i % 2 == 0 ? Stuff.FEATHER : Stuff.CLOTH, (i - 1.5) * 1.9, 1, 1.4, 1.85, upper[i], -3, (i - 1.5) * 1.6);
        }
        m.box(Stuff.CLOTH, -4.6, -0.8, -0.4, 4.6, 1.6, 2.2);
        m.bar(Stuff.LEATHER, 1.4, -4.2, 1.2, 2.2, 4.6, -12.4, 3.2);
        return m;
    }

    /** A fan of feathers in three layers, from the shoulder down over the arm. */
    private static Merchant wing(int s) {
        Merchant m = new Merchant(45 + s);
        m.shrink = CLOAK;
        double[] lengths = {20, 23.4, 26, 27.6, 26.6};
        for (int i = 0; i < 5; i++) { // the first one is in front
            m.feather(i % 2 == 0 ? Stuff.DARK : Stuff.CLOTH, s * (2 - i * 0.55), 0.6, -1.2 + i * 1.25, 2.1, lengths[i], s * (8 - i * 1.6), 9 - i * 6.5);
        }
        double[] middle = {13.6, 15.6, 17, 16.2};
        for (int i = 0; i < 4; i++) {
            m.feather(i % 2 == 0 ? Stuff.FEATHER : Stuff.LIGHT, s * (2.6 - i * 0.5), 0.9, -0.8 + i * 1.3, 2, middle[i], s * (9.5 - i * 1.4), 8 - i * 6);
        }
        double[] upper = {7, 8.4, 7.6};
        for (int i = 0; i < 3; i++) {
            m.feather(Stuff.PLUME, s * (3 - i * 0.4), 1.2, -0.2 + i * 1.3, 1.9, upper[i], s * (12 - i), 6 - i * 6);
        }
        m.box(Stuff.CLOTH, s > 0 ? -1.4 : -3.2, -0.6, -1.9, s > 0 ? 3.2 : 1.4, 1.7, 3.6);
        return m;
    }

    /** From the ground (0) up; both fists hold it. The hooks for the vials are repeated in MerchantPose. */
    private static Merchant crook() {
        Merchant m = new Merchant(60);
        m.shrink = CROOK;
        double[][] knots = {{0, 0.6, 0}, {0.3, 9, -0.2}, {-0.2, 17, 0.2}, {0, 24, 0}, {0, 31, 0}, {0.2, 37, 0.3}, {0, 41.6, -0.6}};
        for (int i = 0; i + 1 < knots.length; i++) {
            m.bar(Stuff.WOOD, 1.5 - i * 0.03, knots[i][0], knots[i][1] - 0.3, knots[i][2], knots[i + 1][0], knots[i + 1][1] + 0.3, knots[i + 1][2]);
        }
        m.box(Stuff.METAL, -0.7, 0, -0.7, 0.7, 2.2, 0.7);
        m.bar(Stuff.WOOD, 1.6, 0, 41, -0.2, 0, 44, -6);
        m.bar(Stuff.WOOD, 1.45, 0, 40.4, -11.3, 0, 44.3, -5.4);
        m.bar(Stuff.WOOD, 1, 0, 43.6, -5.2, 0, 46.6, -6.6);
        m.bar(Stuff.WOOD, 0.9, 0.2, 34.5, 0.2, 2.2, 37, 1.2);
        m.box(Stuff.METAL, -1.05, 39.2, -1.4, 1.05, 41, 0.7);
        m.box(Stuff.METAL, -0.95, 42.3, -6.1, 0.95, 44.6, -4.4).turn(0, 43.4, -5.2, 28, 0, 0);
        for (int i = 0; i < 3; i++) { // rags and a feather below the clamp
            m.box(i == 1 ? Stuff.STRAP : Stuff.BANDAGE, -0.95, 32 + i * 1.2, -0.95, 0.95, 33 + i * 1.2, 0.95);
        }
        m.box(Stuff.PLUME, 0.7, 26.4, -0.6, 1.1, 32.2, 0.8).turn(0.9, 32.2, 0, 0, 0, 9);
        m.box(Stuff.FEATHER, -1.1, 27.6, -0.4, -0.7, 32.2, 0.9).turn(-0.9, 32.2, 0, 0, 0, -8);
        return m;
    }

    private static Merchant vial(int seed) {
        Merchant m = new Merchant(50 + seed);
        m.box(Stuff.METAL, -0.25, -6.4, -0.25, 0.25, 0.2, 0.25);
        m.box(Stuff.METAL, -0.5, -7, -0.5, 0.5, -6.2, 0.5);
        m.box(Stuff.AMBER, -0.65, -9.8, -0.65, 0.65, -6.9, 0.65).glow(9);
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

    /** A long feather with a narrow end. @param out degrees to the side @param back degrees its end is in front */
    private void feather(Stuff stuff, double x, double top, double z, double wide, double length, double out, double back) {
        box(stuff, x - 0.35, top - length * 0.82, z - wide / 2, x + 0.35, top, z + wide / 2).turn(x, top, z, -back, 0, out);
        box(stuff, x - 0.3, top - length, z - wide * 0.28, x + 0.3, top - length * 0.8, z + wide * 0.28).turn(x, top, z, -back, 0, out);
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
            int left = stuff.ordinal() % COLUMNS * TILE;
            int top = stuff.ordinal() / COLUMNS * TILE;
            for (int y = 0; y < TILE; y++) {
                for (int x = 0; x < TILE; x++) {
                    double noise = random.nextDouble() - 0.5;
                    double patch = patches[y / 3 * TILE + x / 2] - 0.5;
                    double tone = switch (stuff) {
                        case DARK, CLOTH, LIGHT, LEATHER, PAD -> 0.16 * noise + 0.2 * (columns[x] - 0.5) + 0.16 * patch;
                        case BANDAGE -> (y % 4 < 2 ? 0 : -0.42) + 0.12 * noise;
                        case FEATHER -> (y + (x / 3 % 2) * 2) % 5 == 0 ? -0.3 : 0.12 * noise + 0.12 * patch;
                        case PLUME -> (y + x / 3 % 2) % 4 == 0 ? -0.42 : 0.14 * noise + 0.1 * patch;
                        case SCALE -> (y % 2 == 0 ? 0.06 : -0.22) + 0.12 * noise;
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
        String[] eye = {"abba", "bPPc", "bPPc", "dccd"}; // round, with a wide pupil
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 4; x++) {
                int color = switch (eye[y].charAt(x)) {
                    case 'P' -> x + y == 2 ? 0x4A2A10 : 0x120B08;
                    case 'a' -> 0xD98A14;
                    case 'b' -> 0xFFD75A;
                    case 'c' -> 0xFFC22E;
                    default -> 0xB8680C;
                };
                put(image, Stuff.EYE, x, y, color);
            }
        }
        for (int y = 0; y < 4; y++) { // the frame of a shoulder pad
            for (int x = 0; x < 4; x++) {
                put(image, Stuff.PAD, x, y, x % 3 == 0 || y % 3 == 0 ? 0x5A4A46 : 0x211A1B);
            }
        }
        return image;
    }

    private static void put(BufferedImage image, Stuff stuff, int x, int y, int rgb) {
        image.setRGB(stuff.ordinal() % COLUMNS * TILE + x, stuff.ordinal() / COLUMNS * TILE + y, 0xFF000000 | rgb);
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
        double left = stuff.ordinal() % COLUMNS * TILE + u;
        double top = stuff.ordinal() / COLUMNS * TILE + v;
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
