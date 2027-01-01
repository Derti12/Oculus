import java.awt.image.BufferedImage;

/**
 * The interface of a conversation with the Broker, made of what he wears: a piece of dark brown wool with the border of
 * his shawl above and below, a fringe at both ends, and the red of his sash. Words stand on the plain wool only.
 * The room around the sheet is the one of {@link Grim}. Sizes are repeated in TalkText.java.
 */
final class Cloth {

    // from dark to light, as in Broker.java
    private static final int LINE = 0x130D0C;
    private static final int[] WOOL = {0x1F1615, 0x241918, 0x291D1A, 0x2F211D};
    private static final int[] WARM = {0x422A25, 0x4D3229, 0x57382C, 0x623F30};
    private static final int[] BAND = {0x33363C, 0x3F444A};
    private static final int[] OCHRE = {0x6E4D2C, 0x96703E, 0xB08750};
    private static final int THREAD = 0xA58F6C;
    private static final int[] SASH = {0x38171C, 0x4F2024, 0x692C2C, 0x823C35};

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

    /** Woven: fine ribs across, a little uneven. */
    private void wool(int x0, int y0, int w, int h, int[] colors) {
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                double tone = noise(x / 9, y / 2, 1) * 1.5 + noise(x / 2, y, 2) * 0.9 + (y % 2 == 0 ? 0.9 : 0.4);
                dot(x, y, colors[Math.clamp((int) tone, 0, 3)]);
            }
        }
    }

    private void frame(int x0, int y0, int w, int h) {
        for (int x = x0; x < x0 + w; x++) {
            dot(x, y0, LINE);
            dot(x, y0 + h - 1, LINE);
        }
        for (int y = y0; y < y0 + h; y++) {
            dot(x0, y, LINE);
            dot(x0 + w - 1, y, LINE);
        }
    }

    /** Triangles between two lines of ochre, five pixels high. @param down whether they point down */
    private void border(int x0, int y0, int w, boolean down) {
        for (int x = 0; x < w; x++) {
            dot(x0 + x, y0, OCHRE[down ? 2 : 1]);
            dot(x0 + x, y0 + 4, OCHRE[down ? 0 : 1]);
            for (int y = 0; y < 3; y++) {
                int narrow = down ? y : 2 - y;
                int in = x % 6;
                boolean light = in >= narrow && in <= 4 - narrow;
                dot(x0 + x, y0 + 1 + y, light ? THREAD : BAND[y == 1 ? 1 : 0]);
            }
        }
    }

    /** Threads, two pixels wide, tied together in pairs. @param way 1: to the right */
    private void fringe(int x, int y0, int h, int way, int length) {
        for (int y = y0; y < y0 + h; y++) {
            int in = (y - y0) % 4;
            if (in == 3) {
                continue;
            }
            int long1 = length - (int) (noise((y - y0) / 4, way, 6) * 4);
            for (int i = 0; i < long1; i++) {
                if (in == 1 && i > length / 2) {
                    continue; // below the knot it opens
                }
                dot(x + way * i, y, i == length / 2 - 1 ? SASH[2] : OCHRE[in == 2 ? 0 : i < 2 ? 2 : 1]);
            }
        }
    }

    // ── pictures ─────────────────────────────────────────────────

    /** The window with the words and everything around it. @param step while it unfolds: 0 to 2, the last one is open */
    static BufferedImage window(int step) {
        BufferedImage whole = Hud.empty(Grim.WIDTH, Grim.HEIGHT);
        int high = new int[] {5, 28, Paper.HEIGHT}[step];
        Cloth cloth = new Cloth(whole, Grim.SIDE, Grim.ABOVE + (Paper.HEIGHT - high) / 2, Paper.WIDTH, high, 7);
        if (step > 0) {
            cloth.fringe(-1, 2, high - 3, -1, step == 1 ? 7 : 12);
            cloth.fringe(Paper.WIDTH, 2, high - 3, 1, step == 1 ? 7 : 12);
        }
        cloth.wool(0, 0, Paper.WIDTH, high, WOOL);
        if (step > 0) {
            cloth.border(1, 1, Paper.WIDTH - 2, true);
            cloth.border(1, high - 6, Paper.WIDTH - 2, false);
        }
        cloth.frame(0, 0, Paper.WIDTH, high);
        return whole;
    }

    /** For the name: an end of his sash. */
    static BufferedImage tag(int width) {
        int high = Paper.TAG_HEIGHT;
        BufferedImage image = Hud.empty(width, high);
        Cloth cloth = new Cloth(image, 0, 0, width, high, 100 + width);
        cloth.wool(0, 1, width, high - 2, new int[] {SASH[0], 0x431B20, SASH[1], 0x58252A});
        for (int x = 1; x < width - 1; x++) {
            cloth.dot(x, 2, SASH[3]);
            cloth.dot(x, high - 3, SASH[0]);
        }
        cloth.frame(0, 1, width, high - 2);
        return image;
    }

    /** Where the paper has its clip: a knot with two short ends. Empty below, see {@link Grim#growth}. */
    static BufferedImage knot() {
        BufferedImage image = Hud.empty(7, 26);
        String[] rows = {".#####.", "#33221#", "#32211#", "#22110#", ".#####.", ".#2#1#.", ".#1#1#.", ".###0#.", "....#.."};
        Cloth cloth = new Cloth(image, 0, 0, 7, 26, 5);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < 7; x++) {
                char c = rows[y].charAt(x);
                if (c != '.') {
                    cloth.dot(x, 8 + y, c == '#' ? LINE : SASH[c - '0']);
                }
            }
        }
        return image;
    }

    /** The plate on the left; {@link Grim#PLATE_ABOVE} higher than {@link Holo#plate}. */
    static BufferedImage plate(int rows) {
        int high = Holo.PLATE_HEAD + rows * Holo.PLATE_ROW + Holo.PLATE_FOOT;
        BufferedImage image = Hud.empty(Holo.PLATE_WIDTH, high + Grim.PLATE_ABOVE);
        Cloth cloth = new Cloth(image, 0, Grim.PLATE_ABOVE, Holo.PLATE_WIDTH, high, 23);
        cloth.wool(0, 0, Holo.PLATE_WIDTH, high, WOOL);
        for (int x = 1; x < Holo.PLATE_WIDTH - 1; x++) {
            cloth.dot(x, 1, OCHRE[2]);
            cloth.dot(x, high - 2, OCHRE[0]);
        }
        for (int x = 6; x < Holo.PLATE_WIDTH - 6; x++) { // under the line that shows how long it stays
            cloth.dot(x, 16, 0x4D3229);
            cloth.dot(x, 17, 0x4D3229);
        }
        cloth.frame(0, 0, Holo.PLATE_WIDTH, high);
        return image;
    }

    /** A strip for an answer. @param hot it is chosen: lighter wool, and the sash at the number */
    static BufferedImage option(int width, boolean hot) {
        int high = Holo.OPTION_HEIGHT;
        BufferedImage image = Hud.empty(width, high);
        Cloth cloth = new Cloth(image, 0, 0, width, high, 300 + width);
        cloth.wool(0, 0, width, high, hot ? WARM : WOOL);
        for (int y = 1; y < high - 1; y++) { // the part with the number
            for (int x = 1; x < 14; x++) {
                cloth.dot(x, y, hot ? SASH[y == 1 ? 3 : 1] : 0x35241F);
            }
            cloth.dot(14, y, LINE);
            cloth.dot(15, y, OCHRE[hot ? 2 : 0]);
            for (int x = width - 5; x < width - 1; x++) { // the other end: a bit of the border
                int in = y % 4;
                cloth.dot(x, y, x == width - 5 ? OCHRE[hot ? 2 : 0] : Math.abs(in - 2) < x - width + 5 ? hot ? THREAD : OCHRE[0] : BAND[0]);
            }
        }
        cloth.frame(0, 0, width, high);
        return image;
    }
}
