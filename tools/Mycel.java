import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The interface of the mycelium: no casing and no screen, but a dark blue body that has grown around the slots, with
 * glowing threads in it and mushrooms on its edges. As big as {@link Terminal}, so the same shifts of the font fit.
 * Also the blue mushroom and the tincture as items. All coordinates are window coordinates.
 */
final class Mycel {

    /** E500 + n in the font of the windows: the main window and a list. */
    static final int BACKGROUNDS = 0xE500;

    /** From the darkest to the light of a thread. */
    private static final int[] RAMP = {0x050818, 0x0A1030, 0x101A45, 0x17275C, 0x1F3A7C, 0x2A57A6, 0x3C82CF, 0x63B5EC, 0xA6E6FF, 0xE9FBFF};

    /** Drawings of 16x16 the vanilla way: few flat shades, a dark outline of the same color, light from the upper left. */
    private static final Map<Character, Integer> COLORS = new HashMap<>();

    static {
        colors("ohlmdst", 0x141E52, 0x8CC4FF, 0x4F8DFF, 0x2F5FDC, 0x2238A0, 0xE2FAFF, 0x9FE0F5); // a cap and its spots
        colors("gGwefk", 0x7F93CC, 0x55669F, 0xF1F3FF, 0xCBD4EF, 0x98A5CF, 0x4A5583); // under it, and the stem
        colors("ABIW", 0x5C87C4, 0x8FB4DE, 0xD5E6F7, 0xFFFFFF); // glass
        colors("KCc", 0x6E3216, 0xA0502B, 0xD98A5B); // a cork
        colors("zVvXuyxb", 0xA65A12, 0xA65A12, 0xDB8A1E, 0xF7B93A, 0xF7B93A, 0xFFE08A, 0xFFE08A, 0x4F8DFF); // gold, with something blue in it
        colors("1234", 0x0E4A55, 0x17808C, 0x2FC4C4, 0x9CF5E8);
        colors("5678", 0x3A1A66, 0x6A36B8, 0xA066F0, 0xDCC2FF);
        colors("jirqp", 0x2C3142, 0x525A70, 0x747C92, 0x9AA2B5, 0xC9CED9); // a cap that is far away
        colors("PQn9", 0xF2E6C4, 0xD6C294, 0x0A1030, 0x3C82CF);
    }

    /** After a picture the user has given: a fat cap with big spots on a leaning stem. */
    private static final String[] MUSHROOM = {
            "....ooooooo.....",
            "..oohhllllmoo...",
            ".ohsslltsslmdo..",
            ".ohsslllsslmmdo.",
            "ohhllhlllllmmsdo",
            "olllllllsslmdsdo",
            "osslhlllsslmmddo",
            "osslllllllmmdddo",
            ".olmmmmmmmddddo.",
            "..oGGkgwekGGoo..",
            "....kgwefk......",
            "...kwwefk.......",
            "..kwwwwefk......",
            "..kwwwwefk......",
            "..kewwwefk......",
            "...kkkkkk......."};

    private static final String[] TINCTURE = {
            "................",
            "............KKK.",
            "...........KcCCK",
            "..........AIcCK.",
            ".........AIIBA..",
            "......AAAIuBA...",
            "....AAIIuuvA....",
            "...AIWuuyuvBA...",
            "..AIWuyyuuuvBA..",
            "..AIuyybuuuvBA..",
            ".AIuyyuuuuvvBA..",
            ".AIuyuuuubvVBA..",
            ".ABuuuuuuvvVA...",
            "..ABvubuvvVBA...",
            "...ABBVVVBBA....",
            "....AAAAAAA....."};

    /** Under these names among the icons. */
    static final Map<String, String[]> ICONS = new LinkedHashMap<>();

    static {
        ICONS.put("mycel/mushroom", MUSHROOM);
        ICONS.put("mycel/tincture", TINCTURE);
        ICONS.put("mycel/away", Arrays.stream(MUSHROOM).map(row -> other(row, "ohlmdst", "jpqriqr")).toArray(String[]::new));
        ICONS.put("mycel/status", new String[] {
                "................",
                "...ooooo........",
                "..ohhlllooo.....",
                "..ohsslllmmo....",
                "..Gohsslllmmo...",
                "...Gohlllltmo...",
                "...eGohllssmdo..",
                "..eewGohllsmdo..",
                ".kewfgGohlmmdo..",
                ".kwwfkgGohmmdo..",
                "kewfk.1111Gdo...",
                "kwwfk1443321o...",
                "kwfk.12433321...",
                ".kk..kw143321...",
                "....kwfk1221....",
                "....kkk..11....."});
        ICONS.put("mycel/network", new String[] {
                "................",
                "..ooo...........",
                ".ohllo...666....",
                ".oslldo.67875...",
                "..Golmdo687765..",
                ".kwGosdo.567765.",
                "kwfkGoo.k5G5765.",
                "kfk..9.kwfk555..",
                ".k9..9kwfk.9....",
                "..9..99kk..9....",
                "..99..9111.9....",
                "...9991443199...",
                "....9.124332....",
                ".....kw14321....",
                "....kwfk121.....",
                "....kkk..1......"});
        ICONS.put("mycel/joined", new String[] {
                "................",
                "..x........x....",
                ".......333......",
                "......34431.....",
                ".x....344331....",
                "......1433321.x.",
                "......k1433321..",
                ".....kwf14321...",
                ".....kwfk1221...",
                "....kwfk..11....",
                "....kwfk........",
                "..kkkwfkkk......",
                ".kGGkkkkGGkk....",
                "kGgGGGGGGGGGk...",
                "kkkkkkkkkkkkk...",
                "................"});
        ICONS.put("mycel/mark", new String[] {
                ".....ooooo......",
                "...oohhlllooo...",
                "..ohlllllllmmo..",
                "..ohlnnnnnnmmo..",
                ".ohlnn3333nnmdo.",
                ".ohlnn344331mdo.",
                ".ohlnnn14321mdo.",
                ".ohlnnwf1431mdo.",
                ".oolnwfnn11nddo.",
                "..ohlnnnnnnmdo..",
                "..oolmnnnnmddo..",
                "...oolmmmmddo...",
                "....oolmmddo....",
                ".....oomddo.....",
                "......oodo......",
                ".......oo......."});
        ICONS.put("mycel/mark_own", new String[] {
                ".....zzzzz......",
                "...zzxxxxxzzz...",
                "..zxxxxxxxxXXz..",
                "..zxxnnnnnnXXz..",
                ".zxxnn3333nnXvz.",
                ".zxxnn344331Xvz.",
                ".zxxnnn14321Xvz.",
                ".zxxnnwf1431Xvz.",
                ".zzxnwfnn11nvvz.",
                "..zxxnnnnnnXvz..",
                "..zzxXnnnnXvvz..",
                "...zzxXXXXvvz...",
                "....zzxXXvvz....",
                ".....zzXvvz.....",
                "......zzvz......",
                ".......zz......."});
        ICONS.put("mycel/memory", new String[] {
                "................",
                "...ooooooooo....",
                "..odPPPPPPPPo...",
                "..odPPPPPPPPQo..",
                "..odPPoooPPPQo..",
                "..odPohlloPPQo..",
                "..odPoslldoPQo..",
                "..odPPGolmdoQo..",
                "..odPkwGosdoQo..",
                "..odkwfkGooPQo..",
                "..odkfkPPPPPQo..",
                "..odPkPPPPPPQo..",
                "..odQQQQQQQQQo..",
                "..omdddddddddo..",
                "...oooooooooo...",
                "................"});
    }

    /** What grows on the edges of the window. */
    private static final String[] SMALL = {
            "..ooo...",
            ".ohllo..",
            ".oslldo.",
            "..Golmdo",
            ".kwGosdo",
            "kwfkGoo.",
            "kefk....",
            ".kk....."};

    private static final String[] SHELF = {
            "ooo..",
            "hlmo.",
            "lsmdo",
            "Gggoo",
            "GG..."};

    /** Edges of the body; the picture ends 15 dots beside and 12 above the window. */
    private static final int LEFT = -11;
    private static final int RIGHT = 186;
    private static final int UP = -4;
    private static final int DOWN = 220;

    static {
        // A big one and two small ones on one tile.
        char[][] grid = Arrays.stream(MUSHROOM).map(String::toCharArray).toArray(char[][]::new);
        int[][] places = {{16 - SMALL[0].length(), 8}, {0, 8}};
        for (int which = 0; which < places.length; which++) {
            for (int y = 0; y < SMALL.length; y++) {
                String row = which == 1 ? new StringBuilder(other(SMALL[y], "hldmwf", "dmhlfw")).reverse().toString() : SMALL[y];
                for (int x = 0; x < row.length(); x++) {
                    if (row.charAt(x) != '.') {
                        grid[places[which][1] + y][places[which][0] + x] = row.charAt(x);
                    }
                }
            }
        }
        ICONS.put("mycel/covered", Arrays.stream(grid).map(String::new).toArray(String[]::new));
    }

    private final BufferedImage image;
    private final int side;
    private final int top;
    private final Random random;

    private Mycel(int seed) {
        this(seed, Terminal.SIDE, Terminal.TOP, Terminal.WIDTH, Terminal.HEIGHT);
    }

    private Mycel(int seed, int side, int top, int width, int height) {
        random = new Random(seed);
        this.side = side;
        this.top = top;
        image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }

    /**
     * What has grown on the casing of a terminal or of the bank when an implant and the mycelium share a head. It keeps
     * off the slots, the title and the numbers of the bank.
     *
     * @param level 1 a little, 3 everywhere
     */
    static BufferedImage growth(int level, boolean bank) {
        Mycel m = bank ? new Mycel(63, Vault.SIDE, Vault.TOP, Vault.WIDTH, Vault.HEIGHT) : new Mycel(29);
        int west = -m.side + 3;
        int east = 172 + m.side;
        int north = -m.top + 3;
        int foot = 130; // the casing; under it is only the narrow tray of the inventory
        m.thread(west, foot, west + 3, 62, 6, true, west, -1);
        m.thread(west + 3, 118, west + 1, 84, 5, false, west, -1);
        m.thread(east, foot, east - 3, 92, 6, true, 178, east);
        m.grow(SHELF, west - 3, 72, true);
        m.grow(SHELF, west - 3, 81, true);
        m.grow(SHELF, east - 4, 108, false);
        m.grow(SMALL, east - 16, north - 3, false);
        if (level > 1) {
            m.thread(west + 3, 62, west + 4, north + 2, 6, true, west, -1);
            m.thread(west + 4, north + 2, 50, north + 1, 5, false, west, 80);
            m.thread(east - 3, 92, east - 2, 24, 6, false, 178, east);
            m.thread(west, foot, 40, 122, 5, false, west, 2);
            m.grow(SMALL, west - 2, north - 3, true);
            m.grow(SMALL, west + 7, north, false);
            m.grow(SMALL, west - 1, 122, true);
            m.grow(SHELF, east - 4, 60, false);
            m.grow(SHELF, east - 4, 68, false);
        }
        if (level > 2) {
            m.thread(122, north + 1, east - 8, north + 2, 6, false, west, east);
            m.thread(3, 4, 3, 60, 5, false, 2, 5);
            m.thread(3, 138, 3, 214, 6, false, 2, 5);
            m.thread(3, 214, 60, 219, 5, false, 2, 70);
            m.thread(172, 150, 172, 216, 5, false, 170, 174);
            m.grow(MUSHROOM, east - 26, north - 3, true);
            m.grow(MUSHROOM, west - 1, 118, true);
            m.grow(SMALL, west + 18, north - 2, true);
            m.grow(SMALL, -1, 206, true);
            m.grow(SMALL, 169, 208, false);
            m.grow(SHELF, 0, 160, true);
            m.grow(SHELF, 172, 178, false);
            m.grow(SHELF, west - 3, 34, true);
            m.grow(SHELF, west - 3, 104, true);
            m.grow(SHELF, east - 4, 34, false);
            m.grow(SMALL, east - 10, 122, false);
        }
        Hud.keepWidth(m.image, m.image.getWidth() - 1);
        return m.image;
    }

    static BufferedImage window(boolean list) {
        Mycel m = new Mycel(list ? 41 : 17);
        m.body();
        m.chamber();
        m.grow(SMALL, 135, 2, true);
        m.grow(SMALL, 165, 1, false);
        m.grow(MUSHROOM, 145, -9, false);
        m.grow(SMALL, 174, 4, false);
        m.grow(SMALL, -7, -2, true);
        m.grow(SMALL, -13, 4, true);
        if (list) {
            m.list();
        } else {
            m.main();
        }
        m.inventory();
        m.grow(SHELF, LEFT - 3, 58, true);
        m.grow(SHELF, LEFT - 3, 66, true);
        m.grow(SHELF, RIGHT - 1, 84, false);
        m.grow(SHELF, RIGHT - 1, 92, false);
        m.grow(SHELF, LEFT - 3, 168, true);
        m.grow(SHELF, RIGHT - 1, 40, false);
        m.spores();
        Hud.keepWidth(m.image, Terminal.WIDTH - 1); // its uneven edge must not move the title
        return m.image;
    }

    // ── a conversation with it ───────────────────────────────────

    /** Its cap fits where the paper has a clip. */
    private static final String[] TINY = {
            "..ooo..",
            ".ohllo.",
            "ohsllmo",
            "olllmdo",
            ".oGkGo.",
            "..kwk..",
            "..kwk..",
            "..kek.."};

    /**
     * A piece of the same body as the windows, for the panels of a conversation. As big as those of {@link Grim}.
     *
     * @param base how light it is in the middle
     */
    private void flesh(int wide, int high, int base, int rim) {
        double[][] cells = noise(60, 40);
        double[][] rough = noise(120, 60);
        int[] west = wave(high + 2);
        int[] east = wave(high + 2);
        int[] north = wave(wide + 2);
        int[] south = wave(wide + 2);
        boolean thin = high < 20;
        boolean[][] solid = new boolean[high + 4][wide + 4];
        int round = Math.min(6, high / 3);
        for (int y = 0; y < high; y++) {
            for (int x = 0; x < wide; x++) {
                int a = Math.min(x - (thin ? 0 : west[y]), wide - 1 - (thin ? 0 : east[y]) - x);
                int b = Math.min(y - (thin ? 0 : north[x]), high - 1 - (thin ? 0 : south[x]) - y);
                solid[y + 2][x + 2] = a >= 0 && b >= 0 && (a >= round || b >= round || Math.hypot(round - a, round - b) <= round + 0.6);
            }
        }
        for (int y = 0; y < high; y++) {
            for (int x = 0; x < wide; x++) {
                int i = x + 2;
                int j = y + 2;
                if (!solid[j][i]) {
                    continue;
                }
                double grain = smooth(cells, x / 11.0, y / 9.0) * 1.5 + smooth(rough, x / 4.0, y / 4.0) * 0.7;
                int step = base + (int) (grain + ((x + y) % 2 == 0 ? 0.15 : -0.15));
                if (!solid[j - 1][i] || !solid[j + 1][i] || !solid[j][i - 1] || !solid[j][i + 1]) {
                    step = 0;
                } else if (!solid[j - 2][i] || !solid[j][i - 2]) {
                    step = rim;
                } else if (!solid[j + 2][i] || !solid[j][i + 2]) {
                    step = Math.max(1, rim - 3);
                }
                tone(x, y, step);
            }
        }
    }

    /** The window with the words and what grows around it. @param step while it unfolds: 0 to 2, the last one is open */
    static BufferedImage talk(int step) {
        int high = new int[] {5, 28, Paper.HEIGHT}[step];
        Mycel m = new Mycel(71, Grim.SIDE, Grim.ABOVE + (Paper.HEIGHT - high) / 2, Grim.WIDTH, Grim.HEIGHT);
        int east = Paper.WIDTH - 1;
        if (step == 2) { // behind it
            m.thread(2, 40, -26, 8, 5, false, -30, 2);
            m.thread(2, 46, -29, 50, 5, false, -30, 2);
            m.thread(-12, 24, -28, 27, 4, false, -30, 2);
            m.thread(east, 34, east + 27, 4, 5, false, east, east + 30);
            m.thread(east, 44, east + 29, 48, 5, false, east, east + 30);
            m.thread(east + 13, 20, east + 28, 24, 4, false, east, east + 30);
        }
        m.flesh(Paper.WIDTH, high, 0, 6);
        if (step < 2) {
            return m.image;
        }
        // Along the edges and in the dark lower part: nothing bright is behind the words.
        m.thread(4, 6, 6, 51, 6, false, 3, 8);
        m.thread(east - 4, 6, east - 5, 50, 6, false, east - 8, east - 3);
        m.thread(6, 52, 92, 52, 5, false, 4, 100);
        m.thread(east - 6, 52, 176, 52, 5, false, 160, east);
        m.thread(228, 4, east - 5, 24, 4, false, 200, east);
        m.thread(236, 52, east - 5, 28, 4, false, 200, east);
        m.grow(MUSHROOM, 236, -13, false);
        m.grow(SMALL, 226, -5, true);
        m.grow(SMALL, 252, -5, false);
        m.grow(SMALL, 176, -6, false);
        m.grow(SHELF, 184, -3, false);
        m.grow(SMALL, east - 5, 44, false);
        m.grow(SHELF, east - 1, 18, false);
        m.grow(SHELF, east - 1, 26, false);
        m.grow(SHELF, -4, 30, true);
        m.grow(SHELF, -4, 38, true);
        m.grow(SMALL, -5, 46, true);
        return m.image;
    }

    static BufferedImage tag(int width) {
        Mycel m = new Mycel(200 + width, 0, 0, width, Paper.TAG_HEIGHT);
        m.flesh(width, Paper.TAG_HEIGHT, 2, 7);
        m.thread(width - 22, 15, width - 4, 5, 6, false, width - 24, width - 3);
        return m.image;
    }

    /** Empty below: the game wants a letter to be higher than its place above the line. */
    static BufferedImage bud() {
        Mycel m = new Mycel(5, 0, 0, 7, 26);
        m.grow(TINY, 0, 9, false);
        return m.image;
    }

    /** The plate on the left; as high as {@link Grim#plate}. */
    static BufferedImage plate(int rows) {
        int high = Holo.PLATE_HEAD + rows * Holo.PLATE_ROW + Holo.PLATE_FOOT;
        Mycel m = new Mycel(83, 0, Grim.PLATE_ABOVE, Holo.PLATE_WIDTH, high + Grim.PLATE_ABOVE);
        m.flesh(Holo.PLATE_WIDTH, high, 0, 6);
        for (int x = 6; x < Holo.PLATE_WIDTH - 6; x++) { // under the line that shows how long it stays
            m.tone(x, 16, 3);
            m.tone(x, 17, 3);
        }
        m.grow(SMALL, 108, -5, false);
        m.grow(SMALL, 99, -4, true);
        m.grow(SHELF, 118, -3, false);
        m.grow(SMALL, 119, high - 10, false);
        return m.image;
    }

    /** A strip for an answer. @param hot it is chosen */
    static BufferedImage option(int width, boolean hot) {
        Mycel m = new Mycel(400 + width, 0, 0, width, Holo.OPTION_HEIGHT);
        m.flesh(width, Holo.OPTION_HEIGHT, hot ? 4 : 0, hot ? 8 : 5);
        for (int y = 3; y < Holo.OPTION_HEIGHT - 3; y++) {
            m.tone(15, y, hot ? 8 : 4);
        }
        if (!hot) {
            m.thread(width - 26, 11, width - 3, 4, 4, false, width - 28, width - 2);
        }
        return m.image;
    }

    // ── dots ─────────────────────────────────────────────────────

    private void dot(int x, int y, int rgb) {
        int px = x + side;
        int py = y + top;
        if (px >= 0 && py >= 0 && px < image.getWidth() && py < image.getHeight()) {
            image.setRGB(px, py, 0xFF000000 | rgb);
        }
    }

    private void tone(int x, int y, int step) {
        dot(x, y, RAMP[Math.clamp(step, 0, RAMP.length - 1)]);
    }

    /** Makes a dot at least this light. */
    private void lift(int x, int y, int step) {
        int px = x + side;
        int py = y + top;
        if (px < 0 || py < 0 || px >= image.getWidth() || py >= image.getHeight()) {
            return;
        }
        int now = image.getRGB(px, py) & 0xFFFFFF;
        if ((now >> 8 & 255) < (RAMP[step] >> 8 & 255)) {
            tone(x, y, step);
        }
    }

    // ── body ─────────────────────────────────────────────────────

    /** Flesh with a soft, uneven edge. */
    private void body() {
        double[][] cells = noise(40, 30);
        double[][] rough = noise(90, 64);
        int[] west = wave(DOWN + 40);
        int[] east = wave(DOWN + 40);
        int[] north = wave(RIGHT + 40);
        boolean[][] solid = new boolean[Terminal.HEIGHT + 2][Terminal.WIDTH + 2];
        for (int y = UP; y <= DOWN; y++) {
            for (int x = LEFT; x <= RIGHT; x++) {
                int a = Math.min(x - LEFT - west[y + 20], RIGHT - east[y + 20] - x);
                int b = Math.min(y - UP - north[x + 20], DOWN - y);
                solid[y + Terminal.TOP + 1][x + Terminal.SIDE + 1] = a >= 0 && b >= 0 && (a >= 7 || b >= 7 || Math.hypot(7 - a, 7 - b) <= 7.6);
            }
        }
        for (int y = UP; y <= DOWN; y++) {
            for (int x = LEFT; x <= RIGHT; x++) {
                int i = x + Terminal.SIDE + 1;
                int j = y + Terminal.TOP + 1;
                if (!solid[j][i]) {
                    continue;
                }
                double grain = smooth(cells, (x + 20) / 11.0, (y + 20) / 13.0) * 2 + smooth(rough, (x + 20) / 4.0, (y + 20) / 4.0) * 1.4;
                int step = 1 + (int) (grain + ((x + y) % 2 == 0 ? 0.2 : -0.2));
                if (y >= 0 && y <= 14 && x < 134) { // calm ground for the letters
                    step = Math.min(step, x > 122 && (x + y) % 2 == 0 ? 2 : 1);
                }
                if (!solid[j - 1][i] || !solid[j + 1][i] || !solid[j][i - 1] || !solid[j][i + 1]) {
                    step = 0;
                } else if (!solid[Math.max(0, j - 2)][i] || !solid[j][Math.max(0, i - 2)]) {
                    step = 6;
                } else if (!solid[Math.max(0, j - 3)][i] || !solid[j][Math.max(0, i - 3)]) {
                    step = 4;
                } else if (j + 2 < solid.length && !solid[j + 2][i] || i + 2 < solid[0].length && !solid[j][i + 2]) {
                    step = 1;
                }
                tone(x, y, step);
            }
        }
        for (int[] pore : new int[][] {{-6, 20}, {-5, 104}, {180, 22}, {181, 118}, {-6, 146}, {180, 156}, {181, 204}, {-5, 200}, {179, 64}}) {
            tone(pore[0], pore[1], 0);
            tone(pore[0] + 1, pore[1], 0);
            tone(pore[0], pore[1] + 1, 0);
            tone(pore[0] + 1, pore[1] + 1, 5);
        }
    }

    /** The hollow behind the slots; the words of the title stand above it on plain flesh. */
    private void chamber() {
        double[][] cells = noise(30, 20);
        for (int y = 15; y <= 124; y++) {
            for (int x = 1; x <= 174; x++) {
                int a = Math.min(x - 1, 174 - x);
                int b = Math.min(y - 15, 124 - y);
                if (a < 5 && b < 5 && Math.hypot(5 - a, 5 - b) > 5.6) {
                    continue;
                }
                double away = Math.hypot((x - 87) / 95.0, (y - 70) / 62.0);
                double deep = 1.9 - away * 1.3 + smooth(cells, x / 14.0, y / 12.0) * 0.8 + ((x + y) % 2 == 0 ? 0.2 : -0.2);
                boolean shadow = y == 15 || x == 1;
                boolean lit = y == 124 || x == 174;
                tone(x, y, shadow ? 0 : lit ? 5 : y == 16 || x == 2 ? 0 : Math.clamp((int) deep, 0, 2));
            }
        }
    }

    // ── threads ──────────────────────────────────────────────────

    /** From one place to another, never straight. @param light of its middle; what is beside it glows a little */
    private void thread(double x, double y, double toX, double toY, int light, boolean branches) {
        thread(x, y, toX, toY, light, branches, 5, 170);
    }

    /** @param from,to where its branches may end */
    private void thread(double x, double y, double toX, double toY, int light, boolean branches, int from, int to) {
        double drift = 0;
        for (int step = 0; step < 400 && Math.hypot(toX - x, toY - y) > 1.2; step++) {
            double left = Math.hypot(toX - x, toY - y);
            double angle = Math.atan2(toY - y, toX - x);
            drift = Math.clamp(drift + (random.nextDouble() - 0.5) * 0.9, -1.1, 1.1) * (from == 5 && to == 170 ? 1 : 0.86); // on a casing it keeps to the edge
            double turn = angle + drift * Math.min(1, left / 14);
            x += Math.cos(turn) * 0.8;
            y += Math.sin(turn) * 0.8;
            int px = (int) Math.round(x);
            int py = (int) Math.round(y);
            glow(px, py, light, step % 11 == 0);
            if (branches && random.nextInt(13) == 0 && left > 5) {
                double side = turn + (random.nextBoolean() ? 1 : -1) * (0.7 + random.nextDouble() * 0.7);
                double length = 7 + random.nextInt(13);
                double endX = Math.clamp(x + Math.cos(side) * length, from, to);
                double endY = from == 5 && to == 170 ? Math.clamp(y + Math.sin(side) * length, 19, 120) : y + Math.sin(side) * length;
                thread(x, y, endX, endY, Math.max(3, light - 3), false);
                lift((int) endX, (int) endY, light - 1);
            }
        }
    }

    private void glow(int x, int y, int light, boolean knot) {
        for (int[] near : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            lift(x + near[0], y + near[1], Math.max(2, light - 4));
        }
        lift(x, y, knot ? Math.min(9, light + 1) : light);
    }

    /** A round hole for a slot with a glowing rim. */
    private void pore(int slot, double radius, int light) {
        double cx = 15.5 + slot % 9 * 18;
        double cy = 25.5 + slot / 9 * 18;
        double turn = random.nextDouble() * 6;
        for (int y = (int) (cy - radius - 3); y <= cy + radius + 3; y++) {
            for (int x = (int) (cx - radius - 3); x <= cx + radius + 3; x++) {
                double angle = Math.atan2(y - cy, x - cx);
                double r = radius + 0.55 * Math.sin(angle * 5 + turn) + 0.35 * Math.sin(angle * 3 - turn);
                double d = Math.hypot(x - cx, y - cy);
                if (d <= r - 1) {
                    tone(x, y, d > r - 2.2 && x + y < cx + cy ? 0 : d > r - 2.2 ? 3 : 1);
                } else if (d <= r) {
                    tone(x, y, x + y < cx + cy - 3 ? Math.min(9, light + 1) : light);
                } else if (d <= r + 1.2) {
                    lift(x, y, Math.max(2, light - 4));
                }
            }
        }
    }

    /** Slots 4, 20, 22, 24, 38, 40, 42 and 49, as in MyceliumMenu.java. */
    private void main() {
        int[] columns = {51, 87, 123};
        for (int x : columns) {
            thread(87, 34, x, 61, 7, true);
            thread(x, 61, x, 97, 6, true);
        }
        thread(51, 97, 87, 115, 5, true);
        thread(87, 97, 87, 115, 6, false);
        thread(123, 97, 87, 115, 5, true);
        for (int[] way : new int[][] {{51, 61, 4, 40}, {51, 97, 4, 110}, {123, 61, 171, 44}, {123, 97, 171, 106}, {80, 25, 10, 20}, {95, 25, 165, 20},
                {51, 61, 6, 78}, {123, 97, 170, 78}, {87, 115, 30, 121}, {87, 115, 146, 121}}) {
            thread(way[0], way[1], way[2], way[3], 4, true);
        }
        pore(4, 10.6, 7);
        for (int slot : new int[] {20, 22, 24, 38, 40, 42}) {
            pore(slot, 11.4, 6);
        }
        pore(49, 9.6, 4);
    }

    /** Tabs 3 to 5, rows 2 to 4 without their edges and the buttons 48 to 50, as in MyceliumListMenu.java. */
    private void list() {
        for (int[] way : new int[][] {{69, 26, 6, 30}, {105, 26, 169, 30}, {15, 40, 6, 112}, {160, 40, 169, 112}, {69, 115, 14, 119}, {105, 115, 162, 119},
                {69, 26, 20, 46}, {87, 26, 87, 50}, {105, 26, 154, 46}, {20, 46, 154, 46}}) {
            thread(way[0], way[1], way[2], way[3], 5, true);
        }
        for (int row = 2; row <= 4; row++) {
            for (int column = 1; column <= 7; column++) {
                well(7 + column * 18, 17 + row * 18, 1, 4, 5);
            }
        }
        for (int slot = 3; slot <= 5; slot++) {
            pore(slot, 8.8, 6);
        }
        for (int slot = 48; slot <= 50; slot++) {
            pore(slot, 8.8, 4);
        }
    }

    /** A soft square hole of 18x18. */
    private void well(int x0, int y0, int fill, int rim, int light) {
        for (int y = 0; y < 18; y++) {
            for (int x = 0; x < 18; x++) {
                int cut = Math.min(x, 17 - x) + Math.min(y, 17 - y);
                if (cut < 2) {
                    continue;
                }
                boolean edge = x == 0 || y == 0 || x == 17 || y == 17 || cut == 2;
                tone(x0 + x, y0 + y, edge ? x + y < 17 ? rim - 2 : x + y > 24 ? light : rim : cut == 3 || x == 1 || y == 1 ? 0 : fill);
            }
        }
    }

    private void inventory() {
        for (int y = 126; y <= 136; y++) { // light, for the dark words of the game
            for (int x = 4; x <= 76; x++) {
                int a = Math.min(x - 4, 76 - x) + Math.min(y - 126, 136 - y);
                if (a >= 3) {
                    tone(x, y, y == 126 || x == 4 || a == 3 ? 8 : y >= 135 || x == 76 ? 5 : (x * 5 + y * 11) % 37 == 0 ? 6 : 7);
                }
            }
        }
        for (int[] way : new int[][] {{78, 131, 170, 130}, {4, 194, 171, 194}}) {
            thread(way[0], way[1], way[2], way[3], 5, false);
        }
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 9; column++) {
                well(7 + column * 18, row == 3 ? 197 : 139 + row * 18, row == 3 ? 2 : 1, row == 3 ? 5 : 4, row == 3 ? 6 : 5);
            }
        }
    }

    // ── what grows on it ─────────────────────────────────────────

    /** @param x,y of the upper left corner @param mirrored leans to the left; the light still comes from there */
    private void grow(String[] drawing, int x, int y, boolean mirrored) {
        for (int j = 0; j < drawing.length; j++) {
            String row = mirrored ? new StringBuilder(other(drawing[j], "hldmwf", "dmhlfw")).reverse().toString() : drawing[j];
            for (int i = 0; i < row.length(); i++) {
                if (row.charAt(i) != '.') {
                    dot(x + i, y + j, COLORS.get(row.charAt(i)));
                }
            }
        }
    }

    /** Lights that hang in the hollow. */
    private void spores() {
        for (int i = 0; i < 46; i++) {
            int x = 5 + random.nextInt(165);
            int y = 18 + random.nextInt(103);
            int now = image.getRGB(x + Terminal.SIDE, y + Terminal.TOP) & 0xFFFFFF;
            if (now == RAMP[1] || now == RAMP[0]) {
                tone(x, y, i % 6 == 0 ? 7 : 4);
            }
        }
    }

    // ── noise ────────────────────────────────────────────────────

    private double[][] noise(int wide, int high) {
        double[][] cells = new double[high][wide];
        for (double[] row : cells) {
            for (int i = 0; i < wide; i++) {
                row[i] = random.nextDouble();
            }
        }
        return cells;
    }

    private static double smooth(double[][] cells, double u, double v) {
        int i = (int) u;
        int j = (int) v;
        double s = u - i;
        double t = v - j;
        return (cells[j][i] * (1 - s) + cells[j][i + 1] * s) * (1 - t) + (cells[j + 1][i] * (1 - s) + cells[j + 1][i + 1] * s) * t;
    }

    /** How far the edge goes in: 0 to 3. */
    private int[] wave(int length) {
        double a = random.nextDouble() * 6;
        double b = random.nextDouble() * 6;
        int[] result = new int[length + 1];
        for (int i = 0; i <= length; i++) {
            result[i] = (int) Math.round(1.4 + Math.sin(i / 9.0 + a) * 0.9 + Math.sin(i / 4.3 + b) * 0.6);
        }
        return result;
    }

    // ── items ────────────────────────────────────────────────────

    private static void colors(String letters, int... colors) {
        for (int i = 0; i < colors.length; i++) {
            COLORS.put(letters.charAt(i), colors[i]);
        }
    }

    /** The same drawing with other letters for some of its colors. */
    private static String other(String row, String from, String to) {
        StringBuilder result = new StringBuilder(row);
        for (int i = 0; i < row.length(); i++) {
            int letter = from.indexOf(row.charAt(i));
            if (letter >= 0) {
                result.setCharAt(i, to.charAt(letter));
            }
        }
        return result.toString();
    }

    /** As {@link Sketch#layers}: nothing here takes the color of the theme. */
    static BufferedImage[] layers(String[] drawing) {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (drawing[y].charAt(x) != '.') {
                    image.setRGB(x, y, 0xFF000000 | COLORS.get(drawing[y].charAt(x)));
                }
            }
        }
        return new BufferedImage[] {new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB), image};
    }

    /** The pictures are among the icons; here vanilla items learn to look like them. Without the mark they stay as they are. */
    static void write() throws IOException {
        vanilla("warped_fungus", "oculus_mushroom", "{ \"type\": \"minecraft:model\", \"model\": \"oculus:item/mycel/mushroom\" }");
        vanilla("dragon_breath", "oculus_tincture", "{ \"type\": \"minecraft:model\", \"model\": \"oculus:item/mycel/tincture\" }");
        dream();
        nightmare();
        shadow();
    }

    /** Levels of the shadow: from hardly there to all it ever is. */
    static final int SHADES = 4;

    /**
     * The mycelium awake: the body of a player that one can look through, dark, with threads and two lights for eyes.
     * An item cannot be faded, so there is a skin for each level.
     */
    private static void shadow() throws IOException {
        for (int level = 1; level <= SHADES; level++) {
            BufferedImage skin = skin(level / (double) SHADES);
            String name = "npc/shadow_" + level;
            PackGenerator.image("assets/oculus/textures/item/" + name + ".png", skin);
            for (String part : new String[] {"body", "head", "left_arm", "left_forearm", "left_leg", "left_shin", "right_arm", "right_forearm", "right_leg", "right_shin"}) {
                PackGenerator.write("assets/oculus/models/item/" + name + "/" + part + ".json", """
                        {
                          "parent": "oculus:item/npc/%1$s",
                          "textures": { "skin": "oculus:item/%2$s", "particle": "oculus:item/%2$s" }
                        }
                        """.formatted(part, name));
                PackGenerator.write("assets/oculus/items/" + name + "/" + part + ".json", """
                        {
                          "model": { "type": "minecraft:model", "model": "oculus:item/%s/%s" }
                        }
                        """.formatted(name, part));
            }
        }
    }

    private static BufferedImage skin(double much) {
        Random random = new Random(7); // the same threads on every level
        int[][] rgb = new int[64][64];
        double[][] alpha = new double[64][64];
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                boolean head = y < 16 && x < 32;
                boolean limbs = y >= 16 && y < 32 || y >= 48 && x >= 16 && x < 48;
                double grain = random.nextDouble();
                rgb[y][x] = RAMP[grain < 0.25 ? 0 : grain < 0.75 ? 1 : 2];
                if (head || limbs) {
                    alpha[y][x] = 0.62;
                }
                boolean leg = y >= 16 && y < 32 && x < 16 || y >= 48 && x >= 16 && x < 32;
                if (leg) { // it does not quite stand on the ground
                    alpha[y][x] *= 1 - 0.75 * Math.max(0, (y % 16 - 5) / 10.0);
                }
                if (limbs && y % 16 < 4) { // inside of the joints
                    alpha[y][x] *= 0.5;
                }
            }
        }
        for (int i = 0; i < 46; i++) { // threads, downwards
            int x = random.nextInt(64);
            int y = random.nextInt(64);
            for (int step = 0; step < 9 && y < 64; step++, y++) {
                if (alpha[y][x] > 0) {
                    rgb[y][x] = RAMP[step % 4 == 1 ? 7 : 5];
                    alpha[y][x] = Math.min(0.85, alpha[y][x] * 1.3);
                }
                x = Math.clamp(x + random.nextInt(3) - 1, 0, 63);
            }
        }
        for (int[] eye : new int[][] {{9, 12}, {10, 12}, {13, 12}, {14, 12}, {9, 11}, {14, 11}}) {
            rgb[eye[1]][eye[0]] = eye[1] == 12 ? RAMP[9] : RAMP[7];
            alpha[eye[1]][eye[0]] = 1.3; // they come first and go last
        }
        BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                int solid = (int) Math.min(255, 255 * alpha[y][x] * much);
                if (solid > 0) {
                    skin.setRGB(x, y, Math.max(28, solid) << 24 | rgb[y][x]);
                }
            }
        }
        return skin;
    }

    /** The darkness of a dream: a box that is seen from the inside, the lids of the eyes, and what floats there. */
    private static void dream() throws IOException {
        plain("void", 0x000000, """
                { "from": [-16, -16, -16], "to": [32, 32, -16], "faces": { "south": { "uv": [0, 0, 16, 16], "texture": "#all" } } },
                    { "from": [-16, -16, 32], "to": [32, 32, 32], "faces": { "north": { "uv": [0, 0, 16, 16], "texture": "#all" } } },
                    { "from": [-16, -16, -16], "to": [-16, 32, 32], "faces": { "east": { "uv": [0, 0, 16, 16], "texture": "#all" } } },
                    { "from": [32, -16, -16], "to": [32, 32, 32], "faces": { "west": { "uv": [0, 0, 16, 16], "texture": "#all" } } },
                    { "from": [-16, -16, -16], "to": [32, -16, 32], "faces": { "up": { "uv": [0, 0, 16, 16], "texture": "#all" } } },
                    { "from": [-16, 32, -16], "to": [32, 32, 32], "faces": { "down": { "uv": [0, 0, 16, 16], "texture": "#all" } } }""");
        plain("lid", 0x000000, """
                { "from": [0, 0, 8], "to": [16, 16, 8], "faces": { "north": { "uv": [0, 0, 16, 16], "texture": "#all" }, "south": { "uv": [0, 0, 16, 16], "texture": "#all" } } }""");
        StringBuilder faces = new StringBuilder();
        for (String side : new String[] {"north", "south", "west", "east", "up", "down"}) {
            faces.append(faces.isEmpty() ? "" : ", ").append("\"").append(side).append("\": { \"uv\": [0, 0, 16, 16], \"texture\": \"#all\" }");
        }
        plain("spark", 0x5BA4F6, "{ \"from\": [7, 7, 7], \"to\": [9, 9, 9], \"light_emission\": 15, \"shade\": false, \"faces\": { " + faces + " } }");
    }

    /** An empty theater: a seat, the round light of a lamp in front of the camera, and the implant with its wires. */
    private static void nightmare() throws IOException {
        // One pixel of the pictures is one of the model. Its front is north; things turn it around.
        Map<String, String> seat = new LinkedHashMap<>();
        for (String side : new String[] {"front", "back", "side", "frame"}) {
            seat.put(side, "dream/seat_" + side);
        }
        StringBuilder parts = new StringBuilder();
        cushion(parts, 0, 1.4, 4.4, 16, 3.7, 12, "side", "side"); // to sit on
        cushion(parts, 0, 0.9, 12, 16, 15, 14.6, "front", "back"); // the back, round at the top
        cushion(parts, 1, 15, 12, 15, 17, 14.6, "front", "back");
        cushion(parts, 3, 17, 12, 13, 18, 14.6, "front", "back");
        for (int side = 0; side < 2; side++) {
            double x = side * 17.5 - 1.5;
            cushion(parts, x, 0, 5.4, x + 1.5, 7, 13.6, "frame", "frame");
            cushion(parts, x, 7, 4.4, x + 1.5, 8.4, 13.6, "side", "side");
        }
        cushion(parts, 2, 0, 6.4, 14, 1.4, 11.4, "frame", "frame");
        model("seat", seat, parts.toString());
        PackGenerator.image("assets/oculus/textures/item/dream/seat_front.png", upholstery(true));
        PackGenerator.image("assets/oculus/textures/item/dream/seat_back.png", upholstery(false));
        BufferedImage cloth = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        BufferedImage wood = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                cloth.setRGB(x, y, 0xFF000000 | RED[(x * 7 + y * 5) % 11 == 0 ? 2 : 3]);
                wood.setRGB(x, y, 0xFF000000 | (x % 4 == 0 ? 0x1C100E : (x + y / 5) % 3 == 0 ? 0x2A1814 : 0x241411));
            }
        }
        PackGenerator.image("assets/oculus/textures/item/dream/seat_side.png", cloth);
        PackGenerator.image("assets/oculus/textures/item/dream/seat_frame.png", wood);

        BufferedImage light = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(3);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                double far = Math.hypot(x - 31.5, y - 31.5) + random.nextDouble() * 0.7;
                int solid = far > 29.5 ? 255 : far > 28 ? 170 : far > 26.5 ? 80 : 0;
                light.setRGB(x, y, solid << 24);
            }
        }
        PackGenerator.image("assets/oculus/textures/item/dream/spotlight.png", light);
        StringBuilder mask = new StringBuilder();
        for (double[] at : new double[][] {{-16, -16, 32, 4}, {-16, 12, 32, 32}, {-16, 4, 4, 12}, {12, 4, 32, 12}, {4, 4, 12, 12}}) {
            String texture = at[0] == 4 && at[1] == 4 ? "light" : "black";
            element(mask, at[0], at[1], 8, at[2], at[3], 8, face("north", texture, 0, 0, 16, 16) + ", " + face("south", texture, 0, 0, 16, 16), "");
        }
        Map<String, String> pictures = new LinkedHashMap<>();
        pictures.put("black", "dream/lid");
        pictures.put("light", "dream/spotlight");
        model("spotlight", pictures, mask.toString());

        implant();
        Map<String, String> colors = new LinkedHashMap<>();
        colors.put("rim", "dream/implant_rim");
        colors.put("glow", "dream/implant_glow");
        colors.put("wire", "dream/implant_wire");
        paint("implant_rim", 0x8E9AAC);
        paint("implant_glow", 0x5FE6FF);
        paint("implant_wire", 0xB4402E);
        // As long as a block; things stretch them. A little wavy.
        StringBuilder wires = new StringBuilder();
        double[][] waves = {{0, 0.25, -0.15, 0.1}, {0.3, -0.1, 0.2, -0.2}, {-0.2, 0.1, 0.3, 0}};
        for (int which = 0; which < 3; which++) {
            for (int i = 0; i < 4; i++) {
                double y = 7.8 + (which - 1) * 0.75 + waves[which][i];
                double z = 7.8 + (which == 1 ? 0.6 : -0.2) + waves[which][3 - i];
                element(wires, i * 4, y, z, i * 4 + 4, y + 0.5, z + 0.5, all(which == 1 ? "glow" : which == 0 ? "wire" : "rim"), which == 1 ? "\"light_emission\": 15, \"shade\": false, " : "");
            }
        }
        model("wires", colors, wires.toString());
        plain("hole", 0x2A0808, "{ \"from\": [7.9, 6.4, 6.4], \"to\": [8.1, 9.6, 9.6], \"faces\": { " + all("all") + " } }");
        plain("mote", 0x9A3A22, "{ \"from\": [7, 7, 7], \"to\": [9, 9, 9], \"light_emission\": 9, \"shade\": false, \"faces\": { " + all("all") + " } }");
    }

    /** Of the implant: steel from dark to light, light from the upper left like on every item of the game. */
    private static final Map<Character, Integer> STEEL = Map.ofEntries(Map.entry('0', 0x14171E), Map.entry('1', 0x232832), Map.entry('2', 0x343B48),
            Map.entry('3', 0x485161), Map.entry('4', 0x616C7F), Map.entry('5', 0x8793A6), Map.entry('6', 0xB9C4D2), Map.entry('7', 0xE8EEF5),
            Map.entry('g', 0x7A4E16), Map.entry('G', 0xB8822C), Map.entry('Y', 0xF0C75E),
            Map.entry('a', 0x0B3344), Map.entry('b', 0x12617A), Map.entry('c', 0x24A5C6), Map.entry('d', 0x5FE6FF), Map.entry('e', 0xD4FBFF), Map.entry('r', 0xC2402C));

    /** Twelve dots wide: a plate with cut corners, screws and conductors, a housing with slits, a ring and a lens. */
    private static void implant() throws IOException {
        dots("implant_plate", "..55555554..", ".5444444432.", "564333334321", "54G3g3g3G321", "54g2222223g1", "543222222321", "543222222321", "53g222222g21",
                "53G3g3g3G321", "542333333211", ".3222222211.", "..11111111..");
        dots("implant_housing", "56666654", "65555543", "65111432", "65555432", "65555432", "65111432", "54444332", "43222221");
        dots("implant_ring", ".6765.", "720012", "60aa03", "50aa03", "410024", ".2345.");
        dots("implant_lens", "ebcc", "bdcc", "cdda", "ccbb");
        dots("implant_side", "654321", "543210", "654321", "432100", "654321", "543210");
        dots("implant_back", "111111111111", "122222222221", "12Y2Y2Y2Y221", "12G2G2G2G221", "122222222221", "123333333321", "123333333321", "122222222221",
                "12Y2Y2Y2Y221", "12G2G2G2G221", "122222222221", "111111111111");
        dots("implant_gold", "YG", "Gg");
        dots("implant_screw", "76", "42");
        Map<String, String> parts = new LinkedHashMap<>();
        for (String part : new String[] {"plate", "housing", "ring", "lens", "side", "back", "gold", "screw"}) {
            parts.put(part, "dream/implant_" + part);
        }
        StringBuilder all = new StringBuilder();
        // From the head outwards; four of its dots are one of the body.
        slab(all, 6, 8, 12, 12, "plate", "back", "");
        slab(all, 8, 9.4, 8, 8, "housing", "back", "");
        slab(all, 9.4, 10.2, 6, 6, "ring", "side", "");
        slab(all, 10.2, 10.6, 4, 4, "lens", "lens", "\"light_emission\": 15, \"shade\": false, ");
        for (double[] at : new double[][] {{3.2, 3.2}, {3.2, 11.8}, {11.8, 3.2}, {11.8, 11.8}}) { // screws
            element(all, 8, at[0], at[1], 8.5, at[0] + 1, at[1] + 1, all("screw"), "");
        }
        for (double z : new double[] {4.5, 7.5, 10.5}) { // cooling ribs above and contacts below
            element(all, 6.6, 14, z, 8.6, 14.8, z + 1, all("side"), "");
            element(all, 6.4, 1, z, 7.4, 2, z + 1, all("gold"), "");
        }
        element(all, 8, 11, 3, 8.4, 13, 3.8, all("gold"), ""); // a small aerial
        element(all, 8.4, 12.2, 3, 10.4, 13, 3.8, all("screw"), "");
        element(all, 10.4, 12, 2.8, 11.2, 13.2, 4, face("east", "lens", 0, 0, 8, 8) + ", " + face("up", "lens", 0, 0, 8, 8) + ", " + face("down", "lens", 8, 8, 16, 16)
                + ", " + face("north", "lens", 0, 8, 8, 16) + ", " + face("south", "lens", 8, 0, 16, 8), "\"light_emission\": 12, ");
        for (double y : new double[] {5, 7.6, 10.2}) { // what was in the head
            element(all, 4.6, y, 7.6, 6, y + 0.8, 8.4, all("gold"), "");
        }
        model("implant", parts, all.toString());
    }

    /** A plate that looks to +X, in the middle of the others. @param more of the element */
    private static void slab(StringBuilder out, double x0, double x1, double high, double wide, String front, String back, String more) {
        double y = 8 - high / 2;
        double z = 8 - wide / 2;
        element(out, x0, y, z, x1, y + high, z + wide, String.join(", ", face("east", front, 0, 0, 16, 16), face("west", back, 0, 0, 16, 16),
                face("up", "side", 0, 0, 16, 3), face("down", "side", 0, 13, 16, 16), face("north", "side", 13, 0, 16, 16), face("south", "side", 0, 0, 3, 16)), more);
    }

    private static void dots(String name, String... rows) throws IOException {
        int size = rows.length > 8 ? 12 : rows.length > 6 ? 8 : rows.length > 4 ? 6 : rows.length > 2 ? 4 : 2;
        BufferedImage picture = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) { // a dot is empty
            for (int x = 0; x < size; x++) {
                Integer color = STEEL.get(rows[y].charAt(x));
                if (color != null) {
                    picture.setRGB(x, y, 0xFF000000 | color);
                }
            }
        }
        BufferedImage large = new BufferedImage(size % 3 == 0 ? 48 : 16, size % 3 == 0 ? 48 : 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < large.getHeight(); y++) {
            for (int x = 0; x < large.getWidth(); x++) {
                large.setRGB(x, y, picture.getRGB(x * size / large.getWidth(), y * size / large.getHeight()));
            }
        }
        PackGenerator.image("assets/oculus/textures/item/dream/" + name + ".png", large);
    }

    private static final int[] RED = {0x4A0E0B, 0x74170F, 0x942016, 0xAE2A1B, 0xC63A25, 0xDB5236};

    /** The picture of the back of a seat, as large as the model: soft ribs in front, a smooth back with a number on it. */
    private static BufferedImage upholstery(boolean front) {
        BufferedImage picture = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        int[] ribs = {1, 3, 4, 3, 1, 3, 4, 3, 3, 4, 3, 1, 3, 4, 3, 1};
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                int up = 17 - y; // from the floor
                int inset = up >= 17 ? 3 : up >= 15 ? 1 : 0;
                boolean seam = x <= inset || x >= 15 - inset || up >= 17;
                int shade;
                if (front) {
                    shade = seam ? 2 : up == 15 || up == 16 ? 4 : ribs[Math.min(x, 15)];
                    shade -= !seam && up == 14 ? 1 : 0;
                } else {
                    shade = seam ? 4 : x == inset + 1 || x == 14 - inset || up == 16 ? 1 : up > 11 ? 3 : (x * 5 + y * 3) % 13 == 0 ? 3 : 2;
                    shade = up < 3 ? 1 : shade;
                }
                picture.setRGB(x, y, 0xFF000000 | RED[Math.clamp(shade, 0, 5)]);
            }
        }
        if (!front) {
            for (int x = 6; x < 10; x++) {
                picture.setRGB(x, 5, 0xFFD9A648);
                picture.setRGB(x, 6, x == 7 || x == 8 ? 0xFF6B4715 : 0xFFB98330);
            }
        }
        return picture;
    }

    /** A box whose pictures are as large as it is; those of the front and the back go on over several boxes. */
    private static void cushion(StringBuilder out, double x0, double y0, double z0, double x1, double y1, double z1, String front, String back) {
        double left = x0 < 0 ? 0 : x0 > 15 ? 0 : x0;
        double wide = x1 - x0;
        String side = front.equals("front") ? "side" : front;
        element(out, x0, y0, z0, x1, y1, z1, String.join(", ", part("north", front, left, 18 - y1, wide, y1 - y0), part("south", back, left, 18 - y1, wide, y1 - y0),
                part("west", side, z0, 18 - y1, z1 - z0, y1 - y0), part("east", side, z0, 18 - y1, z1 - z0, y1 - y0),
                part("up", side, left, z0, wide, z1 - z0), part("down", side, left, z0, wide, z1 - z0)), "");
    }

    /** @param u in pixels of a picture of 32 */
    private static String part(String side, String texture, double u, double v, double wide, double high) {
        return String.format(Locale.ROOT, "\"%s\": { \"uv\": [%.2f, %.2f, %.2f, %.2f], \"texture\": \"#%s\" }", side, u / 2, v / 2, (u + wide) / 2, (v + high) / 2, texture);
    }

    private static void box(StringBuilder out, double x0, double y0, double z0, double x1, double y1, double z1, String front, String back) {
        element(out, x0, y0, z0, x1, y1, z1, String.join(", ", face("north", front, 0, 0, 16, 16), face("up", front, 0, 0, 16, 16), face("south", back, 0, 0, 16, 16),
                face("west", back, 0, 0, 4, 16), face("east", back, 12, 0, 16, 16), face("down", back, 0, 0, 16, 16)), "");
    }

    private static void element(StringBuilder out, double x0, double y0, double z0, double x1, double y1, double z1, String faces, String more) {
        out.append(out.isEmpty() ? "" : ",\n        ").append(String.format(Locale.ROOT,
                "{ \"from\": [%.2f, %.2f, %.2f], \"to\": [%.2f, %.2f, %.2f], %s\"faces\": { %s } }", x0, y0, z0, x1, y1, z1, more, faces));
    }

    private static String face(String side, String texture, int u0, int v0, int u1, int v1) {
        return "\"%s\": { \"uv\": [%d, %d, %d, %d], \"texture\": \"#%s\" }".formatted(side, u0, v0, u1, v1, texture);
    }

    private static String all(String texture) {
        return Stream.of("north", "south", "west", "east", "up", "down").map(side -> face(side, texture, 0, 0, 16, 16)).collect(Collectors.joining(", "));
    }

    /** One color. */
    private static void paint(String name, int color) throws IOException {
        BufferedImage picture = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 256; i++) {
            picture.setRGB(i % 16, i / 16, 0xFF000000 | color);
        }
        PackGenerator.image("assets/oculus/textures/item/dream/" + name + ".png", picture);
    }

    private static void model(String name, Map<String, String> textures, String elements) throws IOException {
        String particle = textures.values().iterator().next();
        PackGenerator.write("assets/oculus/models/item/dream/" + name + ".json", """
                {
                  "textures": { %s, "particle": "oculus:item/%s" },
                  "elements": [
                    %s
                  ]
                }
                """.formatted(textures.entrySet().stream().map(each -> "\"" + each.getKey() + "\": \"oculus:item/" + each.getValue() + "\"")
                .collect(Collectors.joining(", ")), particle, elements));
        PackGenerator.write("assets/oculus/items/dream/" + name + ".json", """
                {
                  "model": { "type": "minecraft:model", "model": "oculus:item/dream/%s" }
                }
                """.formatted(name));
    }

    private static void plain(String name, int color, String elements) throws IOException {
        paint(name, color);
        PackGenerator.write("assets/oculus/models/item/dream/" + name + ".json", """
                {
                  "textures": { "all": "oculus:item/dream/%1$s", "particle": "oculus:item/dream/%1$s" },
                  "elements": [
                    %2$s
                  ]
                }
                """.formatted(name, elements));
        PackGenerator.write("assets/oculus/items/dream/" + name + ".json", """
                {
                  "model": { "type": "minecraft:model", "model": "oculus:item/dream/%s" }
                }
                """.formatted(name));
    }

    private static void vanilla(String item, String mark, String model) throws IOException {
        PackGenerator.write("assets/minecraft/items/" + item + ".json", """
                {
                  "model": {
                    "type": "minecraft:select",
                    "property": "minecraft:custom_model_data",
                    "cases": [
                      { "when": "%s", "model": %s }
                    ],
                    "fallback": { "type": "minecraft:model", "model": "minecraft:item/%s" }
                  }
                }
                """.formatted(mark, model, item));
    }
}
