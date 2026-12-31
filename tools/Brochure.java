import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * The catalogue of the mechanic: a hologram with cells for his goods on the left, a picture and a button on the right, and
 * room for a text below. Coordinates are those of a window, see CatalogMenu.java; it is half transparent, and Glass.java
 * takes away the chest behind it. Next to it: small pictures of all casings, and cartridges with the number of a firmware.
 */
final class Brochure {

    /** Upper edges of the lines of text, in the order of CatalogMenu.Line. */
    static final int[] LINES = {5, 24, 60, 87, 97, 112, 135, 145, 155, 165, 175, 192};

    private static final int LEFT = -Terminal.SIDE;
    private static final int TOP = Terminal.TOP;
    private static final int WIDTH = Terminal.WIDTH;
    private static final int HEIGHT = Terminal.HEIGHT;
    /** The upper edge of the picture of what is chosen. */
    private static final int PICTURE = 18;

    private static final int BOOK = 0xE700;
    private static final int CHOSEN = 0xE710;
    private static final int SMALL = 0xE900;
    private static final int CHIP = 0xE920;
    /** Height of the small pictures; they are drawn twice as fine. */
    private static final int HIGH = 64;

    private static final int DEEP = 0x07202E;
    private static final int LIGHT = 0x63E4FF;
    private static final int WHITE = 0xD9F8FF;
    private static final int SPARK = 0xFFA53C;

    private static final int[] LEVELS = {0xDDE3EE, 0x7C8BFF, 0xFF8A5C, 0xFF4FD8, 0x4BE38A, 0xFFC62E, 0x35D6F0, 0xFF5468, 0xB48CFF};
    private static final String[] DIGITS = {".x./xx./.x./.x./xxx", "xx./..x/.x./x../xxx", "xx./..x/.x./..x/xx.", "x.x/x.x/xxx/..x/..x",
            "xxx/x../xx./..x/xx.", ".xx/x../xxx/x.x/xxx", "xxx/..x/.x./.x./.x.", "xxx/x.x/xxx/x.x/xxx", "xxx/x.x/xxx/..x/xx."};

    private Brochure() {
    }

    static void write(StringBuilder font, Terminal.Theme[] themes) throws IOException {
        provider(font, "catalog", book(), HEIGHT, 13 + TOP, BOOK);
        for (int row : new int[] {1, 3, 4}) { // of the window
            provider(font, "chosen_" + row, chosen(), 22, 13 - (18 + 18 * row - 3), CHOSEN + row);
        }
        for (int i = 0; i < themes.length; i++) {
            provider(font, "small_" + i, small(Terminal.window(themes[i], Terminal.Screen.MAIN)), HIGH, 13 - PICTURE, SMALL + i);
        }
        for (int i = 0; i < LEVELS.length; i++) {
            provider(font, "chip_" + (i + 1), chip(i), HIGH, 13 - PICTURE, CHIP + i + 1);
        }
    }

    private static void provider(StringBuilder font, String name, BufferedImage image, int height, int ascent, int code) throws IOException {
        PackGenerator.image("assets/oculus/textures/gui/" + name + ".png", image);
        font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:gui/").append(name).append(".png\", \"height\": ").append(height)
                .append(", \"ascent\": ").append(ascent).append(", \"chars\": [\"").append(Hud.code(code)).append("\"] }");
    }

    // ── the hologram ─────────────────────────────────────────────

    private static BufferedImage book() {
        BufferedImage image = Hud.empty(WIDTH, HEIGHT);
        // Light from the projector under it.
        for (int y = 200; y <= 218; y++) {
            double part = (218 - y) / 18.0;
            int half = (int) (12 + 84 * part);
            for (int x = 88 - half; x <= 88 + half; x++) {
                double edge = 1 - Math.abs(x - 88) / (double) (half + 1);
                glow(image, x, y, LIGHT, (0.16 + 0.3 * (1 - part)) * Math.min(1, edge * 2.5) * ((x + 200) % 7 < 2 ? 1.3 : 0.8));
            }
        }
        for (int x = 70; x <= 106; x++) {
            double part = Math.sqrt(1 - Math.pow((x - 88) / 19.0, 2));
            glow(image, x, 219, WHITE, 0.9 * part);
            glow(image, x, 218, LIGHT, 0.7 * part);
            glow(image, x, 220, LIGHT, 0.7 * part);
        }
        // The pane: darker where one reads, with lines of the picture.
        for (int y = -4; y <= 203; y++) {
            for (int x = -12; x <= 187; x++) {
                if (corner(x, y, -12, -4, 187, 203, 5)) {
                    continue;
                }
                double alpha = (y & 1) == 0 ? 0.74 : 0.82;
                int color = PackGenerator.mix(DEEP, 0x0E4A63, 0.35 + 0.35 * Math.sin((x + y) * 0.022));
                glow(image, x, y, y % 26 == 7 ? PackGenerator.mix(color, LIGHT, 0.14) : color, alpha);
            }
        }
        frame(image, -12, -4, 187, 203, 5, LIGHT, 0.85);
        frame(image, -13, -5, 188, 204, 5, LIGHT, 0.3);
        frame(image, -14, -6, 189, 205, 5, LIGHT, 0.14);
        brackets(image, -12, -4, 187, 203, 16, WHITE);
        // The head.
        for (int y = 0; y <= 14; y++) {
            line(image, -11, 186, y, LIGHT, 0.13);
        }
        line(image, -11, 186, 15, LIGHT, 0.75);
        line(image, -11, 40, 14, WHITE, 0.8);
        // Cells: one row of firmware, two of designs.
        line(image, 4, 82, 33, LIGHT, 0.3);
        line(image, 4, 82, 69, LIGHT, 0.3);
        for (int row : new int[] {1, 3, 4}) {
            for (int column = 0; column < 4; column++) {
                pane(image, 8 + column * 18 - 1, 18 + row * 18 - 1, 18, 18, LIGHT, 0.12, 0.42);
            }
        }
        // The picture of what is chosen, the cross, and the button.
        pane(image, 88, PICTURE - 2, 65, 68, LIGHT, 0.08, 0.5);
        brackets(image, 88, PICTURE - 2, 152, PICTURE + 65, 7, WHITE);
        pane(image, 154, 18, 14, 14, 0xFF7A5C, 0.25, 0.8);
        for (int i = 0; i < 6; i++) {
            glow(image, 158 + i, 22 + i, 0xFFE6DC, 1);
            glow(image, 163 - i, 22 + i, 0xFFE6DC, 1);
        }
        pane(image, 97, 107, 72, 18, SPARK, 0.42, 1);
        line(image, 98, 167, 108, 0xFFE0AE, 0.55);
        pane(image, 95, 105, 76, 22, SPARK, 0, 0.28);
        // The text.
        line(image, -6, 181, 130, LIGHT, 0.45);
        for (int i = 0; i < 3; i++) {
            box(image, -6 + i * 4, 129, -5 + i * 4, 131, WHITE, 0.9);
        }
        line(image, -6, 181, 188, LIGHT, 0.25);
        Hud.keepWidth(image, WIDTH - 1);
        return image;
    }

    /** Around the cell of what is chosen, 22 pixels wide. */
    private static BufferedImage chosen() {
        BufferedImage image = Hud.empty(22, 22);
        for (int i = 0; i < 22; i++) {
            for (int[] at : new int[][] {{i, 0}, {i, 21}, {0, i}, {21, i}}) {
                boolean near = Math.min(i, 21 - i) < 7;
                image.setRGB(at[0], at[1], near ? 0xFFFFC06A : 0x60FFA53C);
            }
        }
        for (int y = 1; y < 21; y++) {
            for (int x = 1; x < 21; x++) {
                image.setRGB(x, y, Math.min(Math.min(x, 21 - x), Math.min(y, 21 - y)) == 1 ? 0x90FFA53C : 0x38FFA53C);
            }
        }
        return image;
    }

    // ── small pictures ───────────────────────────────────────────

    private static BufferedImage small(BufferedImage window) {
        int height = HIGH * 2;
        int width = Math.round(window.getWidth() * height / (float) window.getHeight());
        BufferedImage image = Hud.empty(width, height);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(window, 0, 0, width, height, null);
        g.dispose();
        for (int y = 0; y < height; y++) { // the font throws away what is almost clear, and shows the rest as it is
            for (int x = 0; x < width; x++) {
                int rgb = image.getRGB(x, y);
                image.setRGB(x, y, rgb >>> 24 < 100 ? 0 : 0xFF000000 | rgb);
            }
        }
        Hud.keepWidth(image, width - 1);
        return image;
    }

    /** A cartridge of 28x32 dots, twice as big on the page. */
    private static BufferedImage chip(int level) {
        BufferedImage image = Hud.empty(28, 32);
        int color = LEVELS[level];
        for (int i = 0; i < 6; i++) { // legs
            for (int side = 0; side < 2; side++) {
                int x = side == 0 ? 0 : 25;
                plain(image, x, 4 + i * 4, x + 2, 5 + i * 4, 0xD9A83C);
                plain(image, x, 5 + i * 4, x + 2, 5 + i * 4, 0x9A6E1E);
            }
        }
        plain(image, 3, 1, 24, 30, 0x12141B);
        plain(image, 4, 2, 23, 29, 0x3A4152);
        plain(image, 4, 2, 23, 2, 0x5C667E);
        plain(image, 4, 29, 23, 29, 0x262B37);
        plain(image, 7, 6, 20, 25, PackGenerator.mix(0x12141B, color, 0.35));
        plain(image, 8, 7, 19, 24, PackGenerator.mix(0x12141B, color, 0.16));
        String[] rows = DIGITS[level].split("/");
        for (int r = 0; r < 5; r++) {
            for (int i = 0; i < 3; i++) {
                if (rows[r].charAt(i) == 'x') {
                    plain(image, 11 + i * 2, 11 + r * 2, 12 + i * 2, 12 + r * 2, color);
                }
            }
        }
        plain(image, 5, 4, 5, 5, color);
        return image;
    }

    // ── drawing ──────────────────────────────────────────────────

    private static void plain(BufferedImage image, int x0, int y0, int x1, int y1, int rgb) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                image.setRGB(x, y, 0xFF000000 | rgb);
            }
        }
    }

    /** Lays light over what is there already. */
    private static void glow(BufferedImage image, int x, int y, int rgb, double alpha) {
        int there = image.getRGB(x - LEFT, y + TOP);
        double under = (there >>> 24) / 255.0;
        double over = Math.clamp(alpha, 0, 1);
        double all = over + under * (1 - over);
        int color = all == 0 ? 0 : PackGenerator.mix(there & 0xFFFFFF, rgb, over / all);
        image.setRGB(x - LEFT, y + TOP, (int) Math.round(all * 255) << 24 | color & 0xFFFFFF);
    }

    private static void line(BufferedImage image, int x0, int x1, int y, int rgb, double alpha) {
        box(image, x0, y, x1, y, rgb, alpha);
    }

    private static void box(BufferedImage image, int x0, int y0, int x1, int y1, int rgb, double alpha) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                glow(image, x, y, rgb, alpha);
            }
        }
    }

    private static void pane(BufferedImage image, int x, int y, int width, int height, int rgb, double inside, double edge) {
        box(image, x + 1, y + 1, x + width - 2, y + height - 2, rgb, inside);
        frame(image, x, y, x + width - 1, y + height - 1, 1, rgb, edge);
    }

    /** Whether a point is in one of the corners that are cut off. */
    private static boolean corner(int x, int y, int x0, int y0, int x1, int y1, int cut) {
        return Math.min(x - x0, x1 - x) + Math.min(y - y0, y1 - y) < cut;
    }

    private static void frame(BufferedImage image, int x0, int y0, int x1, int y1, int cut, int rgb, double alpha) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                int in = Math.min(x - x0, x1 - x) + Math.min(y - y0, y1 - y);
                boolean edge = x == x0 || x == x1 || y == y0 || y == y1;
                if (in >= cut && edge || in == cut) {
                    if (edge || Math.min(x - x0, x1 - x) < cut && Math.min(y - y0, y1 - y) < cut) {
                        glow(image, x, y, rgb, alpha);
                    }
                }
            }
        }
    }

    private static void brackets(BufferedImage image, int x0, int y0, int x1, int y1, int length, int rgb) {
        for (int i = 5; i < length; i++) {
            for (int[] at : new int[][] {{x0 + i, y0}, {x1 - i, y0}, {x0 + i, y1}, {x1 - i, y1}, {x0, y0 + i}, {x1, y0 + i}, {x0, y1 - i}, {x1, y1 - i}}) {
                glow(image, at[0], at[1], rgb, 0.95);
            }
        }
    }

}
