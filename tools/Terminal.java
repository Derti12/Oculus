import java.awt.image.BufferedImage;

/**
 * The steel terminal around every Oculus menu. It is bigger than the 176x222 chest window, so the
 * casing sticks out on both sides and above. All coordinates are window coordinates.
 */
final class Terminal {

    /** How far the casing sticks out on each side and above the window. */
    static final int SIDE = 15;
    static final int TOP = 12;
    static final int WIDTH = 176 + 2 * SIDE;
    static final int HEIGHT = 222 + TOP;

    /**
     * @param metal tint of the casing, or 0 for plain steel
     * @param skin  something else than steel, see {@link Soft}
     */
    record Theme(int rgb, int metal, Soft.Skin skin) {

        Theme(int rgb, int metal) {
            this(rgb, metal, null);
        }
    }

    /** Kinds of screen: E000 + theme, E100 + theme, ... in the font. The bank has another casing, see {@link Vault}. */
    enum Screen { MAIN, APP, CORE, BANK }

    private Terminal() {
    }

    /** Draws in coordinates shifted by {@code dx, dy}. */
    record Canvas(BufferedImage image, Theme theme, int dx, int dy) {

        void dot(int x, int y, int rgb) {
            image.setRGB(x + dx, y + dy, 0xFF000000 | rgb);
        }

        void box(int x0, int y0, int x1, int y1, int rgb) {
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    dot(x, y, rgb);
                }
            }
        }

        /** Casing metal of the given brightness. */
        int metal(int v) {
            if (theme.skin() != null) {
                return theme.skin().shade(v);
            }
            int grey = v << 16 | v << 8 | v;
            return theme.metal() == 0 ? grey
                    : PackGenerator.mix(grey, PackGenerator.mix(0, theme.metal(), Math.min(1, v / 130.0)), 0.6);
        }

        int screen(double glow) {
            return PackGenerator.mix(theme.skin() == null ? 0x12110E : theme.skin().glass(), theme.rgb(), glow);
        }

        /** A plate with cut corners: black outline, light from the top left. */
        void plate(int x0, int y0, int x1, int y1, int v) {
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    int cut = Math.min(x - x0, x1 - x) + Math.min(y - y0, y1 - y);
                    if (cut < 2) {
                        continue;
                    }
                    boolean outline = x == x0 || y == y0 || x == x1 || y == y1 || cut == 2;
                    boolean light = x == x0 + 1 || y == y0 + 1;
                    boolean dark = x >= x1 - 1 || y >= y1 - 2;
                    dot(x, y, outline ? 0x0C0C0D : metal(light ? v + 45 : dark ? v - 35 : v));
                }
            }
        }

        /** A hole in the casing: dark from the top left, light at the bottom right. */
        void hole(int x0, int y0, int x1, int y1, int fill) {
            box(x0, y0, x1, y1, fill);
            for (int x = x0; x <= x1; x++) {
                dot(x, y0, metal(24));
                dot(x, y1, metal(118));
            }
            for (int y = y0; y <= y1; y++) {
                dot(x0, y, metal(24));
                dot(x1, y, metal(118));
            }
        }

        void text(String text, int x, int y, int scale, int rgb) {
            for (char c : text.toCharArray()) {
                String[] rows = c == ' ' ? new String[0] : Hud.LETTERS.get(c).split("/");
                for (int r = 0; r < rows.length; r++) {
                    for (int i = 0; i < rows[r].length(); i++) {
                        if (rows[r].charAt(i) == 'x') {
                            box(x + i * scale, y + r * scale, x + i * scale + scale - 1, y + r * scale + scale - 1, rgb);
                        }
                    }
                }
                x += 6 * scale;
            }
        }
    }

    static BufferedImage window(Theme theme, Screen screen) {
        if (theme.skin() != null) {
            return Soft.window(theme, screen);
        }
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Canvas c = new Canvas(image, theme, SIDE, TOP);
        tray(c);
        c.plate(-SIDE, -TOP, 175 + SIDE, 137, 88);
        for (int y = 14; y < 58; y++) { // cooling fins on both sides
            int fin = y % 9;
            for (int x = -13; x <= -6; x++) {
                c.dot(x, y, c.metal(fin < 5 ? 88 : fin == 5 ? 128 : fin == 8 ? 52 : 104));
                c.dot(175 - x, y, c.metal(fin < 5 ? 80 : fin == 5 ? 118 : fin == 8 ? 46 : 96));
            }
        }
        for (int[] s : new int[][] {{8, -7}, {32, -9}, {128, -6}, {146, -8}, {-10, 122}, {182, 118}, {182, 74}, {-11, 88}}) {
            for (int i = 0; i < 5; i++) { // scratches
                c.dot(s[0] + i, s[1] - i / 2 + 2, c.metal(56));
                c.dot(s[0] + i, s[1] - i / 2 + 3, c.metal(122));
            }
        }
        for (int[] s : new int[][] {{-10, -7}, {185, -7}, {-10, 131}, {185, 131}}) { // screws
            c.box(s[0] - 1, s[1] - 1, s[0] + 1, s[1] + 1, c.metal(40));
            c.dot(s[0], s[1], c.metal(130));
        }
        c.text("OCULUS", 71, -8, 1, c.metal(130));
        c.text("OCULUS", 70, -9, 1, c.metal(34));

        inside(c, screen);
        foot(c);
        return image;
    }

    /** The recessed frame, the screen and the strip with buttons. */
    static void inside(Canvas c, Screen screen) {
        BufferedImage image = c.image();
        Theme theme = c.theme();
        c.box(-4, 0, 177, 108, c.metal(34));
        for (int i = 0; i < 2; i++) {
            for (int x = -4 + i; x <= 177 - i; x++) {
                c.dot(x, 108 - i, c.metal(i == 0 ? 150 : 128));
            }
            for (int y = i; y <= 108 - i; y++) {
                c.dot(-4 + i, y, c.metal(i == 0 ? 138 : 116));
            }
        }
        c.box(-1, 2, 150, 106, 0x0A0A0A);
        for (int y = 3; y <= 106; y++) {
            for (int x = 0; x <= 149; x++) {
                double edge = Math.hypot((x - 76) / 105.0, (y - 54) / 72.0);
                c.dot(x, y, c.screen(Math.max(0.09, 0.225 - 0.09 * edge) - (y % 2 == 0 ? 0 : 0.022)));
            }
        }
        for (int i = 0; i < 26; i++) { // reflection on the glass
            for (int w = 0; w < 5; w++) {
                int x = 142 - i / 2 - w;
                c.dot(x, 4 + i, PackGenerator.mix(image.getRGB(x + c.dx(), 4 + i + c.dy()) & 0xFFFFFF, theme.rgb(), 0.05));
            }
        }
        dashes(c, 2, 5, 145, 0.42);
        dashes(c, 2, 15, 145, 0.30);
        for (int y = 5; y <= 104; y++) {
            if (y % 12 < 8) {
                c.dot(2, y, c.screen(0.36));
                c.dot(147, y, c.screen(0.36));
            }
        }
        panel(c);

        switch (screen) {
            case MAIN -> {
                wave(c, 80, 0.2, 3);
                wires(c);
                cell(c, 4, 0.75);
                deck(c, 49);
            }
            case APP -> {
                for (int slot = 2; slot <= 6; slot++) {
                    cell(c, slot, 0.45);
                }
                for (int row = 2; row <= 4; row++) {
                    for (int column = 1; column <= 7; column++) {
                        cell(c, row * 9 + column, 0.33);
                    }
                }
                deck(c, 46, 48, 49, 50, 52);
            }
            case CORE -> {
                for (int row = 0; row < 5; row++) {
                    cell(c, row * 9, 0.42);
                    cell(c, row * 9 + 1, 0.42);
                    cell(c, row * 9 + 7, 0.42);
                    gauge(c, row);
                }
                deck(c, 46, 47, 48, 49, 50, 51, 52);
            }
            case BANK -> throw new IllegalArgumentException("drawn by Vault");
        }
    }

    /** Lower edge: a label under the vanilla "Inventory" caption, a disk slot, status lights. */
    private static void foot(Canvas c) {
        c.box(5, 126, 72, 135, c.metal(150));
        for (int x = 5; x <= 72; x++) {
            c.dot(x, 126, c.metal(176));
            c.dot(x, 135, c.metal(108));
        }
        c.hole(82, 127, 146, 133, c.metal(52));
        c.box(85, 129, 143, 130, 0x0B0B0C);
        for (int i = 0; i < 3; i++) {
            c.box(152 + i * 7, 129, 154 + i * 7, 131, c.metal(26));
            c.dot(153 + i * 7, 130, i == 0 ? c.theme().rgb() : c.metal(140));
        }
    }

    /** The pull-out part with the player's own inventory. */
    static void tray(Canvas c) {
        c.box(0, 134, 175, 221, 0x0C0C0D);
        c.box(1, 134, 174, 220, c.metal(74));
        for (int y = 134; y <= 219; y++) {
            c.dot(1, y, c.metal(116));
            c.dot(2, y, c.metal(92));
            c.dot(173, y, c.metal(44));
            c.dot(174, y, c.metal(36));
        }
        c.box(2, 218, 174, 220, c.metal(42));
        c.box(1, 138, 174, 138, c.metal(30));
        sockets(c);
    }

    static void sockets(Canvas c) {
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 9; column++) {
                int x = 7 + column * 18;
                int y = row == 3 ? 197 : 139 + row * 18;
                c.hole(x, y, x + 17, y + 17, c.metal(row == 3 ? 66 : 60));
                if (row < 3) { // a connector in every socket
                    c.box(x + 6, y + 4, x + 11, y + 6, c.metal(50));
                    c.box(x + 4, y + 7, x + 13, y + 12, c.metal(50));
                    c.box(x + 6, y + 9, x + 7, y + 10, c.metal(40));
                    c.box(x + 10, y + 9, x + 11, y + 10, c.metal(40));
                    c.box(x + 4, y + 13, x + 13, y + 13, c.metal(72));
                }
            }
        }
    }

    /** The strip on the right: grille, lights and three real buttons (slots 26, 35, 44). */
    private static void panel(Canvas c) {
        c.box(150, 2, 171, 106, c.metal(58));
        for (int y = 2; y <= 106; y++) {
            c.dot(150, y, c.metal(22));
            c.dot(171, y, c.metal(86));
        }
        for (int y = 7; y <= 31; y += 4) {
            c.box(154, y, 166, y, c.metal(26));
            c.box(154, y + 1, 166, y + 1, c.metal(84));
        }
        int[] lights = {0x4BE38A, 0x4BE38A, -1, 0xFF5468};
        for (int i = 0; i < 4; i++) {
            int x = 155 + i % 2 * 8;
            int y = 38 + i / 2 * 7;
            c.box(x - 1, y - 1, x + 3, y + 3, c.metal(26));
            c.box(x, y, x + 2, y + 2, lights[i] < 0 ? c.metal(84) : PackGenerator.mix(0x101010, lights[i], 0.75));
            if (lights[i] >= 0) {
                c.dot(x, y, PackGenerator.mix(lights[i], 0xFFFFFF, 0.6));
            }
        }
        for (int slot : new int[] {26, 35, 44}) {
            key(c, slot, 124);
        }
    }

    static void key(Canvas c, int slot, int v) {
        int x0 = 7 + slot % 9 * 18;
        int y0 = 17 + slot / 9 * 18;
        for (int y = 0; y < 18; y++) {
            for (int x = 0; x < 18; x++) {
                int cut = Math.min(x, 17 - x) + Math.min(y, 17 - y);
                if (cut < 3) {
                    continue;
                }
                boolean gap = x == 0 || y == 0 || x == 17 || y == 17 || cut == 3;
                boolean light = x == 1 || y == 1 || cut == 4 && x + y < 17;
                boolean dark = x == 16 || y >= 15 || cut == 4;
                c.dot(x0 + x, y0 + y, gap ? 0x101011 : c.metal(light ? v + 50 : dark ? v - 48 : v));
            }
        }
    }

    /** Buttons below the screen. */
    private static void deck(Canvas c, int... slots) {
        for (int slot : slots) {
            key(c, slot, 96);
        }
    }

    /** A dashed frame around a slot. */
    private static void cell(Canvas c, int slot, double strength) {
        int x = 7 + slot % 9 * 18;
        int y = 17 + slot / 9 * 18;
        c.box(x + 1, y + 1, x + 16, y + 16, c.screen(0.11));
        for (int i = 1; i < 17; i++) {
            boolean middle = i >= 7 && i <= 10;
            if (i <= 4 || i >= 13 || middle) {
                int color = c.screen(middle ? strength * 0.7 : strength);
                c.dot(x + i, y + 1, color);
                c.dot(x + i, y + 16, color);
                c.dot(x + 1, y + i, color);
                c.dot(x + 16, y + i, color);
            }
        }
    }

    /** Tiles 20, 22, 24 and 38, 40, 42 hang on wires that start at the status eye. */
    private static void wires(Canvas c) {
        int[] columns = {52, 88, 124};
        c.box(87, 35, 88, 43, c.screen(0.5));
        c.box(columns[0] - 1, 43, columns[2], 44, c.screen(0.5));
        for (int x : columns) {
            c.box(x - 1, 45, x, 52, c.screen(0.5));
            c.box(x - 1, 71, x, 88, c.screen(0.36));
            c.box(x - 2, 42, x + 1, 45, c.screen(0.78));
            c.box(x - 1, 43, x, 44, c.screen(0.2));
            c.box(x - 2, 78, x + 1, 81, c.screen(0.55));
            c.box(x - 1, 79, x, 80, c.screen(0.12));
        }
    }

    /** Unlit divisions over slots 2-6 of a row; the lit ones are items. */
    private static void gauge(Canvas c, int row) {
        int y = 17 + row * 18;
        c.box(43, y + 1, 132, y + 16, c.screen(0.11));
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < 4; i++) {
                for (int edge : new int[] {y + 1, y + 16}) {
                    c.dot(side == 0 ? 43 + i : 132 - i, edge, c.screen(0.42));
                }
                c.dot(side == 0 ? 43 : 132, y + 1 + i, c.screen(0.42));
                c.dot(side == 0 ? 43 : 132, y + 16 - i, c.screen(0.42));
            }
        }
        for (int i = 0; i < 15; i++) {
            c.box(45 + i * 6, y + 4, 47 + i * 6, y + 13, c.screen(0.05));
        }
    }

    private static void dashes(Canvas c, int x0, int y, int length, double glow) {
        for (int i = 0; i < length; i++) {
            if (i % 12 < 8) {
                c.dot(x0 + i, y, c.screen(glow));
            }
        }
    }

    /** A cardiogram across the screen. */
    private static void wave(Canvas c, int y, double glow, int height) {
        int[] beat = {0, 0, -1, 0, 1, -height, height, 1, 0, 0, -1, -1};
        int before = y;
        for (int x = 8; x <= 143; x++) {
            int phase = x % 34 - 18;
            int now = phase < 0 || phase >= beat.length ? y : y + beat[phase];
            for (int fill = Math.min(before, now); fill <= Math.max(before, now); fill++) {
                c.dot(x, fill, c.screen(glow));
            }
            before = now;
        }
    }
}
