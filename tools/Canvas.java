import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The body that can wear any skin although the skin is not in the pack: every pixel of it is a white face of its
 * own, and the server sends the colors with the item. The upper layer has holes, and
 * a color cannot be transparent, so every pixel of it can be left out on its own; where there are no holes it is drawn in
 * tiles of 4x4 and 2x2 pixels, for every piece costs the client time. Which color belongs where is written to {@code skin_map.json}, that
 * only the plugin reads (SkinCanvas.java).
 */
final class Canvas {

    private static final int TILE = 4;
    private static final int QUARTER = 2;
    /** Sides in the order of {@link Npc.Cube#faces()}. */
    private static final String[] SIDES = {"east", "north", "west", "south", "up", "down"};

    private static final StringBuilder MAP = new StringBuilder();
    /** Pieces of the upper layer that are written: they are the same all over a side and only moved. */
    private static final Set<String> PIECES = new HashSet<>();

    private Canvas() {
    }

    /** @param name with its folder, as in the models of the mechanic */
    static void part(String name, Npc.Cube inner, Npc.Cube outer) throws IOException {
        List<Integer> base = new ArrayList<>();
        StringBuilder elements = new StringBuilder();
        for (int side = 0; side < SIDES.length; side++) {
            for (int j = 0; j < inner.high(side); j++) {
                for (int i = 0; i < inner.wide(side); i++) {
                    dot(elements, inner, side, i, j, base.size());
                    base.add(inner.pixel(side, i, j));
                }
            }
        }
        write(name, elements);
        Upper upper = new Upper(name, inner, outer, base.size());
        StringBuilder models = new StringBuilder(model(name, java.util.stream.IntStream.range(0, base.size()).boxed().toList(), null));
        for (int side = 0; side < SIDES.length; side++) {
            for (int top = 0; top < outer.high(side); top += TILE) {
                for (int left = 0; left < outer.wide(side); left += TILE) {
                    int wide = Math.min(TILE, outer.wide(side) - left);
                    int high = Math.min(TILE, outer.high(side) - top);
                    models.append(',').append(upper.when(false, side, left, top, wide, high, upper.piece(side, left, top, wide, high)));
                }
            }
        }
        PackGenerator.write("assets/oculus/items/npc/any/" + name + ".json",
                "{\"model\":{\"type\":\"minecraft:composite\",\"models\":[" + models + "]}}\n");
        MAP.append(MAP.isEmpty() ? "{\n" : ",\n").append('"').append(name).append("\":{\"base\":").append(plain(base))
                .append(",\"upper\":").append(plain(upper.pixels)).append(",\"flags\":").append(plain(upper.flags)).append('}');
    }

    private static String plain(List<?> list) {
        return list.toString().replace(" ", "");
    }

    /** The layer over a part. */
    private static final class Upper {

        private final String name;
        private final Npc.Cube inner;
        private final Npc.Cube outer;
        /** The number of its first color. */
        private final int first;
        /** Pairs: a pixel of the skin and the one under it, in the order of the colors. */
        private final List<Integer> pixels = new ArrayList<>();
        /** For each flag 1 when all of its pixels must be there or 0 when one is enough, and the numbers of the pixels. */
        private final List<List<Integer>> flags = new ArrayList<>();
        private final List<Integer> known = new ArrayList<>();

        Upper(String name, Npc.Cube inner, Npc.Cube outer, int first) {
            this.name = name;
            this.inner = inner;
            this.outer = outer;
            this.first = first;
        }

        /** One of its pixels; a new one gets the next color. */
        private int number(int side, int i, int j) {
            int place = side * 10_000 + j * 100 + i;
            if (!known.contains(place)) {
                known.add(place);
                pixels.add(outer.pixel(side, i, j));
                pixels.add(inner.pixel(side, i, j));
            }
            return known.indexOf(place);
        }

        private List<Integer> numbers(int side, int left, int top, int wide, int high) {
            List<Integer> numbers = new ArrayList<>();
            for (int j = top; j < top + high; j++) {
                for (int i = left; i < left + wide; i++) {
                    numbers.add(number(side, i, j));
                }
            }
            return numbers;
        }

        /** @param all whether every pixel must be there @param shown only then */
        String when(boolean all, int side, int left, int top, int wide, int high, String shown) {
            return when(all, side, left, top, wide, high, shown, "{\"type\":\"minecraft:empty\"}");
        }

        private String when(boolean all, int side, int left, int top, int wide, int high, String shown, String otherwise) {
            List<Integer> flag = numbers(side, left, top, wide, high);
            flag.addFirst(all ? 1 : 0);
            int index = flags.indexOf(flag);
            if (index < 0) {
                index = flags.size();
                flags.add(flag);
            }
            return "{\"type\":\"minecraft:condition\",\"property\":\"minecraft:custom_model_data\",\"index\":" + index
                    + ",\"on_true\":" + shown + ",\"on_false\":" + otherwise + "}";
        }

        /** As a whole when it has no holes, otherwise in smaller pieces. */
        String piece(int side, int left, int top, int wide, int high) {
            StringBuilder elements = new StringBuilder();
            for (int j = 0; j < high; j++) {
                for (int i = 0; i < wide; i++) {
                    dot(elements, outer, side, i, j, j * wide + i);
                }
            }
            String file = name + "_" + SIDES[side] + "_" + wide + "x" + high;
            if (PIECES.add(file)) {
                try {
                    write(file, elements);
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }
            double[] here = corner(outer, side, left, top);
            double[] there = corner(outer, side, 0, 0);
            String whole = model(file, numbers(side, left, top, wide, high).stream().map(number -> first + number).toList(),
                    new double[] {here[0] - there[0], here[1] - there[1], here[2] - there[2]});
            if (wide == 1 && high == 1) {
                return whole;
            }
            int step = wide > QUARTER || high > QUARTER ? QUARTER : 1;
            List<String> parts = new ArrayList<>();
            for (int y = 0; y < high; y += step) {
                for (int x = 0; x < wide; x += step) {
                    int w = Math.min(step, wide - x);
                    int h = Math.min(step, high - y);
                    // Of a single pixel "all" and "any" are the same.
                    parts.add(when(w == 1 && h == 1, side, left + x, top + y, w, h, piece(side, left + x, top + y, w, h)));
                }
            }
            return when(true, side, left, top, wide, high, whole, "{\"type\":\"minecraft:composite\",\"models\":[" + String.join(",", parts) + "]}");
        }
    }

    /** After all parts. */
    static void finish() throws IOException {
        BufferedImage white = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 256; i++) {
            white.setRGB(i % 16, i / 16, 0xFFFFFF);
        }
        PackGenerator.image("assets/oculus/textures/item/npc/white.png", white);
        PackGenerator.write("assets/oculus/skin_map.json", MAP + "\n}\n");
    }

    /** @param colors for each of its pixels @param moved pixels to every side; {@code null}: it stays where it is */
    private static String model(String name, List<Integer> colors, double[] moved) {
        StringBuilder json = new StringBuilder("{\"type\":\"minecraft:model\",\"model\":\"oculus:item/npc/any/").append(name).append('"');
        if (moved != null && (moved[0] != 0 || moved[1] != 0 || moved[2] != 0)) {
            json.append(",\"transformation\":{\"translation\":[").append(blocks(moved[0])).append(',').append(blocks(moved[1])).append(',')
                    .append(blocks(moved[2])).append("],\"left_rotation\":[0,0,0,1],\"scale\":[1,1,1],\"right_rotation\":[0,0,0,1]}");
        }
        json.append(",\"tints\":[");
        for (int i = 0; i < colors.size(); i++) {
            json.append(i == 0 ? "" : ",").append("{\"type\":\"minecraft:custom_model_data\",\"index\":").append(colors.get(i)).append(",\"default\":-1}");
        }
        return json.append("]}").toString();
    }

    private static String blocks(double pixels) {
        return String.format(Locale.ROOT, "%.6f", pixels / 16);
    }

    private static void write(String name, StringBuilder elements) throws IOException {
        PackGenerator.write("assets/oculus/models/item/npc/any/" + name + ".json",
                "{\"textures\":{\"w\":\"oculus:item/npc/white\",\"particle\":\"oculus:item/npc/white\"},\"elements\":[" + elements + "]}\n");
    }

    /** Where a pixel of a side begins. */
    private static double[] corner(Npc.Cube cube, int side, int i, int j) {
        double[][] place = place(cube, side, i, j);
        return new double[] {place[0][0], place[1][0], place[2][0]};
    }

    /** From and to on every axis. Pictures lie on the sides as the game puts them there by itself. */
    private static double[][] place(Npc.Cube cube, int side, int i, int j) {
        double u0 = i / (double) cube.wide(side);
        double u1 = (i + 1) / (double) cube.wide(side);
        double v0 = j / (double) cube.high(side);
        double v1 = (j + 1) / (double) cube.high(side);
        double[] from = {cube.x() - cube.grow(), cube.y() - cube.grow(), cube.z() - cube.grow()};
        double[] size = {cube.w() + 2 * cube.grow(), cube.h() + 2 * cube.grow(), cube.d() + 2 * cube.grow()};
        double[][] part = switch (SIDES[side]) { // from and to on every axis, as parts of the box
            case "north" -> new double[][] {{1 - u1, 1 - u0}, {1 - v1, 1 - v0}, {0, 0}};
            case "south" -> new double[][] {{u0, u1}, {1 - v1, 1 - v0}, {1, 1}};
            case "west" -> new double[][] {{0, 0}, {1 - v1, 1 - v0}, {u0, u1}};
            case "east" -> new double[][] {{1, 1}, {1 - v1, 1 - v0}, {1 - u1, 1 - u0}};
            case "up" -> new double[][] {{u0, u1}, {1, 1}, {v0, v1}};
            default -> new double[][] {{u0, u1}, {0, 0}, {1 - v1, 1 - v0}};
        };
        for (int axis = 0; axis < 3; axis++) {
            for (int end = 0; end < 2; end++) {
                part[axis][end] = from[axis] + size[axis] * part[axis][end];
            }
        }
        return part;
    }

    /** One pixel of a side: a plane. */
    private static void dot(StringBuilder to, Npc.Cube cube, int side, int i, int j, int tint) {
        double[][] place = place(cube, side, i, j);
        to.append(to.isEmpty() ? "" : ",").append("{\"from\":[");
        for (int end = 0; end < 2; end++) {
            for (int axis = 0; axis < 3; axis++) {
                to.append(axis == 0 ? "" : ",").append(number(place[axis][end]));
            }
            to.append(end == 0 ? "],\"to\":[" : "],\"faces\":{\"");
        }
        to.append(SIDES[side]).append("\":{\"uv\":[0,0,16,16],\"texture\":\"#w\",\"tintindex\":").append(tint).append("}}}");
    }

    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%.4f", value).replaceAll("0+$", "");
        return text.endsWith(".") ? text.substring(0, text.length() - 1) : text;
    }
}
