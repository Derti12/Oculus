package derti.oculus.applications.npc;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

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

    /** @param flags which pieces of the upper layer there are */
    record Paint(int[] colors, boolean[] flags) {
    }

    /**
     * @param base  pixels of the lower layer
     * @param upper pairs: a pixel of the upper layer and the one under it
     * @param flags first 1 when all pixels must be visible, 0 when one is enough; then their numbers among the pairs
     */
    private record Limb(int[] base, int[] upper, List<int[]> flags) {
    }

    private final Map<String, Limb> limbs = new HashMap<>();

    /** @param map contents of {@code skin_map.json} */
    SkinCanvas(String map) {
        for (Map.Entry<String, JsonElement> entry : JsonParser.parseString(map).getAsJsonObject().entrySet()) {
            JsonObject limb = entry.getValue().getAsJsonObject();
            limbs.put(entry.getKey(), new Limb(numbers(limb.getAsJsonArray("base")),
                    numbers(limb.getAsJsonArray("upper")), limb.getAsJsonArray("flags").asList().stream().map(flag -> numbers(flag.getAsJsonArray())).toList()));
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
        int[] colors = new int[parts.base().length + parts.upper().length / 2];
        int next = 0;
        for (int pixel : parts.base()) {
            colors[next++] = color(skin, pixel) & 0xFFFFFF;
        }
        boolean[] visible = new boolean[parts.upper().length / 2];
        for (int i = 0; i < visible.length; i++) {
            int upper = color(skin, parts.upper()[2 * i]);
            visible[i] = upper >>> 24 >= VISIBLE;
            colors[next++] = over(upper, color(skin, parts.upper()[2 * i + 1]));
        }
        boolean[] flags = new boolean[parts.flags().size()];
        for (int i = 0; i < flags.length; i++) {
            int[] flag = parts.flags().get(i);
            IntStream pixels = Arrays.stream(flag, 1, flag.length);
            flags[i] = flag[0] == 1 ? pixels.allMatch(pixel -> visible[pixel]) : pixels.anyMatch(pixel -> visible[pixel]);
        }
        return new Paint(colors, flags);
    }

    private static int color(BufferedImage skin, int pixel) {
        return skin.getRGB(pixel % 64, pixel / 64);
    }

    /** A model has no half transparent colors, so they are mixed with what is under them. */
    private static int over(int upper, int lower) {
        int alpha = upper >>> 24 >= VISIBLE ? upper >>> 24 : 0;
        int mixed = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            mixed |= ((upper >> shift & 255) * alpha + (lower >> shift & 255) * (255 - alpha) + 127) / 255 << shift;
        }
        return mixed;
    }
}
