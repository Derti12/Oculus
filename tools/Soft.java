import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Casings that are not made of steel: a plush bear, pink ribbons, and kraft paper with tape. The screen, the buttons and
 * the sockets are those of the {@link Terminal}, in other colors; what is around them is bigger, has its own shape, and
 * is shaded as one soft thing: light from the upper left, a dark line around it. Coordinates are those of the window.
 */
final class Soft {

    static final int SIDE = 34;
    static final int TOP = 24;
    private static final int BOTTOM = 8;
    static final int WIDTH = 176 + 2 * SIDE;
    static final int HEIGHT = 222 + TOP + BOTTOM;

    /**
     * What a casing is made of.
     *
     * @param ramp  colors of the parts of the terminal, for brightness 0, 60, 118 and 180
     * @param tones of the casing itself: the line around it, and from dark to light
     * @param glass the screen while it is dark
     * @param rough how much the edge goes in and out, in pixels
     * @param fuzzy how much single pixels differ
     */
    record Skin(String name, int[] ramp, int[] tones, int glass, double rough, double fuzzy) {

        int shade(int v) {
            int[] stops = {0, 60, 118, 180};
            for (int i = 1; i < stops.length; i++) {
                if (v <= stops[i]) {
                    return PackGenerator.mix(ramp[i - 1], ramp[i], (v - stops[i - 1]) / (double) (stops[i] - stops[i - 1]));
                }
            }
            return ramp[3];
        }
    }

    static final Skin PLUSH = new Skin("plush", new int[] {0x20130B, 0x5E3F2C, 0xAE6E40, 0xE6BE92},
            new int[] {0x4A2513, 0x7E4526, 0x9C5A32, 0xB06C3E, 0xC4804E, 0xD99A66}, 0x211812, 1.1, 0.55);
    static final Skin MIMIMI = new Skin("mimimi", new int[] {0x4E2B3A, 0x8C6172, 0xE88FAF, 0xFFD6E3},
            new int[] {0x8A2F55, 0xD2648C, 0xE985A8, 0xF7A6C0, 0xFDBFD2, 0xFFDDE8}, 0x6E4455, 0.35, 0.12);
    static final Skin PAPER = new Skin("paper", new int[] {0x2B2114, 0x75603F, 0xC6A56E, 0xF0D8A8},
            new int[] {0x54391E, 0xA9824E, 0xC6A068, 0xD9B67E, 0xE6C791, 0xF3DBAC}, 0x2B281B, 2.4, 0.16);
    /** Beige insides of the bear. */
    private static final int[] BEIGE = {0x6B3F24, 0xB98F6B, 0xCDA682, 0xDDBA97, 0xE8CBAB, 0xF3DDC3};
    private static final int[] TAPE = {0x9C8A66, 0xC9BB97, 0xD9CDAB, 0xE4DABC, 0xECE4CB, 0xF6F0DD};

    private final BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
    private final Skin skin;
    private final Random random = new Random(11);

    private Soft(Skin skin) {
        this.skin = skin;
    }

    static BufferedImage window(Terminal.Theme theme, Terminal.Screen screen) {
        Soft soft = new Soft(theme.skin());
        Terminal.Canvas c = new Terminal.Canvas(soft.image, theme, SIDE, TOP);
        if (theme.skin() == PLUSH) {
            soft.bear();
        } else if (theme.skin() == MIMIMI) {
            soft.ribbons();
        } else {
            soft.paper();
        }
        c.box(3, 138, 172, 217, c.metal(52));
        Terminal.sockets(c);
        Terminal.inside(c, screen);
        soft.foot(c);
        if (theme.skin() == PLUSH) {
            soft.paws();
        } else if (theme.skin() == MIMIMI) {
            soft.bows();
        } else {
            soft.tapes(c);
        }
        Hud.keepWidth(soft.image, WIDTH - 1);
        return soft.image;
    }

    // ── what is soft ─────────────────────────────────────────────

    /** Fills a shape. @param rough of its edge @param deep how round it looks */
    private void put(Shape shape, int[] tones, double rough, double fuzzy, double deep) {
        boolean[][] in = new boolean[HEIGHT][WIDTH];
        double[][] waves = noise(rough > 1.5 ? 7 : 3);
        double[][] more = noise(2);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                double dx = rough * (waves[y][x] - 0.5) * 2 + rough * 0.5 * (more[y][x] - 0.5);
                double dy = rough * (waves[(y + 37) % HEIGHT][(x + 91) % WIDTH] - 0.5) * 2;
                in[y][x] = shape.contains(x - SIDE + 0.5 + dx, y - TOP + 0.5 + dy);
            }
        }
        int reach = 4;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                if (!in[y][x]) {
                    continue;
                }
                boolean edge = !in(in, x - 1, y) || !in(in, x + 1, y) || !in(in, x, y - 1) || !in(in, x, y + 1);
                double lightX = 0;
                double lightY = 0;
                for (int b = -reach; b <= reach; b++) {
                    for (int a = -reach; a <= reach; a++) {
                        if (!in(in, x + a, y + b)) {
                            lightX += a;
                            lightY += b;
                        }
                    }
                }
                double light = -(0.55 * lightX + 0.85 * lightY) / 75 * deep;
                double tone = 3.1 + Math.clamp(light, -2.2, 2.2) + fuzzy * (random.nextDouble() - 0.5) * 2 + fuzzy * (more[y][x] - 0.5) * 1.5;
                image.setRGB(x, y, 0xFF000000 | (edge ? tones[0] : tones[(int) Math.clamp(Math.round(tone), 1, 5)]));
            }
        }
    }

    private static boolean in(boolean[][] in, int x, int y) {
        return y >= 0 && y < HEIGHT && x >= 0 && x < WIDTH && in[y][x];
    }

    /** From 0 to 1, in waves of so many pixels. */
    private double[][] noise(int size) {
        double[][] knots = new double[HEIGHT / size + 3][WIDTH / size + 3];
        for (double[] row : knots) {
            for (int i = 0; i < row.length; i++) {
                row[i] = random.nextDouble();
            }
        }
        double[][] result = new double[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                int kx = x / size;
                int ky = y / size;
                double a = x % size / (double) size;
                double b = y % size / (double) size;
                result[y][x] = (knots[ky][kx] * (1 - a) + knots[ky][kx + 1] * a) * (1 - b)
                        + (knots[ky + 1][kx] * (1 - a) + knots[ky + 1][kx + 1] * a) * b;
            }
        }
        return result;
    }

    private void put(Shape shape) {
        put(shape, skin.tones, skin.rough, skin.fuzzy, 1);
    }

    private void dot(int x, int y, int rgb) {
        if (x + SIDE >= 0 && x + SIDE < WIDTH && y + TOP >= 0 && y + TOP < HEIGHT) {
            image.setRGB(x + SIDE, y + TOP, 0xFF000000 | rgb);
        }
    }

    private void box(int x0, int y0, int x1, int y1, int rgb) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                dot(x, y, rgb);
            }
        }
    }

    private void over(int x, int y, int rgb, double part) {
        if (x + SIDE >= 0 && x + SIDE < WIDTH && y + TOP >= 0 && y + TOP < HEIGHT) {
            int before = image.getRGB(x + SIDE, y + TOP);
            image.setRGB(x + SIDE, y + TOP, before >>> 24 == 0 ? 0xFF000000 | rgb : 0xFF000000 | PackGenerator.mix(before & 0xFFFFFF, rgb, part));
        }
    }

    private static Shape oval(double x, double y, double wide, double high) {
        return new Ellipse2D.Double(x - wide, y - high, 2 * wide, 2 * high);
    }

    private static Shape round(double x0, double y0, double x1, double y1, double corner) {
        return new RoundRectangle2D.Double(x0, y0, x1 - x0, y1 - y0, corner, corner);
    }

    private static Area area(Shape... shapes) {
        Area all = new Area();
        for (Shape shape : shapes) {
            all.add(new Area(shape));
        }
        return all;
    }

    private static Shape path(double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        path.closePath();
        return path;
    }

    private static Shape mirror(Shape shape, double middle) {
        AffineTransform flip = AffineTransform.getTranslateInstance(2 * middle, 0);
        flip.scale(-1, 1);
        return flip.createTransformedShape(shape);
    }

    private void letters(String text, int x, int y, int rgb) {
        for (char letter : text.toCharArray()) {
            String[] rows = Hud.LETTERS.get(letter).split("/");
            for (int r = 0; r < rows.length; r++) {
                for (int i = 0; i < rows[r].length(); i++) {
                    if (rows[r].charAt(i) == 'x') {
                        dot(x + i, y + r, rgb);
                    }
                }
            }
            x += 6;
        }
    }

    /** The label under "Inventory", a slot for disks and three little lamps. */
    private void foot(Terminal.Canvas c) {
        int[] tones = skin == PLUSH ? BEIGE : skin.tones;
        put(skin == PAPER ? path(1, 125, 40, 124, 76, 125, 73, 129, 77, 132, 74, 137, 30, 138, 0, 137, 2, 131) : round(1, 125, 76, 138, 7),
                tones, skin == PAPER ? 0.8 : 0.2, 0.1, 0.7);
        put(round(82, 127, 147, 135, 5), new int[] {skin.shade(40), skin.shade(30), skin.shade(30), skin.shade(30), skin.shade(34), skin.shade(34)}, 0, 0, 0);
        box(86, 130, 143, 131, skin.shade(6));
        for (int i = 0; i < 3; i++) {
            box(153 + i * 7, 129, 156 + i * 7, 132, skin.shade(16));
            box(154 + i * 7, 130, 155 + i * 7, 131, i == 0 ? c.theme().rgb() : skin.shade(118));
        }
    }

    // ── the bear ─────────────────────────────────────────────────

    private void bear() {
        for (int side = 0; side < 2; side++) {
            Shape ear = oval(-11, -3, 21, 20);
            Shape inside = oval(-12.5, -2, 12.5, 12);
            put(side == 0 ? ear : mirror(ear, 87.5));
            put(side == 0 ? inside : mirror(inside, 87.5), BEIGE, 0.4, 0.3, 0.8);
        }
        put(area(round(-9, 128, 184, 229.5, 22), round(-19, -5, 194, 139, 26), oval(87.5, 6, 100, 25)));
        // A seam between the head and what it holds, and one above the pocket.
        for (int x = -5; x <= 180; x++) {
            double bow = 1.5 * Math.pow((x - 87.5) / 93, 2);
            over(x, (int) (-3 + bow), 0x4A2513, 0.75);
            over(x, (int) (-2 + bow), 0xD99A66, 0.4);
        }
        for (int x = 3; x <= 172; x++) {
            over(x, 137, 0x4A2513, 0.6);
        }
        put(oval(87.5, -9.5, 13, 8.4), BEIGE, 0.2, 0.25, 0.9);
        for (int side = 0; side < 2; side++) { // eyes
            int x = side == 0 ? 61 : 111;
            for (int dy = -3; dy <= 3; dy++) {
                for (int dx = -3; dx <= 3; dx++) {
                    if (dx * dx + dy * dy <= 11) {
                        dot(x + dx, -10 + dy, 0x2C1A11);
                    }
                }
            }
            box(x - 2, -12, x - 1, -11, 0x8A6A55);
        }
        String[] face = {"..xxxxx..", "..xxxxx..", "...xxx...", "....x....", "x...x...x", "xx.x.x.xx", ".xx...xx."};
        for (int y = 0; y < face.length; y++) {
            for (int x = 0; x < 9; x++) {
                if (face[y].charAt(x) == 'x') {
                    dot(83 + x, -13 + y, 0x2C1A11);
                }
            }
        }
    }

    private void paws() {
        for (int side = 0; side < 2; side++) {
            boolean left = side == 0;
            Shape paw = oval(-16, 124, 16, 16);
            put(left ? paw : mirror(paw, 87.5));
            Shape pad = oval(-15, 129, 7, 5.6);
            put(left ? pad : mirror(pad, 87.5), BEIGE, 0, 0.15, 0.6);
            for (double[] toe : new double[][] {{-25, 124, 2.7, 3}, {-19.5, 117.5, 2.9, 3.3}, {-11.5, 117.5, 2.9, 3.3}, {-6, 124, 2.7, 3}}) {
                Shape bean = oval(toe[0], toe[1], toe[2], toe[3]);
                put(left ? bean : mirror(bean, 87.5), BEIGE, 0, 0.1, 0.5);
            }
        }
    }

    // ── ribbons ──────────────────────────────────────────────────

    private void ribbons() {
        for (int side = 0; side < 2; side++) { // what looks out behind the header
            Shape lobe = oval(-10, -4, 17, 15);
            put(side == 0 ? lobe : mirror(lobe, 87.5), skin.tones, 0.3, 0.1, 1.4);
        }
        put(area(round(-9, 128, 184, 229.5, 20), round(-12, -8, 187, 139, 16)));
        put(round(-10, -17, 185, 1, 12), new int[] {0x8A2F55, 0xF7A6C0, 0xFDBFD2, 0xFFCFDD, 0xFFDDE8, 0xFFEBF1}, 0.2, 0.1, 0.8);
        for (int[] star : new int[][] {{-4, 66, 2}, {181, 84, 2}, {-5, 150, 2}, {180, 190, 3}, {181, 24, 2}, {30, 224, 2}, {120, 224, 1}, {24, -9, 2}, {150, -9, 3}, {162, -12, 1}}) {
            star(star[0], star[1], star[2], 0xE985A8);
        }
    }

    private void star(int x, int y, int size, int rgb) {
        for (int i = -size; i <= size; i++) {
            dot(x + i, y, rgb);
            dot(x, y + i, rgb);
        }
        if (size > 2) {
            box(x - 1, y - 1, x + 1, y + 1, rgb);
        }
    }

    private void bows() {
        // Lace along the upper edge of the screen; the title begins below it.
        for (int i = 0; i < 17; i++) {
            put(oval(-1 + i * 11.1, 0, 6, 4.6), new int[] {0xC4688C, 0xF3AFC6, 0xFBC9D8, 0xFFDDE8, 0xFFEAF1, 0xFFF5F8}, 0, 0.1, 0.9);
        }
        for (int x = -7; x <= 182; x++) {
            dot(x, -4, 0xFFEAF1);
            dot(x, -3, x % 4 < 2 ? 0xE985A8 : 0xFFDDE8);
        }
        for (int side = 0; side < 2; side++) {
            ribbon(side == 1);
            bow(side == 0 ? -20 : 195, 46, 0.42);
        }
        bow(87.5, -12, 1);
        bow(-13, 206, 0.6);
    }

    /** A curl down the side: where it turns, one sees its darker back. */
    private void ribbon(boolean right) {
        for (int y = 4; y <= 186; y++) {
            double phase = (y - 4) / 15.5;
            double fades = Math.min(1, (190 - y) / 40.0);
            double middle = -20 + 7.5 * Math.sin(phase) * fades;
            boolean front = Math.cos(phase) > 0;
            double half = 2.2 + 2.4 * Math.abs(Math.cos(phase));
            for (int x = (int) Math.round(middle - half); x <= Math.round(middle + half); x++) {
                double across = (x - middle) / half;
                int tone = Math.abs(across) > 0.86 ? 0 : front ? across < -0.3 ? 5 : across < 0.4 ? 4 : 3 : across < 0.2 ? 2 : 1;
                dot(right ? 175 - x : x, y, skin.tones[tone]);
            }
        }
    }

    private void bow(double x, double y, double size) {
        AffineTransform at = AffineTransform.getTranslateInstance(x, y);
        at.scale(size, size);
        double rough = 0.15;
        Shape tail = path(-2, 3, -21, 14, -15.5, 14.6, -14, 19, 3, 6);
        Shape other = mirror(tail, 0);
        Path2D loop = new Path2D.Double();
        loop.moveTo(-3, 0);
        loop.curveTo(-12, -13, -26, -13, -30, -9);
        loop.curveTo(-32, -2, -32, 5, -28, 8);
        loop.curveTo(-20, 9, -10, 7, -3, 3);
        loop.closePath();
        for (Shape part : new Shape[] {tail, other}) {
            put(at.createTransformedShape(part), new int[] {0x8A2F55, 0xC4577F, 0xD9729A, 0xE985A8, 0xF39AB9, 0xF7A6C0}, rough, 0.1, 1.2);
        }
        for (Shape part : new Shape[] {loop, mirror(loop, 0)}) {
            put(at.createTransformedShape(part), skin.tones, rough, 0.1, 1.5);
        }
        for (int side = -1; side <= 1; side += 2) { // folds
            for (int i = 0; i < 9 * size; i++) {
                over((int) Math.round(x + side * (6 * size + i)), (int) Math.round(y + (0.5 - 0.35 * i / size) * size), 0xB4496F, 0.7);
                over((int) Math.round(x + side * (6 * size + i)), (int) Math.round(y + (2 + 0.25 * i / size) * size), 0xD2648C, 0.6);
            }
        }
        put(at.createTransformedShape(round(-5.5, -5.5, 5.5, 6.5, 6)), skin.tones, 0, 0.1, 1.2);
    }

    // ── paper ────────────────────────────────────────────────────

    private void paper() {
        put(path(-10, 128, 186, 128, 188, 150, 185, 176, 189, 200, 184, 214, 176, 229, 120, 228, 96, 230, 60, 228, 14, 229, -2, 222, -11, 206, -8, 180, -12, 160));
        put(area(path(-15, -13, 20, -12, 44, -15, 54, -19, 112, -20, 118, -16, 150, -17, 190, -16, 191, 20, 188, 58, 192, 90, 190, 118, 192, 139, -14, 139, -18, 116, -14, 96, -17, 60, -14, 34, -17, 12)));
        for (int[] crease : new int[][] {{-10, 20, -6, 52}, {182, 30, 187, 70}, {20, 118, 60, 122}, {110, 118, 140, 111}, {-6, 150, 2, 178}, {179, 150, 184, 186}, {40, 222, 80, 226}, {128, 221, 166, 226}, {-12, -4, 10, -9}, {150, -10, 176, -6}}) {
            crease(crease);
        }
        // A darker band somebody has glued over a tear.
        for (int y = 92; y < 103; y++) {
            for (int x = -16; x < -4; x++) {
                over(x, y + (x + 16) / 5, 0x9C5038, 0.55);
            }
        }
        // The name on a strip of its own.
        put(path(50, -19, 90, -20.5, 114, -20, 118, -15, 113, -8, 117, -3, 80, -2, 52, -3, 49, -9), skin.tones, 0.8, 0.12, 0.9);
        letters("OCULUS", 66, -15, 0x5E4527);
        for (int side = 0; side < 2; side++) {
            int x = side == 0 ? 10 : 124;
            box(x, -11, x + 32, -10, 0xA9824E);
        }
    }

    /** A soft light line with a shadow. */
    private void crease(int[] line) {
        int steps = Math.max(Math.abs(line[2] - line[0]), Math.abs(line[3] - line[1]));
        for (int i = 0; i <= steps; i++) {
            int x = line[0] + (line[2] - line[0]) * i / steps;
            int y = line[1] + (line[3] - line[1]) * i / steps + (int) (1.5 * Math.sin(i * 0.4));
            over(x, y, 0xF3DBAC, 0.8);
            over(x + 1, y + 1, 0xA9824E, 0.55);
        }
    }

    private void tapes(Terminal.Canvas c) {
        tape(path(-25, 1, 7, -21, 12, -13, -19, 9));
        tape(path(170, 119, 196, 101, 202, 110, 176, 128));
        // The folded corner.
        put(path(-13, 203, -4, 207, 17, 222, 19, 229, 4, 229, -7, 220), new int[] {0x54391E, 0x8A6437, 0xA9824E, 0xB8925C, 0xC6A068, 0xD9B67E}, 0.6, 0.12, 1.2);
        // A paper clip over the edge.
        Graphics2D g = image.createGraphics();
        g.translate(SIDE + 178, TOP - 11);
        g.rotate(Math.toRadians(-24));
        for (int layer = 0; layer < 3; layer++) {
            g.setStroke(new BasicStroke(layer == 0 ? 3.4f : layer == 1 ? 1.8f : 0.7f));
            g.setColor(new Color(layer == 0 ? 0x4A3F3C : layer == 1 ? 0x9A8E8A : 0xD8D0CC));
            g.draw(new RoundRectangle2D.Double(-4.5, -10, 9, 23, 9, 9));
            g.draw(new RoundRectangle2D.Double(-1.5, -5, 4, 14, 5, 5));
        }
        g.dispose();
    }

    private void tape(Shape shape) {
        Rectangle2D bounds = shape.getBounds2D();
        for (int y = (int) bounds.getMinY() - 1; y <= bounds.getMaxY() + 1; y++) {
            for (int x = (int) bounds.getMinX() - 1; x <= bounds.getMaxX() + 1; x++) {
                if (!shape.contains(x + 0.5, y + 0.5)) {
                    continue;
                }
                boolean edge = !shape.contains(x + 1.5, y + 0.5) || !shape.contains(x - 0.5, y + 0.5)
                        || !shape.contains(x + 0.5, y + 1.5) || !shape.contains(x + 0.5, y - 0.5);
                over(x, y, edge ? TAPE[0] : TAPE[(x + y) % 7 == 0 ? 5 : 3], edge ? 0.7 : 0.72);
            }
        }
    }
}
