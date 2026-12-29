package derti.oculus.applications.npc;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Colors for the blank body in the pack ({@code npc/any/}): each pixel of a skin is a white face of the model, and
 * the client takes its color from the item. So a skin nobody has heard of yet is seen at once, without another pack.
 * The map of pixels is made together with the models, by tools/Canvas.java.
 */
final class SkinCanvas {

    /** Folder of the item models. */
    static final String FOLDER = "npc/any/";
    /** The game does not draw what is more transparent. */
    private static final int VISIBLE = 26;

    /** @param flags which tiles of the upper layer there are */
    record Paint(int[] colors, boolean[] flags) {
    }

    /** @param base pixels of the lower layer; @param tiles pairs: a pixel of the upper layer and the one under it */
    private record Limb(int[] base, List<int[]> tiles) {
    }

    private final Map<String, Limb> limbs = new HashMap<>();

    /** @param map contents of {@code skin_map.json} */
    SkinCanvas(String map) {
        for (Map.Entry<String, JsonElement> entry : JsonParser.parseString(map).getAsJsonObject().entrySet()) {
            JsonObject limb = entry.getValue().getAsJsonObject();
            limbs.put(entry.getKey(), new Limb(numbers(limb.getAsJsonArray("base")),
                    limb.getAsJsonArray("tiles").asList().stream().map(tile -> numbers(tile.getAsJsonArray())).toList()));
        }
    }

    private static int[] numbers(JsonArray array) {
        return array.asList().stream().mapToInt(JsonElement::getAsInt).toArray();
    }

    /**
     * @param skin 64x64, see {@link SkinLibrary#prepare}
     * @param limb name of the model in {@link #FOLDER}
     */
    Paint paint(BufferedImage skin, String limb) {
        Limb parts = limbs.get(limb);
        if (parts == null) {
            throw new IllegalArgumentException("no such model: " + limb);
        }
        int[] colors = new int[parts.base().length + parts.tiles().stream().mapToInt(tile -> tile.length / 2).sum()];
        boolean[] flags = new boolean[parts.tiles().size()];
        int next = 0;
        for (int pixel : parts.base()) {
            colors[next++] = color(skin, pixel) & 0xFFFFFF;
        }
        for (int i = 0; i < flags.length; i++) {
            int[] tile = parts.tiles().get(i);
            for (int at = 0; at < tile.length; at += 2) {
                int upper = color(skin, tile[at]);
                flags[i] |= upper >>> 24 >= VISIBLE;
                colors[next++] = over(upper, color(skin, tile[at + 1]));
            }
        }
        return new Paint(colors, flags);
    }

    private static int color(BufferedImage skin, int pixel) {
        return skin.getRGB(pixel % 64, pixel / 64);
    }

    /** A model has no transparent colors, so a hole shows what is under it. */
    private static int over(int upper, int lower) {
        int alpha = upper >>> 24 >= VISIBLE ? upper >>> 24 : 0;
        int mixed = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            mixed |= ((upper >> shift & 255) * alpha + (lower >> shift & 255) * (255 - alpha) + 127) / 255 << shift;
        }
        return mixed;
    }
}
