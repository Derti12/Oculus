import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.imageio.ImageIO;

/**
 * The mechanic who gives implants: his body as eight models cut from an ordinary player skin
 * ({@code tools/npc/mechanic.png}, slim arms) and the {@code oculus:talk} font of the conversation:
 * black bars and letters that lie on the lower one. Joints are repeated in NpcPose.java, sizes of the
 * font in TalkText.java.
 */
final class Npc {

    private static final Path SKIN = Path.of("tools/npc/mechanic.png");

    /** Width of the picture of a bar; on the screen it is six (upper) and five (lower) times bigger. */
    private static final int BAR = 240;
    /** Pixels between the usual place of the text above the hotbar and the lower bar. */
    private static final int LETTERS_LOWER = 54;

    private Npc() {
    }

    static void write() throws IOException {
        Files.createDirectories(Path.of("tools/npc"));
        PackGenerator.image("assets/oculus/textures/item/npc/mechanic.png", ImageIO.read(SKIN.toFile()));
        // from = corner of the box when the joint is at 8 8 8; the model looks north, so his right hand is east.
        part("head", 4, 8, 4, 8, 8, 8, 0, 0, 32, 0, 0.5);
        part("body", 4, 8, 6, 8, 12, 4, 16, 16, 16, 32, 0.25);
        // The forearm goes on into the upper arm: when it is bent, that end fills the corner of the elbow.
        arm("right", 7, 40, 16, 40, 32);
        arm("left", 6, 32, 48, 48, 48);
        part("right_leg", 6, -4, 6, 4, 12, 4, 0, 16, 0, 32, 0.22);
        part("left_leg", 6, -4, 6, 4, 12, 4, 16, 48, 0, 48, 0.21);
        font();
    }

    // ── body ─────────────────────────────────────────────────────

    /** @param u,v place on the skin; {@code u2, v2} the same for the upper layer, which is {@code grow} bigger */
    private static void part(String name, double x, double y, double z, int w, int h, int d, int u, int v, int u2, int v2,
                             double grow) throws IOException {
        model(name, box(x, y, z, w, h, d, u, v, 0), box(x, y, z, w, h, d, u2, v2, grow));
        item(name);
    }

    private static void model(String name, String inner, String outer) throws IOException {
        PackGenerator.write("assets/oculus/models/item/npc/" + name + ".json", """
                {
                  "texture_size": [64, 64],
                  "textures": { "skin": "oculus:item/npc/mechanic", "particle": "oculus:item/npc/mechanic" },
                  "elements": [
                %s,
                %s
                  ]
                }
                """.formatted(inner, outer));
    }

    private static void item(String name) throws IOException {
        PackGenerator.write("assets/oculus/items/npc/" + name + ".json", """
                {
                  "model": { "type": "minecraft:model", "model": "oculus:item/npc/%s" }
                }
                """.formatted(name));
    }

    // ── boxes ────────────────────────────────────────────────────
    private static void arm(String side, double x, int u, int v, int u2, int v2) throws IOException {
        model(side + "_arm", sleeve(x, 4, 6, u, v, 0, 0), sleeve(x, 4, 6, u2, v2, 0, 0.27));
        model(side + "_forearm", sleeve(x, 2, 8, u, v, 4, 0), sleeve(x, 2, 8, u2, v2, 4, 0.27));
        item(side + "_arm");
        item(side + "_forearm");
    }

    /** A piece of an arm. @param first row of the arm on the skin where it begins, @param h rows */
    private static String sleeve(double x, double y, int h, int u, int v, int first, double grow) {
        int side = v + 4 + first;
        String cap = face(u + 4, side, u + 7, side + 4);
        return cube(x, y, 6, 3, h, 4, grow, face(u, side, u + 4, side + h), face(u + 4, side, u + 7, side + h),
                face(u + 7, side, u + 11, side + h), face(u + 11, side, u + 14, side + h),
                first == 0 ? face(u + 7, side, u + 4, v) : cap, first == 0 ? cap : face(u + 10, v, u + 7, v + 4));
    }

    private static String box(double x, double y, double z, int w, int h, int d, int u, int v, double grow) {
        int side = v + d;
        return cube(x, y, z, w, h, d, grow,
                face(u, side, u + d, side + h),
                face(u + d, side, u + d + w, side + h),
                face(u + d + w, side, u + 2 * d + w, side + h),
                face(u + 2 * d + w, side, u + 2 * d + 2 * w, side + h),
                face(u + d + w, side, u + d, v),
                face(u + d + 2 * w, v, u + d + w, side));
    }

    private static String cube(double x, double y, double z, int w, int h, int d, double grow, String east, String north,
                               String west, String south, String up, String down) {
        return String.format(Locale.ROOT, """
                    { "from": [%s, %s, %s], "to": [%s, %s, %s], "faces": {
                      "east": %s,
                      "north": %s,
                      "west": %s,
                      "south": %s,
                      "up": %s,
                      "down": %s
                    } }""",
                x - grow, y - grow, z - grow, x + w + grow, y + h + grow, z + d + grow,
                east, north, west, south, up, down);
    }

    private static String face(int u1, int v1, int u2, int v2) {
        return String.format(Locale.ROOT, "{ \"uv\": [%s, %s, %s, %s], \"texture\": \"#skin\" }", u1 / 4.0, v1 / 4.0, u2 / 4.0, v2 / 4.0);
    }

    // ── conversation ─────────────────────────────────────────────

    private static void font() throws IOException {
        StringBuilder font = new StringBuilder("{\n  \"providers\": [\n    { \"type\": \"space\", \"advances\": { \" \": 4");
        Hud.shifts(font);
        // F100: from the middle to the left end of the upper bar, F101: back; F102, F103: the lower bar.
        int upper = BAR * 6;
        int lower = BAR * 5;
        font.append(", \"").append(Hud.code(0xF100)).append("\": ").append(-upper)
                .append(", \"").append(Hud.code(0xF101)).append("\": ").append(-upper - 1)
                .append(", \"").append(Hud.code(0xF102)).append("\": ").append(-lower)
                .append(", \"").append(Hud.code(0xF103)).append("\": ").append(-lower - 1).append(" } }");
        BufferedImage black = Hud.empty(BAR, 10);
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < BAR; x++) {
                black.setRGB(x, y, 0xFF000000);
            }
        }
        // Drawn as the title of a boss bar (3 pixels from the top) and as the text above the hotbar
        // (72 from the bottom). Both bars are bigger than what is seen of them.
        Hud.glyph(font, "talk_top", black, 60, 48, Hud.range(0xE000, 1));
        Hud.glyph(font, "talk_bottom", black.getSubimage(0, 0, BAR, 8), 40, -37, Hud.range(0xE001, 1));

        // The game's own letters, lower. Rows that are not needed stay empty: only their number matters.
        String[] latin = rows(16, 16);
        for (int row = 2; row < 8; row++) {
            StringBuilder chars = new StringBuilder();
            for (int column = 0; column < 16; column++) {
                int c = row * 16 + column;
                chars.append(c == ' ' || c == 127 ? '\0' : (char) c);
            }
            latin[row] = chars.toString();
        }
        put(latin, 10, 14, "«»");
        letters(font, "ascii", 8, 7, latin);
        String[] cyrillic = rows(67, 16);
        put(cyrillic, 4, 6, "АБВГДЕЖЗИК");
        put(cyrillic, 5, 0, "ЛМНОПРСТУФХЦЧШЩЪ");
        put(cyrillic, 6, 0, "ЫЬЭЮЯабвгдежзикл");
        put(cyrillic, 7, 0, "мнопрстуфхцчшщъы");
        put(cyrillic, 8, 0, "ьэюя");
        put(cyrillic, 8, 10, "–—");
        put(cyrillic, 9, 1, "…");
        letters(font, "nonlatin_european", 8, 7, cyrillic);
        String[] accented = rows(75, 16);
        put(accented, 12, 14, "Ё");
        put(accented, 13, 4, "Йй");
        put(accented, 13, 7, "ё");
        put(accented, 16, 15, "№");
        letters(font, "accented", 12, 10, accented);
        PackGenerator.write("assets/oculus/font/talk.json", font.append("\n  ]\n}\n").toString());
    }

    private static String[] rows(int count, int columns) {
        String[] rows = new String[count];
        java.util.Arrays.fill(rows, "\0".repeat(columns));
        return rows;
    }

    private static void put(String[] rows, int row, int column, String chars) {
        rows[row] = rows[row].substring(0, column) + chars + rows[row].substring(column + chars.length());
    }

    private static void letters(StringBuilder font, String file, int height, int ascent, String[] rows) {
        font.append(",\n    { \"type\": \"bitmap\", \"file\": \"minecraft:font/").append(file).append(".png\", \"height\": ")
                .append(height).append(", \"ascent\": ").append(ascent - LETTERS_LOWER).append(", \"chars\": [");
        for (int i = 0; i < rows.length; i++) {
            font.append(i == 0 ? "\"" : ", \"");
            for (char c : rows[i].toCharArray()) {
                font.append(Hud.code(c));
            }
            font.append('"');
        }
        font.append("] }");
    }
}
