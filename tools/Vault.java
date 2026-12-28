import java.awt.image.BufferedImage;

/**
 * The bigger casing of the bank: its panel ({@link Bank}) covers columns 0-7 of all six rows, column
 * 8 is the strip with real buttons. Bigger than the 176x222 chest window on both sides and above.
 */
final class Vault {

    /** How far the casing sticks out on each side and above the window. */
    static final int SIDE = 24;
    static final int TOP = 24;
    /** The game cannot draw a glyph bigger than 256x256. */
    static final int WIDTH = 176 + 2 * SIDE;
    static final int HEIGHT = 222 + TOP;

    static final int GLASS_LEFT = -10;
    static final int GLASS_RIGHT = 149;
    static final int GLASS_TOP = -8;
    static final int GLASS_BOTTOM = 124;

    private Vault() {
    }

    static BufferedImage window(Terminal.Theme theme) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Terminal.Canvas c = new Terminal.Canvas(image, theme, SIDE, TOP);
        Terminal.tray(c);
        casing(c);
        glass(c);
        strip(c);
        return image;
    }

    private static void casing(Terminal.Canvas c) {
        int left = -SIDE;
        int right = 175 + SIDE;
        c.plate(left, -TOP, right, 137, 88);
        for (int y = 26; y < 98; y++) { // cooling fins
            int fin = y % 9;
            for (int x = 0; x < 7; x++) {
                c.dot(left + 2 + x, y, c.metal(fin < 5 ? 88 : fin == 5 ? 128 : fin == 8 ? 52 : 104));
                if (x < 5) {
                    c.dot(right - 2 - x, y, c.metal(fin < 5 ? 80 : fin == 5 ? 118 : fin == 8 ? 46 : 96));
                }
            }
        }
        for (int[] s : new int[][] {{0, -17}, {34, -20}, {128, -16}, {158, -19}, {-20, 112}, {190, 108}, {-21, 14}, {178, 129}}) {
            for (int i = 0; i < 5; i++) { // scratches
                c.dot(s[0] + i, s[1] - i / 2 + 2, c.metal(56));
                c.dot(s[0] + i, s[1] - i / 2 + 3, c.metal(122));
            }
        }
        for (int[] s : new int[][] {{left + 5, -19}, {right - 5, -19}, {left + 5, 131}, {right - 5, 131}}) { // screws
            c.box(s[0] - 1, s[1] - 1, s[0] + 1, s[1] + 1, c.metal(40));
            c.dot(s[0], s[1], c.metal(130));
        }
        for (int side = 0; side < 2; side++) { // grooves on both sides of the name
            int x = side == 0 ? 24 : 110;
            c.box(x, -17, x + 40, -17, c.metal(48));
            c.box(x, -16, x + 40, -16, c.metal(126));
        }
        c.text("OCULUS", 71, -19, 1, c.metal(130));
        c.text("OCULUS", 70, -20, 1, c.metal(34));

        // The recessed frame around the glass and the strip with buttons.
        c.box(-14, -11, 192, 126, c.metal(34));
        for (int i = 0; i < 2; i++) {
            for (int x = -14 + i; x <= 192 - i; x++) {
                c.dot(x, 126 - i, c.metal(i == 0 ? 150 : 128));
            }
            for (int y = -11 + i; y <= 126 - i; y++) {
                c.dot(-14 + i, y, c.metal(i == 0 ? 138 : 116));
            }
        }

        // Lower edge: a label under the vanilla "Inventory" caption, a disk slot, status lights.
        c.box(5, 127, 72, 136, c.metal(150));
        for (int x = 5; x <= 72; x++) {
            c.dot(x, 127, c.metal(176));
            c.dot(x, 136, c.metal(108));
        }
        c.hole(82, 128, 146, 134, c.metal(52));
        c.box(85, 130, 143, 131, 0x0B0B0C);
        for (int i = 0; i < 3; i++) {
            c.box(152 + i * 7, 130, 154 + i * 7, 132, c.metal(26));
            c.dot(153 + i * 7, 131, i == 0 ? c.theme().rgb() : c.metal(140));
        }
        for (int x = -14; x <= -2; x += 3) { // a small speaker
            c.box(x, 129, x, 133, c.metal(30));
            c.box(x + 1, 129, x + 1, 133, c.metal(116));
        }
    }

    /** The strip on the right: grille, lights, a level meter and four real buttons (26, 35, 44, 53). */
    private static void strip(Terminal.Canvas c) {
        c.box(150, GLASS_TOP, 190, GLASS_BOTTOM, c.metal(58));
        for (int y = GLASS_TOP; y <= GLASS_BOTTOM; y++) {
            c.dot(150, y, c.metal(22));
            c.dot(190, y, c.metal(86));
        }
        for (int y = -3; y <= 25; y += 4) {
            c.box(155, y, 185, y, c.metal(26));
            c.box(155, y + 1, 185, y + 1, c.metal(84));
        }
        int[] lights = {0x4BE38A, 0x4BE38A, -1, 0xFF5468};
        for (int i = 0; i < 4; i++) {
            int x = 156 + i * 9;
            int y = 35;
            c.box(x - 1, y - 1, x + 3, y + 3, c.metal(26));
            c.box(x, y, x + 2, y + 2, lights[i] < 0 ? c.metal(84) : PackGenerator.mix(0x101010, lights[i], 0.75));
            if (lights[i] >= 0) {
                c.dot(x, y, PackGenerator.mix(lights[i], 0xFFFFFF, 0.6));
            }
        }
        c.box(154, 44, 186, 44, c.metal(30));
        c.box(154, 45, 186, 45, c.metal(92));
        c.hole(174, 54, 185, 122, 0x0E0E0F);
        for (int i = 0; i < 11; i++) { // the meter
            int y = 57 + i * 6;
            boolean lit = i >= 4;
            c.box(177, y, 182, y + 3, lit ? c.screen(0.45 + 0.04 * i) : c.screen(0.08));
            if (lit) {
                c.box(177, y, 182, y, c.screen(0.95));
            }
        }
        for (int slot : new int[] {26, 35, 44, 53}) {
            Terminal.key(c, slot, slot == 53 ? 100 : 124);
        }
    }


    /** Under the panel; only its round corners stay visible. */
    private static void glass(Terminal.Canvas c) {
        c.box(GLASS_LEFT - 1, GLASS_TOP - 1, GLASS_RIGHT, GLASS_BOTTOM, 0x0A0A0A);
        for (int y = GLASS_TOP; y <= GLASS_BOTTOM; y++) {
            for (int x = GLASS_LEFT; x <= GLASS_RIGHT; x++) {
                if (Math.min(x - GLASS_LEFT, GLASS_RIGHT - x) + Math.min(y - GLASS_TOP, GLASS_BOTTOM - y) < 3) {
                    continue; // round corners
                }
                double edge = Math.hypot((x - 70) / 112.0, (y - 58) / 90.0);
                c.dot(x, y, c.screen(Math.max(0.085, 0.225 - 0.1 * edge) - (y % 2 == 0 ? 0 : 0.022)));
            }
        }
        for (int i = 0; i < 34; i++) { // reflection
            for (int w = 0; w < 9; w++) {
                if (w == 6) {
                    continue;
                }
                int x = 143 - i / 2 - w;
                int y = GLASS_TOP + 2 + i;
                c.dot(x, y, PackGenerator.mix(c.image().getRGB(x + SIDE, y + TOP) & 0xFFFFFF, c.theme().rgb(), 0.05));
            }
        }
    }
}