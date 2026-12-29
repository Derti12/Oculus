import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * The interface of a conversation with something that is no human: a slab dark with age, moss on its lit edge and rust
 * on the other, cracks, dead twigs that hold it from both sides and small dull mushrooms, which grow in it and out of
 * it. The sheet itself is as big as the one of {@link Paper}; around it there is room for what grows. Sizes are
 * repeated in TalkText.java.
 */
final class Grim {

    /** Room beside the sheet, above and below it. */
    static final int SIDE = 32;
    static final int ABOVE = 30;
    static final int WIDTH = Paper.WIDTH + 2 * SIDE;
    static final int HEIGHT = ABOVE + Paper.HEIGHT + 4;
    /** Above the plate on the left. */
    static final int PLATE_ABOVE = 9;

    private static final int LINE = 0x090604;
    private static final int[] SLAB = {0x15100B, 0x1A140D, 0x201910, 0x261E13};
    private static final int[] MOSS = {0x2E3413, 0x444D1A, 0x5F6A22};
    private static final int[] RUST = {0x2C140A, 0x47200F, 0x653015};
    private static final int[] TWIG = {0x120B09, 0x21140F, 0x33211A};
    /** Outside of the window they must be seen before anything, inside they nearly are not. */
    private static final int[] CAP = {0x1C2722, 0x2E3F37, 0x476054, 0x7D9C82};
    private static final int[] FAINT = {0x19160F, 0x252A20, 0x2D382D, 0x44564A};

    private final BufferedImage image;
    private final int left;
    private final int top;
    private final int width;
    private final int height;
    private final Random random;

    private Grim(BufferedImage image, int left, int top, int width, int height, int seed) {
        this.image = image;
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
        random = new Random(seed);
    }

    // ── slab ─────────────────────────────────────────────────────

    private void dot(int x, int y, int rgb) {
        int px = left + x;
        int py = top + y;
        if (px >= 0 && py >= 0 && px < image.getWidth() && py < image.getHeight()) {
            image.setRGB(px, py, 0xFF000000 | rgb);
        }
    }

    private boolean inner(int x, int y) {
        return x > 1 && y > 1 && x < width - 2 && y < height - 2;
    }

    /** @param bite how deep pieces are broken out of the edge */
    private void slab(int bite) {
        int[] up = ragged(width, bite);
        int[] down = ragged(width, bite);
        int[] before = ragged(height, bite);
        int[] behind = ragged(height, bite);
        double[][] grain = new double[height / 5 + 3][width / 9 + 3];
        for (double[] row : grain) {
            for (int i = 0; i < row.length; i++) {
                row[i] = random.nextDouble();
            }
        }
        boolean[][] solid = new boolean[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                solid[y][x] = y >= up[x] && y < height - down[x] && x >= before[y] && x < width - behind[y];
            }
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (!solid[y][x]) {
                    continue;
                }
                double tone = smooth(grain, x / 9.0, y / 5.0) * 3.2 + ((x + y) % 2 == 0 ? 0.25 : -0.25) + 0.5 - 0.9 * y / height;
                int rgb = SLAB[Math.clamp((int) tone, 0, 3)];
                if (edge(solid, x, y, 1)) {
                    rgb = LINE;
                } else if (!at(solid, x, y - 2) || !at(solid, x - 2, y)) {
                    rgb = random.nextInt(9) == 0 ? RUST[1] : MOSS[!at(solid, x, y - 2) ? random.nextInt(4) == 0 ? 1 : 2 : 1];
                } else if (!at(solid, x, y + 2) || !at(solid, x + 2, y)) {
                    rgb = RUST[random.nextInt(4) == 0 ? 2 : 1];
                } else if (!at(solid, x, y - 3) && random.nextInt(3) == 0) {
                    rgb = MOSS[0];
                } else if ((!at(solid, x, y + 3) || !at(solid, x + 3, y)) && random.nextInt(2) == 0) {
                    rgb = RUST[0];
                }
                dot(x, y, rgb);
            }
        }
    }

    private int[] ragged(int length, int bite) {
        int[] deep = new int[length];
        for (int i = 0; i < length; i += 3 + random.nextInt(8)) {
            int cut = random.nextInt(5) < 3 ? 0 : 1 + random.nextInt(Math.max(1, bite));
            for (int j = i; j < Math.min(length, i + 3 + random.nextInt(4)); j++) {
                deep[j] = Math.min(bite, cut);
            }
        }
        return deep;
    }

    private static boolean at(boolean[][] solid, int x, int y) {
        return y >= 0 && x >= 0 && y < solid.length && x < solid[0].length && solid[y][x];
    }

    private static boolean edge(boolean[][] solid, int x, int y, int by) {
        return !at(solid, x - by, y) || !at(solid, x + by, y) || !at(solid, x, y - by) || !at(solid, x, y + by);
    }

    private static double smooth(double[][] grain, double u, double v) {
        int i = (int) u;
        int j = (int) v;
        double s = u - i;
        double t = v - j;
        return (grain[j][i] * (1 - s) + grain[j][i + 1] * s) * (1 - t) + (grain[j + 1][i] * (1 - s) + grain[j + 1][i + 1] * s) * t;
    }

    /** From an edge into the slab. */
    private void crack(double x, double y, double dx, double dy, int length) {
        for (int i = 0; i < length; i++) {
            if (inner((int) x, (int) y)) {
                dot((int) x, (int) y, LINE);
                if (inner((int) x + 1, (int) y + 1) && random.nextInt(3) > 0) {
                    dot((int) x + 1, (int) y + 1, RUST[i < length / 3 ? 1 : 0]);
                }
            }
            if (random.nextInt(9) == 0 && length > 8) {
                crack(x, y, dy + random.nextDouble() - 0.5, dx + random.nextDouble() - 0.5, length / 3);
            }
            x += dx + (random.nextDouble() - 0.5) * 1.1;
            y += dy + (random.nextDouble() - 0.5) * 1.1;
        }
    }

    /** Signs somebody has scratched; one sees them only when one looks for them. */
    private void runes(int x, int y, String... rows) {
        for (int j = 0; j < rows.length; j++) {
            for (int i = 0; i < rows[j].length(); i++) {
                if (rows[j].charAt(i) == 'x' && inner(x + i, y + j)) {
                    dot(x + i, y + j, 0x33261A);
                }
            }
        }
    }

    // ── what grows ───────────────────────────────────────────────

    /** A dead twig with thinner ones on it. @param angle degrees, 90 is straight up */
    private void twig(double x, double y, double angle, double length, double thick) {
        double bend = random.nextDouble() * 5 - 2.5;
        for (double gone = 0; gone < length; gone += 0.5) {
            double now = Math.max(0.6, thick * (1 - 0.75 * gone / length));
            for (double side = -now; side <= now; side += 0.5) {
                double a = Math.toRadians(angle + 90);
                dot((int) Math.round(x + Math.cos(a) * side), (int) Math.round(y - Math.sin(a) * side),
                        side < -now + 0.6 && now > 0.9 ? TWIG[2] : side > now - 0.6 && now > 0.9 ? TWIG[0] : TWIG[1]);
            }
            x += Math.cos(Math.toRadians(angle)) * 0.5;
            y -= Math.sin(Math.toRadians(angle)) * 0.5;
            angle += bend * 0.35 + (random.nextDouble() - 0.5) * 9;
            if (length > 9 && gone > length * 0.25 && random.nextInt(15) == 0) {
                twig(x, y, angle + (random.nextBoolean() ? 1 : -1) * (28 + random.nextInt(22)), (length - gone) * 0.65, thick * 0.6);
            }
        }
    }

    /**
     * A mushroom: "o" is the line around it, 0 to 3 are the shades of the cap, s the stem.
     *
     * @param x,y  the lowest dot of its stem
     * @param kind which of {@link #SHAPES}
     */
    private void mushroom(int x, int y, int kind, boolean faint) {
        String[] rows = SHAPES[kind].split("/");
        int[] shades = faint ? FAINT : CAP;
        for (int j = 0; j < rows.length; j++) {
            for (int i = 0; i < rows[j].length(); i++) {
                char c = rows[j].charAt(i);
                int px = x - rows[j].length() / 2 + i;
                int py = y - rows.length + 1 + j;
                if (c == '.' || faint && (c == 'o' || !inner(px, py))) {
                    continue;
                }
                dot(px, py, c == 'o' ? LINE : c == 's' ? faint ? 0x29271D : 0x4B4A3A : c == 't' ? faint ? 0x211E16 : 0x34332A : shades[c - '0']);
            }
        }
    }

    private static final String[] SHAPES = {
            "..ooooo../.o12321o./o1223221o/o1131121o/oo01110oo/..ostoo../..osto.../..osto.../..osto...",
            "..ooo../.o123o./o11231o/o01110o/.oosoo./..oso../..oso..",
            ".ooo./o123o/o011o/.oso./.oso.",
            "...o.../..o2o../..o3o../.o121o./.o011o./..oso../..oso../..oso../...so../..oso..",
            "oooooo./o12231o/.o0110o/..oooo.",
            ".oooooo/o13221o/o0110o./.oooo.."};

    private void sheet() {
        slab(2);
        for (int[] at : new int[][] {{34, 0, 0, 1, 13}, {118, 0, 0, 1, 9}, {205, 0, 0, 1, 15}, {width - 1, 18, -1, 0, 16}, {width - 1, 41, -1, 0, 11},
                {0, 30, 1, 0, 12}, {71, height - 1, 0, -1, 9}, {158, height - 1, 0, -1, 12}, {238, height - 1, 0, -1, 8}}) {
            crack(at[0], at[1], at[2], at[3], at[4]);
        }
        runes(226, 12, "..x..x..", ".x.xx.x.", "x..xx..x", ".x.xx.x.", "..x..x..", "...xx...", "..x..x..");
        runes(203, 37, "x.x.x", ".xxx.", "..x..", "..x..", ".x.x.");
        // hardly to be seen, in the dark part behind the words
        mushroom(251, 52, 0, true);
        mushroom(243, 53, 1, true);
        mushroom(259, 53, 2, true);
        mushroom(219, 53, 3, true);
        mushroom(12, 53, 2, true);
        mushroom(186, 53, 2, true);
    }

    // ── pictures ─────────────────────────────────────────────────

    /** The window with the words and everything around it. @param step while it unfolds: 0 to 2, the last one is open */
    static BufferedImage window(int step) {
        BufferedImage whole = Hud.empty(WIDTH, HEIGHT);
        int high = new int[] {5, 28, Paper.HEIGHT}[step];
        Grim grim = new Grim(whole, SIDE, ABOVE + (Paper.HEIGHT - high) / 2, Paper.WIDTH, high, 7);
        if (step < 2) {
            grim.slab(1);
            return whole;
        }
        // the twigs come from behind it
        grim.twig(3, 50, 128, 46, 2.6);
        grim.twig(2, 34, 112, 40, 1.8);
        grim.twig(6, 54, 158, 28, 1.6);
        grim.twig(Paper.WIDTH - 4, 52, 58, 52, 2.6);
        grim.twig(Paper.WIDTH - 3, 28, 72, 36, 1.7);
        grim.twig(Paper.WIDTH - 6, 54, 18, 26, 1.5);
        // out of the upper edge, the right one and the left one
        grim.mushroom(228, 3, 1, false);
        grim.mushroom(220, 3, 0, false);
        grim.mushroom(212, 3, 2, false);
        grim.mushroom(252, 3, 3, false);
        grim.mushroom(166, 3, 2, false);
        grim.mushroom(161, 3, 3, false);
        grim.sheet();
        grim.mushroom(Paper.WIDTH + 1, 38, 4, false);
        grim.mushroom(Paper.WIDTH + 2, 45, 4, false);
        grim.mushroom(-2, 22, 5, false);
        return whole;
    }

    /** For the name: a board with a broken end. */
    static BufferedImage tag(int width) {
        BufferedImage image = Hud.empty(width, Paper.TAG_HEIGHT);
        Grim grim = new Grim(image, 0, 0, width, Paper.TAG_HEIGHT, 100 + width);
        grim.slab(1);
        grim.crack(width - 1, 7, -1, 0, 9);
        for (int y = 0; y < Paper.TAG_HEIGHT; y++) { // splinters
            int cut = new int[] {5, 4, 2, 0, 1, 3, 5, 6, 4, 2, 1, 0, 0, 2, 3, 5, 6, 7, 8}[y];
            for (int x = width - cut; x < width; x++) {
                image.setRGB(x, y, 0);
            }
            image.setRGB(width - cut - 1, y, 0xFF000000 | LINE);
        }
        return image;
    }

    /** Grows where the paper has its clip. Empty below: the game wants a letter to be higher than its place above the line. */
    static BufferedImage growth() {
        BufferedImage image = Hud.empty(7, 26);
        Grim grim = new Grim(image, 0, 0, 7, 17, 5);
        grim.mushroom(3, 15, 1, false);
        return image;
    }

    /** The plate on the left; {@link #PLATE_ABOVE} higher than {@link Holo#plate}. */
    static BufferedImage plate(int rows) {
        int high = Holo.PLATE_HEAD + rows * Holo.PLATE_ROW + Holo.PLATE_FOOT;
        BufferedImage image = Hud.empty(Holo.PLATE_WIDTH, high + PLATE_ABOVE);
        Grim grim = new Grim(image, 0, PLATE_ABOVE, Holo.PLATE_WIDTH, high, 23);
        grim.mushroom(112, 3, 0, false);
        grim.mushroom(120, 3, 2, false);
        grim.mushroom(103, 3, 2, false);
        grim.slab(1);
        grim.crack(Holo.PLATE_WIDTH - 1, 40, -1, 0, 10);
        grim.crack(0, 70, 1, 0, 9);
        for (int x = 6; x < Holo.PLATE_WIDTH - 6; x++) { // under the line that shows how long it stays
            grim.dot(x, 16, RUST[0]);
            grim.dot(x, 17, RUST[0]);
        }
        grim.mushroom(118, high - 4, 1, true);
        return image;
    }

    /** A strip for an answer. @param hot it is chosen */
    static BufferedImage option(int width, boolean hot) {
        BufferedImage image = Hud.empty(width, Holo.OPTION_HEIGHT);
        Grim grim = new Grim(image, 0, 0, width, Holo.OPTION_HEIGHT, 300 + width);
        grim.slab(1);
        grim.crack(width - 1, 6, -1, 0, 8);
        if (hot) { // the same strip, but the moss on it glows
            for (int y = 0; y < Holo.OPTION_HEIGHT; y++) {
                for (int x = 0; x < width; x++) {
                    int now = image.getRGB(x, y);
                    int rgb = now & 0xFFFFFF;
                    if (now >>> 24 == 255 && rgb != LINE) {
                        boolean lit = rgb == MOSS[1] || rgb == MOSS[2];
                        grim.dot(x, y, lit ? 0x93A03A : PackGenerator.mix(rgb, 0x5A6424, 0.72));
                    }
                }
            }
        }
        for (int y = 3; y < Holo.OPTION_HEIGHT - 3; y++) {
            grim.dot(15, y, hot ? 0x93A03A : MOSS[0]);
        }
        if (!hot) {
            grim.mushroom(width - 9, Holo.OPTION_HEIGHT - 3, 2, true);
        }
        return image;
    }
}
