import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * The {@code oculus:map} font: the dialogue of an NPC as cards with lines between them, in a window of the game. Every
 * glyph belongs to one line of text, which is 9 pixels high; the first and the last one of a card go 3 pixels beyond it.
 * Codes and sizes are repeated in DialogMap.java.
 */
final class Flow {

    private static final int CARD = 120;
    private static final int BUTTON = 56;
    private static final int LINE = 9;
    private static final int EDGE = 3;
    private static final int CUT = 4;
    /** 9x9. Again, back, end, to a card that is somewhere else, deeper, more, only this branch, walks, waits, a plate, to move it. */
    private static final String[] SIGNS = {
            "-/...x...../..xx...../.xxxxxx../..xx...x./...x...x./.......x./...xxxx../-",
            "-/..x..x.../.xx.xx.../xx.xx..../.xx.xx.../..x..x.../-/-/-",
            "-/-/..xxxxx../..xxxxx../..xxxxx../..xxxxx../..xxxxx../-/-",
            "-/...xxxxx./.....xxx./....xxxx./...xxx.x./.xxx...../.xx....../-/-",
            "-/..x....../..xxx..../..xxxxx../..xxxxxx./..xxxxx../..xxx..../..x....../-",
            "-/....x..../....x..../....x..../.xxxxxxx./....x..../....x..../....x..../-",
            "-/.xxx.xxx./.x.....x./.x.....x./-/.x.....x./.x.....x./.xxx.xxx./-",
            "-/....x..../.....x.../......x../.xxxxxxx./......x../.....x.../....x..../-",
            "-/..xxxxx../...x.x.../...xxx.../....x..../...xxx.../...x.x.../..xxxxx../-",
            "-/.xxxxxxx./.x.....x./.x.xxx.x./.x.....x./.x.xx..x./.xxxxxxx./-/-",
            "....x..../...xxx.../....x..../.x..x..x./xxxxxxxxx/.x..x..x./....x..../...xxx.../....x...."};

    private Flow() {
    }

    static void write() throws IOException {
        StringBuilder font = new StringBuilder("{\n  \"providers\": [\n    { \"type\": \"space\", \"advances\": { \" \": 4");
        Hud.shifts(font);
        font.append(" } }");
        glyph(font, "head", card(LINE + EDGE, true, false, 150), 7 + EDGE, 0xE000);
        glyph(font, "row", card(LINE, false, false, 105), 7, 0xE001);
        glyph(font, "answer", answer(), 7, 0xE002);
        glyph(font, "foot", card(LINE + EDGE, false, true, 105), 7, 0xE003);
        glyph(font, "button", button(), 7, 0xE004);
        glyph(font, "slot", slot(), 7, 0xE005);
        for (int i = 0; i < SIGNS.length; i++) {
            BufferedImage sign = Hud.empty(LINE, LINE);
            Hud.mask(sign, 0, SIGNS[i], LINE);
            glyph(font, "sign_" + i, sign, 7, 0xE010 + i);
        }
        for (int bit = 0; bit < 5; bit++) {
            BufferedImage wire = Hud.empty(1 << bit, LINE);
            fill(wire, 0, LINE / 2, (1 << bit) - 1, LINE / 2, 255, 230);
            glyph(font, "wire_" + bit, wire, 7, 0xE020 + bit);
        }
        for (int part = 0; part < 3; part++) { // the whole line, its upper and its lower half
            BufferedImage wire = Hud.empty(1, LINE);
            fill(wire, 0, part == 2 ? LINE / 2 : 0, 0, part == 1 ? LINE / 2 : LINE - 1, 255, 230);
            glyph(font, "wire_down_" + part, wire, 7, 0xE028 + part);
        }
        BufferedImage arrow = Hud.empty(4, LINE);
        Hud.mask(arrow, 0, "-/x.../xx../xxx./xxxx/xxx./xx../x.../-", 4);
        glyph(font, "arrow", arrow, 7, 0xE02C);
        BufferedImage back = Hud.empty(4, LINE); // for a card further to the left
        Hud.mask(back, 0, "-/...x/..xx/.xxx/xxxx/.xxx/..xx/...x/-", 4);
        glyph(font, "arrow_back", back, 7, 0xE02D);
        PackGenerator.write("assets/oculus/font/map.json", font.append("\n  ]\n}\n").toString());
    }

    private static void glyph(StringBuilder font, String name, BufferedImage image, int ascent, int code) throws IOException {
        Hud.keepWidth(image, image.getWidth() - 1);
        PackGenerator.image("assets/oculus/textures/map/" + name + ".png", image);
        font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:map/").append(name).append(".png\", \"height\": ")
                .append(image.getHeight()).append(", \"ascent\": ").append(ascent).append(", \"chars\": [\"").append(Hud.code(code)).append("\"] }");
    }

    private static void fill(BufferedImage image, int x0, int y0, int x1, int y1, int light, int alpha) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                image.setRGB(x, y, alpha << 24 | light << 16 | light << 8 | light);
            }
        }
    }

    /** A piece of see-through glass with a frame; the corners of the ends are cut off. */
    private static BufferedImage card(int height, boolean first, boolean last, int alpha) {
        BufferedImage image = Hud.empty(CARD, height);
        for (int y = 0; y < height; y++) {
            int cut = Math.max(first ? CUT - y : 0, last ? CUT - (height - 1 - y) : 0);
            for (int x = Math.max(0, cut); x < CARD - Math.max(0, cut); x++) {
                boolean frame = x == Math.max(0, cut) || x == CARD - 1 - Math.max(0, cut) || first && y == 0 || last && y == height - 1;
                int light = frame ? 215 : first ? 75 : 42;
                image.setRGB(x, y, (frame ? 235 : alpha + 60) << 24 | light << 16 | light << 8 | light);
            }
        }
        if (first) {
            fill(image, 1, height - 1, CARD - 2, height - 1, 150, 210);
        }
        return image;
    }

    /** Brighter, with a mark at the left and a place on the right where a wire begins. */
    private static BufferedImage answer() {
        BufferedImage image = card(LINE, false, false, 105);
        fill(image, 1, 0, CARD - 2, LINE - 2, 68, 190);
        for (int i = 0; i < 3; i++) {
            fill(image, 4 + i, 2 + i, 4 + i, 6 - i, 235, 240);
        }
        fill(image, CARD - 2, 3, CARD - 1, 5, 255, 255);
        return image;
    }

    /** An empty place, while a card is moved. */
    private static BufferedImage slot() {
        BufferedImage image = Hud.empty(CARD, LINE);
        fill(image, 0, 0, CARD - 1, LINE - 1, 120, 40);
        for (int x = 2; x < CARD; x += 5) {
            fill(image, x, LINE - 1, x + 1, LINE - 1, 220, 130);
        }
        return image;
    }

    private static BufferedImage button() {
        BufferedImage image = Hud.empty(BUTTON, LINE);
        fill(image, 0, 0, BUTTON - 1, LINE - 1, 95, 190);
        return image;
    }
}
