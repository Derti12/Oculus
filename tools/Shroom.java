import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The blue mushroom as a body: built of cubes as big as a pixel, a wide cap with spots that stand out and a thick stem
 * that leans to one side. In the hand, on the ground, in the scenes; in a slot it is the flat drawing of {@link Mycel}.
 * <p>
 * Only what can be seen gets a face: for every direction and every layer the faces that touch each other are put
 * together into rectangles, and all their pixels lie in one picture.
 */
final class Shroom {

    private static final int SIZE = 16;
    /** Tiles in a row of the picture; there are 6 x 16 of them. */
    private static final int COLUMNS = 16;
    private static final int WIDTH = COLUMNS * SIZE;
    private static final int HEIGHT = 128;

    /** From the shadow to the light. */
    private static final int[] CAP = {0x131A4E, 0x1C2A74, 0x263F9E, 0x3059C8, 0x3F7BE6, 0x5BA4F6, 0x86CCFF};
    private static final int[] SPOT = {0x9FCDF2, 0xC4E6FB, 0xE6F8FF, 0xFFFFFF};
    private static final int[] STEM = {0x5B6CA8, 0x7E90C8, 0xA4B4E0, 0xC6D2F0, 0xE2EAFB, 0xF7FAFF};
    private static final int[] GILLS = {0x18225C, 0x2A3A86, 0x4759AE};

    /** Middles of the spots on the dome, as directions from the middle of the cap, and how wide they are. */
    private static final double[][] SPOTS = {{-0.55, 0.5, 0.67, 2.3}, {0.32, 0.72, 0.62, 2.2}, {0.86, 0.34, 0.38, 1.9}, {-0.05, 1, -0.12, 1.9},
            {-0.92, 0.36, -0.1, 2.0}, {0.55, 0.62, -0.56, 2.1}, {-0.5, 0.66, -0.56, 1.8}, {0.05, 0.4, -0.92, 2.2}, {0.92, 0.3, -0.35, 1.7},
            {0.12, 0.28, 0.95, 1.6}, {-0.62, 0.22, -0.76, 1.5}};

    /** The six directions: which axis, and which end of it. */
    private enum Side {
        DOWN(1, false), UP(1, true), NORTH(2, false), SOUTH(2, true), WEST(0, false), EAST(0, true);

        private final int axis;
        private final boolean far;

        Side(int axis, boolean far) {
            this.axis = axis;
            this.far = far;
        }
    }

    private final int[][][] colors = new int[SIZE][SIZE][SIZE];
    private final BufferedImage picture = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
    private final List<String> elements = new ArrayList<>();

    private Shroom() {
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                for (int z = 0; z < SIZE; z++) {
                    colors[x][y][z] = color(x + 0.5, y + 0.5, z + 0.5);
                }
            }
        }
    }

    static void write() throws IOException {
        Shroom shroom = new Shroom();
        shroom.faces();
        PackGenerator.image("assets/oculus/textures/item/mycel/mushroom_solid.png", shroom.picture);
        PackGenerator.write("assets/oculus/models/item/mycel/mushroom_solid.json", """
                {
                  "texture_size": [%d, %d],
                  "textures": { "all": "oculus:item/mycel/mushroom_solid", "particle": "oculus:item/mycel/mushroom_solid" },
                  "gui_light": "side",
                  "display": {
                    "thirdperson_righthand": { "rotation": [70, 0, 0], "translation": [0, 3, 1.5], "scale": [0.6, 0.6, 0.6] },
                    "thirdperson_lefthand": { "rotation": [70, 0, 0], "translation": [0, 3, 1.5], "scale": [0.6, 0.6, 0.6] },
                    "firstperson_righthand": { "rotation": [0, 25, 0], "translation": [0, 3, 0], "scale": [0.55, 0.55, 0.55] },
                    "firstperson_lefthand": { "rotation": [0, 25, 0], "translation": [0, 3, 0], "scale": [0.55, 0.55, 0.55] },
                    "ground": { "translation": [0, 3, 0], "scale": [0.6, 0.6, 0.6] },
                    "head": { "translation": [0, 14, 0] },
                    "fixed": { "rotation": [0, 180, 0], "scale": [0.9, 0.9, 0.9] }
                  },
                  "elements": [
                    %s
                  ]
                }
                """.formatted(WIDTH, HEIGHT, String.join(",\n    ", shroom.elements)));
        PackGenerator.write("assets/oculus/items/mycel/mushroom_solid.json", """
                {
                  "model": { "type": "minecraft:model", "model": "oculus:item/mycel/mushroom_solid" }
                }
                """);
    }

    // ── shape ────────────────────────────────────────────────────

    /** 0: nothing is there. */
    private static int color(double x, double y, double z) {
        double wide = 7.9;
        double dx = x - 8;
        double dz = z - 8;
        double out = Math.hypot(dx, dz);
        double up = y - 8;
        double noise = ((int) x * 7 + (int) y * 13 + (int) z * 5) % 4 / 4.0 - 0.4;
        boolean spot = spot(dx, up, dz);
        double rim = up < 0 ? 7.4 : wide * Math.sqrt(Math.max(0, 1 - Math.pow(up / 7.4, 2.4)));
        if (up >= -1 && out <= rim) {
            if (up < 0 && out < 6.2) {
                return 0xFF000000 | GILLS[Math.floorMod((int) Math.round(Math.atan2(dz, dx) * 5), 2) + (out > 5 ? 0 : 1)];
            }
            double light = 0.5 + 0.34 * up / 7.4 - 0.27 * dx / wide + 0.16 * dz / wide - (up < 0 ? 0.32 : 0);
            return spot ? of(SPOT, light + noise * 0.1 + 0.15) : of(CAP, light + noise * 0.14);
        }
        if (up >= 7) {
            return 0;
        }
        // The stem bends to the side where its thick foot is.
        double part = Math.clamp(y / 8, 0, 1);
        double middle = 6.4 + 1.9 * Math.pow(part, 0.8);
        double thick = part < 0.55 ? 3.4 - 1.5 * Math.pow(Math.abs(part - 0.22) / 0.33, 2) : 2.1 + 0.5 * (part - 0.55);
        double sx = x - middle;
        if (up < 0 && Math.hypot(sx, dz) <= Math.max(1.9, thick)) {
            double light = 0.62 - 0.12 * sx - 0.03 * dz * -1 - 0.62 * Math.pow(part, 2) + noise * 0.12;
            return of(STEM, light + (part < 0.5 ? 0.16 : 0));
        }
        return 0;
    }

    private static boolean spot(double dx, double up, double dz) {
        double length = Math.sqrt(dx * dx + up * up + dz * dz);
        if (length < 5 || up < 0) {
            return false;
        }
        for (double[] each : SPOTS) {
            double long1 = Math.sqrt(each[0] * each[0] + each[1] * each[1] + each[2] * each[2]);
            double far = Math.hypot(Math.hypot(dx - each[0] / long1 * 7.6, up - each[1] / long1 * 7.2), dz - each[2] / long1 * 7.6);
            if (far < each[3] * 0.8) {
                return true;
            }
        }
        return false;
    }

    private static int of(int[] ramp, double light) {
        return 0xFF000000 | ramp[(int) Math.clamp(Math.floor(light * ramp.length), 0, ramp.length - 1)];
    }

    // ── faces ────────────────────────────────────────────────────

    private void faces() {
        for (Side side : Side.values()) {
            for (int layer = 0; layer < SIZE; layer++) {
                int[][] seen = new int[SIZE][SIZE]; // [row][column] of the picture
                boolean any = false;
                for (int row = 0; row < SIZE; row++) {
                    for (int column = 0; column < SIZE; column++) {
                        int[] at = cube(side, layer, column, row);
                        int[] before = at.clone();
                        before[side.axis] += side.far ? 1 : -1;
                        int color = colors[at[0]][at[1]][at[2]];
                        if (color != 0 && !filled(before)) {
                            seen[row][column] = color;
                            any = true;
                        }
                    }
                }
                if (any) {
                    layer(side, layer, seen);
                }
            }
        }
    }

    private boolean filled(int[] at) {
        for (int each : at) {
            if (each < 0 || each >= SIZE) {
                return false;
            }
        }
        return colors[at[0]][at[1]][at[2]] != 0;
    }

    /** Which cube one sees at a place of the picture of this side; the way the game puts a picture on a face. */
    private static int[] cube(Side side, int layer, int column, int row) {
        int down = SIZE - 1 - row;
        return switch (side) {
            case DOWN -> new int[] {column, layer, down};
            case UP -> new int[] {column, layer, row};
            case NORTH -> new int[] {SIZE - 1 - column, down, layer};
            case SOUTH -> new int[] {column, down, layer};
            case WEST -> new int[] {layer, down, column};
            case EAST -> new int[] {layer, down, SIZE - 1 - column};
        };
    }

    private void layer(Side side, int layer, int[][] seen) {
        int tile = side.ordinal() * SIZE + layer;
        int left = tile % COLUMNS * SIZE;
        int top = tile / COLUMNS * SIZE;
        paint(seen, left, top);
        boolean[][] done = new boolean[SIZE][SIZE];
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) {
                if (seen[row][column] == 0 || done[row][column]) {
                    continue;
                }
                boolean lit = lit(seen[row][column]);
                int right = column;
                while (right < SIZE && fits(seen, done, row, right, lit)) {
                    right++;
                }
                int bottom = row;
                boolean whole = true;
                while (whole && bottom < SIZE) {
                    for (int i = column; i < right && whole; i++) {
                        whole = fits(seen, done, bottom, i, lit);
                    }
                    bottom += whole ? 1 : 0;
                }
                for (int y = row; y < bottom; y++) {
                    for (int x = column; x < right; x++) {
                        done[y][x] = true;
                    }
                }
                element(side, layer, column, row, right, bottom, left, top, lit);
            }
        }
    }

    private static boolean fits(int[][] seen, boolean[][] done, int row, int column, boolean lit) {
        return seen[row][column] != 0 && !done[row][column] && lit(seen[row][column]) == lit;
    }

    /** The spots shine by themselves. */
    private static boolean lit(int color) {
        for (int each : SPOT) {
            if ((color & 0xFFFFFF) == each) {
                return true;
            }
        }
        return false;
    }

    private void element(Side side, int layer, int column, int row, int right, int bottom, int left, int top, boolean lit) {
        int[] a = cube(side, layer, column, row);
        int[] b = cube(side, layer, right - 1, bottom - 1);
        int[] from = new int[3];
        int[] to = new int[3];
        for (int i = 0; i < 3; i++) {
            from[i] = Math.min(a[i], b[i]);
            to[i] = Math.max(a[i], b[i]) + 1;
        }
        if (side.far) {
            from[side.axis] = to[side.axis];
        } else {
            to[side.axis] = from[side.axis];
        }
        double u = 16.0 / WIDTH;
        double v = 16.0 / HEIGHT;
        elements.add(String.format(Locale.ROOT, "{ \"from\": [%d, %d, %d], \"to\": [%d, %d, %d], \"light_emission\": %d, "
                        + "\"faces\": { \"%s\": { \"uv\": [%s, %s, %s, %s], \"texture\": \"#all\" } } }",
                from[0], from[1], from[2], to[0], to[1], to[2], lit ? 14 : 6, side.name().toLowerCase(Locale.ROOT),
                (left + column) * u, (top + row) * v, (left + right) * u, (top + bottom) * v));
    }

    /** What is empty takes the color of its neighbor, or the edges would become thin when the picture is made smaller. */
    private void paint(int[][] seen, int left, int top) {
        int[][] full = new int[SIZE][SIZE];
        ArrayDeque<int[]> next = new ArrayDeque<>();
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                full[y][x] = seen[y][x];
                if (seen[y][x] != 0) {
                    next.add(new int[] {x, y});
                }
            }
        }
        while (!next.isEmpty()) {
            int[] at = next.poll();
            for (int[] way : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = at[0] + way[0];
                int y = at[1] + way[1];
                if (x >= 0 && y >= 0 && x < SIZE && y < SIZE && full[y][x] == 0) {
                    full[y][x] = full[at[1]][at[0]];
                    next.add(new int[] {x, y});
                }
            }
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                picture.setRGB(left + x, top + y, full[y][x]);
            }
        }
    }
}
