import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * The {@code oculus:bank} font: a carved panel that covers the whole glass of the terminal in bank
 * menus, the caption on its tab, the big numbers of the balance and the sockets of the buttons. The
 * casing around it stays the terminal's. Sizes and code points are repeated in BankPanel.java.
 */
final class Bank {

    /** The panel covers the glass. */
    static final int LEFT = Vault.GLASS_LEFT;
    static final int TOP = Vault.GLASS_TOP;
    static final int WIDTH = Vault.GLASS_RIGHT - LEFT + 1;
    static final int HEIGHT = Vault.GLASS_BOTTOM - TOP + 1;
    /** The big plate between the two coin tubes; slots of columns 0-6 are on it. */
    private static final int PLATE_LEFT = 5;
    private static final int PLATE_RIGHT = 134;
    static final int CENTER = 69;
    static final int CAPTION_TOP = -5;
    static final int DIGITS_TOP = 17;
    static final String CAPTION = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ";
    static final int DIGIT = 11;
    static final int CURRENCY = 16;

    /** Drawn dot by dot at their real size: scaled up letters looked like a heap of squares. */
    private static final String[] DIGITS = {
            "..xxxxxx../.xxxxxxxx./xxx....xxx/xx......xx/xx......xx/xx......xx/xx......xx/xx......xx/xx......xx/xx......xx/xx......xx/xxx....xxx/.xxxxxxxx./..xxxxxx..",
            "....xxx.../...xxxx.../..xxxxx.../..xx.xx.../.....xx.../.....xx.../.....xx.../.....xx.../.....xx.../.....xx.../.....xx.../.....xx.../..xxxxxxxx/..xxxxxxxx",
            "..xxxxxx../.xxxxxxxx./xxx....xxx/xx......xx/........xx/.......xxx/......xxx./.....xxx../....xxx.../...xxx..../..xxx...../.xxx....../xxxxxxxxxx/xxxxxxxxxx",
            "..xxxxxx../.xxxxxxxx./xxx....xxx/xx......xx/........xx/.......xxx/...xxxxxx./...xxxxxx./.......xxx/........xx/xx......xx/xxx....xxx/.xxxxxxxx./..xxxxxx..",
            "......xxx./.....xxxx./....xxxxx./...xxx.xx./..xxx..xx./.xxx...xx./xxx....xx./xx.....xx./xxxxxxxxxx/xxxxxxxxxx/.......xx./.......xx./.......xx./.......xx.",
            "xxxxxxxxxx/xxxxxxxxxx/xx......../xx......../xx......../xxxxxxxx../xxxxxxxxx./.......xxx/........xx/........xx/xx......xx/xxx....xxx/.xxxxxxxx./..xxxxxx..",
            "...xxxxxx./..xxxxxxx./.xxx....../xxx......./xx......../xx.xxxxx../xxxxxxxxx./xxx....xxx/xx......xx/xx......xx/xx......xx/xxx....xxx/.xxxxxxxx./..xxxxxx..",
            "xxxxxxxxxx/xxxxxxxxxx/........xx/.......xxx/.......xx./......xxx./......xx../.....xxx../.....xx.../....xxx.../....xx..../...xxx..../...xx...../...xx.....",
            "..xxxxxx../.xxxxxxxx./xxx....xxx/xx......xx/xx......xx/xxx....xxx/.xxxxxxxx./.xxxxxxxx./xxx....xxx/xx......xx/xx......xx/xxx....xxx/.xxxxxxxx./..xxxxxx..",
            "..xxxxxx../.xxxxxxxx./xxx....xxx/xx......xx/xx......xx/xx......xx/xxx....xxx/.xxxxxxxxx/..xxxxx.xx/........xx/.......xxx/......xxx./.xxxxxxx../.xxxxxx..."};
    private static final String AR = "-/-/-/-/..xxx...xxxxxx./.xxxxx..xxxxxxx/xx...xx.xx...xx/xx...xx.xx...xx/xx...xx.xxxxxxx/xxxxxxx.xxxxxx./xxxxxxx.xx...../xx...xx.xx...../xx...xx.xx...../xx...xx.xx.....";

    /** Colors from the darkest to the lightest. */
    record Metal(int deep, int screen, int cell, int shadow, int body, int light, int bright) {
    }

    static final Metal COPPER = new Metal(0x241012, 0x431F1B, 0x572F28, 0x643A2E, 0x8A5A3C, 0xC98F66, 0xECC08F);
    static final Metal MALACHITE = new Metal(0x0C1A16, 0x15302A, 0x20463A, 0x2A5546, 0x4E7F62, 0x8CBF8E, 0xD0EDB4);

    /** What is on the panel. Order = E000 + n. */
    enum Panel {
        ACCOUNT(COPPER, false), LIST(COPPER, true), TREASURY(MALACHITE, false), TREASURY_LIST(MALACHITE, true);

        final Metal metal;
        final boolean list;

        Panel(Metal metal, boolean list) {
            this.metal = metal;
            this.list = list;
        }
    }

    private Bank() {
    }

    static void write() throws IOException {
        StringBuilder font = new StringBuilder("{\n  \"providers\": [\n    { \"type\": \"space\", \"advances\": { \" \": 6");
        Hud.shifts(font);
        font.append(" } }");
        for (Panel panel : Panel.values()) {
            BufferedImage image = panel(panel);
            Hud.keepWidth(image, WIDTH - 1);
            glyph(font, panel.name().toLowerCase(), image, TOP, Hud.range(0xE000 + panel.ordinal(), 1));
        }
        glyph(font, "fine", socket(null, false), 107, Hud.range(0xE008, 1));
        glyph(font, "officer", socket(COPPER, false), 107, Hud.range(0xE009, 1));
        for (int i = 0; i < 2; i++) {
            Metal metal = i == 0 ? COPPER : MALACHITE;
            String suffix = i == 0 ? "_copper" : "_malachite";
            glyph(font, "socket" + suffix, socket(metal, false), 53, Hud.range(0xE010 + i * 2, 1));
            glyph(font, "socket_wired" + suffix, socket(metal, true), 71, Hud.range(0xE011 + i * 2, 1));
            for (int button = 0; button < 4; button++) {
                glyph(font, "wire" + button + suffix, wire(metal, button), WIRE_TOP, Hud.range(0xE014 + i * 4 + button, 1));
            }
        }
        BufferedImage caption = Hud.empty(CAPTION.length() * 5, 19); // empty rows keep ascent <= height
        for (int i = 0; i < CAPTION.length(); i++) {
            Hud.mask(caption, i * 5, Hud.LETTERS.get(CAPTION.charAt(i)), 5);
        }
        glyph(font, "caption", caption, CAPTION_TOP, CAPTION);
        glyph(font, "digits", digits(), DIGITS_TOP, Hud.range(0xE100, DIGITS.length));
        glyph(font, "currency", currency(), DIGITS_TOP, Hud.range(0xE10A, 1));
        Office.glyphs(font);
        PackGenerator.write("assets/oculus/font/bank.json", font.append("\n  ]\n}\n").toString());
    }

    /** @param top window row of the glyph's first pixel; the text baseline of a title is row 13 */
    static void glyph(StringBuilder font, String name, BufferedImage image, int top, String chars) throws IOException {
        PackGenerator.image("assets/oculus/textures/bank/" + name + ".png", image);
        font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:bank/").append(name).append(".png\", \"height\": ")
                .append(image.getHeight()).append(", \"ascent\": ").append(13 - top).append(", \"chars\": [\"");
        for (char c : chars.toCharArray()) {
            font.append(Hud.code(c));
        }
        font.append("\"] }");
    }

    // ── numbers ──────────────────────────────────────────────────

    static BufferedImage digits() {
        BufferedImage image = Hud.empty(DIGITS.length * DIGIT, 15);
        for (int i = 0; i < DIGITS.length; i++) {
            embossed(image, i * DIGIT, DIGITS[i]);
            Hud.keepWidth(image, i * DIGIT + DIGIT - 1);
        }
        return image;
    }

    static BufferedImage currency() {
        BufferedImage image = Hud.empty(CURRENCY, 15);
        embossed(image, 0, AR);
        Hud.keepWidth(image, CURRENCY - 1);
        return image;
    }

    /** One even face and one dark shadow, nothing inside the strokes. */
    private static void embossed(BufferedImage image, int x0, String drawing) {
        String[] rows = drawing.split("/");
        for (int pass = 0; pass < 2; pass++) {
            for (int y = 0; y < rows.length; y++) {
                for (int x = 0; x < rows[y].length(); x++) {
                    if (rows[y].charAt(x) == 'x') {
                        int v = pass == 0 ? 42 : 255 - y * 2;
                        image.setRGB(x0 + x + 1 - pass, y + 1 - pass, 0xFF000000 | v << 16 | v << 8 | v);
                    }
                }
            }
        }
    }

    // ── panel ────────────────────────────────────────────────────

    static BufferedImage panel(Panel panel) {
        BufferedImage image = Hud.empty(WIDTH, HEIGHT);
        Metal m = panel.metal;
        Terminal.Canvas c = new Terminal.Canvas(image, new Terminal.Theme(0xFFFFFF, 0), -LEFT, -TOP);
        for (int y = TOP; y < TOP + HEIGHT; y++) {
            c.box(LEFT, y, LEFT + WIDTH - 1, y, y % 2 == 0 ? m.deep() : PackGenerator.mix(m.deep(), 0, 0.25));
        }
        frame(c, m);
        tab(c, m);
        if (m == MALACHITE) {
            column(c, m, 0);
            column(c, m, 145);
        } else {
            coins(c, m, 0, 11);
            coins(c, m, 145, 8);
        }
        String text = m == MALACHITE ? "В КАЗНЕ" : "НА СЧЕТЕ";
        c.text(text, CENTER - (text.length() * 6 - 1) / 2, 7, 1, m.body());
        if (panel.list) {
            for (int row = 1; row <= 4; row++) {
                for (int column = 0; column <= 6; column++) {
                    small(c, m, 8 + column * 18, 18 + row * 18);
                }
            }
            c.box(9, 109, 130, 122, m.screen());
            c.box(9, 109, 130, 109, m.shadow());
            c.box(9, 122, 130, 122, m.light());
        } else {
            channel(c, m, 68, 35, 71, WIRE - 1); // where the wires of the buttons start
            ornament(c, m, 7, 126, 107);
        }
        return image;
    }

    /** An engraved line with a jewel in the last row. */
    private static void ornament(Terminal.Canvas c, Metal m, int x0, int width, int y0) {
        int right = x0 + width - 1;
        for (int i = 0; i < 3; i++) {
            c.box(x0 + 7, y0 + 7 + i, right - 7, y0 + 7 + i, i == 0 ? m.shadow() : i == 1 ? m.deep() : m.light());
        }
        for (int y = -5; y <= 5; y++) {
            for (int x = -9; x <= 9; x++) {
                int d = Math.abs(x) + 2 * Math.abs(y);
                if (d <= 10) {
                    c.dot(x0 + width / 2 + x, y0 + 8 + y, d > 8 ? m.deep() : d > 6 ? m.light() : y < 0 ? 0x8FEFEF : 0x3FB3C4);
                }
            }
        }
        for (int x : new int[] {x0 + 5, right - 5}) {
            c.box(x - 1, y0 + 7, x + 1, y0 + 9, m.light());
            c.dot(x, y0 + 8, m.bright());
        }
    }

    /** An engraved line, 4 pixels thick, along the longer side. */
    private static void channel(Terminal.Canvas c, Metal m, int x0, int y0, int x1, int y1) {
        boolean vertical = x1 - x0 == 3;
        for (int i = 0; i < 4; i++) {
            int color = i == 0 ? m.shadow() : i == 3 ? m.light() : m.deep();
            if (vertical) {
                c.box(x0 + i, y0, x0 + i, y1, color);
            } else {
                c.box(x0, y0 + i, x1, y0 + i, color);
            }
        }
    }

    /** A small stone where wires meet; {@code x, y} is its upper left middle pixel. */
    private static void stone(Terminal.Canvas c, Metal m, int x, int y) {
        for (int dy = -3; dy <= 4; dy++) {
            for (int dx = -3; dx <= 4; dx++) {
                int d = Math.max(dx - 1, -dx) + Math.max(dy - 1, -dy);
                if (d <= 3) {
                    c.dot(x + dx, y + dy, d == 3 ? m.deep() : d == 2 ? m.light() : dy < 1 ? 0x8FEFEF : 0x3FB3C4);
                }
            }
        }
    }

    /** The big plate, y 2..124, with a sunken header on top. */
    private static void frame(Terminal.Canvas c, Metal m) {
        for (int y = 2; y <= 124; y++) {
            for (int x = PLATE_LEFT; x <= PLATE_RIGHT; x++) {
                int side = Math.min(x - PLATE_LEFT, PLATE_RIGHT - x);
                int top = y - 2;
                int bottom = 124 - y;
                int cut = side + Math.min(top, bottom);
                if (cut < 2) {
                    continue;
                }
                boolean edge = side == 0 || top == 0 || bottom == 0 || cut == 2;
                boolean lit = x == PLATE_LEFT || top == 0;
                int face = PackGenerator.mix(m.body(), m.shadow(), 0.25 + 0.5 * (y - 34) / 90.0 + (y % 3 == 0 ? 0.06 : 0));
                c.dot(x, y, edge ? lit || cut == 2 ? m.bright() : m.light() : face);
            }
        }
        for (int y = 5; y <= 32; y++) {
            for (int x = 9; x <= 130; x++) {
                boolean dark = x == 9 || y == 5;
                boolean lit = x == 130 || y == 32;
                c.dot(x, y, dark ? m.deep() : lit ? m.light() : y % 2 == 0 ? PackGenerator.mix(m.screen(), 0, 0.06) : m.screen());
            }
        }
        for (int[] s : new int[][] {{12, 8}, {128, 8}, {12, 29}, {128, 29}}) { // rivets of the header
            c.box(s[0] - 1, s[1] - 1, s[0], s[1], m.body());
            c.dot(s[0] - 1, s[1] - 1, m.light());
        }
        c.box(7, 34, 132, 34, m.deep());
    }

    private static void tab(Terminal.Canvas c, Metal m) {
        for (int y = -7; y <= 4; y++) {
            int half = Math.min(50, 42 + (y + 7));
            for (int x = CENTER - half; x <= CENTER + half; x++) {
                boolean edge = x == CENTER - half || x == CENTER + half;
                c.dot(x, y, y == -7 || edge ? m.deep() : y == -6 ? m.bright() : y == 4 ? m.shadow() : m.light());
            }
        }
    }

    /** A glass tube with coins beside the plate. */
    private static void coins(Terminal.Canvas c, Metal m, int dx, int count) {
        for (int y = -5; y <= 121; y++) {
            boolean cap = y < 1 || y > 115;
            c.box(dx - 9, y, dx + 3, y, cap ? m.body() : 0x14090A);
            c.dot(dx - 9, y, cap ? m.bright() : m.light());
            c.dot(dx + 3, y, m.shadow());
        }
        c.box(dx - 9, -5, dx + 3, -5, m.bright());
        c.box(dx - 9, 0, dx + 3, 0, m.shadow());
        c.box(dx - 9, 116, dx + 3, 116, m.bright());
        c.box(dx - 9, 121, dx + 3, 121, m.shadow());
        for (int i = 0; i < count; i++) {
            int y = 110 - i * 6;
            int shift = dx + (i % 4 == 1 ? 1 : i % 4 == 3 ? -1 : 0);
            c.box(-6 + shift, y, 0 + shift, y, 0xF7D77C);
            c.box(-6 + shift, y + 1, 0 + shift, y + 3, 0xD9A03C);
            c.box(-6 + shift, y + 4, 0 + shift, y + 4, 0x8A5A24);
            c.box(-4 + shift, y + 2, -2 + shift, y + 2, 0x3FB3C4);
        }
        for (int y = 3; y <= 113; y++) { // the shine of the glass
            c.dot(dx - 7, y, PackGenerator.mix(c.image().getRGB(dx - 7 - LEFT, y - TOP) & 0xFFFFFF, 0xFFFFFF, 0.28));
        }
    }

    /** A pillar beside the plate of the treasury. */
    private static void column(Terminal.Canvas c, Metal m, int dx) {
        for (int y = -5; y <= 121; y++) {
            int cap = Math.min(y + 5, 121 - y);
            for (int x = -9; x <= 3; x++) {
                int i = x + 9;
                if (cap > 5 && (i < 1 || i > 11)) {
                    continue;
                }
                int flute = (i - 1) % 4;
                c.dot(dx + x, y, cap == 0 || cap == 3 ? m.bright() : cap <= 5 ? m.body()
                        : flute == 0 ? m.light() : flute == 3 ? m.shadow() : m.body());
            }
        }
    }

    /** First row of the glyphs with the wires between the header and the upper buttons. */
    static final int WIRE_TOP = 38;
    /** First row of the wire itself. */
    private static final int WIRE = 41;

    /**
     * The socket of a one slot button, a pixel wider than the icon on every side.
     *
     * @param m     metal, or null for the red socket of an unpaid fine
     * @param wired with the wire from the button two rows above it
     */
    static BufferedImage socket(Metal m, boolean wired) {
        int top = wired ? 18 : 0;
        BufferedImage image = Hud.empty(18, top + 18);
        Terminal.Canvas c = new Terminal.Canvas(image, new Terminal.Theme(0xFFFFFF, 0), 0, top);
        if (wired) {
            channel(c, m, 7, -18, 10, -1);
            stone(c, m, 8, -10);
        }
        for (int y = 0; y < 18; y++) {
            for (int x = 0; x < 18; x++) {
                int cut = Math.min(x, 17 - x) + Math.min(y, 17 - y);
                if (cut < 2) {
                    continue;
                }
                boolean rim = x == 0 || y == 0 || x == 17 || y == 17 || cut == 2;
                boolean upper = x + y < 17;
                boolean inner = (x == 1 || y == 1) && upper;
                if (m == null) {
                    c.dot(x, y, rim ? upper ? 0xF07A85 : 0xE0525F : inner ? 0x2A0A0E : (x + y) % 6 < 3 ? 0x5C1D25 : 0x4C161D);
                } else {
                    int fill = PackGenerator.mix(m.cell(), m.screen(), y % 2 == 0 ? 0.15 : 0.35);
                    c.dot(x, y, rim ? upper ? m.shadow() : m.bright() : inner ? m.deep() : fill);
                }
            }
        }
        Hud.keepWidth(image, 17);
        return image;
    }

    /** The wire from below the header to a button of the upper row (0-3). It covers the whole row of slots. */
    static BufferedImage wire(Metal m, int button) {
        BufferedImage image = Hud.empty(126, 53 - WIRE_TOP);
        Terminal.Canvas c = new Terminal.Canvas(image, new Terminal.Theme(0xFFFFFF, 0), -7, -WIRE_TOP);
        int x = 15 + button * 36;
        channel(c, m, Math.min(x, 68), WIRE, Math.max(x + 1, 71), WIRE + 3);
        c.box(69, WIRE, 70, WIRE, m.deep());
        channel(c, m, x - 1, WIRE + 4, x + 2, 52);
        stone(c, m, x, WIRE + 1);
        Hud.keepWidth(image, 125);
        return image;
    }

    private static void small(Terminal.Canvas c, Metal m, int x0, int y0) {
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int cut = Math.min(x, 15 - x) + Math.min(y, 15 - y);
                if (cut < 2) {
                    continue;
                }
                c.dot(x0 + x, y0 + y, y == 0 || x == 0 || cut == 2 && x + y < 15 ? m.deep()
                        : y == 15 || x == 15 ? m.light() : m.cell());
            }
        }
    }
}
