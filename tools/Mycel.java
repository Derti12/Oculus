import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Random;

/**
 * The interface of the mycelium: no casing and no screen, but a dark blue body that has grown around the slots, with
 * glowing threads in it and mushrooms on its edges. As big as {@link Terminal}, so the same shifts of the font fit.
 * Also the blue mushroom and the tincture as items. All coordinates are window coordinates.
 */
final class Mycel {

    /** E500 + n in the font of the windows: the main window and a list. */
    static final int BACKGROUNDS = 0xE500;

    /** From the darkest to the light of a thread. */
    private static final int[] RAMP = {0x050818, 0x0A1030, 0x101A45, 0x17275C, 0x1F3A7C, 0x2A57A6, 0x3C82CF, 0x63B5EC, 0xA6E6FF, 0xE9FBFF};
    private static final int CAP = 0x3F7BFF;
    private static final int SPOT = 0xBFF2FF;
    private static final int STEM = 0xC9DBFA;

    /** Edges of the body; the picture ends 15 dots beside and 12 above the window. */
    private static final int LEFT = -11;
    private static final int RIGHT = 186;
    private static final int UP = -4;
    private static final int DOWN = 220;

    private final BufferedImage image = new BufferedImage(Terminal.WIDTH, Terminal.HEIGHT, BufferedImage.TYPE_INT_ARGB);
    private final Random random;

    private Mycel(int seed) {
        random = new Random(seed);
    }

    static BufferedImage window(boolean list) {
        Mycel m = new Mycel(list ? 41 : 17);
        m.body();
        m.chamber();
        m.mushroom(173, 5, 7, 3, 7);
        m.mushroom(139, 6, 7, 4, 6);
        m.mushroom(162, 7, 9, 5, 9);
        m.mushroom(150, 9, 15, 7, 13);
        m.mushroom(-6, 8, 7, 4, 11);
        m.mushroom(0, 9, 5, 3, 8);
        if (list) {
            m.list();
        } else {
            m.main();
        }
        m.inventory();
        m.shelf(LEFT + 1, 58, -1, 5);
        m.shelf(LEFT + 1, 66, -1, 3);
        m.shelf(RIGHT - 1, 84, 1, 5);
        m.shelf(RIGHT - 1, 92, 1, 4);
        m.shelf(LEFT + 1, 168, -1, 4);
        m.shelf(RIGHT - 1, 40, 1, 3);
        m.spores();
        Hud.keepWidth(m.image, Terminal.WIDTH - 1); // its uneven edge must not move the title
        return m.image;
    }

    // ── dots ─────────────────────────────────────────────────────

    private void dot(int x, int y, int rgb) {
        int px = x + Terminal.SIDE;
        int py = y + Terminal.TOP;
        if (px >= 0 && py >= 0 && px < image.getWidth() && py < image.getHeight()) {
            image.setRGB(px, py, 0xFF000000 | rgb);
        }
    }

    private void tone(int x, int y, int step) {
        dot(x, y, RAMP[Math.clamp(step, 0, RAMP.length - 1)]);
    }

    /** Makes a dot at least this light. */
    private void lift(int x, int y, int step) {
        int px = x + Terminal.SIDE;
        int py = y + Terminal.TOP;
        if (px < 0 || py < 0 || px >= image.getWidth() || py >= image.getHeight()) {
            return;
        }
        int now = image.getRGB(px, py) & 0xFFFFFF;
        if ((now >> 8 & 255) < (RAMP[step] >> 8 & 255)) {
            tone(x, y, step);
        }
    }

    // ── body ─────────────────────────────────────────────────────

    /** Flesh with a soft, uneven edge. */
    private void body() {
        double[][] cells = noise(40, 30);
        double[][] rough = noise(90, 64);
        int[] west = wave(DOWN + 40);
        int[] east = wave(DOWN + 40);
        int[] north = wave(RIGHT + 40);
        boolean[][] solid = new boolean[Terminal.HEIGHT + 2][Terminal.WIDTH + 2];
        for (int y = UP; y <= DOWN; y++) {
            for (int x = LEFT; x <= RIGHT; x++) {
                int a = Math.min(x - LEFT - west[y + 20], RIGHT - east[y + 20] - x);
                int b = Math.min(y - UP - north[x + 20], DOWN - y);
                solid[y + Terminal.TOP + 1][x + Terminal.SIDE + 1] = a >= 0 && b >= 0 && (a >= 7 || b >= 7 || Math.hypot(7 - a, 7 - b) <= 7.6);
            }
        }
        for (int y = UP; y <= DOWN; y++) {
            for (int x = LEFT; x <= RIGHT; x++) {
                int i = x + Terminal.SIDE + 1;
                int j = y + Terminal.TOP + 1;
                if (!solid[j][i]) {
                    continue;
                }
                double grain = smooth(cells, (x + 20) / 11.0, (y + 20) / 13.0) * 2 + smooth(rough, (x + 20) / 4.0, (y + 20) / 4.0) * 1.4;
                int step = 1 + (int) (grain + ((x + y) % 2 == 0 ? 0.2 : -0.2));
                if (y >= 0 && y <= 14 && x < 134) { // calm ground for the letters
                    step = Math.min(step, x > 122 && (x + y) % 2 == 0 ? 2 : 1);
                }
                if (!solid[j - 1][i] || !solid[j + 1][i] || !solid[j][i - 1] || !solid[j][i + 1]) {
                    step = 0;
                } else if (!solid[Math.max(0, j - 2)][i] || !solid[j][Math.max(0, i - 2)]) {
                    step = 6;
                } else if (!solid[Math.max(0, j - 3)][i] || !solid[j][Math.max(0, i - 3)]) {
                    step = 4;
                } else if (j + 2 < solid.length && !solid[j + 2][i] || i + 2 < solid[0].length && !solid[j][i + 2]) {
                    step = 1;
                }
                tone(x, y, step);
            }
        }
        for (int[] pore : new int[][] {{-6, 20}, {-5, 104}, {180, 22}, {181, 118}, {-6, 146}, {180, 156}, {181, 204}, {-5, 200}, {179, 64}}) {
            tone(pore[0], pore[1], 0);
            tone(pore[0] + 1, pore[1], 0);
            tone(pore[0], pore[1] + 1, 0);
            tone(pore[0] + 1, pore[1] + 1, 5);
        }
    }

    /** The hollow behind the slots; the words of the title stand above it on plain flesh. */
    private void chamber() {
        double[][] cells = noise(30, 20);
        for (int y = 15; y <= 124; y++) {
            for (int x = 1; x <= 174; x++) {
                int a = Math.min(x - 1, 174 - x);
                int b = Math.min(y - 15, 124 - y);
                if (a < 5 && b < 5 && Math.hypot(5 - a, 5 - b) > 5.6) {
                    continue;
                }
                double away = Math.hypot((x - 87) / 95.0, (y - 70) / 62.0);
                double deep = 1.9 - away * 1.3 + smooth(cells, x / 14.0, y / 12.0) * 0.8 + ((x + y) % 2 == 0 ? 0.2 : -0.2);
                boolean shadow = y == 15 || x == 1;
                boolean lit = y == 124 || x == 174;
                tone(x, y, shadow ? 0 : lit ? 5 : y == 16 || x == 2 ? 0 : Math.clamp((int) deep, 0, 2));
            }
        }
    }

    // ── threads ──────────────────────────────────────────────────

    /** From one place to another, never straight. @param light of its middle; what is beside it glows a little */
    private void thread(double x, double y, double toX, double toY, int light, boolean branches) {
        double drift = 0;
        for (int step = 0; step < 400 && Math.hypot(toX - x, toY - y) > 1.2; step++) {
            double left = Math.hypot(toX - x, toY - y);
            double angle = Math.atan2(toY - y, toX - x);
            drift = Math.clamp(drift + (random.nextDouble() - 0.5) * 0.9, -1.1, 1.1);
            double turn = angle + drift * Math.min(1, left / 14);
            x += Math.cos(turn) * 0.8;
            y += Math.sin(turn) * 0.8;
            int px = (int) Math.round(x);
            int py = (int) Math.round(y);
            glow(px, py, light, step % 11 == 0);
            if (branches && random.nextInt(13) == 0 && left > 5) {
                double side = turn + (random.nextBoolean() ? 1 : -1) * (0.7 + random.nextDouble() * 0.7);
                double length = 7 + random.nextInt(13);
                double endX = Math.clamp(x + Math.cos(side) * length, 5, 170);
                double endY = Math.clamp(y + Math.sin(side) * length, 19, 120);
                thread(x, y, endX, endY, Math.max(3, light - 3), false);
                lift((int) endX, (int) endY, light - 1);
            }
        }
    }

    private void glow(int x, int y, int light, boolean knot) {
        for (int[] near : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            lift(x + near[0], y + near[1], Math.max(2, light - 4));
        }
        lift(x, y, knot ? Math.min(9, light + 1) : light);
    }

    /** A round hole for a slot with a glowing rim. */
    private void pore(int slot, double radius, int light) {
        double cx = 15.5 + slot % 9 * 18;
        double cy = 25.5 + slot / 9 * 18;
        double turn = random.nextDouble() * 6;
        for (int y = (int) (cy - radius - 3); y <= cy + radius + 3; y++) {
            for (int x = (int) (cx - radius - 3); x <= cx + radius + 3; x++) {
                double angle = Math.atan2(y - cy, x - cx);
                double r = radius + 0.55 * Math.sin(angle * 5 + turn) + 0.35 * Math.sin(angle * 3 - turn);
                double d = Math.hypot(x - cx, y - cy);
                if (d <= r - 1) {
                    tone(x, y, d > r - 2.2 && x + y < cx + cy ? 0 : d > r - 2.2 ? 3 : 1);
                } else if (d <= r) {
                    tone(x, y, x + y < cx + cy - 3 ? Math.min(9, light + 1) : light);
                } else if (d <= r + 1.2) {
                    lift(x, y, Math.max(2, light - 4));
                }
            }
        }
    }

    /** Slots 4, 20, 22, 24, 38, 40, 42 and 49, as in MyceliumMenu.java. */
    private void main() {
        int[] columns = {51, 87, 123};
        for (int x : columns) {
            thread(87, 34, x, 61, 7, true);
            thread(x, 61, x, 97, 6, true);
        }
        thread(51, 97, 87, 115, 5, true);
        thread(87, 97, 87, 115, 6, false);
        thread(123, 97, 87, 115, 5, true);
        for (int[] way : new int[][] {{51, 61, 4, 40}, {51, 97, 4, 110}, {123, 61, 171, 44}, {123, 97, 171, 106}, {80, 25, 10, 20}, {95, 25, 165, 20},
                {51, 61, 6, 78}, {123, 97, 170, 78}, {87, 115, 30, 121}, {87, 115, 146, 121}}) {
            thread(way[0], way[1], way[2], way[3], 4, true);
        }
        pore(4, 10.6, 7);
        for (int slot : new int[] {20, 22, 24, 38, 40, 42}) {
            pore(slot, 11.4, 6);
        }
        pore(49, 9.6, 4);
    }

    /** Tabs 3 to 5, rows 2 to 4 without their edges and the buttons 48 to 50, as in MyceliumListMenu.java. */
    private void list() {
        for (int[] way : new int[][] {{69, 26, 6, 30}, {105, 26, 169, 30}, {15, 40, 6, 112}, {160, 40, 169, 112}, {69, 115, 14, 119}, {105, 115, 162, 119},
                {69, 26, 20, 46}, {87, 26, 87, 50}, {105, 26, 154, 46}, {20, 46, 154, 46}}) {
            thread(way[0], way[1], way[2], way[3], 5, true);
        }
        for (int row = 2; row <= 4; row++) {
            for (int column = 1; column <= 7; column++) {
                well(7 + column * 18, 17 + row * 18, 1, 4, 5);
            }
        }
        for (int slot = 3; slot <= 5; slot++) {
            pore(slot, 8.8, 6);
        }
        for (int slot = 48; slot <= 50; slot++) {
            pore(slot, 8.8, 4);
        }
    }

    /** A soft square hole of 18x18. */
    private void well(int x0, int y0, int fill, int rim, int light) {
        for (int y = 0; y < 18; y++) {
            for (int x = 0; x < 18; x++) {
                int cut = Math.min(x, 17 - x) + Math.min(y, 17 - y);
                if (cut < 2) {
                    continue;
                }
                boolean edge = x == 0 || y == 0 || x == 17 || y == 17 || cut == 2;
                tone(x0 + x, y0 + y, edge ? x + y < 17 ? rim - 2 : x + y > 24 ? light : rim : cut == 3 || x == 1 || y == 1 ? 0 : fill);
            }
        }
    }

    private void inventory() {
        for (int y = 126; y <= 136; y++) { // light, for the dark words of the game
            for (int x = 4; x <= 76; x++) {
                int a = Math.min(x - 4, 76 - x) + Math.min(y - 126, 136 - y);
                if (a >= 3) {
                    tone(x, y, y == 126 || x == 4 || a == 3 ? 8 : y >= 135 || x == 76 ? 5 : (x * 5 + y * 11) % 37 == 0 ? 6 : 7);
                }
            }
        }
        for (int[] way : new int[][] {{78, 131, 170, 130}, {4, 194, 171, 194}}) {
            thread(way[0], way[1], way[2], way[3], 5, false);
        }
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 9; column++) {
                well(7 + column * 18, row == 3 ? 197 : 139 + row * 18, row == 3 ? 2 : 1, row == 3 ? 5 : 4, row == 3 ? 6 : 5);
            }
        }
    }

    // ── what grows on it ─────────────────────────────────────────

    /** @param x,y where the stem ends @param wide,high of the cap */
    private void mushroom(int x, int y, int wide, int high, int stem) {
        int thick = Math.max(1, wide / 5);
        for (int j = -stem - 1; j <= 2; j++) {
            for (int i = -thick - 1; i <= thick; i++) {
                dot(x + i, y + j, i == -thick - 1 || i == thick ? RAMP[0] : Sketch.shade(STEM, i == thick - 1 ? 1.2 : 0.3));
            }
        }
        int base = y - stem;
        double half = wide / 2.0;
        for (int j = -high - 1; j <= 1; j++) {
            for (int i = -wide; i <= wide; i++) {
                double u = (i + (wide % 2 == 0 ? 0.5 : 0)) / half;
                double v = -j / (double) high;
                double d = j <= 0 ? u * u + v * v : Math.abs(u) + 0.3;
                if (d <= 1) {
                    double tone = j == 0 ? 1.8 : j == 1 ? 2.4 : -1.2 + d * 0.4 + (u + 0.4 - v) * 1.1;
                    dot(x + i, base + j, Sketch.shade(CAP, tone));
                } else if (j <= 0 && Math.pow((Math.abs(u) * half - 1) / half, 2) + Math.pow(Math.max(0, (v * high - 1) / high), 2) <= 1) {
                    dot(x + i, base + j, RAMP[0]);
                }
            }
        }
        if (wide >= 7) {
            int[][] spots = {{-wide / 4, -high / 2}, {wide / 5, -high * 2 / 3}, {wide / 3, -1}, {0, -1}};
            for (int n = 0; n < (wide > 10 ? 4 : 2); n++) {
                dot(x + spots[n][0], base + spots[n][1], SPOT);
                if (wide > 12 && n < 2) {
                    dot(x + spots[n][0] + 1, base + spots[n][1], SPOT);
                }
            }
        }
    }

    /** A half cap that grows sideways. @param side -1 to the left, 1 to the right */
    private void shelf(int x, int y, int side, int out) {
        for (int j = -2; j <= 2; j++) {
            int length = Math.abs(j) == 2 ? out - 2 : j == -1 ? out - 1 : out;
            for (int i = -length; i <= Math.min(length, 4); i++) { // half of it is on the body
                boolean edge = Math.abs(i) == length || i == 4 || Math.abs(j) == 2;
                dot(x + side * i, y + j, edge ? RAMP[0] : Sketch.shade(j == 1 ? STEM : CAP, j == -1 ? -1.4 : j == 0 ? 0.2 : 1));
            }
        }
    }

    /** Lights that hang in the hollow. */
    private void spores() {
        for (int i = 0; i < 46; i++) {
            int x = 5 + random.nextInt(165);
            int y = 18 + random.nextInt(103);
            int now = image.getRGB(x + Terminal.SIDE, y + Terminal.TOP) & 0xFFFFFF;
            if (now == RAMP[1] || now == RAMP[0]) {
                tone(x, y, i % 6 == 0 ? 7 : 4);
            }
        }
    }

    // ── noise ────────────────────────────────────────────────────

    private double[][] noise(int wide, int high) {
        double[][] cells = new double[high][wide];
        for (double[] row : cells) {
            for (int i = 0; i < wide; i++) {
                row[i] = random.nextDouble();
            }
        }
        return cells;
    }

    private static double smooth(double[][] cells, double u, double v) {
        int i = (int) u;
        int j = (int) v;
        double s = u - i;
        double t = v - j;
        return (cells[j][i] * (1 - s) + cells[j][i + 1] * s) * (1 - t) + (cells[j + 1][i] * (1 - s) + cells[j + 1][i + 1] * s) * t;
    }

    /** How far the edge goes in: 0 to 3. */
    private int[] wave(int length) {
        double a = random.nextDouble() * 6;
        double b = random.nextDouble() * 6;
        int[] result = new int[length + 1];
        for (int i = 0; i <= length; i++) {
            result[i] = (int) Math.round(1.4 + Math.sin(i / 9.0 + a) * 0.9 + Math.sin(i / 4.3 + b) * 0.6);
        }
        return result;
    }

    // ── items ────────────────────────────────────────────────────

    /** The pictures are among the icons; here vanilla items learn to look like them. Without the mark they stay as they are. */
    static void write() throws IOException {
        vanilla("warped_fungus", "oculus_mushroom", "mycel/mushroom");
        vanilla("dragon_breath", "oculus_tincture", "mycel/tincture");
    }

    private static void vanilla(String item, String mark, String model) throws IOException {
        PackGenerator.write("assets/minecraft/items/" + item + ".json", """
                {
                  "model": {
                    "type": "minecraft:select",
                    "property": "minecraft:custom_model_data",
                    "cases": [
                      { "when": "%s", "model": { "type": "minecraft:model", "model": "oculus:item/%s" } }
                    ],
                    "fallback": { "type": "minecraft:model", "model": "minecraft:item/%s" }
                  }
                }
                """.formatted(mark, model, item));
    }
}
