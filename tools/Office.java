import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * The bank for players without an implant: an ordinary office with an awning, a sign, a board with the
 * balance and shelves with money, nothing of the terminal. As big as {@link Vault} and with the slots of
 * {@link Bank}, but the panel is part of the background. Drawn in the look of {@link Sketch}.
 */
final class Office {

    /** E400 + n in the font of the windows, in the order of {@link Bank.Panel}. */
    static final int BACKGROUNDS = 0xE400;
    /** E020 + n in the font of the bank, repeated in BankPanel.java. */
    private static final int SOCKETS = 0xE020;

    static final int GOLD_INK = 0xFFD98A;
    static final int BLUE_INK = 0xBFE6FF;
    static final int SIGN_INK = 0x6B2410;
    static final int TREASURY_SIGN_INK = 0x14304F;

    /** @param awning the colored stripes; the others are cream */
    private record Look(int awning, int wood, int paper, int board, int sign, int button) {
    }

    private static final Look ACCOUNT = new Look(Sketch.RED, Sketch.WOOD, Sketch.PAPER, 0x23604A, Sketch.GOLD, 0xF0CC92);
    private static final Look TREASURY = new Look(Sketch.BLUE, 0x7E86A0, 0xE4ECF7, 0x274A86, 0x9FD4FF, 0xB9CBE6);

    private Office() {
    }

    private static Look look(Bank.Panel panel) {
        return panel.metal == Bank.MALACHITE ? TREASURY : ACCOUNT;
    }

    /** The buttons, for the font of the bank. */
    static void glyphs(StringBuilder font) throws IOException {
        for (int i = 0; i < 2; i++) {
            BufferedImage socket = socket((i == 0 ? ACCOUNT : TREASURY).button());
            String name = i == 0 ? "office_account" : "office_treasury";
            Bank.glyph(font, name, socket, 53, Hud.range(SOCKETS + i * 2, 1));
            Bank.glyph(font, name + "_low", socket, 89, Hud.range(SOCKETS + 1 + i * 2, 1));
        }
        Bank.glyph(font, "office_fine", socket(0xFF8C80), 107, Hud.range(SOCKETS + 4, 1));
        Bank.glyph(font, "office_officer", socket(ACCOUNT.button()), 107, Hud.range(SOCKETS + 5, 1));
    }

    static BufferedImage window(Bank.Panel panel) {
        Look look = look(panel);
        BufferedImage image = new BufferedImage(Vault.WIDTH, Vault.HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Terminal.Canvas c = new Terminal.Canvas(image, new Terminal.Theme(0xFFFFFF, 0), Vault.SIDE, Vault.TOP);
        tray(c, look);
        block(c, -20, -14, 195, 137, 3, look.wood());
        planks(c, look.wood(), -17, -11, 192, 132);
        page(c, look);
        shelves(c, look, panel);
        board(c, look, panel.list ? 35 : 39); // the list starts right below it
        if (panel.list) {
            for (int row = 1; row <= 4; row++) {
                for (int column = 0; column <= 6; column++) {
                    well(c, 8 + column * 18, 18 + row * 18, 16, 16, look.paper(), 0.55);
                }
            }
            well(c, 7, 108, 126, 16, look.paper(), 0.4);
        } else {
            for (int y : new int[] {46, 80}) { // ruled lines between the rows of buttons
                for (int x = 2; x <= 137; x++) {
                    if (x % 6 < 4) {
                        c.dot(x, y, Sketch.shade(look.paper(), 0.7));
                    }
                }
            }
        }
        awning(c, look);
        block(c, Bank.CENTER - 48, -9, Bank.CENTER + 48, 6, 3, look.sign());
        // A light label under the vanilla "Inventory" caption.
        block(c, 4, 125, 76, 137, 1, look.paper());
        // The only button of the strip: the way out.
        BufferedImage exit = socket(look.board());
        image.createGraphics().drawImage(exit, Vault.SIDE + 151, Vault.TOP + 107, null);
        String text = look == TREASURY ? "В КАЗНЕ" : "НА СЧЕТЕ";
        c.text(text, Bank.CENTER - (text.length() * 6 - 1) / 2, 9, 1, Sketch.shade(look.board(), -1.4));
        return image;
    }

    // ── parts ────────────────────────────────────────────────────

    /** A slab with round corners: outline, bright rim, thick lower edge. */
    private static void block(Terminal.Canvas c, int x0, int y0, int x1, int y1, int round, int rgb) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                int left = x - x0;
                int right = x1 - x;
                int top = y - y0;
                int bottom = y1 - y;
                int cut = Math.min(left, right) + Math.min(top, bottom) - round;
                if (cut < 0) {
                    continue;
                }
                boolean outline = left == 0 || right == 0 || top == 0 || bottom == 0 || cut == 0;
                double tone = outline ? 3 : bottom <= 2 ? 1.9 : left == 1 || top == 1 || cut == 1 && top < bottom ? -1
                        : right == 1 || bottom == 3 ? 1.3 : (top == 2 || left == 2) && top < y1 - y0 - 5 ? -1.9 : 0;
                c.dot(x, y, Sketch.shade(rgb, tone));
            }
        }
    }

    private static void planks(Terminal.Canvas c, int wood, int x0, int y0, int x1, int y1) {
        for (int y = y0; y <= y1; y++) {
            int row = y - y0;
            for (int x = x0; x <= x1; x++) {
                int seam = (x + row / 12 * 47) % 90;
                boolean grain = (x * 7 + row / 12 * 31) % 41 < 9 && row % 12 == 4 || (x * 5 + row / 12 * 17) % 53 < 12 && row % 12 == 8;
                double tone = row % 12 == 11 ? 1.9 : row % 12 == 0 ? -0.6 : seam == 0 ? 1.7 : grain ? 0.7 : 0.25;
                c.dot(x, y, Sketch.shade(wood, tone));
            }
        }
    }

    /** Something sunken: dark from the top left, light at the bottom right. */
    private static void well(Terminal.Canvas c, int x0, int y0, int width, int height, int rgb, double tone) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (Math.min(x, width - 1 - x) + Math.min(y, height - 1 - y) < 1) {
                    continue;
                }
                double t = x == 0 || y == 0 ? 1.5 : y == height - 1 || x == width - 1 ? -1.5 : y == 1 ? tone + 0.35 : tone;
                c.dot(x0 + x, y0 + y, Sketch.shade(rgb, t));
            }
        }
    }

    private static void page(Terminal.Canvas c, Look look) {
        c.box(-12, -8, 148, 125, Sketch.shade(look.wood(), 3));
        for (int y = -7; y <= 124; y++) {
            for (int x = -11; x <= 147; x++) {
                boolean light = x == -11 || y == -7;
                boolean dark = x == 147 || y >= 123;
                c.dot(x, y, Sketch.shade(look.paper(), light ? -1.5 : dark ? 1.2 : 0.12));
            }
        }
        for (int y = -4; y <= 120; y++) { // margin lines of a ledger
            c.dot(-1, y, Sketch.shade(look.awning(), -1.2));
            c.dot(140, y, Sketch.shade(look.awning(), -1.2));
        }
        for (int y = 14; y <= 116; y += 17) { // holes for the binding
            for (int x : new int[] {-7, 143}) {
                c.box(x, y, x + 2, y + 2, Sketch.shade(look.wood(), 2.4));
                c.dot(x + 2, y + 2, Sketch.shade(look.paper(), -1.5));
            }
        }
    }

    /** The board with the number, in a wooden frame. */
    private static void board(Terminal.Canvas c, Look look, int bottom) {
        int end = Math.min(34, bottom - 3);
        block(c, 5, 1, 134, bottom, 2, look.wood());
        c.box(8, 4, 131, end, Sketch.shade(look.board(), 2.6));
        for (int y = 5; y < end; y++) {
            for (int x = 9; x <= 130; x++) {
                boolean smear = (x + y * 2) % 37 < 5 && x > 88 || (x + y * 2) % 53 < 3 && x < 40;
                c.dot(x, y, Sketch.shade(look.board(), y == 5 || x == 9 ? 1.5 : smear ? 0.45 : 0.75));
            }
        }
    }

    /** Striped cloth over the whole width, with a scalloped edge. */
    private static void awning(Terminal.Canvas c, Look look) {
        int left = -Vault.SIDE;
        int width = Vault.WIDTH;
        int stripe = 16;
        for (int x = 0; x < width; x++) {
            int in = x % stripe;
            double arc = Math.sqrt(Math.max(0, 1 - Math.pow((in - 7.5) / 8.0, 2)));
            int end = -13 + (int) Math.round(arc * 6);
            int rgb = x / stripe % 2 == 0 ? look.awning() : 0xFFF3DC;
            for (int y = -Vault.TOP; y <= end; y++) {
                int top = y + Vault.TOP;
                if (Math.min(x, width - 1 - x) + top < 3) {
                    continue;
                }
                boolean outline = top == 0 || x == 0 || x == width - 1 || y == end || Math.min(x, width - 1 - x) + top == 3;
                double tone = outline ? 3 : top == 1 ? -1.2 : top == 2 ? -1.9 : y >= end - 2 ? 1.8 : y >= -15 ? 0.9
                        : in == 0 ? -1 : in == 15 ? 1.2 : 0;
                c.dot(left + x, y, Sketch.shade(rgb, tone));
            }
            for (int y = end + 1; y <= end + 2; y++) { // its shadow
                if (x > 4 && x < width - 5) {
                    c.dot(left + x, y, PackGenerator.mix(c.image().getRGB(x, y + Vault.TOP) & 0xFFFFFF, 0x2A1020, 0.4));
                }
            }
        }
    }

    /** Three shelves beside the page. Nothing here looks like a button. */
    private static void shelves(Terminal.Canvas c, Look look, Bank.Panel panel) {
        int back = Sketch.shade(look.wood(), 2.3);
        c.box(151, -8, 190, 104, Sketch.shade(look.wood(), 3));
        c.box(152, -7, 189, 103, back);
        BufferedImage[] things = panel.metal == Bank.MALACHITE
                ? new BufferedImage[] {bars(), chest(), stacks()} : new BufferedImage[] {plant(), stacks(), bag()};
        for (int i = 0; i < 3; i++) {
            int floor = 27 + i * 37;
            c.image().createGraphics().drawImage(things[i], Vault.SIDE + 155, Vault.TOP + floor - 30, null);
            block(c, 150, floor - 1, 191, floor + 5, 0, look.wood());
        }
    }

    private static BufferedImage picture(Sketch sketch) {
        return sketch.layers()[1]; // only colors of their own
    }

    private static BufferedImage plant() {
        return picture(Sketch.fine().line(15.5, 20, 15.5, 8, 2.4, Sketch.TEAL).disc(9.5, 12, 5, Sketch.GREEN).disc(21.5, 11, 5, Sketch.GREEN)
                .disc(15.5, 6.5, 5, Sketch.GREEN).poly(Sketch.ORANGE, 8, 17, 23.6, 17, 21.6, 28.4, 10, 28.4).box(7, 16, 24, 19, Sketch.ORANGE));
    }

    private static BufferedImage stacks() {
        Sketch s = Sketch.fine();
        int[] heights = {4, 6, 2};
        for (int i = 0; i < 3; i++) {
            for (int n = 0; n < heights[i]; n++) {
                int x = 2 + i * 10 + (n % 3 == 1 ? 1 : 0);
                s.plate(x, 25 - n * 4, x + 8, 28 - n * 4, 1, Sketch.GOLD);
            }
        }
        return picture(s);
    }

    private static BufferedImage bag() {
        return picture(Sketch.fine().poly(0xD9A05B, 11, 3, 20.6, 3, 18.6, 9, 13, 9)
                .part((x, y) -> y >= 9 && y <= 28 && Math.hypot((x - 15.5) / 12.0, (y - 19) / 10.6) <= 1, 0xD9A05B)
                .box(11, 8, 20, 10, Sketch.RED).poly(Sketch.CYAN, 15.5, 13, 21, 19, 15.5, 25.4, 10, 19));
    }

    private static BufferedImage bars() {
        return picture(Sketch.fine().poly(Sketch.GOLD, 10, 11, 21, 11, 23, 18.4, 8, 18.4)
                .poly(Sketch.GOLD, 4, 20, 13, 20, 15, 28.4, 2, 28.4).poly(Sketch.GOLD, 18, 20, 27, 20, 29, 28.4, 16.6, 28.4));
    }

    private static BufferedImage chest() {
        return picture(Sketch.fine().plate(3, 8, 28, 17, 2, Sketch.WOOD).box(3, 17, 28, 28, Sketch.WOOD).box(3, 16, 28, 18, Sketch.GOLD)
                .box(5, 8, 7, 28, Sketch.GOLD).box(24, 8, 26, 28, Sketch.GOLD).plate(12, 13, 19, 21, 1, Sketch.STEEL).box(15, 16, 16, 18, 0));
    }

    /** A button of one slot: a raised tile, a pixel wider than the icon on every side. */
    private static BufferedImage socket(int rgb) {
        BufferedImage image = Hud.empty(18, 18);
        Terminal.Canvas c = new Terminal.Canvas(image, new Terminal.Theme(0xFFFFFF, 0), 0, 0);
        block(c, 0, 0, 17, 17, 2, rgb);
        Hud.keepWidth(image, 17);
        return image;
    }

    /** The counter with the player's own inventory. */
    private static void tray(Terminal.Canvas c, Look look) {
        block(c, -4, 132, 179, 221, 2, look.wood());
        planks(c, look.wood(), -1, 135, 176, 217);
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 9; column++) {
                well(c, 7 + column * 18, row == 3 ? 197 : 139 + row * 18, 18, 18, look.wood(), row == 3 ? 0.9 : 1.2);
            }
        }
    }
}
