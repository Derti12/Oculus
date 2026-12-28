import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * The {@code oculus:heat} font: the gauge right of the hotbar and the sweat that runs down the screen.
 * Sizes and characters are repeated in HeatHud.java.
 */
final class Heat {

    /**
     * The game draws the text above the hotbar with its top 72 pixels above the lower edge of the
     * screen, a glyph 7 - ascent lower. This puts a plate of 20 pixels one pixel above the edge.
     */
    static final int PLATE_ASCENT = 7 - 72 + 21;

    static final int FRAMES = 24;
    /** Drawn as a title, four times as big as text: a pixel of the picture is two of the interface. */
    static final int WIDTH = 240;
    static final int HEIGHT = 136;

    private static final String THERMOMETER =
            "..xxx..../..x.x.xx./..x.x..../..xxx.xx./..xxx..../..xxx.xx./.xxxxx.../.xxxxx.../..xxx....";

    /** Drops: x, first y, last y, radius, first frame. All are gone before the last frame. */
    private static final int[][] DROPS = {
            {26, 8, 96, 4, 0}, {52, 20, 74, 3, 7}, {13, 40, 118, 3, 9}, {70, 4, 40, 2, 3},
            {212, 14, 104, 4, 5}, {188, 6, 66, 3, 0}, {227, 34, 112, 3, 10}, {166, 10, 44, 2, 8},
            {98, 3, 20, 2, 1}, {143, 4, 24, 2, 10}};
    private static final int LIFE = 13;
    private static final int FORMING = 4;

    private Heat() {
    }

    static void write() throws IOException {
        StringBuilder font = new StringBuilder("{\n  \"providers\": [\n    { \"type\": \"space\", \"advances\": { \" \": 4");
        Hud.shifts(font);
        font.append(" } }");
        Hud.glyph(font, "plate", Hud.casing(Hud.PLATE, 20, 3), 20, PLATE_ASCENT, Hud.range(0xE000, 1));
        Hud.glyph(font, "plate_screen", Hud.glass(Hud.PLATE, 20, 3, null), 20, PLATE_ASCENT, Hud.range(0xE001, 1));
        BufferedImage icon = Hud.empty(9, 9);
        Hud.mask(icon, 0, THERMOMETER, 9);
        Hud.glyph(font, "thermometer", icon, 9, PLATE_ASCENT - 6, Hud.range(0xE002, 1));
        Hud.glyph(font, "heat_cell", cell(), 10, PLATE_ASCENT - 5, Hud.range(0xE003, 1));
        for (int i = 0; i < FRAMES; i++) {
            // The middle of the picture is the middle of the screen.
            Hud.glyph(font, "sweat_" + i, sweat(i), HEIGHT / 2, HEIGHT / 4 - 10 + 7, Hud.range(0xE100 + i, 1));
        }
        PackGenerator.write("assets/oculus/font/heat.json", font.append("\n  ]\n}\n").toString());
    }

    /** One division of the gauge in shades of grey. */
    private static BufferedImage cell() {
        BufferedImage image = Hud.empty(4, 10);
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 4; x++) {
                image.setRGB(x, y, x == 0 || y == 0 ? 0xFFFFFFFF : y == 9 || x == 3 ? 0xFF9A9A9A : 0xFFD8D8D8);
            }
        }
        return image;
    }

    static BufferedImage sweat(int frame) {
        BufferedImage image = Hud.empty(WIDTH, HEIGHT);
        for (int[] drop : DROPS) {
            int age = frame - drop[4];
            if (age < 0 || age >= LIFE) {
                continue;
            }
            // A bead swells, then breaks away faster and faster, then dries up.
            double run = Math.max(0, age - FORMING + 1) / (double) (LIFE - FORMING);
            double y = drop[1] + (drop[2] - drop[1]) * Math.pow(run, 1.6);
            double radius = drop[3] * Math.min(1, (age + 1.5) / FORMING);
            double fade = Math.min(1, (LIFE - age) / 3.0);
            for (int t = drop[1]; t < y - radius; t++) { // the wet trail
                double part = (t - drop[1]) / Math.max(1, y - drop[1]);
                blend(image, drop[0], t, 0xCFEBFF, (20 + 70 * part) * fade);
            }
            bead(image, drop[0], y, radius, fade);
        }
        Hud.keepWidth(image, WIDTH - 1);
        return image;
    }

    /** A drop: round below, pointed above, light on the left. */
    private static void bead(BufferedImage image, int middle, double y, double radius, double fade) {
        int reach = (int) Math.ceil(radius * 2) + 1;
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                double part = dy < 0 && radius >= 2 ? Math.hypot(dx * (1 + -dy / (radius * 1.6)), dy / 1.7) : Math.hypot(dx, dy);
                if (part > radius + 0.3) {
                    continue;
                }
                boolean rim = part > radius - 0.8;
                boolean shine = radius >= 2 && dx == -(int) (radius / 2) && (dy == 0 || dy == -1);
                blend(image, middle + dx, (int) Math.round(y) + dy, shine ? 0xFFFFFF : rim ? 0x7FB4DA : 0xC4E6FF,
                        (shine ? 235 : rim ? 165 : 115) * fade);
            }
        }
    }

    private static void blend(BufferedImage image, int x, int y, int rgb, double alpha) {
        if (x >= 0 && y >= 0 && x < WIDTH && y < HEIGHT) {
            image.setRGB(x, y, (int) alpha << 24 | rgb);
        }
    }
}
