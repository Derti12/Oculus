import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The body that can wear any skin although the skin is not in the pack: every pixel of it is a white face of its
 * own, and the server sends the colors with the item. The upper layer is cut into tiles of 4x4 pixels, each of which
 * is shown only when there is something on it. Which color belongs where is written to {@code skin_map.json}, that
 * only the plugin reads (SkinCanvas.java).
 */
final class Canvas {

    private static final int TILE = 4;
    /** Sides in the order of {@link Npc.Cube#faces()}. */
    private static final String[] SIDES = {"east", "north", "west", "south", "up", "down"};

    private static final StringBuilder MAP = new StringBuilder();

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
        StringBuilder models = new StringBuilder(model(name, 0, base.size()));
        StringBuilder tiles = new StringBuilder();
        int colors = base.size();
        int tile = 0;
        for (int side = 0; side < SIDES.length; side++) {
            for (int top = 0; top < outer.high(side); top += TILE) {
                for (int left = 0; left < outer.wide(side); left += TILE) {
                    elements.setLength(0);
                    int count = 0;
                    tiles.append(tile == 0 ? "[" : ",[");
                    for (int j = top; j < Math.min(top + TILE, outer.high(side)); j++) {
                        for (int i = left; i < Math.min(left + TILE, outer.wide(side)); i++) {
                            dot(elements, outer, side, i, j, count);
                            tiles.append(count == 0 ? "" : ",").append(outer.pixel(side, i, j)).append(',').append(inner.pixel(side, i, j));
                            count++;
                        }
                    }
                    tiles.append(']');
                    write(name + "_" + tile, elements);
                    models.append(",{\"type\":\"minecraft:condition\",\"property\":\"minecraft:custom_model_data\",\"index\":").append(tile)
                            .append(",\"on_true\":").append(model(name + "_" + tile, colors, count)).append(",\"on_false\":{\"type\":\"minecraft:empty\"}}");
                    colors += count;
                    tile++;
                }
            }
        }
        PackGenerator.write("assets/oculus/items/npc/any/" + name + ".json",
                "{\"model\":{\"type\":\"minecraft:composite\",\"models\":[" + models + "]}}\n");
        MAP.append(MAP.isEmpty() ? "{\n" : ",\n").append('"').append(name).append("\":{\"base\":").append(base.toString().replace(" ", ""))
                .append(",\"tiles\":[").append(tiles).append("]}");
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

    private static String model(String name, int first, int count) {
        StringBuilder json = new StringBuilder("{\"type\":\"minecraft:model\",\"model\":\"oculus:item/npc/any/").append(name).append("\",\"tints\":[");
        for (int i = 0; i < count; i++) {
            json.append(i == 0 ? "" : ",").append("{\"type\":\"minecraft:custom_model_data\",\"index\":").append(first + i).append(",\"default\":-1}");
        }
        return json.append("]}").toString();
    }

    private static void write(String name, StringBuilder elements) throws IOException {
        PackGenerator.write("assets/oculus/models/item/npc/any/" + name + ".json",
                "{\"textures\":{\"w\":\"oculus:item/npc/white\",\"particle\":\"oculus:item/npc/white\"},\"elements\":[" + elements + "]}\n");
    }

    /** One pixel of a side: a plane. Pictures lie on the sides as the game puts them there by itself. */
    private static void dot(StringBuilder to, Npc.Cube cube, int side, int i, int j, int tint) {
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
        to.append(to.isEmpty() ? "" : ",").append("{\"from\":[");
        for (int end = 0; end < 2; end++) {
            for (int axis = 0; axis < 3; axis++) {
                to.append(axis == 0 ? "" : ",").append(number(from[axis] + size[axis] * part[axis][end]));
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
