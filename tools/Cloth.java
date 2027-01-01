import java.awt.image.BufferedImage;

/**
 * The interface of a conversation with the Broker, made of what he wears: a board of dark leather with a seam, steel at
 * its corners and bandages around its ends; behind it his torn cloak, whose ribbons stand off to both sides, and the hilt
 * of his sword; at the right edge hangs the lamp with the violet light. Words stand on the leather only, where it is calm.
 * The room around the sheet is the one of {@link Grim}. Sizes are repeated in TalkText.java.
 */
final class Cloth {

    // from dark to light, as in Broker.java
    private static final int LINE = 0x0B0709;
    private static final int[] HIDE = {0x150F10, 0x1A1313, 0x201716, 0x281D19};
    private static final int[] MAROON = {0x25121B, 0x38191F, 0x4B2127, 0x5C2B2B, 0x6D3830, 0x7F4837};
    private static final int[] STEEL = {0x262D44, 0x3B4862, 0x56697F, 0x7690A0, 0x9DB5BA, 0xCBD9D6};
    private static final int[] WRAP = {0x7C685C, 0xA38B76, 0xC2AC90, 0xDCCBAE};
    private static final int[] GLOW = {0x8A2A9A, 0xC94BD0, 0xEE82F0, 0xFAC4F8};

    private final BufferedImage image;
    private final int left;
    private final int top;
    private final int width;
    private final int height;
    private final int seed;

    private Cloth(BufferedImage image, int left, int top, int width, int height, int seed) {
        this.image = image;
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
        this.seed = seed;
    }

    private double noise(int x, int y, int salt) {
        int h = x * 374761393 + y * 668265263 + (seed * 31 + salt) * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536.0;
    }

    private void dot(int x, int y, int rgb) {
        int px = left + x;
        int py = top + y;
        if (px >= 0 && py >= 0 && px < image.getWidth() && py < image.getHeight()) {
            image.setRGB(px, py, 0xFF000000 | rgb);
        }
    }

    // ── pieces ───────────────────────────────────────────────────

    /** The board: leather with a worn rim, lit from above. @param seam whether it is sewn along the rim */
    private void leather(boolean seam) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                boolean corner = (x == 0 || x == width - 1) && (y == 0 || y == height - 1);
                if (corner) {
                    continue;
                }
                double grain = noise(x / 5, y / 3, 1) * 0.9 + noise(x / 2, y, 2) * 0.6 + noise(x / 17, y / 9, 3) * 1.1;
                int rgb = HIDE[Math.clamp((int) grain, 0, 3)];
                if (x == 0 || y == 0 || x == width - 1 || y == height - 1) {
                    rgb = LINE;
                } else if (y == 1) {
                    rgb = noise(x / 3, 0, 4) > 0.3 ? 0x5A3B2A : 0x452C22;
                } else if (x == 1) {
                    rgb = 0x3A2620;
                } else if (y == height - 2 || x == width - 2) {
                    rgb = 0x0F0A0C;
                }
                dot(x, y, rgb);
            }
        }
        if (seam) {
            for (int x = 7; x < width - 8; x += 5) {
                for (int y : new int[] {3, height - 4}) {
                    boolean lost = noise(x, y, 5) < 0.12; // a stitch is missing
                    for (int i = 0; i < 3 && !lost; i++) {
                        dot(x + i, y, i == 1 ? 0x8B7362 : 0x6B5548);
                        dot(x + i, y + 1, 0x0F0A0C);
                    }
                }
            }
        }
    }

    /** An end of the cloak that the wind has torn: wide at first, then a point. @param way 1: to the right */
    private void ribbon(double x, double y, int way, int length, double wide, double falls, int tone) {
        double phase = noise(tone, length, 6) * 6;
        for (int i = 0; i < length; i++) {
            double part = (double) i / length;
            double middle = y + falls * part * part + 1.6 * Math.sin(phase + i * 0.28) * part;
            double half = wide * (1 - 0.55 * part) / 2;
            int px = (int) Math.round(x + way * i);
            int from = (int) Math.round(middle - half);
            int to = (int) Math.round(middle + half);
            if (i >= length - 3 && noise(i, tone, 7) < 0.5) {
                to--; // torn
            }
            for (int py = from; py <= to; py++) {
                double fold = noise((py - from) / 2, tone, 8) * 2.4 + 1.3 * noise(i / 5, py - from, 9) + 1.5 - 2.2 * part;
                int rgb = MAROON[Math.clamp((int) fold, 0, 5)];
                dot(px, py, py == to || i == length - 1 ? 0x1A0D14 : py == from ? MAROON[Math.clamp((int) fold + 1, 0, 5)] : rgb);
            }
        }
    }

    /** A bandage around the board. */
    private void bandage(int x, int wide, int lean) {
        for (int y = -1; y <= height; y++) {
            int at = x + lean * y / height;
            for (int i = 0; i < wide; i++) {
                boolean edge = i == 0 || i == wide - 1;
                int tone = edge ? 1 : (y + i / 2) % 7 == 0 ? 1 : noise(at + i, y / 2, 10) > 0.35 ? 3 : 2;
                dot(at + i, y, y == -1 || y == height ? LINE : WRAP[y > height - 5 ? Math.max(0, tone - 1) : tone]);
            }
            dot(at + wide, y, LINE);
        }
    }

    private void box(int x, int y, int w, int h) {
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                boolean rim = i == 0 || j == 0 || i == w - 1 || j == h - 1;
                dot(x + i, y + j, rim ? 0x141826 : STEEL[j == 1 ? 4 : i == 1 ? 3 : j == h - 2 || i == w - 2 ? 1 : 2]);
            }
        }
    }

    /** "." nothing, 0 to 5 steel, a to d cloth, w to z light, "#" the line around it. */
    private void drawing(int x, int y, String... rows) {
        for (int j = 0; j < rows.length; j++) {
            for (int i = 0; i < rows[j].length(); i++) {
                char c = rows[j].charAt(i);
                if (c != '.') {
                    dot(x + i, y + j, c == '#' ? LINE : c >= 'w' ? GLOW[c - 'w'] : c >= 'a' ? WRAP[c - 'a'] : STEEL[c - '0']);
                }
            }
        }
    }

    /** Steel around a corner of the board. */
    private void corner(boolean right, boolean low) {
        String[] rows = {"#########", "#45444432", "#43333321", "#4352####", "#4321#...", "#4321#...", "#3211#...", "#321#....", "#21#.....", "###......"};
        for (int j = 0; j < rows.length; j++) {
            for (int i = 0; i < 9; i++) {
                char c = rows[j].charAt(i);
                if (c != '.') {
                    dot(right ? width - 1 - i : i, low ? height - 1 - j : j, c == '#' ? LINE : STEEL[Math.max(0, c - '0' - (low || right ? 1 : 0))]);
                }
            }
        }
    }

    /** Hangs on a hook; x is its middle, y the hook. */
    private void lamp(int x, int y) {
        drawing(x - 6, y, "....####.....", "...#4333#....", "...#3##2#....", "....#..#.....", "...######....", "..#455432#...", ".##########..", "#44455443321#",
                "#3#######331#".replace("331", "#21"), "#43#zzyy#321#", "#43#zyyx#321#", "#43#yyyx#321#", "#43#yyxx#321#", "#43#yxxw#321#", "#43#xxww#321#", "#33######221#",
                "#33322221111#", ".##########..", "..#332211#...", "...######....");
        for (int i = 0; i < 90; i++) { // its light around it, only where there is nothing else
            int px = left + x + (int) (noise(i, 1, 11) * 30) - 15;
            int py = top + y + 11 + (int) (noise(i, 2, 11) * 26) - 13;
            double far = Math.hypot(px - left - x, py - top - y - 11);
            if (far < 14 && px >= 0 && py >= 0 && px < image.getWidth() && py < image.getHeight() && image.getRGB(px, py) >>> 24 == 0) {
                image.setRGB(px, py, (int) (110 - 6 * far) << 24 | 0xC94BD0);
            }
        }
    }

    /** The hilt of the sword on his back, from behind the upper edge. */
    private void hilt(double x, double y, double angle) {
        double dx = Math.cos(Math.toRadians(angle));
        double dy = -Math.sin(Math.toRadians(angle));
        for (double along = 0; along < 31; along += 0.4) {
            double half = along < 7 ? 3.6 : along < 11 ? 9 : along < 26 ? 2.4 : along < 30 ? 5 : 4;
            for (double side = -half - 1; side <= half + 1; side += 0.4) {
                int px = (int) Math.round(x + dx * along - dy * side);
                int py = (int) Math.round(y + dy * along + dx * side);
                boolean rim = Math.abs(side) > half || along > 30 || along > 7 && along < 11 && (along < 7.8 || along > 10.2) && Math.abs(side) > 4;
                int tone = side < -half / 3 ? 4 : side < half / 3 ? 3 : 1;
                int rgb = along < 7 ? new int[] {0x22140F, 0x352016, 0x493019, 0x5C431F, 0x755A34}[tone - 1]
                        : along < 11 || along >= 26 ? STEEL[tone] : (int) (along / 2.6) % 2 == 0 ? WRAP[Math.min(3, tone - 1)] : tone > 2 ? 0x493019 : 0x2A1A14;
                dot(px, py, rim ? LINE : rgb);
            }
        }
    }

    // ── pictures ─────────────────────────────────────────────────

    /** The window with the words and everything around it. @param step while it unfolds: 0 to 2, the last one is open */
    static BufferedImage window(int step) {
        BufferedImage whole = Hud.empty(Grim.WIDTH, Grim.HEIGHT);
        int high = new int[] {5, 28, Paper.HEIGHT}[step];
        Cloth cloth = new Cloth(whole, Grim.SIDE, Grim.ABOVE + (Paper.HEIGHT - high) / 2, Paper.WIDTH, high, 7);
        int east = Paper.WIDTH - 1;
        if (step == 1) { // the cloak opens first
            cloth.ribbon(2, 9, -1, 15, 9, 3, 1);
            cloth.ribbon(2, 20, -1, 11, 8, 2, 2);
            cloth.ribbon(east - 2, 9, 1, 12, 9, 3, 3);
            cloth.ribbon(east - 2, 20, 1, 15, 8, 2, 4);
        }
        if (step < 2) {
            cloth.leather(false);
            return whole;
        }
        cloth.hilt(226, 7, 52);
        int[][] west = {{6, 26, 11, -7}, {16, 30, 10, 2}, {27, 23, 11, 5}, {37, 31, 10, 6}, {48, 24, 11, 5}};
        int[][] right = {{5, 22, 10, -6}, {15, 27, 10, -1}, {27, 20, 11, 4}, {38, 29, 10, 7}, {48, 25, 11, 5}};
        for (int i = 0; i < 5; i++) {
            cloth.ribbon(3, west[i][0], -1, west[i][1], west[i][2], west[i][3], 10 + i);
            cloth.ribbon(east - 3, right[i][0], 1, right[i][1], right[i][2], right[i][3], 20 + i);
        }
        cloth.leather(true);
        cloth.corner(false, false);
        cloth.corner(false, true);
        cloth.corner(true, true);
        cloth.bandage(east - 9, 5, 2);
        cloth.box(east - 7, 5, 11, 5);
        cloth.lamp(east + 11, 7);
        return whole;
    }

    /** For the name: a plate of steel, held by a bandage. */
    static BufferedImage tag(int width) {
        int high = Paper.TAG_HEIGHT;
        BufferedImage image = Hud.empty(width, high);
        Cloth cloth = new Cloth(image, 0, 0, width, high, 100 + width);
        for (int y = 1; y < high - 1; y++) {
            for (int x = 0; x < width; x++) {
                int cut = Math.max(0, Math.max(4 - y, y - high + 5)) / 2;
                if (x < cut || x >= width - cut) {
                    continue;
                }
                boolean rim = y == 1 || y == high - 2 || x == cut || x == width - 1 - cut;
                int dark = cloth.noise(x / 7, y / 2, 1) > 0.5 ? 0x232A3D : 0x1E2435;
                cloth.dot(x, y, rim ? LINE : y == 2 ? STEEL[3] : y == high - 3 ? 0x141826 : x == cut + 1 ? STEEL[2] : y == 3 ? 0x2E3850 : dark);
            }
        }
        for (int i = 0; i < 4; i++) { // scratches
            int x = 20 + (int) (cloth.noise(i, 3, 2) * (width - 40));
            for (int j = 0; j < 4; j++) {
                cloth.dot(x + j, 6 + i * 2 - j / 2, 0x303B54);
            }
        }
        return image;
    }

    /** Where the paper has its clip: a rivet with a loose end of the bandage. Empty below, see {@link Grim#growth}. */
    static BufferedImage rivet() {
        BufferedImage image = Hud.empty(7, 26);
        new Cloth(image, 0, 0, 7, 26, 5).drawing(0, 9, ".#####.", "#45432#", "#54321#", "#43211#", "#32110#", ".#####.", "..#cb#.", "..#dc#.");
        return image;
    }

    /** The plate on the left; {@link Grim#PLATE_ABOVE} higher than {@link Holo#plate}. */
    static BufferedImage plate(int rows) {
        int high = Holo.PLATE_HEAD + rows * Holo.PLATE_ROW + Holo.PLATE_FOOT;
        BufferedImage image = Hud.empty(Holo.PLATE_WIDTH, high + Grim.PLATE_ABOVE);
        Cloth cloth = new Cloth(image, 0, Grim.PLATE_ABOVE, Holo.PLATE_WIDTH, high, 23);
        for (int x = 92; x < 124; x++) { // a fold of the cloak behind it
            int up = (int) Math.round(3 + 4 * cloth.noise(x / 4, 0, 1));
            for (int y = -up; y < 2; y++) {
                cloth.dot(x, y, y == -up ? 0x1A0D14 : MAROON[Math.clamp((int) (cloth.noise(x / 2, 0, 2) * 5), 0, 5)]);
            }
        }
        cloth.leather(false);
        for (int x = 6; x < Holo.PLATE_WIDTH - 6; x++) { // under the line that shows how long it stays
            cloth.dot(x, 16, 0x3A2620);
            cloth.dot(x, 17, 0x3A2620);
        }
        cloth.corner(true, false);
        cloth.corner(true, true);
        cloth.corner(false, true);
        return image;
    }

    /** A strip for an answer. @param hot it is chosen: the cloak instead of leather, and violet light at its edge */
    static BufferedImage option(int width, boolean hot) {
        int high = Holo.OPTION_HEIGHT;
        BufferedImage image = Hud.empty(width, high);
        Cloth cloth = new Cloth(image, 0, 0, width, high, 300 + width);
        cloth.leather(false);
        if (hot) {
            for (int y = 1; y < high - 1; y++) {
                for (int x = 1; x < width - 1; x++) {
                    double fold = cloth.noise(x / 9, y / 3, 1) * 1.6 + cloth.noise(x / 3, y, 2) * 0.9 + 0.9;
                    cloth.dot(x, y, y == 1 ? MAROON[5] : y == high - 2 ? MAROON[0] : MAROON[Math.clamp((int) fold, 0, 3)]);
                }
            }
        }
        for (int y = 1; y < high - 1; y++) { // the part with the number
            for (int x = 1; x < 14; x++) {
                cloth.dot(x, y, y == 1 ? STEEL[3] : x == 1 ? STEEL[2] : y == high - 2 || x == 13 ? 0x141826 : hot ? 0x3A2444 : 0x1E2435);
            }
            cloth.dot(14, y, LINE);
            cloth.dot(15, y, hot ? GLOW[1] : 0x3A2620);
        }
        for (int y = 1; y < high - 1; y++) { // the other end is torn or bandaged
            for (int x = width - 7; x < width - 3; x++) {
                int tone = (y + x) % 4 == 0 ? 1 : cloth.noise(x, y, 3) > 0.5 ? 3 : 2;
                cloth.dot(x, y, WRAP[hot ? tone : tone - 1]);
            }
            cloth.dot(width - 8, y, LINE);
            cloth.dot(width - 3, y, LINE);
        }
        return image;
    }
}
