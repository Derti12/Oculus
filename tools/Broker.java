import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The Broker, who takes implants out of heads and belongs to nobody: a hood with hardly a face in it, a heavy cloak in
 * layers that hangs over his left side, steel on the right shoulder and the forearms, bandages, a short sword on the
 * back. On the strap across his chest he carries dead implants, at the belt his tongs and a vial that glows.
 *
 * <p>The same rules as for {@link Amelie}: muted colors whose shadows turn to violet, folds as uneven stripes, torn
 * edges, two layers. The cloth is woven by numbers, see {@link #cloth}, what matters is drawn by hand.
 */
final class Broker {

    private static final String SKIN = "broker";
    private static final String GEAR = "broker_gear";
    private static final String CLOAK = "broker_cloak";

    // from dark to light
    private static final int[] MAROON = {0x23111B, 0x341722, 0x45202A, 0x562A2E, 0x693735, 0x7E483F};
    private static final int[] DARK = {0x121118, 0x1A1922, 0x24232E, 0x2F303C, 0x3C3E4B};
    private static final int[] STEEL = {0x262D3D, 0x374357, 0x4E5F73, 0x6D8292, 0x93A6AD, 0xBDC8C5};
    private static final int[] LEATHER = {0x28181A, 0x3B251F, 0x523628, 0x6B4933, 0x856043};
    private static final int[] WRAP = {0x7E6A5C, 0xA08A73, 0xBEA98A, 0xD6C5A4};
    private static final int[] GLOW = {0x5A1763, 0x9A2C9F, 0xCF4BD0, 0xF59AF0};

    private Broker() {
    }

    static void write() throws IOException {
        PackGenerator.image("assets/oculus/textures/item/npc/" + SKIN + ".png", skin());
        PackGenerator.image("assets/oculus/textures/item/npc/" + CLOAK + ".png", cloak());
        PackGenerator.image("assets/oculus/textures/item/npc/" + GEAR + ".png", gear());
        save("head", Npc.box(4, 8, 4, 8, 8, 8, 0, 0, 0), Npc.box(4, 8, 4, 8, 8, 8, 32, 0, 0.6), hood());
        save("body", Npc.box(4, 8, 6, 8, 12, 4, 16, 16, 0), Npc.box(4, 8, 6, 8, 12, 4, 16, 32, 0.3), torso());
        save("right_arm", Npc.limb(7, 4, 4, 6, 40, 16, 0, 0), Npc.limb(7, 4, 4, 6, 40, 32, 0, 0.27), pauldron());
        save("right_forearm", Npc.limb(7, 2, 4, 8, 40, 16, 4, 0), Npc.limb(7, 2, 4, 8, 40, 32, 4, 0.3), bracer(false));
        save("left_arm", Npc.limb(5, 4, 4, 6, 32, 48, 0, 0), Npc.limb(5, 4, 4, 6, 48, 48, 0, 0.27), drape());
        save("left_forearm", Npc.limb(5, 2, 4, 8, 32, 48, 4, 0), Npc.limb(5, 2, 4, 8, 48, 48, 4, 0.3), bracer(true));
        save("right_leg", Npc.limb(6, 2, 4, 6, 0, 16, 0, 0), Npc.limb(6, 2, 4, 6, 0, 32, 0, 0.34), List.of());
        save("right_shin", Npc.limb(6, 2, 4, 8, 0, 16, 4, 0), Npc.limb(6, 2, 4, 8, 0, 32, 4, 0.3), greave());
        save("left_leg", Npc.limb(6, 2, 4, 6, 16, 48, 0, 0), Npc.limb(6, 2, 4, 6, 0, 48, 0, 0.33), List.of());
        save("left_shin", Npc.limb(6, 2, 4, 8, 16, 48, 4, 0), Npc.limb(6, 2, 4, 8, 0, 48, 4, 0.29), greave());
        model("tongs", String.join(",\n", tongs()));
        // As dream/implant, without light.
        List<String> dead = new ArrayList<>();
        box(dead, "implant", 7.4, 6, 6, 8.6, 10, 10, "", 0);
        box(dead, "steel", 8.6, 6.6, 6.6, 9, 9.4, 9.4, "", 0);
        box(dead, "implant", 9, 7.2, 7.2, 9.3, 8.8, 8.8, "", 0);
        model("implant", String.join(",\n", dead));
    }

    // ── what is more than a skin ─────────────────────────────────

    /** A brim that throws a shadow, its edges beside the face and what hangs behind the neck. */
    private static List<String> hood() {
        List<String> all = new ArrayList<>();
        cloth(all, 3.1, 15.3, 2.3, 12.9, 17.1, 6, 0, 40, 10, 2, "");
        cloth(all, 3.7, 16.2, 4.6, 12.3, 17.5, 12, 0, 43, 9, 8, "");
        cloth(all, 3, 8.1, 2.7, 4.2, 15.4, 5.2, 11, 40, 2, 8, "");
        cloth(all, 11.8, 7.4, 2.7, 13, 15.4, 5.2, 14, 40, 2, 8, "");
        cloth(all, 4.1, 9.6, 12.3, 11.9, 16.6, 13.9, 17, 40, 8, 7, tilt(8, 16.6, 12.3, -7, 0));
        return all;
    }

    private static List<String> torso() {
        List<String> all = new ArrayList<>();
        // The collar hides the chin.
        cloth(all, 3.5, 17.2, 4.6, 12.5, 20.7, 6.4, 26, 40, 9, 4, "");
        cloth(all, 3.3, 18.2, 6.4, 12.7, 20.4, 11.5, 26, 45, 9, 2, "");
        // Two layers down the back, farther away from the heels than from the shoulders.
        cloth(all, 3.1, -2.6, 10.5, 12.9, 19.6, 11, 0, 0, 10, 22, tilt(8, 19.6, 10.5, -7, 0));
        cloth(all, 2.7, 5.4, 11.1, 13.1, 20, 11.7, 11, 0, 11, 15, tilt(8, 19.8, 11, -8, 0));
        // The half that hangs over his left side.
        cloth(all, 3, 4, 4.9, 7.8, 18.6, 5.5, 23, 0, 5, 15, tilt(5, 18.6, 5.2, 3, -3));
        box(all, "steel", 6.6, 15.9, 4.5, 8.6, 16.7, 5, "", 0);
        box(all, "steel", 6.4, 13.5, 4.35, 8.4, 14.3, 4.85, "", 0);
        // A strap from the left shoulder to the right hip with implants that nobody needs any more.
        String across = tilt(9.4, 13.4, 5.4, 0, 38);
        box(all, "leather", 8.7, 7.6, 5.2, 10.1, 18.4, 5.7, across, 0);
        for (int i = 0; i < 3; i++) {
            double y = 8.3 + 3.1 * i;
            box(all, "implant", 8.3, y, 4.6, 10.5, y + 2.2, 5.3, across, 0);
        }
        // The belt, a pouch, the vial.
        box(all, "leather", 3.4, 8.2, 5.3, 12.6, 9.7, 10.7, "", 0);
        box(all, "steel", 7.2, 8, 4.9, 8.9, 9.9, 5.4, "", 0);
        box(all, "pouch", 12.4, 5.9, 7, 13.9, 9.1, 10, "", 0);
        box(all, "steel", 10.3, 7.3, 4, 12.3, 8.1, 6, "", 0);
        box(all, "glow", 10.6, 4.6, 4.3, 12, 7.3, 5.7, "", 15);
        box(all, "steel", 10.3, 3.8, 4, 12.3, 4.6, 6, "", 0);
        box(all, "steel", 10.2, 4.6, 3.9, 10.6, 7.3, 4.3, "", 0);
        box(all, "steel", 12, 4.6, 3.9, 12.4, 7.3, 4.3, "", 0);
        // The sword: the hilt is above the right shoulder.
        String slung = tilt(8, 13, 12.6, 0, -37);
        box(all, "leather", 6.8, 2.6, 12, 9.2, 20.4, 13.6, slung, 0);
        box(all, "wrap", 6.6, 15.4, 11.8, 9.4, 16.8, 13.8, slung, 0);
        box(all, "wrap", 6.6, 9.2, 11.8, 9.4, 10.3, 13.8, slung, 0);
        box(all, "steel", 6.7, 1.6, 11.9, 9.3, 3.6, 13.7, slung, 0);
        box(all, "steel", 5.4, 20.4, 12, 10.6, 21.4, 13.6, slung, 0);
        box(all, "wrap", 7.3, 21.4, 12.2, 8.7, 25.4, 13.4, slung, 0);
        box(all, "steel", 7, 25.4, 12, 9, 26.8, 13.7, slung, 0);
        return all;
    }

    /** Three plates on the right shoulder, one over the other. */
    private static List<String> pauldron() {
        List<String> all = new ArrayList<>();
        box(all, "steel", 7, 9.2, 5.1, 11.7, 11, 10.9, tilt(7, 11, 8, 0, -9), 0);
        box(all, "plate", 9.3, 6.9, 5.2, 12, 9.5, 10.8, tilt(11, 9.5, 8, 0, 7), 0);
        box(all, "plate", 9.9, 4.9, 5.5, 11.9, 7.1, 10.5, tilt(11, 7, 8, 0, 4), 0);
        return all;
    }

    /** The cloak over the left arm; it goes up with it. */
    private static List<String> drape() {
        List<String> all = new ArrayList<>();
        cloth(all, 4, 9.5, 4.8, 9.2, 11, 11.2, 29, 0, 6, 2, "");
        cloth(all, 3.9, -3.4, 4.9, 4.6, 10.6, 11.1, 36, 0, 6, 14, tilt(4.2, 10.6, 8, 0, -5));
        cloth(all, 4.3, -1.6, 10.5, 8.9, 10.4, 11.1, 43, 0, 5, 12, tilt(6, 10.4, 10.8, -4, 0));
        return all;
    }

    private static List<String> bracer(boolean left) {
        List<String> all = new ArrayList<>();
        double x = left ? 4.2 : 11;
        box(all, "plate", x, 4.4, 6.3, x + 0.8, 8.6, 9.7, "", 0);
        box(all, "wrap", left ? 4.5 : 6.6, 3.1, 5.5, left ? 9.4 : 11.5, 3.9, 10.5, "", 0);
        return all;
    }

    private static List<String> greave() {
        List<String> all = new ArrayList<>();
        box(all, "plate", 6.3, 4.2, 5.1, 9.7, 8.4, 5.8, "", 0);
        box(all, "steel", 6.9, 8, 4.8, 9.1, 9.5, 5.8, "", 0);
        return all;
    }

    /** What he takes implants out with: held at its middle, the jaws are at the top. */
    private static List<String> tongs() {
        List<String> all = new ArrayList<>();
        for (int side = -1; side <= 1; side += 2) {
            double x = 8 + side * 0.9;
            box(all, "wrap", x - 0.35, 3.5, 7.6, x + 0.35, 8, 8.4, tilt(8, 9, 8, 0, side * 7), 0);
            box(all, "steel", x - 0.35, 9, 7.6, x + 0.35, 13, 8.4, tilt(8, 9, 8, 0, side * 7), 0);
            box(all, "steel", 8 + side * 0.55 - 0.3, 12.6, 7.5, 8 + side * 0.55 + 0.3, 14.6, 8.5, tilt(8, 13, 8, 0, side * 14), 0);
        }
        box(all, "steel", 7.2, 7.8, 7.4, 8.8, 9.3, 8.6, "", 0);
        box(all, "glow", 7.6, 8.1, 7.2, 8.4, 8.9, 8.8, "", 12);
        return all;
    }

    private static String tilt(double x, double y, double z, double forward, double aside) {
        return String.format(Locale.ROOT, ", \"rotation\": { \"origin\": [%s, %s, %s], \"x\": %s, \"y\": 0, \"z\": %s }", x, y, z, forward, aside);
    }

    /** A piece of cloth; its narrow sides have the color of the pixels beside them. @param u,v,w,h on the picture of the cloak */
    private static void cloth(List<String> to, double x0, double y0, double z0, double x1, double y1, double z1, int u, int v, int w, int h, String turn) {
        boolean flat = x1 - x0 > z1 - z0;
        String wide = uv("cloak", u, v, w, h);
        String left = uv("cloak", u, v, 1, h);
        String right = uv("cloak", u + w - 1, v, 1, h);
        String top = uv("cloak", u, v, w, 1);
        boolean deep = Math.min(x1 - x0, z1 - z0) > 2; // it is seen from every side
        element(to, x0, y0, z0, x1, y1, z1, turn, 0, flat || deep ? wide : left, flat || deep ? wide : right, flat && !deep ? left : wide,
                flat && !deep ? right : wide, top, h > 2 ? null : top);
    }

    /** Something hard: every side is cut out of the patch of this material. */
    private static void box(List<String> to, String material, double x0, double y0, double z0, double x1, double y1, double z1, String turn, int light) {
        int patch = List.of("steel", "plate", "leather", "pouch", "wrap", "glow", "implant").indexOf(material);
        int u = patch % 4 * 8;
        int v = patch / 4 * 8;
        boolean whole = material.equals("plate") || material.equals("pouch") || material.equals("implant");
        String[] faces = new String[6];
        double[][] sizes = {{x1 - x0, y1 - y0}, {x1 - x0, y1 - y0}, {z1 - z0, y1 - y0}, {z1 - z0, y1 - y0}, {x1 - x0, z1 - z0}, {x1 - x0, z1 - z0}};
        for (int i = 0; i < 6; i++) {
            int w = material.equals("implant") ? 4 : whole ? 8 : (int) Math.clamp(Math.round(sizes[i][0]), 1, 8);
            int h = material.equals("implant") ? 4 : whole ? 8 : (int) Math.clamp(Math.round(sizes[i][1]), 1, 8);
            if (whole && (sizes[i][0] < 1 || sizes[i][1] < 1)) { // an edge
                w = 1;
                h = 1;
            }
            faces[i] = uv("gear", u, v, w, h);
        }
        element(to, x0, y0, z0, x1, y1, z1, turn, light, faces[0], faces[1], faces[2], faces[3], faces[4], faces[5]);
    }

    private static void element(List<String> to, double x0, double y0, double z0, double x1, double y1, double z1, String turn, int light,
                                String north, String south, String east, String west, String up, String down) {
        to.add(String.format(Locale.ROOT, "    { \"from\": [%.2f, %.2f, %.2f], \"to\": [%.2f, %.2f, %.2f]%s%s, \"faces\": { \"north\": %s, \"south\": %s, \"east\": %s, \"west\": %s, \"up\": %s%s } }",
                x0, y0, z0, x1, y1, z1, turn, light > 0 ? ", \"light_emission\": " + light : "", north, south, east, west, up,
                down == null ? "" : ", \"down\": " + down));
    }

    private static String uv(String texture, int u, int v, int w, int h) {
        double k = texture.equals("gear") ? 0.5 : 0.25;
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
     * @param hangs folds from top to bottom; otherwise across, as on a sleeve
     * @param light how light it is on the whole, from 0 to 1
     * @param torn  pixels that the lower edge is shorter at most
     */
    private static void cloth(BufferedImage image, int u, int v, int w, int h, int[] colors, boolean hangs, double light, int torn, int seed) {
        for (int x = 0; x < w; x++) {
            int end = h - (int) Math.round(torn * Math.pow(noise(x / 2, 7, seed), 1.4) + (torn > 0 ? 1.4 * noise(x, 9, seed) : 0));
            for (int y = 0; y < end; y++) {
                double fold = hangs ? waves(x / 1.7, y / 7.0, seed) : waves(x / 3.0, y / 1.6, seed);
                double streak = hangs ? noise(x, (y + 3 * x) / 3, seed + 1) : noise((x + y) / 2, y, seed + 1);
                double much = light + 0.95 * (fold - 0.5) + 0.34 * (streak - 0.5) - (torn > 0 && y >= end - 2 ? 0.16 : 0);
                set(image, u + x, v + y, colors[(int) Math.clamp(Math.round(much * (colors.length - 1)), 0, colors.length - 1)]);
            }
        }
    }

    private static void set(BufferedImage image, int x, int y, int color) {
        image.setRGB(x, y, 0xFF000000 | color);
    }

    private static void clear(BufferedImage image, int x, int y, int w, int h) {
        for (int i = 0; i < w * h; i++) {
            image.setRGB(x + i % w, y + i / w, 0);
        }
    }

    // ── pictures ─────────────────────────────────────────────────

    private static BufferedImage skin() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        // The head: nothing but shade, a cloth over mouth and nose, and two eyes one has to look for.
        cloth(image, 8, 0, 16, 8, DARK, false, 0.1, 0, 3);
        cloth(image, 0, 8, 32, 8, DARK, false, 0.12, 0, 4);
        String[] face = {"00000000", "00000000", "00100100", "01111110", "01e11e10", "23322332", "12333321", "01222210"};
        int[] shades = {0x0D0A10, 0x17131B, 0x242A38, 0x313B4C};
        for (int i = 0; i < 64; i++) {
            char pixel = face[i / 8].charAt(i % 8);
            set(image, 8 + i % 8, 8 + i / 8, pixel == 'e' ? 0x6A8795 : shades[pixel - '0']);
        }
        // The hood, open before the face.
        cloth(image, 40, 0, 8, 8, MAROON, false, 0.62, 0, 11);
        cloth(image, 32, 8, 32, 8, MAROON, true, 0.5, 0, 12);
        clear(image, 41, 9, 6, 7);
        for (int y = 9; y < 16; y++) { // it is darker inside
            set(image, 40, y, MAROON[y % 3 == 0 ? 0 : 1]);
            set(image, 47, y, MAROON[y % 3 == 1 ? 0 : 1]);
        }
        // Body: a dark shirt, and a quilted coat over it that is open in the middle.
        cloth(image, 16, 16, 24, 16, DARK, false, 0.45, 0, 21);
        cloth(image, 20, 32, 8, 4, MAROON, false, 0.45, 0, 22);
        cloth(image, 16, 36, 24, 12, MAROON, false, 0.42, 0, 23);
        clear(image, 23, 37, 2, 11);
        clear(image, 22, 41, 1, 7);
        for (int y = 38; y < 46; y += 3) { // laced
            set(image, 23, y, LEATHER[3]);
            set(image, 24, y, LEATHER[2]);
        }
        limb(image, 40, 16, 40, 32, 31);
        limb(image, 32, 48, 48, 48, 41);
        leg(image, 0, 16, 0, 32, 51);
        leg(image, 16, 48, 0, 48, 61);
        return image;
    }

    /** A sleeve, steel below the elbow, a glove whose fingers are bandaged. */
    private static void limb(BufferedImage image, int u, int v, int u2, int v2, int seed) {
        cloth(image, u + 4, v, 8, 4, DARK, false, 0.4, 0, seed);
        cloth(image, u, v + 4, 16, 12, DARK, false, 0.5, 0, seed + 1);
        cloth(image, u, v + 13, 16, 3, LEATHER, false, 0.35, 0, seed + 2);
        cloth(image, u + 8, v, 4, 4, LEATHER, false, 0.2, 0, seed + 2);
        cloth(image, u2, v2 + 4, 16, 4, MAROON, false, 0.4, 1, seed + 3);
        for (int x = 0; x < 16; x++) {
            boolean edge = x % 4 == 0;
            set(image, u2 + x, v2 + 8, STEEL[edge ? 2 : x % 4 == 1 ? 4 : 3]);
            set(image, u2 + x, v2 + 9, STEEL[edge ? 1 : x % 4 == 2 ? 3 : 2]);
            set(image, u2 + x, v2 + 10, STEEL[edge ? 1 : 2]);
            set(image, u2 + x, v2 + 11, LEATHER[1 + (int) (noise(x, 1, seed) * 3)]);
            set(image, u2 + x, v2 + 12, STEEL[edge ? 1 : 3]);
            if (noise(x / 3, 2, seed) > 0.3) {
                set(image, u2 + x, v2 + 14, WRAP[1 + (int) (noise(x, 3, seed) * 2.9)]);
            }
        }
    }

    /** Trousers and boots, over them the skirts of the coat and steel. */
    private static void leg(BufferedImage image, int u, int v, int u2, int v2, int seed) {
        cloth(image, u + 4, v, 4, 4, DARK, false, 0.4, 0, seed);
        cloth(image, u, v + 4, 16, 8, DARK, false, 0.5, 0, seed + 1);
        cloth(image, u, v + 12, 16, 4, LEATHER, false, 0.35, 0, seed + 2);
        cloth(image, u + 8, v, 4, 4, LEATHER, false, 0.1, 0, seed + 2);
        cloth(image, u2, v2 + 4, 16, 6, MAROON, true, 0.45, 3, seed + 3);
        for (int x = 0; x < 16; x++) {
            boolean edge = x % 4 == 0;
            boolean front = x / 4 == 1;
            set(image, u2 + x, v2 + 10, LEATHER[1 + (int) (noise(x, 4, seed) * 3)]);
            if (front || x / 4 != 3) {
                set(image, u2 + x, v2 + 11, STEEL[edge ? 2 : x % 4 == 1 ? 4 : 3]);
                set(image, u2 + x, v2 + 12, STEEL[edge ? 1 : 3]);
            }
            set(image, u2 + x, v2 + 13, LEATHER[1 + (int) (noise(x, 5, seed) * 3)]);
            if (front) {
                set(image, u2 + x, v2 + 14, STEEL[edge ? 2 : 3]);
                set(image, u2 + x, v2 + 15, STEEL[edge ? 1 : 2]);
            }
        }
    }

    /** 64x64: the pieces of the cloak and of the hood. */
    private static BufferedImage cloak() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        cloth(image, 0, 0, 10, 22, MAROON, true, 0.34, 5, 101);
        cloth(image, 11, 0, 11, 15, MAROON, true, 0.52, 5, 102);
        cloth(image, 23, 0, 5, 15, MAROON, true, 0.55, 5, 103);
        cloth(image, 29, 0, 6, 2, MAROON, false, 0.62, 0, 104);
        cloth(image, 36, 0, 6, 14, MAROON, true, 0.52, 4, 105);
        cloth(image, 43, 0, 5, 12, MAROON, true, 0.44, 4, 106);
        cloth(image, 0, 40, 10, 2, MAROON, false, 0.66, 0, 107);
        cloth(image, 0, 43, 9, 8, MAROON, false, 0.62, 0, 108);
        cloth(image, 11, 40, 2, 8, MAROON, true, 0.55, 2, 109);
        cloth(image, 14, 40, 2, 8, MAROON, true, 0.55, 1, 110);
        cloth(image, 17, 40, 8, 7, MAROON, true, 0.5, 2, 111);
        cloth(image, 26, 40, 9, 4, MAROON, false, 0.48, 1, 112);
        cloth(image, 26, 45, 9, 2, MAROON, false, 0.42, 0, 113);
        return image;
    }

    /** 32x32: a patch of every material. */
    private static BufferedImage gear() {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(5);
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                int light = y == 0 || y == 4 ? 4 : y == 3 || y == 7 ? 2 : 3;
                set(image, x, y, STEEL[Math.clamp(light - (x % 4 == 3 ? 1 : 0) + (random.nextInt(7) == 0 ? 1 : 0), 0, 5)]);
                boolean rim = x == 0 || y == 7 || x == 7;
                int plate = y == 0 ? 4 : rim ? 1 : x + y < 6 ? 3 : 2;
                set(image, 8 + x, y, STEEL[(x == 1 || x == 6) && y == 1 ? 5 : x == 5 && y > 2 && y < 6 ? 1 : plate]);
                set(image, 16 + x, y, LEATHER[x == 0 ? 3 : random.nextInt(5) == 0 ? 3 : 1 + (y / 2 + x) % 2]);
                set(image, 24 + x, y, LEATHER[y == 0 || y == 3 ? 4 : x == 0 || x == 7 || y == 7 ? 1 : y == 4 ? 1 : 2]);
                set(image, x, 8 + y, WRAP[Math.clamp(2 - y % 2 + (x + y) % 3 / 2 + (random.nextInt(6) == 0 ? 1 : 0), 0, 3)]);
                set(image, 8 + x, 8 + y, GLOW[y == 0 ? 3 : Math.clamp(3 - (y + 1) / 2 - (x + y) % 2, 0, 3)]);
            }
        }
        // A dead implant: a round plate with a lens in which there is no light.
        String[] implant = {"2453", "4rr3", "50r3", "2331"};
        for (int i = 0; i < 16; i++) {
            char pixel = implant[i / 4].charAt(i % 4);
            set(image, 16 + i % 4, 8 + i / 4, pixel == 'r' ? 0x5B2A33 : STEEL[pixel - '0']);
        }
        return image;
    }

    private static void save(String name, Npc.Cube inner, Npc.Cube outer, List<String> more) throws IOException {
        StringBuilder elements = new StringBuilder(inner + ",\n" + outer);
        more.forEach(each -> elements.append(",\n").append(each));
        model(name, elements.toString());
    }

    private static void model(String name, String elements) throws IOException {
        PackGenerator.write("assets/oculus/models/item/npc/broker/" + name + ".json", """
                {
                  "texture_size": [64, 64],
                  "textures": { "skin": "oculus:item/npc/%s", "gear": "oculus:item/npc/%s", "cloak": "oculus:item/npc/%s", "particle": "oculus:item/npc/%s" },
                  "elements": [
                %s
                  ]
                }
                """.formatted(SKIN, GEAR, CLOAK, CLOAK, elements));
        PackGenerator.write("assets/oculus/items/npc/broker/" + name + ".json", """
                {
                  "model": { "type": "minecraft:model", "model": "oculus:item/npc/broker/%s" }
                }
                """.formatted(name));
    }
}
