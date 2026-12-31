import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Draws the Oculus resource pack: pixel icons, the terminal behind every menu ({@link Terminal}),
 * the bank ({@link Vault}, {@link Bank}, {@link Office}), HUD plates ({@link Hud}), the hologram ({@link Holo}), the mechanic ({@link Npc}) , the mycelium ({@link Mycel}) and the post effects.
 *
 * <pre>java tools/PackGenerator.java resourcepack [preview-folder]</pre>
 *
 * Most icons are in {@link Icons}. The small 16x16 ones here are text: one character per pixel, rows separated by "/". "M3:" = 8 columns mirrored to
 * 16, starting at row 3; "F3:" = all 16 columns; "+" lays another drawing on top.
 * 1-4 are shades tinted with the player's theme color, letters are fixed colors.
 */
public final class PackGenerator {

    /** Order = {@code background} number of a theme in config.yml. */
    private static final Terminal.Theme[] THEMES = {
            new Terminal.Theme(0xE8ECF4, 0), new Terminal.Theme(0x35D6F0, 0), new Terminal.Theme(0xFF5468, 0),
            new Terminal.Theme(0x4BE38A, 0), new Terminal.Theme(0xB48CFF, 0), new Terminal.Theme(0xFFB347, 0),
            new Terminal.Theme(0xFF4FD8, 0x7A3F96), new Terminal.Theme(0xCFC38A, 0),
            new Terminal.Theme(0x7C8BFF, 0x4A66B0), new Terminal.Theme(0xFF8A5C, 0xB0603C),
            new Terminal.Theme(0xE0A86C, 0, Soft.PLUSH), new Terminal.Theme(0xFFD0E0, 0, Soft.MIMIMI), new Terminal.Theme(0xD8C684, 0, Soft.PAPER)};

    private static final Map<Character, Integer> TINTED = Map.of('1', 0xFFFFFF, '2', 0xBEBEBE, '3', 0x868686, '4', 0x585858);
    private static final Map<Character, Integer> FIXED = Map.of('o', 0x1C202B, 'd', 0x0B0D13, 'w', 0xFFFFFF,
            'r', 0xFF5468, 'y', 0xFFD35A, 'g', 0x4BE38A, 'b', 0x4DA3FF, 'p', 0xB48CFF, 'k', 0xFF9EC4);
    private static final int OUTLINE = 0xFF0B0D13;

    private static final Map<String, String> ICONS = new LinkedHashMap<>();

    static {
        // Lumi keeps her own minimalist look whatever happens to the other icons.
        ICONS.put("key/lumi", "M3:......yy/.....yyy/....yydy/....yydy/....yyyy/.....yyy/......22/......22");
        // Lumi is a plain little bulb everywhere except for her face in chat (see Hud).
        ICONS.put("core/lumi", "M1:.....yyy/....yyyy/...yyyyy/...yyyyy/...yyyyy/...yyyyy/...yyyyy/....yyyy/....yyyy/.....yyy/.....222/.....333/.....222/......33+F3:.....ww/....ww/....w");
    }

    private static Path root;

    public static void main(String[] args) throws IOException {
        root = Path.of(args[0]);
        write("pack.mcmeta", """
                {
                  "pack": {
                    "description": "Oculus // нейроинтерфейс",
                    "min_format": 97,
                    "max_format": 200
                  },
                  "overlays": {
                    "entries": [ { "min_format": 97, "max_format": 97, "directory": "%s" } ]
                  }
                }
                """.formatted(Glass.FOLDER));
        Glass.write();
        Map<String, BufferedImage[]> icons = Icons.draw();
        ICONS.forEach((name, drawing) -> icons.put(name, draw(name, drawing)));
        for (int filled = 0; filled <= 3; filled++) {
            icons.put("gui/bar_" + filled, bar(filled));
        }
        for (Map.Entry<String, BufferedImage[]> icon : icons.entrySet()) {
            item(icon.getKey(), icon.getValue());
        }
        // The mechanic's tool is a real item, so it must also look right without the pack: a debug
        // stick turns into our model by its custom_model_data string.
        write("assets/minecraft/items/debug_stick.json", """
                {
                  "model": {
                    "type": "minecraft:select",
                    "property": "minecraft:custom_model_data",
                    "cases": [
                      { "when": "oculus_tool", "model": { "type": "minecraft:model", "model": "oculus:item/tool/held" } }
                    ],
                    "fallback": { "type": "minecraft:model", "model": "minecraft:item/debug_stick" }
                  }
                }
                """);
        Guard.solderingIron();
        Mycel.pulled();

        // F001: from the title to the terminal's left edge; F002: back to the title after it. F003 and
        // F004 are the same for the bigger casing of the bank.
        int side = Terminal.SIDE + 8;
        int bankSide = Vault.SIDE + 8;
        int softSide = Soft.SIDE + 8;
        StringBuilder font = new StringBuilder("{\n  \"providers\": [\n    { \"type\": \"space\", \"advances\": { \"")
                .append(Hud.code(0xF001)).append("\": ").append(-side).append(", \"")
                .append(Hud.code(0xF002)).append("\": ").append(side - Terminal.WIDTH - 1).append(", \"")
                .append(Hud.code(0xF003)).append("\": ").append(-bankSide).append(", \"")
                .append(Hud.code(0xF004)).append("\": ").append(bankSide - Vault.WIDTH - 1).append(", \"")
                .append(Hud.code(0xF005)).append("\": ").append(-softSide).append(", \"")
                .append(Hud.code(0xF006)).append("\": ").append(softSide - Soft.WIDTH - 1).append(" } }");
        for (Terminal.Screen screen : Terminal.Screen.values()) {
            boolean bank = screen == Terminal.Screen.BANK;
            for (int i = 0; i < THEMES.length; i++) {
                String name = screen.name().toLowerCase(Locale.ROOT) + "_" + i;
                boolean soft = THEMES[i].skin() != null;
                image("assets/oculus/textures/gui/" + name + ".png",
                        bank ? Vault.window(THEMES[i]) : Terminal.window(THEMES[i], screen));
                font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:gui/").append(name)
                        .append(".png\", \"height\": ").append(bank ? Vault.HEIGHT : soft ? Soft.HEIGHT : Terminal.HEIGHT)
                        .append(", \"ascent\": ").append(13 + (bank ? Vault.TOP : soft ? Soft.TOP : Terminal.TOP))
                        .append(", \"chars\": [\"").append(Hud.code(0xE000 + 0x100 * screen.ordinal() + i)).append("\"] }");
            }
        }
        for (Bank.Panel panel : Bank.Panel.values()) { // the bank without an implant has no themes
            String name = "office_" + panel.name().toLowerCase(Locale.ROOT);
            image("assets/oculus/textures/gui/" + name + ".png", Office.window(panel));
            font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:gui/").append(name)
                    .append(".png\", \"height\": ").append(Vault.HEIGHT).append(", \"ascent\": ").append(13 + Vault.TOP)
                    .append(", \"chars\": [\"").append(Hud.code(Office.BACKGROUNDS + panel.ordinal())).append("\"] }");
        }
        for (int i = 0; i < 2; i++) { // neither has the mycelium
            String name = i == 0 ? "mycel_main" : "mycel_list";
            image("assets/oculus/textures/gui/" + name + ".png", Mycel.window(i == 1));
            font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:gui/").append(name)
                    .append(".png\", \"height\": ").append(Terminal.HEIGHT).append(", \"ascent\": ").append(13 + Terminal.TOP)
                    .append(", \"chars\": [\"").append(Hud.code(Mycel.BACKGROUNDS + i)).append("\"] }");
        }
        for (int i = 0; i < 6; i++) { // what it lets grow on the windows of an implant
            boolean bank = i > 2;
            String name = (bank ? "growth_bank_" : "growth_") + (i % 3 + 1);
            image("assets/oculus/textures/gui/" + name + ".png", Mycel.growth(i % 3 + 1, bank));
            font.append(",\n    { \"type\": \"bitmap\", \"file\": \"oculus:gui/").append(name)
                    .append(".png\", \"height\": ").append(bank ? Vault.HEIGHT : Terminal.HEIGHT)
                    .append(", \"ascent\": ").append(13 + (bank ? Vault.TOP : Terminal.TOP))
                    .append(", \"chars\": [\"").append(Hud.code((bank ? 0xE610 : 0xE600) + i % 3)).append("\"] }");
        }
        Brochure.write(font, THEMES);
        write("assets/oculus/font/gui.json", font.append("\n  ]\n}\n").toString());
        Hud.write();
        Heat.write();
        Guard.write();
        Mycel.write();
        Npc.write();
        Bank.write();
        Holo.write();
        Flow.write();
        Film.write();
        // Plates are boss bar titles; this empties the bar under them (blue bars only).
        image("assets/minecraft/textures/gui/sprites/boss_bar/blue_background.png",
                new BufferedImage(182, 5, BufferedImage.TYPE_INT_ARGB));

        // Built from the game's own shaders. The only GLSL of ours is in Glass, for one version of the game.
        write("assets/oculus/post_effect/implant_blur.json", effect(
                blur("minecraft:main", "swap", 1, 0, 7), blur("swap", "minecraft:main", 0, 1, 7),
                convolve("0.45, 0.35, 0.10", "0.15, 0.70, 0.20", "0.15, 0.45, 0.55"), blit()));
        write("assets/oculus/post_effect/glitch.json", effect(
                convolve("0.85, 0.05, 0.10", "0.05, 0.80, 0.25", "0.20, 0.10, 0.95"), bits(64, 3)));
        write("assets/oculus/post_effect/mycelium.json", effect(
                blur("minecraft:main", "swap", 1, 0, 3), blur("swap", "minecraft:main", 0, 1, 3),
                convolve("0.25, 0.15, 0.10", "0.15, 0.55, 0.25", "0.25, 0.50, 0.70"), blit()));
        if (args.length > 1) {
            preview(Path.of(args[1]), icons);
        }
        System.out.println(icons.size() + " icons, " + THEMES.length + " themes");
    }

    // ── icons ────────────────────────────────────────────────────

    private static void item(String name, BufferedImage[] layers) throws IOException {
        image("assets/oculus/textures/item/" + name + ".png", layers[0]);
        image("assets/oculus/textures/item/" + name + "_detail.png", layers[1]);
        write("assets/oculus/models/item/" + name + ".json", """
                {
                  "parent": "minecraft:item/generated",
                  "textures": {
                    "layer0": "oculus:item/%1$s",
                    "layer1": "oculus:item/%1$s_detail"
                  }
                }
                """.formatted(name));
        write("assets/oculus/items/" + name + ".json", """
                {
                  "model": {
                    "type": "minecraft:model",
                    "model": "oculus:item/%s",
                    "tints": [
                      { "type": "minecraft:custom_model_data", "index": 0, "default": -1 },
                      { "type": "minecraft:custom_model_data", "index": 1, "default": -1 }
                    ]
                  }
                }
                """.formatted(name));
    }

    /** Lit divisions of a gauge; the unlit ones are part of the CORE screen. */
    private static BufferedImage[] bar(int filled) {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < filled; i++) {
            int left = 1 + i * 6;
            for (int y = 3; y <= 12; y++) {
                for (int x = left; x <= left + 2; x++) {
                    image.setRGB(x, y, x == left || y == 3 ? 0xFFFFFFFF : y == 12 ? 0xFF8A8A8A : 0xFFD0D0D0);
                }
            }
        }
        return new BufferedImage[] {image, new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)};
    }

    private static BufferedImage[] draw(String name, String drawing) {
        BufferedImage tinted = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        BufferedImage detail = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        boolean flip = drawing.startsWith("R");
        for (String part : drawing.isEmpty() ? List.<String>of() : List.of((flip ? drawing.substring(1) : drawing).split("\\+"))) {
            int colon = part.indexOf(':');
            boolean mirror = part.charAt(0) == 'M';
            int y = Integer.parseInt(part.substring(1, colon));
            for (String row : part.substring(colon + 1).split("/")) {
                if (row.length() > (mirror ? 8 : 16) || y > 15) {
                    throw new IllegalStateException(name + ": row '" + row + "' at " + y + " does not fit");
                }
                for (int x = 0; x < row.length(); x++) {
                    int column = flip ? 15 - x : x;
                    dot(tinted, detail, column, y, row.charAt(x), name);
                    if (mirror) {
                        dot(tinted, detail, 15 - column, y, row.charAt(x), name);
                    }
                }
                y++;
            }
        }
        outline(tinted, detail);
        return new BufferedImage[] {tinted, detail};
    }

    /** A dark line around everything drawn so far. */
    static void outline(BufferedImage tinted, BufferedImage detail) {
        int size = tinted.getWidth();
        boolean[][] filled = new boolean[size][size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                filled[y][x] = tinted.getRGB(x, y) != 0 || detail.getRGB(x, y) != 0;
            }
        }
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean edge = (x > 0 && filled[y][x - 1]) || (x < size - 1 && filled[y][x + 1])
                        || (y > 0 && filled[y - 1][x]) || (y < size - 1 && filled[y + 1][x]);
                if (!filled[y][x] && edge) {
                    detail.setRGB(x, y, OUTLINE);
                }
            }
        }
    }

    private static void dot(BufferedImage tinted, BufferedImage detail, int x, int y, char c, String name) {
        if (c == '.') {
            return;
        }
        Integer shade = TINTED.get(c);
        Integer color = FIXED.get(c);
        if (shade == null && color == null) {
            throw new IllegalStateException(name + ": unknown color '" + c + "'");
        }
        tinted.setRGB(x, y, shade == null ? 0 : 0xFF000000 | shade);
        detail.setRGB(x, y, color == null ? 0 : 0xFF000000 | color);
    }

    static int mix(int from, int to, double amount) {
        int result = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = from >> shift & 255;
            int b = to >> shift & 255;
            result |= (int) Math.round(a + (b - a) * amount) << shift;
        }
        return result;
    }

    private static String effect(String... passes) {
        return "{\n  \"targets\": { \"swap\": {} },\n  \"passes\": [\n" + String.join(",\n", passes) + "\n  ]\n}\n";
    }

    private static String pass(String shader, String in, String out, boolean bilinear, String block, String uniforms) {
        return """
                    {
                      "vertex_shader": "minecraft:core/screenquad",
                      "fragment_shader": "minecraft:post/%s",
                      "inputs": [ { "sampler_name": "In", "target": "%s"%s } ],
                      "output": "%s",
                      "uniforms": { "%s": [ %s ] }
                    }""".formatted(shader, in, bilinear ? ", \"bilinear\": true" : "", out, block, uniforms);
    }

    private static String uniform(String name, String type, String value) {
        return "{ \"name\": \"" + name + "\", \"type\": \"" + type + "\", \"value\": " + value + " }";
    }

    private static String blur(String in, String out, int dx, int dy, int radius) {
        return pass("box_blur", in, out, true, "BlurConfig", uniform("BlurDir", "vec2", "[ " + dx + ".0, " + dy + ".0 ]")
                + ", " + uniform("Radius", "float", radius + ".0"));
    }

    private static String convolve(String red, String green, String blue) {
        return pass("color_convolve", "minecraft:main", "swap", false, "ColorConfig",
                uniform("RedMatrix", "vec3", "[ " + red + " ]") + ", " + uniform("GreenMatrix", "vec3", "[ " + green + " ]")
                        + ", " + uniform("BlueMatrix", "vec3", "[ " + blue + " ]"));
    }

    private static String bits(int resolution, int mosaic) {
        return pass("bits", "swap", "minecraft:main", false, "BitsConfig",
                uniform("Resolution", "float", resolution + ".0") + ", " + uniform("MosaicSize", "float", mosaic + ".0"));
    }

    private static String blit() {
        return pass("blit", "swap", "minecraft:main", false, "BlitConfig",
                uniform("ColorModulate", "vec4", "[ 1.0, 1.0, 1.0, 1.0 ]"));
    }

    // ── output ───────────────────────────────────────────────────

    static void write(String path, String text) throws IOException {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    static void image(String path, BufferedImage image) throws IOException {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        ImageIO.write(image, "png", file.toFile());
    }

    private static void preview(Path folder, Map<String, BufferedImage[]> icons) throws IOException {
        Files.createDirectories(folder);
        // Slot -> icon, "+" = a button in a socket of the bank. The same places as in the menus.
        Map<Integer, String> main = new HashMap<>(Map.of(4, "gui/status", 20, "app/vault", 22, "app/echo", 24, "app/vector",
                38, "app/nexus", 40, "app/pulse", 42, "app/core", 49, "gui/power"));
        Map<Integer, String> app = new HashMap<>(Map.of(2, "note/all", 3, "note/events", 4, "note/lore", 5, "note/announcements",
                6, "note/archive", 49, "gui/back", 19, "note/events", 20, "note/lore", 21, "note/page", 48, "gui/previous"));
        app.put(50, "gui/next");
        Map<Integer, String> core = new HashMap<>(Map.of(46, "core/theme", 47, "core/boot", 49, "gui/back",
                51, "core/lumi", 52, "core/glitch", 48, "core/dossier", 50, "core/journal"));
        List<String> rows = List.of("core/health", "core/food", "core/heat", "core/integrity", "core/firmware");
        int[] levels = {13, 15, 4, 7, 10};
        for (int row = 0; row < 5; row++) {
            core.put(row * 9, "core/info");
            core.put(row * 9 + 1, rows.get(row));
            core.put(row * 9 + 7, "core/plus");
            for (int i = 0; i < 5; i++) {
                core.put(row * 9 + 2 + i, "gui/bar_" + Math.clamp(levels[row] - i * 3, 0, 3));
            }
        }
        Map<Integer, String> bank = new HashMap<>(Map.of(18, "+bank/deposit", 20, "+bank/withdraw", 22, "+bank/transfer",
                24, "+bank/donate", 36, "+bank/history", 38, "+bank/invoice", 40, "+bank/donors", 42, "+bank/treasury", 53, "gui/back"));
        Map<Integer, String> fined = new HashMap<>(bank);
        bank.remove(42);
        fined.putAll(Map.of(46, "+bank/fine", 50, "+bank/gavel"));
        Map<Integer, String> list = Map.of(9, "bank/in", 10, "bank/out", 11, "bank/fine", 12, "bank/in",
                50, "bank/up", 51, "bank/down", 53, "gui/back", 45, "contract/create");
        Map<Integer, String> treasury = Map.of(18, "+bank/donate", 20, "+bank/history", 22, "+bank/donors", 24, "+bank/invoice",
                38, "+bank/withdraw", 40, "+bank/transfer", 53, "gui/back");
        Map<Integer, String> amounts = new HashMap<>(Map.of(53, "gui/back", 42, "+bank/custom"));
        for (int slot : new int[] {18, 20, 22, 24, 36, 38, 40}) {
            amounts.put(slot, "+bank/ore");
        }

        int scale = 3;
        List<Map<Integer, String>> contents = List.of(main, core, app, main, bank, fined, list, treasury, amounts, list);
        List<Terminal.Screen> screens = List.of(Terminal.Screen.MAIN, Terminal.Screen.CORE, Terminal.Screen.APP, Terminal.Screen.MAIN);
        int[] colors = {7, 7, 7, 6, 7, 1, 7, 9, 0, 2};
        String[] captions = {"БАНК", "БАНК", "ВЫПИСКА", "КАЗНА", "ВЫВОД", "ШТРАФЫ"};
        Bank.Panel[] panels = {Bank.Panel.ACCOUNT, Bank.Panel.ACCOUNT, Bank.Panel.LIST, Bank.Panel.TREASURY, Bank.Panel.ACCOUNT, Bank.Panel.TREASURY_LIST};
        for (int sheet = 0; sheet < 2; sheet++) {
            boolean vault = sheet == 1;
            int side = vault ? Vault.SIDE : Terminal.SIDE;
            int above = vault ? Vault.TOP : Terminal.TOP;
            int width = 176 + 2 * side;
            int height = above + 140;
            int count = vault ? 6 : 4;
            BufferedImage windows = new BufferedImage(width * scale * 2, height * scale * count / 2, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = windows.createGraphics();
            for (int i = 0; i < count; i++) {
                Terminal.Theme theme = THEMES[colors[sheet * 4 + i]];
                BufferedImage window = vault ? Vault.window(theme) : Terminal.window(theme, screens.get(i));
                Graphics2D w = window.createGraphics();
                w.translate(side, above);
                int tint = theme.rgb();
                Bank.Metal metal = vault ? panels[i].metal : null;
                if (vault) {
                    tint = metal == Bank.MALACHITE ? 0xCDEBB0 : 0xF2C691;
                    w.drawImage(Bank.panel(panels[i]), Bank.LEFT, Bank.TOP, null);
                    new Terminal.Canvas(window, theme, side, above)
                            .text(captions[i], Bank.CENTER - (captions[i].length() * 6 - 1) / 2, Bank.CAPTION_TOP, 1, metal.screen());
                    for (int button : panels[i].list ? new int[0] : new int[] {0, 3, 1, 2}) {
                        w.drawImage(Bank.wire(metal, button), 7, Bank.WIRE_TOP, null);
                    }
                    BufferedImage digits = tinted(Bank.digits(), tint);
                    String number = i == 4 ? "100" : i == 1 ? "0" : "12480";
                    int length = number.length() * 12 + (number.length() > 3 ? 4 : 0) + 5 + Bank.CURRENCY;
                    int x = Bank.CENTER - length / 2;
                    for (int d = 0; d < number.length(); d++) {
                        x += d > 0 && (number.length() - d) % 3 == 0 ? 4 : 0;
                        w.drawImage(digits.getSubimage((number.charAt(d) - '0') * Bank.DIGIT, 0, Bank.DIGIT, 15), x, Bank.DIGITS_TOP, null);
                        x += 12;
                    }
                    w.drawImage(tinted(Bank.currency(), tint), x + 5, Bank.DIGITS_TOP, null);
                }
                Map<Integer, String> all = new HashMap<>(contents.get(sheet * 4 + i));
                all.put(26, "key/home");
                all.put(35, "key/theme");
                all.put(44, "key/lumi");
                for (int slot : all.keySet()) {
                    if (all.get(slot).startsWith("+")) {
                        boolean wired = slot / 9 == 4;
                        w.drawImage(Bank.socket(slot == 46 ? null : metal, wired), 7 + slot % 9 * 18,
                                17 + slot / 9 * 18 - (wired ? 18 : 0), null);
                    }
                }
                w.dispose();
                int left = i % 2 * width * scale;
                int top = i / 2 * height * scale;
                g.setClip(left, top, width * scale, height * scale);
                g.drawImage(window, left, top, width * scale, window.getHeight() * scale, null);
                int color = tint;
                all.forEach((slot, icon) -> {
                    icon(g, icons.get(icon.startsWith("+") ? icon.substring(1) : icon), left + (side + 8 + slot % 9 * 18) * scale,
                            top + (above + 18 + slot / 9 * 18) * scale, 16 * scale, color);
                });
            }
            g.dispose();
            ImageIO.write(windows, "png", folder.resolve(vault ? "bank.png" : "windows.png").toFile());
        }
        List<Map<Integer, String>> grown = List.of(
                Map.of(4, "mycel/status", 20, "mycel/sense", 22, "mycel/whisper", 24, "mycel/mark", 38, "mycel/cough", 40, "mycel/memory",
                        42, "mycel/network", 49, "mycel/close"),
                Map.of(3, "mycel/memory", 4, "mycel/mark", 5, "mycel/network", 19, "mycel/whisper", 20, "mycel/death", 21, "mycel/joined",
                        22, "mycel/mark_own", 23, "mycel/away", 49, "gui/back", 50, "gui/next"));
        BufferedImage mycel = new BufferedImage(Terminal.WIDTH * scale * 2, Terminal.HEIGHT * scale, BufferedImage.TYPE_INT_ARGB);
        Graphics2D m = mycel.createGraphics();
        for (int i = 0; i < 2; i++) {
            int left = i * Terminal.WIDTH * scale;
            m.drawImage(Mycel.window(i == 1), left, 0, Terminal.WIDTH * scale, Terminal.HEIGHT * scale, null);
            grown.get(i).forEach((slot, icon) -> icon(m, icons.get(icon), left + (Terminal.SIDE + 8 + slot % 9 * 18) * scale,
                    (Terminal.TOP + 18 + slot / 9 * 18) * scale, 16 * scale, 0x9FE0FF));
        }
        m.dispose();
        ImageIO.write(mycel, "png", folder.resolve("mycel.png").toFile());
        BufferedImage shared = new BufferedImage(Vault.WIDTH * scale * 2, Vault.HEIGHT * scale * 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D o = shared.createGraphics();
        for (int i = 0; i < 4; i++) {
            boolean vault = i == 3;
            int left = i % 2 * Vault.WIDTH * scale;
            int above = i / 2 * Vault.HEIGHT * scale;
            BufferedImage[] both = {vault ? Vault.window(THEMES[1]) : Terminal.window(THEMES[i == 0 ? 7 : 6], Terminal.Screen.MAIN),
                    Mycel.growth(vault ? 3 : i + 1, vault)};
            for (BufferedImage layer : both) {
                o.drawImage(layer, left, above, layer.getWidth() * scale, layer.getHeight() * scale, null);
            }
            if (!vault) {
                Map<Integer, String> tiles = new HashMap<>(main);
                tiles.putAll(Map.of(26, "key/home", 35, "key/theme", 44, "key/lumi", 31, "mycel/status", 20, "mycel/covered"));
                tiles.forEach((slot, icon) -> icon(o, icons.get(icon), left + (Terminal.SIDE + 8 + slot % 9 * 18) * scale,
                        above + (Terminal.TOP + 18 + slot / 9 * 18) * scale, 16 * scale, 0xC0B070));
            }
        }
        o.dispose();
        ImageIO.write(shared, "png", folder.resolve("shared.png").toFile());
        int rgb = THEMES[7].rgb();
        BufferedImage hud = new BufferedImage(Hud.TITLE * 3, 420, BufferedImage.TYPE_INT_RGB);
        Graphics2D h = hud.createGraphics();
        h.setColor(new Color(0x7FA7D8));
        h.fillRect(0, 0, hud.getWidth(), hud.getHeight());
        h.drawImage(Hud.casing(Hud.PLATE, 20, 3), 20, 10, Hud.PLATE * 3, 60, null);
        h.drawImage(tinted(Hud.glass(Hud.PLATE, 20, 3, null), rgb), 20, 10, Hud.PLATE * 3, 60, null);
        h.drawImage(Hud.casing(Hud.TITLE, 92, 7), 0, 90, Hud.TITLE * 3, 276, null);
        h.drawImage(tinted(Hud.glass(Hud.TITLE, 92, 7, "МАРШРУТ ПРОЙДЕН"), rgb), 0, 90, Hud.TITLE * 3, 276, null);
        int at = 10;
        for (String file : List.of("lumi", "icons", "digits")) {
            BufferedImage part = ImageIO.read(root.resolve("assets/oculus/textures/hud/" + file + ".png").toFile());
            h.drawImage(part, at, 376, part.getWidth() * 4, part.getHeight() * 4, null);
            at += part.getWidth() * 4 + 20;
        }
        h.dispose();
        ImageIO.write(hud, "png", folder.resolve("hud.png").toFile());

        BufferedImage sheet = new BufferedImage(10 * 100, (icons.size() + 9) / 10 * 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D s = sheet.createGraphics();
        s.setColor(new Color(0x3A3830));
        s.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        int n = 0;
        for (BufferedImage[] layers : icons.values()) {
            icon(s, layers, n % 10 * 100 + 2, n / 10 * 100 + 2, 96, rgb);
            n++;
        }
        s.dispose();
        ImageIO.write(sheet, "png", folder.resolve("icons.png").toFile());

        List<String> names = List.of("panel_1", "panel_2", "panel_3", "panel_4", "panel_4_glitch", "board", "notice",
                "ribbon", "button", "button_hot", "lumi_plate", "lumi", "eye_0", "eye_1", "eye_2");
        BufferedImage holo = new BufferedImage(1500, 1560, BufferedImage.TYPE_INT_RGB);
        Graphics2D p = holo.createGraphics();
        p.setColor(new Color(0x6C8F5A));
        p.fillRect(0, 0, holo.getWidth(), holo.getHeight());
        for (int i = 0; i < names.size(); i++) {
            BufferedImage part = seeThrough(ImageIO.read(root.resolve("assets/oculus/textures/holo/" + names.get(i) + ".png").toFile()),
                    names.get(i).equals("lumi") ? 0xFFFFFF : new int[] {0xD8CC90, 0x35D6F0, 0xFF8A5C, 0xFF4FD8}[i % 4]);
            boolean big = i < 7;
            p.drawImage(part, big ? 10 + i % 2 * 740 : 20 + (i - 7) % 4 * 370, big ? 10 + i / 2 * 350 : 1400 + (i - 7) / 4 * 80,
                    part.getWidth() * (big ? 3 : 2), part.getHeight() * (big ? 2 : 2), null);
        }
        p.dispose();
        ImageIO.write(holo, "png", folder.resolve("holo.png").toFile());
    }

    /** A grey picture in the color of a theme, with its own transparency. */
    private static BufferedImage seeThrough(BufferedImage grey, int tint) {
        BufferedImage result = new BufferedImage(grey.getWidth(), grey.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < grey.getHeight(); y++) {
            for (int x = 0; x < grey.getWidth(); x++) {
                int source = grey.getRGB(x, y);
                int rgb = 0;
                for (int shift = 16; shift >= 0; shift -= 8) {
                    rgb |= (source >> shift & 255) * (tint >> shift & 255) / 255 << shift;
                }
                result.setRGB(x, y, source & 0xFF000000 | rgb);
            }
        }
        return result;
    }

    private static void icon(Graphics2D g, BufferedImage[] layers, int x, int y, int size, int tint) {
        g.drawImage(tinted(layers[0], tint), x, y, size, size, null);
        g.drawImage(layers[1], x, y, size, size, null);
    }

    private static BufferedImage tinted(BufferedImage grey, int tint) {
        BufferedImage result = new BufferedImage(grey.getWidth(), grey.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < grey.getHeight(); y++) {
            for (int x = 0; x < grey.getWidth(); x++) {
                int source = grey.getRGB(x, y);
                if (source >>> 24 > 25) {
                    result.setRGB(x, y, 0xFF000000 | mix(0, tint, (source & 255) / 255.0));
                }
            }
        }
        return result;
    }
}
