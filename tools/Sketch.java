import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.function.DoublePredicate;

/**
 * A 32x32 icon made of simple parts, shaded like a glossy toy: a dark line of its own color around it,
 * a bright rim at the top left, shadows that shift in hue (yellow to brown, green to teal, blue to
 * indigo) and a thick lower edge, as if it was cut out of a slab. This is the standard look of
 * everything new in the pack.
 *
 * <p>Paint: 1 (light) to 5 (deep) are shades tinted with the theme color, 0 is a dark hole,
 * anything bigger is a fixed 0xRRGGBB color.
 */
final class Sketch {

    static final int SIZE = 32;
    static final int RED = 0xF23B3B;
    static final int ORANGE = 0xFF8F2E;
    static final int GOLD = 0xFFC62E;
    static final int GREEN = 0x5FD42F;
    static final int TEAL = 0x27C4A4;
    static final int BLUE = 0x3F8CFF;
    static final int PINK = 0xFF72B4;
    static final int VIOLET = 0xA066FF;
    static final int CYAN = 0x4FE0F0;
    static final int STEEL = 0xAEBACB;
    static final int IRON = 0x66728A;
    static final int PAPER = 0xFBEBC8;
    static final int INK = 0xB98F62;
    static final int WOOD = 0xB9713C;
    static final int SKIN = 0xF3B98A;
    static final int WHITE = 0xFFFFFF;

    private static final int HOLE = 0x1B1D2B;
    /** Brightness of the tinted paints; 255 is left for their highlights. */
    private static final int[] SHADES = {228, 188, 146, 106, 74};
    /** How thick the slab is. */
    private static final int EDGE = 2;
    private static final double OUTLINE = 3;

    interface Shape {
        boolean contains(double x, double y);
    }

    /** What every dot is made of, -1 for nothing, and how dark it is: -2 a highlight, 0 plain, 3 the outline. */
    private final int[][] paints = new int[SIZE][SIZE];
    private final double[][] tones = new double[SIZE][SIZE];

    Sketch() {
        for (int[] row : paints) {
            java.util.Arrays.fill(row, -1);
        }
    }

    // ── parts ────────────────────────────────────────────────────

    Sketch box(int x0, int y0, int x1, int y1, int paint) {
        return part((x, y) -> x >= x0 && x <= x1 && y >= y0 && y <= y1, paint);
    }

    /** A box with cut corners. */
    Sketch plate(int x0, int y0, int x1, int y1, int cut, int paint) {
        return part((x, y) -> x >= x0 && x <= x1 && y >= y0 && y <= y1
                && Math.min(x - x0, x1 - x) + Math.min(y - y0, y1 - y) >= cut, paint);
    }

    Sketch disc(double cx, double cy, double r, int paint) {
        return part((x, y) -> Math.hypot(x - cx, y - cy) <= r, paint);
    }

    Sketch ring(double cx, double cy, double r, double width, int paint) {
        return part((x, y) -> {
            double d = Math.hypot(x - cx, y - cy);
            return d <= r && d > r - width;
        }, paint);
    }

    /** A piece of a ring; angles in degrees, 0 is to the right, growing clockwise. */
    Sketch arc(double cx, double cy, double r, double width, DoublePredicate angle, int paint) {
        return part((x, y) -> {
            double d = Math.hypot(x - cx, y - cy);
            return d <= r && d > r - width && angle.test((Math.toDegrees(Math.atan2(y - cy, x - cx)) + 360) % 360);
        }, paint);
    }

    Sketch line(double x0, double y0, double x1, double y1, double width, int paint) {
        double length = Math.max(1e-6, (x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0));
        return part((x, y) -> {
            double t = Math.clamp(((x - x0) * (x1 - x0) + (y - y0) * (y1 - y0)) / length, 0.0, 1.0);
            return Math.hypot(x - x0 - t * (x1 - x0), y - y0 - t * (y1 - y0)) <= width / 2;
        }, paint);
    }

    /** @param points x, y, x, y, ... */
    Sketch poly(int paint, double... points) {
        return part((x, y) -> inside(points, x, y), paint);
    }

    /** The outline of the letter-like drawing: rows separated by "/", "x" is a dot of {@code scale} pixels. */
    Sketch glyph(int x0, int y0, int scale, int paint, String rows) {
        String[] lines = rows.split("/");
        return part((x, y) -> {
            int column = (int) Math.floor((x - x0) / scale);
            int row = (int) Math.floor((y - y0) / scale);
            return row >= 0 && row < lines.length && column >= 0 && column < lines[row].length()
                    && lines[row].charAt(column) == 'x';
        }, paint);
    }

    Sketch erase(int x0, int y0, int x1, int y1) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                paints[y][x] = -1;
            }
        }
        return this;
    }

    /** The square of an application tile: a thick bezel in the color of the theme around a dark screen. */
    Sketch frame() {
        plate(1, 1, 30, 29, 2, 2);
        part((x, y) -> x >= 5 && x <= 26 && y >= 5 && y <= 25, 0);
        for (int y = 5; y <= 25; y++) {
            for (int x = 5; x <= 26; x++) {
                tones[y][x] = y == 5 || x == 5 ? 1 : y % 2 == 0 ? 0 : 0.4;
            }
        }
        return this;
    }

    // ── shading ──────────────────────────────────────────────────

    /** Any shape at all; the other methods are shortcuts for this one. */
    Sketch part(Shape shape, int paint) {
        boolean[][] mask = new boolean[SIZE][SIZE];
        int top = SIZE;
        int bottom = 0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                mask[y][x] = shape.contains(x, y);
                if (mask[y][x]) {
                    top = Math.min(top, y);
                    bottom = y;
                }
            }
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (!mask[y][x]) { // a shadow on what is already there
                    if (paints[y][x] >= 0 && (at(mask, x - 1, y) || at(mask, x, y - 1) || at(mask, x - 1, y - 1))) {
                        tones[y][x] = Math.max(tones[y][x], 1.7);
                    }
                    continue;
                }
                int lit = Math.min(depth(mask, x, y, -1, 0), depth(mask, x, y, 0, -1));
                int dark = Math.min(depth(mask, x, y, 1, 0), depth(mask, x, y, 0, 1));
                boolean thick = lit + dark > 5;
                double low = bottom - top > 7 && y > top + (bottom - top) * 0.62 ? 0.45 : 0;
                double tone = lit == 1 && dark == 1 ? 0
                        : thick ? lit == 1 ? -0.9 : dark == 1 ? 1.7 : lit == 2 ? -1.8 : dark == 2 ? 0.9 : low
                        : lit == 1 ? -1.2 : dark == 1 ? 1.1 : 0;
                paints[y][x] = paint;
                tones[y][x] = paint == 0 ? lit == 1 ? 1 : 0 : tone;
            }
        }
        return this;
    }

    private static boolean at(boolean[][] mask, int x, int y) {
        return x >= 0 && y >= 0 && x < SIZE && y < SIZE && mask[y][x];
    }

    /** How many dots of the shape there are from here to its border, up to 4. */
    private static int depth(boolean[][] mask, int x, int y, int dx, int dy) {
        int steps = 1;
        while (steps < 4 && at(mask, x + dx * steps, y + dy * steps)) {
            steps++;
        }
        return steps;
    }

    /** A color of the ramp that starts at {@code rgb}. */
    static int shade(int rgb, double tone) {
        if (tone < 0) {
            return PackGenerator.mix(PackGenerator.mix(rgb, 0xFFF6B0, -tone * 0.12), WHITE, -tone * 0.30);
        }
        float[] hsb = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
        double hue = hsb[0] * 360;
        double cold = hue < 20 ? -14 : hue < 75 ? -24 : hue < 200 ? 32 : hue < 300 ? 22 : 14; // for tone 3
        double part = tone / OUTLINE;
        double saturation = hsb[1] < 0.12 ? hsb[1] + part * 0.12 : Math.min(1, hsb[1] * (1 + part * 0.35));
        double brightness = hsb[2] * (1 - part * 0.72);
        return Color.HSBtoRGB((float) ((hue + cold * part + 360) % 360 / 360), (float) saturation, (float) brightness) & 0xFFFFFF;
    }

    private static int grey(int paint, double tone) {
        int base = SHADES[paint - 1];
        return (int) Math.round(tone < 0 ? base + (255 - base) * Math.min(1, -tone * 0.5) : base * (1 - tone / OUTLINE * 0.76));
    }

    static boolean inside(double[] points, double x, double y) {
        boolean inside = false;
        int count = points.length / 2;
        for (int i = 0, j = count - 1; i < count; j = i++) {
            double xi = points[2 * i];
            double yi = points[2 * i + 1];
            double xj = points[2 * j];
            double yj = points[2 * j + 1];
            if (yi > y != yj > y && x < (xj - xi) * (y - yi) / (yj - yi) + xi) {
                inside = !inside;
            }
        }
        return inside;
    }

    /** Layer 0 takes the theme color, layer 1 keeps its own. */
    BufferedImage[] layers() {
        BufferedImage first = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        BufferedImage second = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        extrude();
        outline();
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int paint = paints[y][x];
                if (paint < 0) {
                    continue;
                }
                if (paint >= 1 && paint <= SHADES.length) {
                    int v = grey(paint, tones[y][x]);
                    first.setRGB(x, y, 0xFF000000 | v << 16 | v << 8 | v);
                } else {
                    second.setRGB(x, y, 0xFF000000 | shade(paint == 0 ? HOLE : paint, tones[y][x]));
                }
            }
        }
        return new BufferedImage[] {first, second};
    }

    /** The lower side of the slab, one dot up so that it fits. */
    private void extrude() {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                paints[y][x] = y + 1 < SIZE ? paints[y + 1][x] : -1;
                tones[y][x] = y + 1 < SIZE ? tones[y + 1][x] : 0;
            }
        }
        for (int x = 0; x < SIZE; x++) {
            int left = 0;
            int paint = -1;
            for (int y = 0; y < SIZE; y++) {
                if (paints[y][x] >= 0) {
                    paint = paints[y][x];
                    left = EDGE;
                } else if (left > 0) {
                    paints[y][x] = paint;
                    tones[y][x] = left == EDGE ? 1.9 : 2.2;
                    left--;
                }
            }
        }
    }

    /** A line around everything, in the darkest shade of what it surrounds. */
    private void outline() {
        int[][] around = new int[SIZE][SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                around[y][x] = paints[y][x] >= 0 ? -1 : Math.max(Math.max(paint(x - 1, y), paint(x + 1, y)),
                        Math.max(paint(x, y - 1), paint(x, y + 1)));
            }
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (around[y][x] >= 0) {
                    paints[y][x] = around[y][x];
                    tones[y][x] = OUTLINE;
                }
            }
        }
    }

    private int paint(int x, int y) {
        return x < 0 || y < 0 || x >= SIZE || y >= SIZE ? -1 : paints[y][x];
    }
}
