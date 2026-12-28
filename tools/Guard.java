import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Map;

/**
 * What a blaze rod and a lead turn into in the main hand of a guard: a baton and handcuffs; and the
 * soldering iron of a mechanic. Drawn the vanilla way: 16x16, few flat shades, light from the upper left, no gradients and no glow.
 * The items stay ordinary ones; GuardItems.java marks the held one by its custom_model_data.
 */
final class Guard {

    private static final Map<Character, Integer> COLORS = Map.ofEntries(
            // black rubber
            Map.entry('k', 0x17171C), Map.entry('d', 0x26262E), Map.entry('m', 0x3A3B46), Map.entry('l', 0x575967),
            Map.entry('h', 0x8488A0),
            // iron, the shades of the ingot
            Map.entry('W', 0xFFFFFF), Map.entry('L', 0xD8D8D8), Map.entry('M', 0xA8A8A8), Map.entry('D', 0x6B6B6B),
            Map.entry('K', 0x414141),
            // wood, the shades of the stick, and a hot copper tip
            Map.entry('s', 0x281E0B), Map.entry('b', 0x493615), Map.entry('n', 0x684E1E), Map.entry('w', 0x896727),
            Map.entry('c', 0x8A2F10), Map.entry('o', 0xE0641C), Map.entry('y', 0xFFC24A));

    private static final String[] BATON = {
            "................",
            "............kkk.",
            "...........klhk.",
            "..........klmdk.",
            ".........klmdk..",
            "........klmdk...",
            "...kk..klmdk....",
            "..klhkklmdk.....",
            "..kdmllmdk......",
            "...kdmmdk.......",
            "....klmdk.......",
            "...klldk........",
            "..klmdk.........",
            ".klldk..........",
            ".kmdk...........",
            "..kk............"};

    private static final String[] HANDCUFFS = {
            ".........LLLL...",
            "........LWMMMD..",
            ".......LWD..DMD.",
            ".......LM....MD.",
            ".......LM....MD.",
            ".......MMD..DMK.",
            "......K.DMMMDK..",
            ".....KMK.DKKK...",
            "...LLLK.........",
            "..LWMMMD........",
            ".LWD..DMD.......",
            ".LM....MD.......",
            ".LM....MD.......",
            ".MMD..DMK.......",
            "..DMMMDK........",
            "...DKKK........."};

    private static final String[] SOLDERING_IRON = {
            "................",
            "..............y.",
            ".............o..",
            "............Lc..",
            "...........LMK..",
            "..........LMK...",
            ".........LMK....",
            "......KKLMK.....",
            ".....wKDMK......",
            "....wwnKDK......",
            "...wwnnbKK......",
            "..wwnnbs........",
            ".wwnnbs.........",
            ".wnnbs..........",
            ".nbbs...........",
            "..ss............"};

    private Guard() {
    }

    static void write() throws IOException {
        item("baton", "blaze_rod", "handheld", BATON);
        item("handcuffs", "lead", "generated", HANDCUFFS);
    }

    /** Under the names the repair tool always had, so tools that players already have change too. */
    static void solderingIron() throws IOException {
        PackGenerator.image("assets/oculus/textures/item/tool/repair.png", image(SOLDERING_IRON));
        PackGenerator.write("assets/oculus/items/tool/repair.json", """
                { "model": { "type": "minecraft:model", "model": "oculus:item/tool/held" } }
                """);
        PackGenerator.write("assets/oculus/models/item/tool/held.json", """
                {
                  "parent": "minecraft:item/handheld",
                  "textures": { "layer0": "oculus:item/tool/repair" }
                }
                """);
    }

    private static BufferedImage image(String[] drawing) {
        BufferedImage image = Hud.empty(16, 16);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                char c = drawing[y].charAt(x);
                if (c != '.') {
                    image.setRGB(x, y, 0xFF000000 | COLORS.get(c));
                }
            }
        }
        return image;
    }

    private static void item(String name, String vanilla, String parent, String[] drawing) throws IOException {
        PackGenerator.image("assets/oculus/textures/item/guard/" + name + ".png", image(drawing));
        PackGenerator.write("assets/oculus/models/item/guard/" + name + ".json", """
                {
                  "parent": "minecraft:item/%s",
                  "textures": { "layer0": "oculus:item/guard/%s" }
                }
                """.formatted(parent, name));
        PackGenerator.write("assets/minecraft/items/" + vanilla + ".json", """
                {
                  "model": {
                    "type": "minecraft:select",
                    "property": "minecraft:custom_model_data",
                    "cases": [
                      { "when": "oculus_%s", "model": { "type": "minecraft:model", "model": "oculus:item/guard/%s" } }
                    ],
                    "fallback": { "type": "minecraft:model", "model": "minecraft:item/%s" }
                  }
                }
                """.formatted(name, name, vanilla));
    }
}
