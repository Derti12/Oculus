import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * What somebody without an implant has in place of a warning: a bad feeling. A dark smudge that comes over the eyes, with
 * veins in it, and in it an eye that opens. Nothing here is straight or lit by a machine.
 */
final class Gut {

    static final int WIDTH = 208;
    static final int HEIGHT = 76;
    /** Pictures of the opening eye. */
    static final int STEPS = 4;
    private static final int EYE_Y = 24;

    private Gut() {
    }

    /** @param step from 0, a closed eye, to {@link #STEPS} - 1 */
    static BufferedImage feeling(int step) {
        BufferedImage image = Hud.empty(WIDTH, HEIGHT);
        smudge(image);
        veins(image);
        eye(image, step / (double) (STEPS - 1));
        return image;
    }

    private static double grain(double[][] cells, double x, double y) {
        int i = (int) x;
        int j = (int) y;
        double u = x - i;
        double v = y - j;
        u = u * u * (3 - 2 * u);
        v = v * v * (3 - 2 * v);
        return (cells[j][i] * (1 - u) + cells[j][i + 1] * u) * (1 - v) + (cells[j + 1][i] * (1 - u) + cells[j + 1][i + 1] * u) * v;
    }

    /** Thick in the middle, torn at the edge. */
    private static void smudge(BufferedImage image) {
        Random random = new Random(5);
        double[][] cells = new double[40][60];
        for (double[] row : cells) {
            for (int i = 0; i < row.length; i++) {
                row[i] = random.nextDouble();
            }
        }
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                double away = Math.hypot((x - WIDTH / 2.0) / (WIDTH / 2.0), (y - HEIGHT / 2.0) / (HEIGHT / 2.0));
                double torn = 0.55 * grain(cells, x / 15.0, y / 7.0) + 0.3 * grain(cells, x / 6.0 + 3, y / 3.4 + 2);
                double thick = Math.clamp((1.32 - away - torn * 0.75) * 2.4, 0, 1);
                double step = Math.floor(thick * 5 + ((x + y) % 2 == 0 ? 0.25 : -0.25)) / 5; // in steps, as everything else in pixels
                if (step > 0) {
                    image.setRGB(x, y, (int) (Math.min(1, step) * 214) << 24 | (torn > 0.5 ? 0x1C070B : 0x120509));
                }
            }
        }
    }

    /** They run from the eye to the edges and become thinner. */
    private static void veins(BufferedImage image) {
        Random random = new Random(23);
        for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI / 8 + (random.nextDouble() - 0.5) * 0.3;
            double x = WIDTH / 2.0 + Math.cos(angle) * 31;
            double y = EYE_Y + Math.sin(angle) * 13;
            vein(image, random, x, y, Math.atan2(Math.sin(angle) * 0.45, Math.cos(angle)), 34 + random.nextInt(34), true);
        }
    }

    private static void vein(BufferedImage image, Random random, double x, double y, double angle, int length, boolean parts) {
        for (int gone = 0; gone < length; gone++) {
            angle += (random.nextDouble() - 0.5) * 0.55;
            x += Math.cos(angle);
            y += Math.sin(angle);
            int px = (int) Math.round(x);
            int py = (int) Math.round(y);
            if (px < 1 || py < 1 || px >= WIDTH - 1 || py >= HEIGHT - 1) {
                return;
            }
            double left = 1 - gone / (double) length;
            boolean words = py > 42 && py < 68 && Math.abs(px - WIDTH / 2) < 88; // they must stay easy to read
            int under = image.getRGB(px, py) >>> 24;
            image.setRGB(px, py, Math.max(under, (int) (200 * left)) << 24 | (words ? 0x3A0E14 : left > 0.6 ? 0x9C2430 : 0x651722));
            if (parts && gone % 13 == 9) {
                vein(image, random, x, y, angle + (random.nextBoolean() ? 0.8 : -0.8), length / 3, false);
            }
        }
    }

    /** @param open from 0 to 1 */
    private static void eye(BufferedImage image, double open) {
        int middle = WIDTH / 2;
        int half = 27;
        for (int x = -half; x <= half; x++) {
            double bow = 1 - Math.pow(Math.abs(x) / (double) half, 1.8);
            double lower = EYE_Y + 6 * bow;
            double upper = lower - (15 * bow) * open;
            for (int y = EYE_Y - 13; y <= EYE_Y + 10; y++) {
                int color;
                if (Math.abs(y - upper) <= 0.75 || Math.abs(y - lower) <= 0.6) {
                    color = y < EYE_Y ? 0xE9B9A6 : 0xB86A62;
                } else if (y > upper && y < lower) {
                    double away = Math.hypot(x, (y - EYE_Y + 1.5));
                    double lid = y - upper;
                    if (away <= 7.6) {
                        boolean slit = Math.abs(x) <= 1.7 * Math.sqrt(Math.max(0, 1 - Math.pow((y - EYE_Y + 1.5) / 7.0, 2)));
                        color = slit ? 0x0A0204 : away > 6.4 ? 0x6E1410 : away > 4 ? (x + y) % 3 == 0 ? 0xF0752A : 0xD04A1E : 0xFFB24A;
                        if (x >= -4 && x <= -3 && y >= EYE_Y - 6 && y <= EYE_Y - 5) {
                            color = 0xFFF3DC;
                        }
                    } else {
                        color = Math.abs(x) > 19 ? 0xA97068 : (x * 7 + y * 5) % 11 == 0 ? 0xC98A7E : 0xE3C4B4;
                    }
                    if (lid < 2.6 && color != 0x0A0204) { // the shadow of the lid
                        color = (color & 0xFEFEFE) >> 1;
                    }
                } else if (y < upper && upper - y < 3.4 && upper - y > 1.6 && Math.abs(x) < half - 5) {
                    color = 0x5A1A1E; // a fold above it
                } else {
                    continue;
                }
                image.setRGB(middle + x, y, 0xFF000000 | color);
            }
        }
    }
}
