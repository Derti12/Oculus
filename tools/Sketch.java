import java.awt.image.BufferedImage;
import java.util.function.DoublePredicate;

/**
 * A 32x32 icon made of simple parts. Every part gets its own light from the top left and shade at
 * the bottom right, so icons look alike without shading each of them by hand.
 *
 * <p>Paint: 1 (light) to 5 (deep) are shades tinted with the theme color, 0 is a dark hole,
 * anything bigger is a fixed 0xRRGGBB accent.
 */
final class Sketch {

    static final int SIZE = 32;
    static final int RED = 0xFF5468;
    static final int GOLD = 0xFFD35A;
    static final int GREEN = 0x4BE38A;
    static final int BLUE = 0x4DA3FF;
    static final int PINK = 0xFF9EC4;
    static final int VIOLET = 0xB48CFF;
    static final int CYAN = 0x6FE3E8;

    private static final int HOLE = 0x14161C;
    private static final int[] SHADES = {255, 214, 168, 118, 78, 52};

    interface Shape {
        boolean contains(double x, double y);
    }

    private final int[][] tinted = new int[SIZE][SIZE];
    private final int[][] fixed = new int[SIZE][SIZE];
    private boolean framed;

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
                tinted[y][x] = 0;
                fixed[y][x] = 0;
            }
        }
        return this;
    }

    /** The square of an application tile, like a node of a skill tree. */
    Sketch frame() {
        framed = true;
        plate(1, 1, 30, 30, 1, 3);
        for (int y = 3; y <= 28; y++) {
            for (int x = 3; x <= 28; x++) {
                tinted[y][x] = 0;
                fixed[y][x] = 0xFF000000 | (y % 2 == 0 ? 0x191B22 : 0x15171D);
            }
        }
        for (int[] corner : new int[][] {{1, 1, 1, 1}, {30, 1, -1, 1}, {1, 30, 1, -1}, {30, 30, -1, -1}}) {
            for (int i = 0; i < 8; i++) { // bright brackets on the corners
                for (int w = 0; w < 2; w++) {
                    if (i + w > 0) {
                        grey(corner[0] + i * corner[2], corner[1] + w * corner[3], 1);
                        grey(corner[0] + w * corner[2], corner[1] + i * corner[3], 1);
                    }
                }
            }
        }
        return this;
    }

    // ── shading ──────────────────────────────────────────────────

    /** Any shape at all; the other methods are shortcuts for this one. */
    Sketch part(Shape shape, int paint) {
        boolean[][] mask = new boolean[SIZE + 4][SIZE + 4];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                mask[y + 2][x + 2] = shape.contains(x, y);
            }
        }
        if (framed) { // the part throws a shadow on the tile
            for (int y = 3; y <= 28; y++) {
                for (int x = 3; x <= 28; x++) {
                    if (!mask[y + 2][x + 2] && mask[y + 1][x + 1] && tinted[y][x] == 0) {
                        fixed[y][x] = 0xFF07080B;
                    }
                }
            }
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (!mask[y + 2][x + 2]) {
                    continue;
                }
                boolean lit = !mask[y + 1][x + 2] || !mask[y + 2][x + 1];
                boolean dark = !mask[y + 3][x + 2] || !mask[y + 2][x + 3];
                boolean near = !mask[y + 4][x + 2] || !mask[y + 2][x + 4] || !mask[y + 3][x + 3];
                double step = lit == dark ? 0 : lit ? -0.9 : 0.95;
                if (step == 0 && !lit && near) {
                    step = 0.4;
                }
                if (paint == 0) {
                    tinted[y][x] = 0;
                    fixed[y][x] = 0xFF000000 | (lit ? 0x0A0B0E : HOLE);
                } else if (paint <= 5) {
                    fixed[y][x] = 0;
                    grey(x, y, paint + step);
                } else {
                    tinted[y][x] = 0;
                    fixed[y][x] = 0xFF000000 | (step < 0 ? PackGenerator.mix(paint, 0xFFFFFF, 0.38)
                            : PackGenerator.mix(paint, 0x101018, step * 0.42));
                }
            }
        }
        return this;
    }

    private void grey(int x, int y, double tone) {
        double at = Math.clamp(tone - 1, 0.0, SHADES.length - 1.0);
        int low = (int) at;
        int high = Math.min(low + 1, SHADES.length - 1);
        int v = (int) Math.round(SHADES[low] + (SHADES[high] - SHADES[low]) * (at - low));
        fixed[y][x] = 0;
        tinted[y][x] = 0xFF000000 | v << 16 | v << 8 | v;
    }

    private static boolean inside(double[] points, double x, double y) {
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
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                first.setRGB(x, y, tinted[y][x]);
                second.setRGB(x, y, fixed[y][x]);
            }
        }
        PackGenerator.outline(first, second);
        return new BufferedImage[] {first, second};
    }
}
