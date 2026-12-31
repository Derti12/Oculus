import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * The catalogue of the mechanic: an open booklet with nine cells on the left page, and a preview, a text and a button on
 * the right one. Coordinates are those of a window, see CatalogMenu.java. Next to it: the arrow of windows that hang in
 * the world, small pictures of all casings, and cartridges with the number of a firmware.
 */
final class Brochure {

    private static final int LEFT = -32;
    private static final int TOP = 10;
    private static final int WIDTH = 240;
    private static final int HEIGHT = 200;

    private static final int BOOK = 0xE700;
    private static final int ARROW = 0xE800;
    private static final int SMALL = 0xE900;
    private static final int CHIP = 0xE920;
    /** Height of the small pictures; they are drawn twice as fine. */
    private static final int HIGH = 64;

    private static final int INK = 0x2A2430;
    private static final int COVER = 0x3A3F4E;
    private static final int PAGE = 0xF1E8D3;
    private static final int SHADE = 0xDCCFB2;
    private static final int LINE = 0xB9A682;
    private static final int SPARK = 0xF08A2C;
    private static final int GLASS = 0x1D2029;

    private static final int[] LEVELS = {0xDDE3EE, 0x7C8BFF, 0xFF8A5C, 0xFF4FD8, 0x4BE38A, 0xFFC62E, 0x35D6F0, 0xFF5468, 0xB48CFF};
    private static final String[] DIGITS = {".x./xx./.x./.x./xxx", "xx./..x/.x./x../xxx", "xx./..x/.x./..x/xx.", "x.x/x.x/xxx/..x/..x",
            "xxx/x../xx./..x/xx.", ".xx/x../xxx/x.x/xxx", "xxx/..x/.x./.x./.x.", "xxx/x.x/xxx/x.x/xxx", "xxx/x.x/xxx/..x/xx."};
    private static final String[] POINTER = {"o..........", "oo.........", "owo........", "owwo.......", "owwwo......", "owwwwo.....",
            "owwwwwo....", "owwwwwwo...", "owwwwwwwo..", "owwwwwwwwo.", "owwwwwooooo", "owwowwo....", "owo.owwo...", "oo..owwo...", ".....owwo..",
            ".....ooo..."};

    private Brochure() {
    }

    static void write(StringBuilder font, Terminal.Theme[] themes) throws IOException {
        provider(font, "catalog", book(), HEIGHT, 13 + TOP, BOOK);
        provider(font, "arrow", arrow(), POINTER.length, 7, ARROW);
        for (int i = 0; i < themes.length; i++) {
            provider(font, "small_" + i, small(Terminal.window(themes[i], Terminal.Screen.MAIN)), HIGH, 7, SMALL + i);
        }
        for (int i = 0; i < LEVELS.length; i++) {
            provider(font, "chip_" + (i + 1), chip(i), HIGH, 7, CHIP + i + 1);
        }
    }

    private static void provider(StringBuilder font, String name, BufferedImage image, int height, int ascent, int code) throws IOException {
        PackGenerator.image("assets/oculus/textures/gui/" + name + ".png", image);
        font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:gui/").append(name).append(".png\", \"height\": ").append(height)
                .append(", \"ascent\": ").append(ascent).append(", \"chars\": [\"").append(Hud.code(code)).append("\"] }");
    }

    // ── the booklet ──────────────────────────────────────────────

    private static BufferedImage book() {
        BufferedImage image = Hud.empty(WIDTH, HEIGHT);
        round(image, LEFT, -10, 207, 189, INK, 4);
        round(image, LEFT + 1, -9, 206, 188, COVER, 3);
        for (int side = 0; side < 2; side++) {
            int x0 = side == 0 ? -28 : 89;
            int x1 = side == 0 ? 86 : 203;
            // Pages below the open one look out a little.
            box(image, x0 - (side == 0 ? 1 : 0), -5, x1 + (side == 0 ? 0 : 1), 185, LINE);
            box(image, x0, -6, x1, 184, PAGE);
            for (int i = 0; i < 9; i++) { // it bends towards the spine
                int x = side == 0 ? x1 - i : x0 + i;
                for (int y = -6; y <= 184; y++) {
                    dot(image, x, y, PackGenerator.mix(PAGE, 0x8F7F61, 0.5 * Math.pow(1 - i / 9.0, 1.6)));
                }
            }
        }
        box(image, 87, -8, 88, 187, INK);
        // Left: a band under the title and nine cells.
        box(image, -28, -6, 78, 9, SPARK);
        box(image, -28, 10, 78, 10, 0xB65F16);
        spark(image, 66, -5);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                cell(image, -20 + column * 34, row == 0 ? 26 : 42 + row * 36);
            }
        }
        for (int x = -20; x < 80; x += 3) {
            dot(image, x, 154, LINE);
        }
        // Right: a small screen, lines and a button.
        round(image, 99, 0, 196, 71, INK, 3);
        round(image, 100, 1, 195, 70, GLASS, 2);
        for (int y = 3; y < 70; y += 3) {
            box(image, 101, y, 194, y, 0x232733);
        }
        round(image, 103, 154, 193, 173, 0x8E4510, 4);
        round(image, 104, 154, 192, 171, 0xD9731C, 3);
        round(image, 105, 155, 191, 169, SPARK, 3);
        box(image, 108, 156, 188, 156, 0xFFBE7A);
        // A cross to go.
        round(image, 191, -5, 202, 6, 0xC4483A, 3);
        for (int i = 0; i < 6; i++) {
            box(image, 194 + i, -2 + i, 194 + i, -2 + i, 0xFFF3E4);
            box(image, 199 - i, -2 + i, 199 - i, -2 + i, 0xFFF3E4);
        }
        return image;
    }

    private static void cell(BufferedImage image, int x, int y) {
        round(image, x, y, x + 31, y + 31, LINE, 3);
        round(image, x + 1, y + 1, x + 30, y + 30, 0xFBF5E6, 2);
        box(image, x + 2, y + 23, x + 29, y + 29, SHADE);
    }

    /** The sign of the company. */
    private static void spark(BufferedImage image, int x, int y) {
        String[] rows = {"....xx", "...xx.", "..xx..", ".xxxxx", "...xx.", "..xx..", ".xx...", ".x...."};
        for (int r = 0; r < rows.length; r++) {
            for (int i = 0; i < 6; i++) {
                if (rows[r].charAt(i) == 'x') {
                    dot(image, x + i, y + r + 2, 0xFFF3C4);
                }
            }
        }
    }

    // ── small pictures ───────────────────────────────────────────

    private static BufferedImage arrow() {
        BufferedImage image = Hud.empty(11, POINTER.length);
        for (int y = 0; y < POINTER.length; y++) {
            for (int x = 0; x < 11; x++) {
                char c = POINTER[y].charAt(x);
                if (c != '.') {
                    image.setRGB(x, y, 0xFF000000 | (c == 'o' ? 0x14161D : 0xFFFFFF));
                }
            }
        }
        return image;
    }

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

    private static void dot(BufferedImage image, int x, int y, int rgb) {
        image.setRGB(x - LEFT, y + TOP, 0xFF000000 | rgb);
    }

    private static void box(BufferedImage image, int x0, int y0, int x1, int y1, int rgb) {
        plain(image, x0 - LEFT, y0 + TOP, x1 - LEFT, y1 + TOP, rgb);
    }

    /** A box without its corners. */
    private static void round(BufferedImage image, int x0, int y0, int x1, int y1, int rgb, int corner) {
        for (int y = y0; y <= y1; y++) {
            int in = Math.max(0, corner - 1 - Math.min(y - y0, y1 - y));
            box(image, x0 + in, y, x1 - in, y, rgb);
        }
    }
}
