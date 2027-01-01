import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * The {@code oculus:holo} font: see-through panels that hang in the world. A player's dossier with a
 * frame for every firmware and small plates around it, the notice about an implant, the contract
 * board and the answers in a conversation, whose other panels are in the {@code oculus:talk} font. Everything is in shades of grey, the color of the text makes it match the theme. Sizes and
 * code points are repeated in HoloPanel.java.
 */
final class Holo {

    static final int WIDTH = 220;
    static final int HEIGHT = 116;
    /** Room around the panel for the ornaments of its frame. */
    static final int MARGIN = 10;
    static final int LEVELS = 4;
    static final int SCAN_WIDTH = WIDTH - 12;
    /** The square for the portrait. */
    static final int FACE_X = 9;
    static final int FACE_Y = 23;
    static final int FACE = 46;
    /** Name, the line under it and the rows. */
    static final int TEXT_X = 63;
    static final int NAME_Y = 22;
    static final int ROWS_Y = 44;
    static final int RIBBON = 176;
    static final int BUTTON = 78;
    static final int LUMI_WIDTH = 138;
    static final int LUMI_HEIGHT = 24;
    static final int NOTICE_WIDTH = 170;
    static final int NOTICE_HEIGHT = 84;
    static final int BOARD_WIDTH = 176;
    static final int BOARD_HEIGHT = 112;
    /** The live inventory; places are middles of slots. */
    static final int INVENTORY_WIDTH = 200;
    static final int INVENTORY_HEIGHT = 158;
    static final int SLOT_X = 20;
    static final int SLOT_STEP = 20;
    static final int[] SLOT_ROWS = {32, 56, 76, 96, 120};
    static final int CURSOR_Y = 145;
    /** Widths of the plates with answers in a conversation; the narrowest one that has room is taken. */
    static final int[] OPTIONS = {90, 120, 150, 180, 215};
    static final int OPTION_HEIGHT = 14;
    /** What a player reads in a conversation. */
    static final int TALK_WIDTH = 384;
    static final int TALK_HEIGHT = 50;
    /** The plate on the left is put together from a head, rows and a foot. */
    static final int PLATE_WIDTH = 130;
    static final int PLATE_HEAD = 20;
    static final int PLATE_ROW = 10;
    static final int PLATE_FOOT = 8;
    private static final int CUT = 7;

    /** Faint pictures in the slots that have a purpose: armor, second hand, crafting, cursor. */
    private static final String[] PURPOSES = {
            ".######./########/########/##....##/##....##",
            "##.##.##/########/.######./.######./.######./.######.",
            ".######./.######./.##..##./.##..##./.##..##./.##..##.",
            ".##..##./.##..##./.##..##./###..###/###..###",
            "########/########/########/.######./.######./..####..",
            "###.###./###.###./###.###./......../###.###./###.###./###.###.",
            "##....../####..../######../#####.../##.##.../....##.."};

    /** The same bulb as in menus. */
    private static final String[] BULB = {"......yyyy......", "....yyyyyyyy....", "...yywwyyyyyy...", "...ywwyyyyyyy...",
            "...ywyyyyyyyy...", "...yyyyyyyyyy...", "...yyyyyyyyyy...", "...yyyyyyyyyy...", "....yyyyyyyy....", "....yyyyyyyy....",
            ".....yyyyyy.....", ".....ssssss.....", ".....dddddd.....", ".....ssssss.....", "......dddd......", "................"};

    private final BufferedImage image;
    /** Where the panel begins on the image. */
    private final int margin;
    private final int width;
    private final int height;

    private Holo(int width, int height, int margin) {
        this.image = Hud.empty(width + 2 * margin, height + 2 * margin);
        this.margin = margin;
        this.width = width;
        this.height = height;
    }

    static void write() throws IOException {
        StringBuilder font = new StringBuilder("{\n  \"providers\": [\n    { \"type\": \"space\", \"advances\": { \" \": 6");
        Hud.shifts(font);
        font.append(" } }");
        for (int level = 1; level <= LEVELS; level++) {
            BufferedImage panel = panel(level);
            centered(font, "panel_" + level, panel, 0xE000 + level - 1);
            centered(font, "panel_" + level + "_glitch", glitch(panel), 0xE004 + level - 1);
        }
        glyph(font, "scan", scan(), 5, Hud.range(0xE008, 1));
        centered(font, "ribbon", ribbon(), 0xE009);
        centered(font, "button", button(false, "ПЕРЕВОД АР"), 0xE00A);
        centered(font, "button_hot", button(true, "ПЕРЕВОД АР"), 0xE00B);
        centered(font, "lumi_plate", lumiPlate(), 0xE00C);
        centered(font, "lumi", bulb(), 0xE00D);
        centered(font, "notice", notice(), 0xE00E);
        for (int i = 0; i < 3; i++) {
            centered(font, "eye_" + i, eye(i), 0xE010 + i);
        }
        centered(font, "board", board(), 0xE018);
        centered(font, "inventory", inventory(), 0xE019);
        centered(font, "button_inventory", button(false, "ИНВЕНТАРЬ"), 0xE01A);
        centered(font, "button_inventory_hot", button(true, "ИНВЕНТАРЬ"), 0xE01B);
        centered(font, "slot_held", heldSlot(), 0xE01C);
        for (int i = 0; i < OPTIONS.length; i++) {
            centered(font, "option_" + i, option(OPTIONS[i], false), 0xE020 + i);
            centered(font, "option_" + i + "_hot", option(OPTIONS[i], true), 0xE028 + i);
            centered(font, "option_paper_" + i, Paper.option(OPTIONS[i], false), 0xE030 + i);
            centered(font, "option_paper_" + i + "_hot", Paper.option(OPTIONS[i], true), 0xE038 + i);
            centered(font, "option_grim_" + i, Grim.option(OPTIONS[i], false), 0xE040 + i);
            centered(font, "option_grim_" + i + "_hot", Grim.option(OPTIONS[i], true), 0xE048 + i);
            centered(font, "option_mycel_" + i, Mycel.option(OPTIONS[i], false), 0xE050 + i);
            centered(font, "option_mycel_" + i + "_hot", Mycel.option(OPTIONS[i], true), 0xE058 + i);
            centered(font, "option_cloak_" + i, Cloth.option(OPTIONS[i], false), 0xE070 + i);
            centered(font, "option_cloak_" + i + "_hot", Cloth.option(OPTIONS[i], true), 0xE078 + i);
        }
        centered(font, "warning", warning(false), 0xE060);
        centered(font, "warning_hot", warning(true), 0xE061);
        BufferedImage letters = Hud.empty(Bank.CAPTION.length() * 5, 7);
        for (int i = 0; i < Bank.CAPTION.length(); i++) {
            Hud.mask(letters, i * 5, Hud.LETTERS.get(Bank.CAPTION.charAt(i)), 5);
        }
        glyph(font, "letters", letters, 7, Bank.CAPTION);
        PackGenerator.write("assets/oculus/font/holo.json", font.append("\n  ]\n}\n").toString());
    }

    /** The middle of the picture is where the entity stands: see how the game places a line of text. */
    private static void centered(StringBuilder font, String name, BufferedImage image, int code) throws IOException {
        Hud.keepWidth(image, image.getWidth() - 1);
        glyph(font, name, image, image.getHeight() / 2 - 2, Hud.range(code, 1));
    }

    private static void glyph(StringBuilder font, String name, BufferedImage image, int ascent, String chars) throws IOException {
        PackGenerator.image("assets/oculus/textures/holo/" + name + ".png", image);
        font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:holo/").append(name).append(".png\", \"height\": ")
                .append(image.getHeight()).append(", \"ascent\": ").append(ascent).append(", \"chars\": [\"");
        for (char c : chars.toCharArray()) {
            font.append(Hud.code(c));
        }
        font.append("\"] }");
    }

    // ── drawing ──────────────────────────────────────────────────

    private void dot(int x, int y, int light, int alpha) {
        int px = x + margin;
        int py = y + margin;
        if (px >= 0 && py >= 0 && px < image.getWidth() && py < image.getHeight()) {
            image.setRGB(px, py, alpha << 24 | light << 16 | light << 8 | light);
        }
    }

    private void box(int x0, int y0, int x1, int y1, int light, int alpha) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                dot(x, y, light, alpha);
            }
        }
    }

    private void dashes(int x0, int x1, int y, int light, int alpha) {
        for (int x = x0; x <= x1; x++) {
            if ((x - x0) % 12 < 8) {
                dot(x, y, light, alpha);
            }
        }
    }

    private void text(String text, int x, int y, int light, int alpha) {
        for (char c : text.toCharArray()) {
            String[] rows = c == ' ' ? new String[0] : Hud.LETTERS.get(c).split("/");
            for (int r = 0; r < rows.length; r++) {
                for (int i = 0; i < rows[r].length(); i++) {
                    if (rows[r].charAt(i) == 'x') {
                        dot(x + i, y + r, light, alpha);
                    }
                }
            }
            x += 6;
        }
    }

    private void diamond(int x, int y, int radius) {
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                int d = Math.abs(dx) + Math.abs(dy);
                if (d <= radius) {
                    dot(x + dx, y + dy, d == radius ? 255 : d == radius - 1 ? 60 : 210, 240);
                }
            }
        }
    }

    /** Distance from the edge of a plate, whose upper left and lower right corners are cut. */
    private int inset(int x, int y, int cut) {
        int right = width - 1 - x;
        int bottom = height - 1 - y;
        return Math.min(Math.min(Math.min(x, right), Math.min(y, bottom)), Math.min(x + y, right + bottom) - cut);
    }

    /** Dark glass with a bright edge; the first {@code header} rows are lighter. */
    private void glass(int cut, int header, boolean innerLine) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int inset = inset(x, y, cut);
                if (inset < 0) {
                    continue;
                }
                double middle = Math.hypot((x - width / 2.0) / width, (y - height / 2.0) / height);
                boolean top = y >= 3 && y <= header && inset > 2;
                int light = top ? 70 : (int) (26 + 26 * middle);
                int alpha = (y % 2 == 0 ? 196 : 168) + (top ? 14 : 0);
                if (inset == 0) {
                    light = 235;
                    alpha = 225;
                } else if (inset == 1) {
                    light = 120;
                    alpha = 120;
                } else if (inset == 3 && innerLine && !top) {
                    light = 90;
                    alpha = 130;
                }
                dot(x, y, light, alpha);
            }
        }
    }

    private void corners(int length) {
        for (int i = 0; i < length; i++) {
            box(width - 1 - i, 0, width - 1 - i, 1, 255, 240);
            box(width - 2, i, width - 1, i, 255, 240);
            box(i, height - 2, i, height - 1, 255, 240);
            box(0, height - 1 - i, 1, height - 1 - i, 255, 240);
        }
    }

    // ── dossier ──────────────────────────────────────────────────

    /** @param level firmware of the implant: every next one has a richer frame */
    static BufferedImage panel(int level) {
        Holo h = new Holo(WIDTH, HEIGHT, MARGIN);
        h.glass(CUT, 15, true);
        h.corners(16);
        h.header("ДОСЬЕ");
        h.portrait();
        h.dashes(TEXT_X, WIDTH - 10, NAME_Y + 15, 190, 200);
        for (int row = 0; row < 6; row++) { // where every row begins, and thin lines between them
            int y = ROWS_Y + row * 10;
            h.box(TEXT_X - 4, y + 2, TEXT_X - 3, y + 4, 200, 200);
            if (row > 0) {
                h.dashes(TEXT_X, WIDTH - 10, y - 2, 74, 130);
            }
        }
        for (int i = 0; i <= 49; i++) { // an instrument scale along the lower edge
            boolean long1 = i % 5 == 0;
            h.box(11 + i * 4, HEIGHT - (long1 ? 9 : 7), 11 + i * 4, HEIGHT - 6, 160, long1 ? 210 : 140);
        }
        if (level >= 2) {
            h.rails();
        }
        if (level >= 3) {
            h.brackets();
        }
        if (level >= 4) {
            h.wings();
        }
        return h.image;
    }

    /** Second firmware: a rail with notches on both sides. */
    private void rails() {
        for (int side = 0; side < 2; side++) {
            int x = side == 0 ? -4 : WIDTH + 2;
            int inner = side == 0 ? -2 : WIDTH;
            box(x, 30, x + 1, HEIGHT - 31, 225, 225);
            for (int y : new int[] {30, HEIGHT - 32}) {
                box(Math.min(x, inner), y, Math.max(x, inner) + 1, y + 1, 225, 225);
            }
            for (int i = 0; i < 7; i++) {
                box(x, 37 + i * 7, x + 1, 38 + i * 7, 60, 200);
            }
        }
    }

    /** Third firmware: brackets around all four corners. */
    private void brackets() {
        int far = 5;
        for (int i = 0; i < 26; i++) {
            box(WIDTH - 1 + far - i, -far, WIDTH - 1 + far - i, 1 - far, 240, 235); // upper right
            box(WIDTH - 2 + far, i - far, WIDTH - 1 + far, i - far, 240, 235);
            box(i - far, HEIGHT - 2 + far, i - far, HEIGHT - 1 + far, 240, 235); // lower left
            box(-far, HEIGHT - 1 + far - i, 1 - far, HEIGHT - 1 + far - i, 240, 235);
        }
        for (int i = 0; i <= CUT + far; i++) { // along the two cut corners
            box(CUT - i, i - far, CUT - i + 1, i - far, 240, 235);
            box(WIDTH - 1 - CUT + i - 1, HEIGHT - 1 + far - i, WIDTH - 1 - CUT + i, HEIGHT - 1 + far - i, 240, 235);
        }
        for (int i = 0; i < 14; i++) {
            box(CUT + 1 + i, -far, CUT + 1 + i, 1 - far, 240, 235);
            box(WIDTH - CUT - 2 - i, HEIGHT - 2 + far, WIDTH - CUT - 2 - i, HEIGHT - 1 + far, 240, 235);
        }
        for (int i = 0; i < 4; i++) { // dots running on from the brackets
            box(27 + i * 5, -4, 28 + i * 5, -3, 200, 210 - i * 40);
            box(WIDTH - 29 - i * 5, HEIGHT + 2, WIDTH - 28 - i * 5, HEIGHT + 3, 200, 210 - i * 40);
        }
    }

    /** Fourth firmware: a stone and three rays in the middle of both sides. */
    private void wings() {
        int middle = HEIGHT / 2;
        for (int side = 0; side < 2; side++) {
            for (int ray = 1; ray <= 3; ray++) {
                int length = 9 - ray * 2;
                for (int up = -1; up <= 1; up += 2) {
                    int y = middle + up * (ray * 6 + 3);
                    int from = side == 0 ? -3 - length : WIDTH + 2;
                    box(from, y, from + length, y + 1, 255, 240 - ray * 25);
                }
            }
            diamond(side == 0 ? -4 : WIDTH + 3, middle, 6);
        }
        diamond(WIDTH - 1, 0, 4);
        diamond(0, HEIGHT - 1, 4);
    }

    private void header(String title) {
        eye(18, 9, 8, 4.4, true);
        text("OCULUS", 31, 6, 255, 240);
        box(69, 5, 69, 13, 150, 180);
        text(title, 74, 6, 205, 230);
        signal();
        box(4, 16, width - 5, 16, 220, 215);
    }

    private void signal() {
        for (int i = 0; i < 9; i++) {
            int height = new int[] {2, 3, 5, 4, 7, 6, 8, 5, 7}[i];
            box(width - 50 + i * 4, 13 - height, width - 49 + i * 4, 13, i < 7 ? 235 : 110, i < 7 ? 225 : 170);
        }
    }

    /** The eye of Oculus. */
    private void eye(int cx, int cy, double half, double lids, boolean pupil) {
        for (int y = (int) -lids; y <= lids; y++) {
            for (int x = (int) -half; x <= half; x++) {
                double lid = x / half * (x / half) * lids + Math.abs(y);
                double distance = Math.hypot(x, y);
                double iris = lids * 0.6;
                if (lid <= lids + 0.1) {
                    boolean edge = lid > lids - Math.max(1, lids / 9);
                    dot(cx + x, cy + y, edge || pupil && distance <= iris * 0.45 ? 255 : pupil && distance <= iris ? 60 : 150, 235);
                }
            }
        }
    }

    private void portrait() {
        int right = FACE_X + FACE - 1;
        int bottom = FACE_Y + FACE - 1;
        box(FACE_X, FACE_Y, right, bottom, 20, 170);
        square(FACE_X, FACE_Y, FACE, 9);
        text("ИМПЛАНТ", FACE_X + 3, bottom + 6, 170, 210);
        int[] beat = {0, 0, -2, 0, 2, -8, 7, 2, 0, 0, -2, -3, -1, 0};
        int before = bottom + 28;
        for (int x = 0; x < FACE; x++) { // pulse
            int phase = x - 14;
            int now = bottom + 28 + (phase < 0 || phase >= beat.length ? 0 : beat[phase]);
            box(FACE_X + x, Math.min(before, now), FACE_X + x, Math.max(before, now), 240, 225);
            before = now;
        }
    }

    /** The outline of a square with bright corners. */
    private void square(int x, int y, int size, int corner) {
        for (int i = 0; i < size; i++) {
            boolean bright = i < corner || i >= size - corner;
            int light = bright ? 255 : 110;
            int alpha = bright ? 240 : 150;
            dot(x + i, y, light, alpha);
            dot(x + i, y + size - 1, light, alpha);
            dot(x, y + i, light, alpha);
            dot(x + size - 1, y + i, light, alpha);
        }
    }

    /** The panel of an infected implant: bands of it slip aside. */
    private static BufferedImage glitch(BufferedImage panel) {
        int width = panel.getWidth();
        BufferedImage result = Hud.empty(width, panel.getHeight());
        int[] shifts = {0, 6, -4, 0, 9, -7, 3, 0, -9, 5, 0, -3};
        for (int y = 0; y < panel.getHeight(); y++) {
            int shift = shifts[y / 6 * 5 % shifts.length];
            for (int x = 0; x < width; x++) {
                int from = x - shift;
                int color = from < 0 || from >= width ? 0 : panel.getRGB(from, y);
                int ghost = from + 6 < 0 || from + 6 >= width ? 0 : panel.getRGB(from + 6, y);
                if (shift != 0 && (ghost & 255) > 180 && (color & 255) <= 180) {
                    color = 0x96A0A0A0;
                }
                result.setRGB(x, y, color);
            }
        }
        return result;
    }

    /** A bright line that runs down the panel, with a fading tail above it. */
    private static BufferedImage scan() {
        Holo h = new Holo(SCAN_WIDTH, 7, 0);
        int[] tail = {28, 34, 44, 56, 72, 190, 60};
        for (int y = 0; y < tail.length; y++) {
            h.box(0, y, SCAN_WIDTH - 1, y, 255, tail[y]);
        }
        return h.image;
    }

    /** The plate above the panel, for the player's own words. */
    private static BufferedImage ribbon() {
        Holo h = new Holo(RIBBON, 16, 0);
        h.glass(4, 0, false);
        h.box(5, 4, 5, 11, 230, 230);
        h.box(7, 4, 7, 11, 150, 200);
        h.box(RIBBON - 6, 4, RIBBON - 6, 11, 230, 230);
        h.box(RIBBON - 8, 4, RIBBON - 8, 11, 150, 200);
        return h.image;
    }

    /** @param hot the reader looks at the button */
    private static BufferedImage button(boolean hot, String label) {
        Holo h = new Holo(BUTTON, 16, 0);
        h.glass(3, 0, false);
        if (hot) {
            for (int y = 2; y < 14; y++) {
                for (int x = 2; x < BUTTON - 2; x++) {
                    if (h.inset(x, y, 3) > 1) {
                        h.dot(x, y, 215, 235);
                    }
                }
            }
        }
        int ink = hot ? 20 : 245;
        if (label.equals("ИНВЕНТАРЬ")) {
            for (int i = 0; i < 6; i++) { // six slots
                h.box(5 + i % 3 * 3, 5 + i / 3 * 3, 6 + i % 3 * 3, 6 + i / 3 * 3, ink, 245);
            }
        } else {
            h.box(5, 5, 11, 6, ink, 245); // two arrows
            h.box(6, 9, 12, 10, ink, 245);
            for (int i = 0; i < 3; i++) {
                h.box(9 + i, 4 - (i == 0 ? 1 : 0) + (i == 2 ? 1 : 0), 9 + i, 7 + (i == 0 ? 1 : 0) - (i == 2 ? 1 : 0), ink, 245);
                h.box(8 - i, 8 - (i == 0 ? 1 : 0) + (i == 2 ? 1 : 0), 8 - i, 11 + (i == 0 ? 1 : 0) - (i == 2 ? 1 : 0), ink, 245);
            }
        }
        h.text(label, 16, 4, ink, 245);
        return h.image;
    }

    private static BufferedImage lumiPlate() {
        Holo h = new Holo(LUMI_WIDTH, LUMI_HEIGHT, 0);
        h.glass(4, 0, false);
        h.box(21, 4, 21, LUMI_HEIGHT - 5, 110, 170);
        return h.image;
    }

    /** Lumi in her own colors. */
    private static BufferedImage bulb() {
        BufferedImage image = Hud.empty(16, 16);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int rgb = switch (BULB[y].charAt(x)) {
                    case 'y' -> 0xFFD35A;
                    case 'w' -> 0xFFFFFF;
                    case 's' -> 0xBEC4CE;
                    case 'd' -> 0x868D99;
                    default -> 0;
                };
                if (rgb != 0) {
                    image.setRGB(x, y, 0xFF000000 | rgb);
                }
            }
        }
        return image;
    }

    // ── notice ───────────────────────────────────────────────────

    private static BufferedImage notice() {
        Holo h = new Holo(NOTICE_WIDTH, NOTICE_HEIGHT, 0);
        h.glass(CUT, 0, true);
        h.corners(14);
        for (int side = 0; side < 2; side++) { // rays on both sides of the eye
            for (int i = 0; i < 5; i++) {
                int x = side == 0 ? 42 - i * 7 : NOTICE_WIDTH - 45 + i * 7;
                h.box(x, 21, x + 2, 22, 220, 230 - i * 38);
            }
        }
        h.dashes(14, NOTICE_WIDTH - 15, 54, 190, 200);
        return h.image;
    }

    /** The eye opens: 0 closed, 2 wide open. */
    private static BufferedImage eye(int step) {
        Holo h = new Holo(60, 30, 0);
        if (step == 0) {
            for (int x = -26; x <= 26; x++) {
                int y = (int) Math.round(3 - x * x / 676.0 * 3);
                h.box(30 + x, 14 + y, 30 + x, 15 + y, 255, 240);
            }
        } else {
            h.eye(30, 15, 27, step == 1 ? 7 : 13, true);
        }
        return h.image;
    }

    // ── inventory ────────────────────────────────────────────────

    /** Armor, second hand and crafting above, then the inventory as the player sees it, the cursor below. */
    static BufferedImage inventory() {
        Holo h = new Holo(INVENTORY_WIDTH, INVENTORY_HEIGHT, 0);
        h.glass(CUT, 15, true);
        h.corners(16);
        h.header("ИНВЕНТАРЬ");
        for (int row = 0; row < SLOT_ROWS.length; row++) {
            for (int column = 0; column < 9; column++) {
                h.slot(SLOT_X + column * SLOT_STEP, SLOT_ROWS[row], row > 0 ? null : PURPOSES[Math.min(column, 5)]);
            }
        }
        for (int y : new int[] {44, 108, 132}) {
            h.dashes(11, INVENTORY_WIDTH - 12, y, 120, 180);
        }
        h.slot(SLOT_X + 8 * SLOT_STEP, CURSOR_Y, PURPOSES[6]);
        return h.image;
    }

    /** @param purpose rows of a small picture, or null */
    private void slot(int cx, int cy, String purpose) {
        box(cx - 9, cy - 9, cx + 8, cy + 8, 14, 170);
        square(cx - 9, cy - 9, 18, 4);
        if (purpose != null) {
            String[] rows = purpose.split("/");
            for (int y = 0; y < rows.length; y++) {
                for (int x = 0; x < rows[y].length(); x++) {
                    if (rows[y].charAt(x) == '#') {
                        dot(cx - 4 + x, cy - rows.length / 2 + y, 90, 170);
                    }
                }
            }
        }
    }

    /** The frame around what the player holds. */
    private static BufferedImage heldSlot() {
        Holo h = new Holo(22, 22, 0);
        for (int i = 0; i < 2; i++) {
            h.square(i, i, 22 - 2 * i, 11);
        }
        return h.image;
    }

    // ── conversation ─────────────────────────────────────────────

    /** Before the eyes of whoever is offered a mushroom: dark glass, amber edges with stripes, and the sign. */
    private static BufferedImage warning(boolean hot) {
        int width = 192;
        int height = 34;
        BufferedImage image = Hud.empty(width, height);
        int amber = hot ? 0xFFE08A : 0xFFB02E;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int inset = Math.min(Math.min(Math.min(x, width - 1 - x), Math.min(y, height - 1 - y)), Math.min(x + y, width + height - 2 - x - y) - 4);
                if (inset < 0) {
                    continue;
                }
                boolean stripes = x < 5 || x >= width - 5;
                int color = inset == 0 ? 0xF0000000 | amber
                        : stripes ? (x + y) % 8 < 4 ? 0xE0000000 | amber : 0xE0191108
                        : (y % 2 == 0 ? 0xD0000000 : 0xB8000000) | (hot ? 0x4A2608 : 0x1C1209);
                image.setRGB(x, y, inset == 1 && !stripes ? 0x90000000 | (amber & 0xFEFEFE) >> 1 : color);
            }
        }
        for (int row = 0; row < 20; row++) { // the triangle, two pixels wider in every second row
            int half = 1 + row * 11 / 20;
            for (int x = -half; x <= half; x++) {
                boolean mark = Math.abs(x) <= 1 && (row >= 6 && row <= 13 || row >= 16 && row <= 17);
                boolean edge = Math.abs(x) == half || row == 19;
                image.setRGB(19 + x, 7 + row, 0xFF000000 | (mark ? 0x1A0F05 : edge ? hot ? 0xFFFFFF : 0xFFD98A : amber));
            }
        }
        return image;
    }

    /** An answer: its number stands in the cell on the left. @param hot it is the chosen one */
    private static BufferedImage option(int width, boolean hot) {
        Holo h = new Holo(width, OPTION_HEIGHT, 0);
        h.glass(4, 0, false);
        if (hot) {
            for (int y = 1; y < OPTION_HEIGHT - 1; y++) {
                for (int x = 1; x < width - 1; x++) {
                    if (h.inset(x, y, 4) > 1) {
                        h.dot(x, y, x < 15 ? 255 : 215, 240);
                    }
                }
            }
        }
        h.box(15, 3, 15, OPTION_HEIGHT - 4, hot ? 90 : 130, 200);
        return h.image;
    }

    /**
     * The panel with the words. It lies on the bar of experience, so it is thicker than other glass.
     *
     * @param step 0 a line, 1 half open, 2 open
     */
    static BufferedImage talk(int step) {
        int height = new int[] {2, 24, TALK_HEIGHT}[step];
        Holo h = new Holo(TALK_WIDTH, height, 0);
        if (step == 0) {
            h.box(TALK_WIDTH / 4, 0, TALK_WIDTH * 3 / 4, 1, 255, 230);
        } else {
            h.glass(CUT, step == 2 ? 15 : 0, step == 2);
            h.corners(step == 2 ? 14 : 8);
            h.dense();
        }
        if (step == 2) {
            for (int y = 17; y < height - 1; y++) { // the bar of experience must not be seen through the words
                for (int x = 1; x < TALK_WIDTH - 1; x++) {
                    if (h.inset(x, y, CUT) > 1) {
                        h.image.setRGB(x, y, 250 << 24 | h.image.getRGB(x, y) & 0xFFFFFF);
                    }
                }
            }
            h.eye(17, 9, 8, 4.4, true);
            h.text("OCULUS", TALK_WIDTH - 90, 6, 190, 230);
            h.signal();
            h.box(4, 16, TALK_WIDTH - 5, 16, 220, 225);
            for (int i = 0; i <= 88; i++) {
                boolean longer = i % 8 == 0;
                h.box(16 + i * 4, TALK_HEIGHT - (longer ? 6 : 5), 16 + i * 4, TALK_HEIGHT - 5, 130, longer ? 230 : 200);
            }
        }
        BufferedImage whole = Hud.empty(TALK_WIDTH, TALK_HEIGHT);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < TALK_WIDTH; x++) {
                whole.setRGB(x, y + (TALK_HEIGHT - height) / 2, h.image.getRGB(x, y));
            }
        }
        return whole;
    }

    /** The plate with as much room as it may have; Npc.java cuts it into its parts. */
    static BufferedImage plate(int rows) {
        Holo h = new Holo(PLATE_WIDTH, PLATE_HEAD + rows * PLATE_ROW + PLATE_FOOT, 0);
        h.glass(CUT, 15, true);
        h.corners(PLATE_FOOT);
        h.box(4, 16, PLATE_WIDTH - 5, 17, 95, 215);
        h.dense();
        return h.image;
    }

    /** Less of the world is seen through it: there is text to be read on it. */
    private void dense() {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int color = image.getRGB(x, y);
                if (color >>> 24 > 0) {
                    image.setRGB(x, y, Math.min(240, (color >>> 24) + 36) << 24 | color & 0xFFFFFF);
                }
            }
        }
    }

    // ── contract board ───────────────────────────────────────────

    private static BufferedImage board() {
        Holo h = new Holo(BOARD_WIDTH, BOARD_HEIGHT, 0);
        h.glass(CUT, 15, true);
        h.corners(16);
        h.eye(16, 9, 8, 4.4, true);
        h.text("OCULUS", 29, 6, 255, 240);
        h.box(67, 5, 67, 13, 150, 180);
        h.text("КОНТРАКТЫ", 72, 6, 205, 230);
        h.box(4, 16, BOARD_WIDTH - 5, 16, 220, 215);
        h.square(10, 21, 34, 7);
        h.text("НУЖНО", 52, 21, 170, 215);
        h.dashes(10, BOARD_WIDTH - 11, 58, 120, 180);
        h.square(15, 63, 24, 6);
        h.text("НАГРАДА", 52, 63, 170, 215);
        h.box(4, 96, BOARD_WIDTH - 5, 96, 120, 170);
        return h.image;
    }
}
