import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * The black bars above and below a scene ({@code oculus:film}), see Letterbox.java. One picture, drawn at many heights:
 * the font can put a glyph anywhere above or below its line.
 */
final class Film {

    /** Steps in which a bar comes in, from 0: out of sight. */
    private static final int STEPS = 13;
    /** Pixels of the interface that a bar covers in the end. */
    private static final int BAR = 24;
    /** A picture is this many times bigger on the screen; three of them lie side by side. */
    private static final int SCALE = 8;
    private static final int WIDTH = 128;
    private static final int HEIGHT = 24;
    /** Rows of it that are black. A glyph cannot end above its line, so there is nothing in the rest. */
    private static final int BLACK = 14;
    /** The title of the first boss bar is this far from the upper edge, the next one so much lower. */
    private static final int TITLE = 3;
    private static final int NEXT = 19;
    private static final int PUSHED = 4;
    /** The line above the hotbar is this far from the lower edge. */
    private static final int LINE = 72;

    private Film() {
    }

    static void write() throws IOException {
        StringBuilder font = new StringBuilder("{\n  \"providers\": [\n    { \"type\": \"space\", \"advances\": { \"")
                .append(Hud.code(0xF001)).append("\": -1 } }");
        BufferedImage black = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < BLACK; y++) {
            for (int x = 0; x < WIDTH; x++) {
                black.setRGB(x, y, 0xFF000000);
            }
        }
        PackGenerator.image("assets/oculus/textures/hud/film.png", black);
        int high = BLACK * SCALE;
        for (int pushed = 0; pushed < PUSHED; pushed++) {
            for (int step = 0; step < STEPS; step++) {
                int edge = BAR * step / (STEPS - 1) - TITLE - NEXT * pushed; // of the lower side, from the top of the letters
                glyph(font, 7 + high - edge, 0xE000 + pushed * STEPS + step);
            }
        }
        for (int step = 0; step < STEPS; step++) {
            glyph(font, 7 - (LINE - BAR * step / (STEPS - 1)), 0xE040 + step);
        }
        PackGenerator.write("assets/oculus/font/film.json", font.append("\n  ]\n}\n").toString());
    }

    private static void glyph(StringBuilder font, int ascent, int code) {
        font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:hud/film.png\", \"height\": ").append(HEIGHT * SCALE)
                .append(", \"ascent\": ").append(ascent).append(", \"chars\": [\"").append(Hud.code(code)).append("\"] }");
    }
}
