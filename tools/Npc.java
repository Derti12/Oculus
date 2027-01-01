import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.imageio.ImageIO;

/**
 * The mechanic who gives implants: his body as ten models cut from an ordinary player skin
 * ({@code tools/npc/mechanic.png}, slim arms), the same with broad arms and with the skin of Alex for
 * NPCs of other plugins, and the {@code oculus:talk} font of the conversation:
 * the panel with the words, the plate on the left and letters for every line on them. Joints are repeated in
 * NpcPose.java, sizes of the font in TalkText.java.
 */
final class Npc {

    private static final Path SKIN = Path.of("tools/npc/mechanic.png");

    private static final String ALEX = "minecraft:entity/player/slim/alex";
    private static final String[] PARTS = {"head", "body", "right_arm", "left_arm", "right_forearm", "left_forearm",
            "right_leg", "left_leg", "right_shin", "left_shin"};

    /** Where things of the {@code oculus:talk} font are, in pixels of the interface; repeated in TalkText.java. The
     * panel is text above the hotbar, which usually begins 72 above the lower edge; the plate is the title of a
     * boss bar, which begins 3 below the upper one. */
    private static final int PANEL_TOP = 14;
    private static final int[] PANEL_LETTERS = {5, 21, 32};
    private static final int PLATE_TOP = 31;
    private static final int PLATE_TITLE = 5;
    private static final int PLATE_TEXT = 21;
    private static final int PLATE_ROWS = 8;
    /** The same for the style of paper. The game draws no letter higher than one pixel above usual text, so the tag with
     * the name cannot be higher either. */
    private static final int PAPER_TOP = 10;
    private static final int TAG_TOP = -6;
    private static final int[] PAPER_LETTERS = {-1, PAPER_TOP + 10, PAPER_TOP + 22, PAPER_TOP + 34};
    /** 9x9. Order = Catalog.SIGNS: a message, a task, done, attention. */
    private static final String[] SIGNS = {
            "-/..xxxxx../.x.....x./x..xxx..x/x..xxx..x/x..xxx..x/.x.....x./..xxxxx../-",
            "....x..../...xxx.../..xx.xx../.xxx.xxx./xxxx.xxxx/.xxxxxxx./..xx.xx../...xxx.../....x....",
            "-/-/.......xx/......xx./.....xx../xx..xx.../xxxx..../.xx....../-",
            "....x..../...xxx.../...x.x.../..xx.xx../..xx.xx../.xxx.xxx./.xxxxxxx./.xxx.xxx./xxxxxxxxx"};

    private Npc() {
    }

    static void write() throws IOException {
        Files.createDirectories(Path.of("tools/npc"));
        PackGenerator.image("assets/oculus/textures/item/npc/mechanic.png", ImageIO.read(SKIN.toFile()));
        // from = corner of the box when the joint is at 8 8 8; the model looks north, so his right hand is east.
        part("head", 4, 8, 4, 8, 8, 8, 0, 0, 32, 0, 0.5);
        part("body", 4, 8, 6, 8, 12, 4, 16, 16, 16, 32, 0.25);
        // The forearm goes on into the upper arm: when it is bent, that end fills the corner of the elbow.
        arm("", "right", 7, 3, 40, 16, 40, 32);
        arm("", "left", 6, 3, 32, 48, 48, 48);
        arm("wide/", "right", 7, 4, 40, 16, 40, 32);
        arm("wide/", "left", 5, 4, 32, 48, 48, 48);
        leg("right", 0, 16, 0, 32, 0.22);
        leg("left", 16, 48, 0, 48, 0.21);
        for (String part : PARTS) { // a mannequin without a skin of its own
            PackGenerator.write("assets/oculus/models/item/npc/alex/" + part + ".json", """
                    {
                      "parent": "oculus:item/npc/%s",
                      "textures": { "skin": "%s", "particle": "%s" }
                    }
                    """.formatted(part, ALEX, ALEX));
            item("alex/" + part);
        }
        faces();
        Canvas.finish();
        Merchant.write();
        Stump.write();
        Amelie.write();
        Broker.write();
        PackGenerator.write("assets/minecraft/atlases/items.json", """
                {
                  "sources": [ { "type": "minecraft:single", "resource": "%s" } ]
                }
                """.formatted(ALEX));
        font();
    }

    // ── body ─────────────────────────────────────────────────────

    /** @param u,v place on the skin; {@code u2, v2} the same for the upper layer, which is {@code grow} bigger */
    private static void part(String name, double x, double y, double z, int w, int h, int d, int u, int v, int u2, int v2,
                             double grow) throws IOException {
        model(name, box(x, y, z, w, h, d, u, v, 0), box(x, y, z, w, h, d, u2, v2, grow));
        item(name);
    }

    /**
     * The head once more for every look of his while he talks, see Mimic.java. Only dots of his own face change, as on
     * any skin of the game: nothing stands out from it, and with the mouth shut it is the face he always had.
     */
    private static void faces() throws IOException {
        BufferedImage skin = ImageIO.read(SKIN.toFile());
        int inside = 0xFF4A2630;
        int tongue = 0xFF8C4A55;
        for (String eyes : new String[] {"look", "blink", "brow", "cross"}) {
            for (String mouth : new String[] {"shut", "small", "half", "wide", "open"}) {
                BufferedImage face = face(skin);
                switch (eyes) {
                    case "blink" -> dots(face, 0xFFA68F9D, 5, 5, 6, 5);
                    case "cross" -> { // it comes down over the eye
                        dots(face, face.getRGB(5, 4), 4, 4, 4, 5);
                        dots(face, 0xFF94839A, 6, 5);
                    }
                    case "brow" -> {
                        for (int x = 5; x < 7; x++) {
                            int brow = face.getRGB(x, 4);
                            face.setRGB(x, 4, face.getRGB(x, 3));
                            face.setRGB(x, 3, brow);
                        }
                    }
                    default -> { }
                }
                mouth(face, mouth, inside, tongue);
                String name = "face_" + eyes + "_" + mouth;
                if (name.equals("face_look_shut")) {
                    continue; // that is the head itself
                }
                PackGenerator.image("assets/oculus/textures/item/npc/face/" + eyes + "_" + mouth + ".png", face);

                PackGenerator.write("assets/oculus/models/item/npc/" + name + ".json", """
                        {
                          "texture_size": [64, 64],
                          "textures": { "skin": "oculus:item/npc/mechanic", "face": "oculus:item/npc/face/%s", "particle": "oculus:item/npc/mechanic" },
                          "elements": [
                        %s,
                        %s
                          ]
                        }
                        """.formatted(eyes + "_" + mouth, faced(box(4, 8, 4, 8, 8, 8, 0, 0, 0)), box(4, 8, 4, 8, 8, 8, 32, 0, 0.5)));
                item(name);
            }
        }
    }

    /** The face of a skin in a picture of its own; a smaller one would take the distant levels from all items. */
    static BufferedImage face(BufferedImage skin) {
        BufferedImage face = Hud.empty(16, 16);
        face.getGraphics().drawImage(skin.getSubimage(8, 8, 8, 8), 0, 0, null);
        return face;
    }

    /** A few dots at the lower edge. */
    static void mouth(BufferedImage face, String mouth, int inside, int tongue) {
        switch (mouth) {
            case "small" -> dots(face, inside, 4, 7);
            case "half" -> dots(face, inside, 3, 7, 4, 7);
            case "wide" -> dots(face, inside, 3, 7, 4, 7, 5, 7);
            case "open" -> {
                dots(face, inside, 3, 6, 4, 6);
                dots(face, tongue, 3, 7, 4, 7);
            }
            default -> { }
        }
    }

    /** The head with the texture "face" in front. */
    static String faced(Cube head) {
        String usual = "\"north\": { \"uv\": [2.0, 2.0, 4.0, 4.0], \"texture\": \"#skin\" }";
        String model = head.toString();
        if (!model.contains(usual)) {
            throw new IllegalStateException("The face is somewhere else now: " + model);
        }
        return model.replace(usual, "\"north\": { \"uv\": [0, 0, 8, 8], \"texture\": \"#face\" }");
    }

    /** @param at pairs of x and y */
    static void dots(BufferedImage picture, int color, int... at) {
        for (int i = 0; i < at.length; i += 2) {
            picture.setRGB(at[i], at[i + 1], color);
        }
    }

    private static void model(String name, Cube inner, Cube outer) throws IOException {
        Canvas.part(name, inner, outer);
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

    /**
     * A box with a skin on it.
     *
     * @param faces u1, v1, u2, v2 on the skin for east, north, west, south, up, down; may be turned round
     */
    record Cube(double x, double y, double z, int w, int h, int d, double grow, int[][] faces) {

        /** Pixels of a side. */
        int wide(int side) {
            return Math.abs(faces[side][2] - faces[side][0]);
        }

        int high(int side) {
            return Math.abs(faces[side][3] - faces[side][1]);
        }

        /** Number of a pixel on the skin, row by row. @param i,j from the upper left corner of the side */
        int pixel(int side, int i, int j) {
            int[] f = faces[side];
            return (f[3] > f[1] ? f[1] + j : f[1] - 1 - j) * 64 + (f[2] > f[0] ? f[0] + i : f[0] - 1 - i);
        }

        @Override
        public String toString() {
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
                    uv(faces[0]), uv(faces[1]), uv(faces[2]), uv(faces[3]), uv(faces[4]), uv(faces[5]));
        }

        private static String uv(int[] f) {
            return String.format(Locale.ROOT, "{ \"uv\": [%s, %s, %s, %s], \"texture\": \"#skin\" }", f[0] / 4.0, f[1] / 4.0, f[2] / 4.0, f[3] / 4.0);
        }
    }

    private static void arm(String folder, String side, double x, int w, int u, int v, int u2, int v2) throws IOException {
        model(folder + side + "_arm", limb(x, 4, w, 6, u, v, 0, 0), limb(x, 4, w, 6, u2, v2, 0, 0.27));
        model(folder + side + "_forearm", limb(x, 2, w, 8, u, v, 4, 0), limb(x, 2, w, 8, u2, v2, 4, 0.27));
        if (folder.isEmpty()) {
            item(side + "_arm");
            item(side + "_forearm");
        }
    }

    /** The knee is six pixels below the hip; the shin goes on into the thigh like the forearm into the arm. */
    private static void leg(String side, int u, int v, int u2, int v2, double grow) throws IOException {
        model(side + "_leg", limb(6, 2, 4, 6, u, v, 0, 0), limb(6, 2, 4, 6, u2, v2, 0, grow));
        model(side + "_shin", limb(6, 2, 4, 8, u, v, 4, 0), limb(6, 2, 4, 8, u2, v2, 4, grow));
        item(side + "_leg");
        item(side + "_shin");
    }

    /** A piece of an arm or a leg. @param first row of it on the skin where the piece begins, @param h rows */
    static Cube limb(double x, double y, int w, int h, int u, int v, int first, double grow) {
        int side = v + 4 + first;
        int[] cap = face(u + 4, side, u + 4 + w, side + 4);
        return new Cube(x, y, 6, w, h, 4, grow, new int[][] {face(u, side, u + 4, side + h), face(u + 4, side, u + 4 + w, side + h),
                face(u + 4 + w, side, u + 8 + w, side + h), face(u + 8 + w, side, u + 8 + 2 * w, side + h),
                first == 0 ? face(u + 4 + w, side, u + 4, v) : cap, first == 0 ? cap : face(u + 4 + 2 * w, v, u + 4 + w, v + 4)});
    }

    static Cube box(double x, double y, double z, int w, int h, int d, int u, int v, double grow) {
        int side = v + d;
        return new Cube(x, y, z, w, h, d, grow, new int[][] {
                face(u, side, u + d, side + h),
                face(u + d, side, u + d + w, side + h),
                face(u + d + w, side, u + 2 * d + w, side + h),
                face(u + 2 * d + w, side, u + 2 * d + 2 * w, side + h),
                face(u + d + w, side, u + d, v),
                face(u + d + 2 * w, v, u + d + w, side)});
    }

    private static int[] face(int u1, int v1, int u2, int v2) {
        return new int[] {u1, v1, u2, v2};
    }

    // ── conversation ─────────────────────────────────────────────

    private static void font() throws IOException {
        StringBuilder font = begin();
        for (int step = 0; step < 3; step++) { // two halves: a glyph has at most 256 pixels
            BufferedImage panel = Holo.talk(step);
            int half = Holo.TALK_WIDTH / 2;
            for (int side = 0; side < 2; side++) {
                glyph(font, "panel_" + step + (side == 0 ? "_left" : "_right"), panel.getSubimage(side * half, 0, half, Holo.TALK_HEIGHT),
                        PANEL_TOP, 0xE000 + step * 2 + side);
            }
        }
        BufferedImage next = Hud.empty(7, 4);
        Hud.mask(next, 0, "xxxxxxx/.xxxxx./..xxx../...x...", 7);
        glyph(font, "next", next, PANEL_TOP + 38, 0xE006);

        BufferedImage plate = Holo.plate(PLATE_ROWS);
        BufferedImage row = plate.getSubimage(0, Holo.PLATE_HEAD, Holo.PLATE_WIDTH, Holo.PLATE_ROW);
        BufferedImage foot = plate.getSubimage(0, plate.getHeight() - Holo.PLATE_FOOT, Holo.PLATE_WIDTH, Holo.PLATE_FOOT);
        glyph(font, "plate_head", plate.getSubimage(0, 0, Holo.PLATE_WIDTH, Holo.PLATE_HEAD), PLATE_TOP, 0xE010);
        for (int i = 0; i <= PLATE_ROWS; i++) {
            int top = PLATE_TOP + Holo.PLATE_HEAD + i * Holo.PLATE_ROW;
            if (i < PLATE_ROWS) {
                glyph(font, "plate_row", row, top, 0xE011 + i);
            }
            glyph(font, "plate_foot", foot, top, 0xE020 + i);
        }
        for (int bit = 0; bit < 7; bit++) { // the line that shows how long the plate stays
            BufferedImage line = Hud.empty(1 << bit, 2);
            for (int x = 0; x < 1 << bit; x++) {
                line.setRGB(x, 0, -1);
                line.setRGB(x, 1, -1);
            }
            glyph(font, "line_" + bit, line, PLATE_TOP + 16, 0xE030 + bit);
        }
        for (int i = 0; i < SIGNS.length; i++) {
            BufferedImage sign = Hud.empty(9, 9);
            Hud.mask(sign, 0, SIGNS[i], 9);
            glyph(font, "sign_" + i, sign, PLATE_TOP + 4, 0xE040 + i);
        }
        paper(font, next);
        grown(font, next, "grim", 0xE200, new BufferedImage[] {Grim.window(0), Grim.window(1), Grim.window(2)}, Grim::tag, Grim.growth(), Grim.plate(PLATE_ROWS));
        grown(font, next, "mycel", 0xE300, new BufferedImage[] {Mycel.talk(0), Mycel.talk(1), Mycel.talk(2)}, Mycel::tag, Mycel.bud(), Mycel.plate(PLATE_ROWS));
        grown(font, next, "cloak", 0xE400, new BufferedImage[] {Cloth.window(0), Cloth.window(1), Cloth.window(2)}, Cloth::tag, Cloth.knot(), Cloth.plate(PLATE_ROWS));
        PackGenerator.write("assets/oculus/font/talk.json", font.append("\n  ]\n}\n").toString());

        for (int i = 0; i < PANEL_LETTERS.length; i++) {
            letters("panel_" + i, PANEL_TOP + PANEL_LETTERS[i]);
        }
        for (int i = 0; i < Brochure.LINES.length; i++) {
            letters("holo_" + i, Brochure.LINES[i] - 6);
        }
        for (int i = 0; i < PAPER_LETTERS.length; i++) {
            letters("paper_" + i, PAPER_LETTERS[i]);
        }
        letters("title", PLATE_TOP + PLATE_TITLE);
        for (int i = 0; i < PLATE_ROWS; i++) {
            letters("plate_" + i, PLATE_TOP + PLATE_TEXT + i * Holo.PLATE_ROW);
        }
    }

    /** The same things from paper: codes are 0x100 higher. */
    private static void paper(StringBuilder font, BufferedImage next) throws IOException {
        for (int step = 0; step < 3; step++) {
            BufferedImage sheet = Paper.sheet(step);
            int half = Paper.WIDTH / 2;
            for (int side = 0; side < 2; side++) {
                glyph(font, "paper_" + step + (side == 0 ? "_left" : "_right"), sheet.getSubimage(side * half, 0, half, Paper.HEIGHT),
                        PAPER_TOP, 0xE100 + step * 2 + side);
            }
        }
        glyph(font, "next_paper", next, PAPER_TOP + 45, 0xE106);
        for (int i = 0; i < Paper.TAGS.length; i++) {
            glyph(font, "paper_tag_" + i, Paper.tag(Paper.TAGS[i]), TAG_TOP, 0xE108 + i);
        }
        glyph(font, "paper_clip", Paper.clip(), TAG_TOP + 9, 0xE10C);
        BufferedImage note = Paper.note(PLATE_ROWS);
        glyph(font, "note_head", note.getSubimage(0, 0, Holo.PLATE_WIDTH, Holo.PLATE_HEAD), PLATE_TOP, 0xE110);
        BufferedImage foot = note.getSubimage(0, note.getHeight() - Holo.PLATE_FOOT, Holo.PLATE_WIDTH, Holo.PLATE_FOOT);
        for (int i = 0; i <= PLATE_ROWS; i++) {
            int top = Holo.PLATE_HEAD + i * Holo.PLATE_ROW;
            if (i < PLATE_ROWS) {
                glyph(font, "note_row_" + i, note.getSubimage(0, top, Holo.PLATE_WIDTH, Holo.PLATE_ROW), PLATE_TOP + top, 0xE111 + i);
            }
            glyph(font, "note_foot", foot, PLATE_TOP + top, 0xE120 + i);
        }
    }

    /** The same things of the dark window and of the mycelium, which have room around them for what grows. Letters are where they are on paper. */
    private static void grown(StringBuilder font, BufferedImage next, String name, int codes, BufferedImage[] windows,
                              java.util.function.IntFunction<BufferedImage> tag, BufferedImage bud, BufferedImage plate) throws IOException {
        for (int step = 0; step < 3; step++) {
            BufferedImage window = windows[step];
            int half = Grim.WIDTH / 2;
            for (int side = 0; side < 2; side++) {
                glyph(font, name + "_" + step + (side == 0 ? "_left" : "_right"), window.getSubimage(side * half, 0, half, Grim.HEIGHT),
                        PAPER_TOP - Grim.ABOVE, codes + 0x00 + step * 2 + side);
            }
        }
        glyph(font, "next_" + name, next, PAPER_TOP + 45, codes + 0x06);
        for (int i = 0; i < Paper.TAGS.length; i++) {
            glyph(font, name + "_tag_" + i, tag.apply(Paper.TAGS[i]), TAG_TOP, codes + 0x08 + i);
        }
        glyph(font, name + "_growth", bud, TAG_TOP - 11, codes + 0x0C);
        int head = Grim.PLATE_ABOVE + Holo.PLATE_HEAD;
        glyph(font, name + "_plate_head", plate.getSubimage(0, 0, Holo.PLATE_WIDTH, head), PLATE_TOP - Grim.PLATE_ABOVE, codes + 0x10);
        BufferedImage foot = plate.getSubimage(0, plate.getHeight() - Holo.PLATE_FOOT, Holo.PLATE_WIDTH, Holo.PLATE_FOOT);
        for (int i = 0; i <= PLATE_ROWS; i++) {
            int top = Holo.PLATE_HEAD + i * Holo.PLATE_ROW;
            if (i < PLATE_ROWS) {
                glyph(font, name + "_plate_row_" + i, plate.getSubimage(0, head + i * Holo.PLATE_ROW, Holo.PLATE_WIDTH, Holo.PLATE_ROW),
                        PLATE_TOP + top, codes + 0x11 + i);
            }
            glyph(font, name + "_plate_foot", foot, PLATE_TOP + top, codes + 0x20 + i);
        }
    }

    private static StringBuilder begin() {
        StringBuilder font = new StringBuilder("{\n  \"providers\": [\n    { \"type\": \"space\", \"advances\": { \" \": 4");
        Hud.shifts(font);
        return font.append(" } }");
    }

    /** @param lower how far the upper edge is below the one of usual text */
    private static void glyph(StringBuilder font, String name, BufferedImage part, int lower, int code) throws IOException {
        BufferedImage image = Hud.empty(part.getWidth(), part.getHeight());
        image.setRGB(0, 0, part.getWidth(), part.getHeight(), part.getRGB(0, 0, part.getWidth(), part.getHeight(), null, 0, part.getWidth()), 0, part.getWidth());
        Hud.keepWidth(image, image.getWidth() - 1);
        PackGenerator.image("assets/oculus/textures/talk/" + name + ".png", image);
        font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:talk/").append(name).append(".png\", \"height\": ").append(image.getHeight())
                .append(", \"ascent\": ").append(7 - lower).append(", \"chars\": [\"").append(Hud.code(code)).append("\"] }");
    }

    /** A font with the game's own letters, lower than usual. */
    private static void letters(String name, int lower) throws IOException {
        StringBuilder font = begin();
        // Rows that are not needed stay empty: only their number matters.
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
        letters(font, "ascii", 8, 7 - lower, latin);
        String[] cyrillic = rows(67, 16);
        put(cyrillic, 4, 6, "АБВГДЕЖЗИК");
        put(cyrillic, 5, 0, "ЛМНОПРСТУФХЦЧШЩЪ");
        put(cyrillic, 6, 0, "ЫЬЭЮЯабвгдежзикл");
        put(cyrillic, 7, 0, "мнопрстуфхцчшщъы");
        put(cyrillic, 8, 0, "ьэюя");
        put(cyrillic, 8, 10, "–—");
        put(cyrillic, 9, 1, "…");
        letters(font, "nonlatin_european", 8, 7 - lower, cyrillic);
        String[] accented = rows(75, 16);
        put(accented, 12, 14, "Ё");
        put(accented, 13, 4, "Йй");
        put(accented, 13, 7, "ё");
        put(accented, 16, 15, "№");
        letters(font, "accented", 12, 10 - lower, accented);
        PackGenerator.write("assets/oculus/font/talk/" + name + ".json", font.append("\n  ]\n}\n").toString());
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
                .append(height).append(", \"ascent\": ").append(ascent).append(", \"chars\": [");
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
