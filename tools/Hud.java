import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * The {@code oculus:hud} font: plates shown outside menus (boss bar, action bar, titles), the
 * characters written on them and Lumi's face for chat. Sizes are repeated in HudPlates.java.
 */
final class Hud {

    static final int PLATE = 74;
    static final int TITLE = 232;

    /** Characters of the sheet, all 5x7. */
    private static final String SHEET = "0123456789/м-?";
    static final Map<Character, String> LETTERS = new HashMap<>();

    static {
        String[] glyphs = {
                "0", ".xxx./x...x/x..xx/x.x.x/xx..x/x...x/.xxx.", "1", "..x../.xx../..x../..x../..x../..x../.xxx.",
                "2", ".xxx./x...x/....x/..xx./.x.../x..../xxxxx", "3", ".xxx./x...x/....x/..xx./....x/x...x/.xxx.",
                "4", "...xx/..x.x/.x..x/x...x/xxxxx/....x/....x", "5", "xxxxx/x..../xxxx./....x/....x/x...x/.xxx.",
                "6", "..xx./.x.../x..../xxxx./x...x/x...x/.xxx.", "7", "xxxxx/....x/...x./..x../.x.../.x.../.x...",
                "8", ".xxx./x...x/x...x/.xxx./x...x/x...x/.xxx.", "9", ".xxx./x...x/x...x/.xxxx/....x/...x./.xx..",
                "/", "....x/....x/...x./..x../.x.../x..../x....", "м", "-/-/x...x/xx.xx/x.x.x/x...x/x...x",
                "-", "-/-/-/xxxxx", "?", ".xxx./x...x/....x/...x./..x../-/..x..",
                "М", "x...x/xx.xx/x.x.x/x.x.x/x...x/x...x/x...x", "А", ".xxx./x...x/x...x/xxxxx/x...x/x...x/x...x",
                "Р", "xxxx./x...x/x...x/xxxx./x..../x..../x....", "Ш", "x.x.x/x.x.x/x.x.x/x.x.x/x.x.x/x.x.x/xxxxx",
                "У", "x...x/x...x/x...x/.xxxx/....x/x...x/.xxx.", "Т", "xxxxx/..x../..x../..x../..x../..x../..x..",
                "П", "xxxxx/x...x/x...x/x...x/x...x/x...x/x...x", "О", ".xxx./x...x/x...x/x...x/x...x/x...x/.xxx.",
                "Й", ".x.x./..x../x...x/x..xx/x.x.x/xx..x/x...x", "И", "x...x/x...x/x..xx/x.x.x/xx..x/x...x/x...x",
                "Д", "..xx./.x.x./.x.x./.x.x./.x.x./xxxxx/x...x", "Е", "xxxxx/x..../x..../xxxx./x..../x..../xxxxx",
                "Н", "x...x/x...x/x...x/xxxxx/x...x/x...x/x...x", "Б", "xxxxx/x..../x..../xxxx./x...x/x...x/xxxx.",
                "К", "x...x/x..x./x.x../xx.../x.x../x..x./x...x", "С", ".xxx./x...x/x..../x..../x..../x...x/.xxx.",
                "Ы", "x...x/x...x/x...x/xxx.x/x..xx/x..xx/xxx.x", "O", ".xxx./x...x/x...x/x...x/x...x/x...x/.xxx.",
                "C", ".xxx./x...x/x..../x..../x..../x...x/.xxx.", "U", "x...x/x...x/x...x/x...x/x...x/x...x/.xxx.",
                "L", "x..../x..../x..../x..../x..../x..../xxxxx", "S", ".xxxx/x..../x..../.xxx./....x/....x/xxxx.",
                "В", "xxxx./x...x/x...x/xxxx./x...x/x...x/xxxx.", "Г", "xxxxx/x..../x..../x..../x..../x..../x....",
                "Ё", ".x.x./-/xxxxx/x..../xxxx./x..../xxxxx", "Ж", "x.x.x/x.x.x/.xxx./..x../.xxx./x.x.x/x.x.x",
                "З", ".xxx./x...x/....x/..xx./....x/x...x/.xxx.", "Л", "..xxx/.x..x/.x..x/.x..x/.x..x/x...x/x...x",
                "Ф", "..x../.xxx./x.x.x/x.x.x/.xxx./..x../..x..", "Х", "x...x/x...x/.x.x./..x../.x.x./x...x/x...x",
                "Ц", "x..x./x..x./x..x./x..x./x..x./xxxxx/....x", "Ч", "x...x/x...x/x...x/.xxxx/....x/....x/....x",
                "Щ", "x.x.x/x.x.x/x.x.x/x.x.x/x.x.x/xxxxx/....x", "Ъ", "xx.../.x.../.x.../.xxx./.x..x/.x..x/.xxx.",
                "Ь", "x..../x..../x..../xxxx./x...x/x...x/xxxx.", "Э", ".xxx./x...x/....x/..xxx/....x/x...x/.xxx.",
                "Ю", "x..x./x.x.x/x.x.x/xxx.x/x.x.x/x.x.x/x..x.", "Я", ".xxxx/x...x/x...x/.xxxx/..x.x/.x..x/x...x"};
        for (int i = 0; i < glyphs.length; i += 2) {
            LETTERS.put(glyphs[i].charAt(0), glyphs[i + 1]);
        }
    }

    /** 9x9. Order = E010 + n: place, points, done, error. */
    private static final String[] ICONS = {
            "..xxxxx../.xxxxxxx./.xx...xx./.xx...xx./.xxxxxxx./..xxxxx../...xxx.../....x..../....x....",
            ".x......./.xxxxxxx./.xxxxxx../.xxxxx.../.xxxxxx../.xxxxxxx./.x......./.x......./.x.......",
            "-/-/.......xx/......xx./.....xx../xx..xx.../xxxx..../.xx....../-",
            "....x..../...xxx.../...x.x.../..xx.xx../..xx.xx../.xxx.xxx./.xxxxxxx./.xxx.xxx./xxxxxxxxx"};

    /** Lumi's face, 10x9. Order = E020 + n: calm, happy, scared, glitching. */
    private static final String[] FACES = {
            "...yyyy.../..yyyyyy../.gggyyggg./.gbdggdbg./.gbdyydbg./.gggyyggg./..yyddyy../...yyyy.../...ssss...",
            "...yyyy.../..yyyyyy../.gggyyggg./.gdbggbdg./.dbdyydbd./.gggyyggg./..dyyyyd../...dddd.../...ssss...",
            "...wwww.../..wwwwww../.gggwwggg./.gbbggbbg./.gdbwwbdg./.gggwwggg./..wwddww../...wddw.../...ssss...",
            "...yyrr.../.yyyyyy.../..gggrrggg/.gbdggdbg./gbdyydbg../.gggyyrrr./...yddyyy./..yyyy..../...ssss..."};
    private static final Map<Character, Integer> FACE_COLORS = Map.of('y', 0xFFD35A, 'w', 0xDDF3FF, 'b', 0xFFFFFF,
            'd', 0x2A1E3A, 's', 0x8A93A3, 'r', 0xFF5468, 'g', 0x4A5570);

    private Hud() {
    }

    static void write() throws IOException {
        StringBuilder font = new StringBuilder("{\n  \"providers\": [\n    { \"type\": \"space\", \"advances\": { \" \": 4");
        shifts(font);
        font.append(" } }");

        BufferedImage digits = empty(SHEET.length() * 5, 7);
        for (int i = 0; i < SHEET.length(); i++) {
            mask(digits, i * 5, LETTERS.get(SHEET.charAt(i)), 5);
        }
        glyph(font, "digits", digits, 7, 2, SHEET);
        BufferedImage signs = empty(ICONS.length * 9, 9);
        for (int i = 0; i < ICONS.length; i++) {
            mask(signs, i * 9, ICONS[i], 9);
        }
        glyph(font, "icons", signs, 9, 3, range(0xE010, ICONS.length));

        BufferedImage faces = empty(FACES.length * 10, 9);
        for (int i = 0; i < FACES.length; i++) {
            String[] rows = FACES[i].split("/");
            for (int y = 0; y < rows.length; y++) {
                for (int x = 0; x < rows[y].length(); x++) {
                    if (rows[y].charAt(x) != '.') {
                        faces.setRGB(i * 10 + x, y, 0xFF000000 | FACE_COLORS.get(rows[y].charAt(x)));
                    }
                }
            }
            keepWidth(faces, i * 10 + 9);
        }
        glyph(font, "lumi", faces, 9, 8, range(0xE020, FACES.length));

        glyph(font, "plate", casing(PLATE, 20, 3), 20, 9, range(0xE000, 1));
        glyph(font, "plate_screen", glass(PLATE, 20, 3, null), 20, 9, range(0xE001, 1));
        // Titles are drawn 4x: a quarter of the size gives one pixel per interface pixel.
        glyph(font, "title", casing(TITLE, 92, 7), 23, 11, range(0xE002, 1));
        glyph(font, "title_done", glass(TITLE, 92, 7, "МАРШРУТ ПРОЙДЕН"), 23, 11, range(0xE003, 1));
        glyph(font, "title_error", glass(TITLE, 92, 7, "ОШИБКА СИСТЕМЫ"), 23, 11, range(0xE004, 1));
        PackGenerator.write("assets/oculus/font/hud.json", font.append("\n  ]\n}\n").toString());
    }

    /** F800 + i moves the text 2^i pixels right, F810 + i left. */
    static void shifts(StringBuilder font) {
        for (int i = 0; i < 9; i++) {
            font.append(", \"").append(code(0xF800 + i)).append("\": ").append(1 << i)
                    .append(", \"").append(code(0xF810 + i)).append("\": ").append(-(1 << i));
        }
    }

    static BufferedImage empty(int width, int height) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }

    static String range(int from, int count) {
        StringBuilder chars = new StringBuilder();
        for (int i = 0; i < count; i++) {
            chars.append((char) (from + i));
        }
        return chars.toString();
    }

    /** JSON escape of a character. */
    static String code(int c) {
        return "\\" + "u" + String.format("%04X", c);
    }

    static void glyph(StringBuilder font, String name, BufferedImage image, int height, int ascent, String chars)
            throws IOException {
        PackGenerator.image("assets/oculus/textures/hud/" + name + ".png", image);
        font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:hud/").append(name).append(".png\", \"height\": ")
                .append(height).append(", \"ascent\": ").append(ascent).append(", \"chars\": [\"");
        for (char c : chars.toCharArray()) {
            font.append(code(c));
        }
        font.append("\"] }");
    }

    /** The game measures a glyph by its last non-empty column; an invisible pixel pins the width. */
    static void keepWidth(BufferedImage image, int x) {
        if (image.getRGB(x, 0) == 0) {
            image.setRGB(x, 0, 0x01FFFFFF);
        }
    }

    static void mask(BufferedImage image, int x0, String drawing, int width) {
        String[] rows = drawing.split("/");
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                if (rows[y].charAt(x) == 'x') {
                    image.setRGB(x0 + x, y, 0xFFFFFFFF);
                }
            }
        }
        keepWidth(image, x0 + width - 1);
    }

    /** Steel frame of a plate. */
    static BufferedImage casing(int width, int height, int border) {
        BufferedImage image = empty(width, height);
        Terminal.Canvas c = new Terminal.Canvas(image, new Terminal.Theme(0xFFFFFF, 0), 0, 0);
        c.plate(0, 0, width - 1, height - 1, 92);
        c.hole(border - 1, border - 1, width - border, height - border, 0x0A0A0A);
        if (border > 4) {
            for (int[] s : new int[][] {{3, 3}, {width - 5, 3}, {3, height - 5}, {width - 5, height - 5}}) {
                c.box(s[0], s[1], s[0] + 1, s[1] + 1, c.metal(24));
                c.dot(s[0] + 1, s[1] + 1, c.metal(150));
            }
        }
        keepWidth(image, width - 1);
        return image;
    }

    /** Glass of a plate in shades of grey: the text color makes it match the theme. */
    static BufferedImage glass(int width, int height, int border, String caption) {
        BufferedImage image = empty(width, height);
        Terminal.Canvas c = new Terminal.Canvas(image, new Terminal.Theme(0xFFFFFF, 0), 0, 0);
        for (int y = border; y < height - border; y++) {
            c.box(border, y, width - border - 1, y, y % 2 == 0 ? 0x343434 : 0x2D2D2D);
        }
        if (caption != null) {
            for (int x = border + 4; x < width - border - 4; x++) {
                if (x % 12 < 8) {
                    c.dot(x, border + 3, 0x808080);
                    c.dot(x, height - border - 4, 0x808080);
                }
            }
            c.text(caption, (width - caption.length() * 12) / 2 + 1, 19, 2, 0xFFFFFF);
            for (int i = 0; i < 28; i++) { // a full gauge
                c.box(33 + i * 6, 42, 35 + i * 6, 49, 0xB4B4B4);
            }
        } else {
            for (int y = border + 2; y < height - border - 2; y++) {
                c.dot(17, y, y % 3 == 0 ? 0x343434 : 0x6A6A6A); // between the icon and the number
            }
        }
        keepWidth(image, width - 1);
        return image;
    }
}
