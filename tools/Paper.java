import java.awt.image.BufferedImage;

/**
 * The interface of a conversation without an implant: old sheets of paper with worn edges, folds and stains, a tag
 * with the name that a clip holds, and strips for the answers. In their own colors, unlike the panels of {@link Holo}.
 * Sizes are repeated in TalkText.java.
 */
final class Paper {

    static final int WIDTH = 272;
    static final int HEIGHT = 56;
    static final int[] TAGS = {64, 100, 150, 212};
    static final int TAG_HEIGHT = 19;

    private static final int LIGHT = 0xDDC48B;
    private static final int BASE = 0xCBAC6C;
    private static final int DARK = 0xBB9853;
    private static final int GREY = 0xBBA878;
    private static final int EDGE = 0x5E4122;
    private static final int WORN = 0x9A7840;
    private static final int RUST = 0xB0683F;
    private static final int BLOOD = 0x9C4A30;
    private static final int BRIGHT = 0xF0DEAF;
    private static final int RED = 0x8C2F1B;

    private final BufferedImage image;
    private final int width;
    private final int height;
    private final int seed;

    private Paper(int width, int height, int seed) {
        this.width = width;
        this.height = height;
        this.seed = seed;
        image = Hud.empty(width, height);
    }

    // ── chance that is the same every time ───────────────────────

    private double random(int x, int y, int salt) {
        int h = x * 374761393 + y * 668265263 + (seed * 31 + salt) * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536.0;
    }

    /** Smooth spots of about this size. */
    private double spots(double x, double y, double wide, double high, int salt) {
        double u = x / wide;
        double v = y / high;
        int i = (int) Math.floor(u);
        int j = (int) Math.floor(v);
        double s = smooth(u - i);
        double t = smooth(v - j);
        double top = random(i, j, salt) * (1 - s) + random(i + 1, j, salt) * s;
        double bottom = random(i, j + 1, salt) * (1 - s) + random(i + 1, j + 1, salt) * s;
        return top * (1 - t) + bottom * t;
    }

    private static double smooth(double part) {
        return part * part * (3 - 2 * part);
    }

    // ── sheet ────────────────────────────────────────────────────

    /** How far the edge is worn away here: mostly not at all, now and then a small tear. */
    private int worn(int along, int side, boolean arrow) {
        if (arrow && along < 20) { // the number of an answer stands there
            return 0;
        }
        int tear = along / 23;
        int middle = tear * 23 + 5 + (int) (random(tear, side, 5) * 13);
        int away = Math.abs(along - middle);
        int deep = height > Holo.OPTION_HEIGHT && random(tear, side, 6) < 0.3 ? Math.max(0, 3 - away) : 0;
        return Math.max(deep, random(along / 9, side, 7) < 0.3 ? 1 : 0);
    }

    private boolean inside(int x, int y, boolean arrow) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return false;
        }
        if (x < worn(y, 1, arrow) || y < worn(x, 2, arrow) || height - 1 - y < worn(x, 3, arrow)) {
            return false;
        }
        int cut = arrow ? Math.max(0, height / 2 - 2 - Math.min(y, height - 1 - y)) : worn(y, 4, false);
        return width - 1 - x >= cut;
    }

    private void paint(boolean arrow) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (inside(x, y, arrow)) {
                    set(x, y, color(x, y));
                }
            }
        }
        for (int y = 0; y < height; y++) { // light falls from above
            for (int x = 0; x < width; x++) {
                if (!inside(x, y, arrow)) {
                    continue;
                }
                if (!inside(x - 1, y, arrow) || !inside(x + 1, y, arrow) || !inside(x, y - 1, arrow) || !inside(x, y + 1, arrow)) {
                    set(x, y, EDGE);
                } else if (!inside(x, y - 2, arrow)) {
                    set(x, y, LIGHT);
                } else if (!inside(x, y + 2, arrow) || !inside(x + 2, y, arrow)) {
                    set(x, y, WORN);
                }
            }
        }
    }

    private int color(int x, int y) {
        double tone = 0.75 * spots(x, y, 34, 13, 1) + 0.25 * spots(x, y, 9, 5, 2);
        if (spots(x, y, 48, 22, 3) > 0.74) {
            return GREY;
        }
        return tone > 0.62 ? LIGHT : tone < 0.36 ? DARK : BASE;
    }

    private void set(int x, int y, int color) {
        image.setRGB(x, y, 0xFF000000 | color);
    }

    /** Only on the paper, not on its edge. */
    private void draw(int x, int y, int color) {
        if (x > 0 && y > 0 && x < width - 1 && y < height - 1 && image.getRGB(x, y) >>> 24 == 255 && (image.getRGB(x, y) & 0xFFFFFF) != EDGE) {
            set(x, y, color);
        }
    }

    /** A line where it was folded, with the light side below. */
    private void fold(int x1, int y1, int x2, int y2) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        for (int i = 0; i <= steps; i++) {
            int x = x1 + Math.round((x2 - x1) * i / (float) steps);
            int y = y1 + Math.round((y2 - y1) * i / (float) steps);
            if (random(i / 4, x1, 8) < 0.85) {
                draw(x, y, WORN);
                draw(x, y + 1, LIGHT);
            }
        }
    }

    /** Something was spilled here. */
    private void stain(int cx, int cy, int rx, int ry, int color, int middle) {
        for (int y = cy - ry; y <= cy + ry; y++) {
            for (int x = cx - rx; x <= cx + rx; x++) {
                double away = Math.hypot((x - cx) / (double) rx, (y - cy) / (double) ry) + (spots(x, y, 6, 4, 9) - 0.5) * 0.7;
                if (away < 0.45) {
                    draw(x, y, middle);
                } else if (away < 0.85) {
                    draw(x, y, color);
                }
            }
        }
    }

    /** A burnt spot at an edge. */
    private void burn(int cx, int cy) {
        for (int y = cy - 3; y <= cy + 3; y++) {
            for (int x = cx - 4; x <= cx + 4; x++) {
                if (x >= 0 && y >= 0 && x < width && y < height && image.getRGB(x, y) >>> 24 == 255) {
                    double away = Math.hypot((x - cx) / 1.3, y - cy) + random(x, y, 10) * 1.2;
                    if (away < 1.6) {
                        set(x, y, 0x2A1B0E);
                    } else if (away < 3) {
                        set(x, y, EDGE);
                    }
                }
            }
        }
    }

    // ── pictures ─────────────────────────────────────────────────

    /** The sheet with the words. @param step while it unfolds: 0 to 2, the last one is open */
    static BufferedImage sheet(int step) {
        int height = new int[] {5, 28, HEIGHT}[step];
        Paper paper = new Paper(WIDTH, height, 11);
        paper.paint(false);
        if (step == 2) {
            paper.fold(WIDTH - 40, 0, WIDTH - 1, 24);
            paper.fold(WIDTH - 62, HEIGHT - 1, WIDTH - 1, 27);
            paper.fold(0, 40, 34, HEIGHT - 1);
            paper.fold(96, HEIGHT - 1, 128, HEIGHT - 10);
            paper.fold(128, HEIGHT - 10, 170, HEIGHT - 1);
            paper.stain(WIDTH - 14, HEIGHT - 7, 17, 10, RUST, BLOOD);
            paper.stain(WIDTH - 38, HEIGHT - 5, 7, 4, RUST, RUST);
            paper.burn(WIDTH - 66, HEIGHT - 2);
            paper.burn(112, 0);
            paper.burn(WIDTH - 1, 34);
        } else if (step == 1) {
            paper.fold(0, 14, WIDTH - 1, 14);
        }
        BufferedImage whole = Hud.empty(WIDTH, HEIGHT);
        copy(paper.image, whole, 0, (HEIGHT - height) / 2);
        return whole;
    }

    /** For the name. */
    static BufferedImage tag(int width) {
        Paper paper = new Paper(width, TAG_HEIGHT, 29);
        paper.paint(true);
        paper.fold(width - 26, 0, width - 8, TAG_HEIGHT - 1);
        paper.burn(width - 34, TAG_HEIGHT - 1);
        return paper.image;
    }

    /** Holds the tag on the sheet. */
    static BufferedImage clip() {
        BufferedImage image = Hud.empty(7, 17);
        String[] rows = {"..xxx..", ".x...x.", ".x...x.", ".x.x.x.", ".x.x.x.", ".x.x.x.", ".x.x.x.", ".x.x.x.", ".x.x.x.", ".x.x.x.", ".x.x.x.",
                ".x.x.x.", ".x.x.x.", "...x.x.", "...x.x.", "...x.x.", "....x.."};
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < 7; x++) {
                if (rows[y].charAt(x) == 'x') {
                    image.setRGB(x, y, 0xFF000000 | (x < 3 ? 0xD5D6D2 : x == 3 ? 0xA9ABA8 : 0x777A78));
                }
            }
        }
        return image;
    }

    /** The note on the left, as high as {@link Holo#plate}. */
    static BufferedImage note(int rows) {
        Paper paper = new Paper(Holo.PLATE_WIDTH, Holo.PLATE_HEAD + rows * Holo.PLATE_ROW + Holo.PLATE_FOOT, 47);
        paper.paint(false);
        int width = paper.width;
        int height = paper.height;
        for (int x = 6; x < width - 6; x++) { // under the line that shows how long it stays
            paper.draw(x, 16, WORN);
            paper.draw(x, 17, WORN);
        }
        paper.fold(0, height - 34, 40, height - 1);
        paper.stain(width - 10, height - 6, 13, 8, RUST, BLOOD);
        int[] pin = {0x5A1710, 0xC4452D, 0xE98A6B};
        for (int y = 0; y < 7; y++) {
            for (int x = 0; x < 7; x++) {
                double away = Math.hypot(x - 3, y - 3);
                if (away < 3.4) {
                    paper.set(width - 16 + x, 3 + y, away > 2.4 ? pin[0] : x + y < 5 ? pin[2] : pin[1]);
                }
            }
        }
        return paper.image;
    }

    /** A strip for an answer. @param hot it is chosen */
    static BufferedImage option(int width, boolean hot) {
        Paper paper = new Paper(width, Holo.OPTION_HEIGHT, 61 + width);
        paper.paint(true);
        for (int y = 0; y < paper.height; y++) {
            for (int x = 0; x < width; x++) {
                int now = paper.image.getRGB(x, y);
                if (hot && now >>> 24 == 255) {
                    paper.set(x, y, (now & 0xFFFFFF) == EDGE ? RED : (now & 0xFFFFFF) == WORN ? LIGHT : BRIGHT);
                }
            }
        }
        for (int y = 3; y < paper.height - 3; y++) {
            paper.draw(15, y, hot ? RED : WORN);
        }
        return paper.image;
    }

    private static void copy(BufferedImage from, BufferedImage to, int x, int y) {
        to.setRGB(x, y, from.getWidth(), from.getHeight(), from.getRGB(0, 0, from.getWidth(), from.getHeight(), null, 0, from.getWidth()), 0, from.getWidth());
    }
}
