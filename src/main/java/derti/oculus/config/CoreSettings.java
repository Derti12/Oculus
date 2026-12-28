package derti.oculus.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.jspecify.annotations.Nullable;

/** CORE: firmware levels, glitches, themes and the diagnostics screen. */
public record CoreSettings(
        boolean selfUpgrade,
        List<Firmware> firmware,
        Glitch glitch,
        Map<String, ThemeSpec> themes,
        String defaultTheme,
        @Nullable SoundSpec upgradeSound,
        Gui gui
) {

    /** Rows of the diagnostics screen, top to bottom. */
    public static final List<String> ROWS = List.of("health", "food", "heat", "integrity", "firmware");
    /** Window backgrounds drawn in the resource pack. */
    private static final int BACKGROUNDS = 10;

    /**
     * Firmware levels in order; the first is what every implant starts with.
     *
     * @param glitchMultiplier scales the chance of glitches at this level
     */
    public record Firmware(String name, List<String> features, int xpLevels, Map<Material, Integer> items,
                           double glitchMultiplier) {
    }

    public record Glitch(boolean enabled, int checkIntervalTicks, int cooldownSeconds, double lowHealth,
                         Map<String, Double> chances, List<String> phrases, List<SoundSpec> sounds,
                         @Nullable Key postEffect, int durationTicks) {
    }

    /** One gauge: the "i" cell explains it, the "+" cell does something about it. */
    public record Row(IconSpec icon, List<String> info, String plusName, List<String> plusLore) {
    }

    public record Gui(String title, Map<String, Row> rows, IconSpec info, IconSpec plus, String barName,
                      String upgradeMax, String upgradeCostXp, String upgradeCostItem, String upgradeAction,
                      String upgradeDisabled,
                      ButtonSpec themes, ButtonSpec boot, ButtonSpec dossier, ButtonSpec journal, ButtonSpec lumy,
                      ButtonSpec glitches,
                      String on, String off, String locked,
                      String themesTitle, List<Integer> themeSlots, List<String> themeLore, String themeSelected) {
    }

    public Firmware level(int level) {
        return firmware.get(Math.clamp(level, 1, firmware.size()) - 1);
    }

    /** The theme by id, or the default one if it was removed from the config. */
    public ThemeSpec theme(@Nullable String id) {
        ThemeSpec theme = id == null ? null : themes.get(id);
        return theme != null ? theme : themes.getOrDefault(defaultTheme, themes.values().iterator().next());
    }

    static CoreSettings parse(ConfigReader reader) {
        String base = "core";
        int size = FrameSettings.ROWS * ConfigReader.COLUMNS;

        List<Firmware> firmware = new ArrayList<>();
        for (int level = 1; reader.config().contains(base + ".firmware.levels.v" + level); level++) {
            String path = base + ".firmware.levels.v" + level;
            Map<Material, Integer> items = new LinkedHashMap<>();
            for (String name : reader.keys(path + ".cost.items", false)) {
                Material material = Material.matchMaterial(name);
                if (material == null || !material.isItem() || material.isAir()) {
                    reader.warn(path + ".cost.items", "'" + name + "' is not an item, ignored");
                    continue;
                }
                items.put(material, reader.intIn(path + ".cost.items." + name, 1, 1, 2304));
            }
            firmware.add(new Firmware(
                    reader.string(path + ".name", "v" + level),
                    reader.config().getStringList(path + ".features"),
                    reader.intIn(path + ".cost.xp-levels", 0, 0, 10_000),
                    items,
                    reader.doubleIn(path + ".glitch-multiplier", 1.0, 0.0, 10.0)));
        }
        if (firmware.isEmpty()) {
            reader.warn(base + ".firmware.levels", "no levels, using a single one");
            firmware.add(new Firmware("v1", List.of(), 0, Map.of(), 1.0));
        }

        Map<String, Double> chances = new LinkedHashMap<>();
        for (String cause : List.of("low-health", "storm", "nether")) {
            chances.put(cause, reader.doubleIn(base + ".glitches.chance." + cause, 0.0, 0.0, 1.0));
        }
        Glitch glitch = new Glitch(
                reader.config().getBoolean(base + ".glitches.enabled", true),
                reader.intIn(base + ".glitches.check-interval-ticks", 40, 10, 1200),
                reader.intIn(base + ".glitches.cooldown-seconds", 25, 1, 3600),
                reader.doubleIn(base + ".glitches.low-health", 6.0, 0.0, 1000.0),
                chances,
                reader.config().getStringList(base + ".glitches.phrases"),
                reader.soundList(base + ".glitches.sounds"),
                reader.key(reader.string(base + ".glitches.post-effect", "oculus:glitch"), base + ".glitches.post-effect"),
                reader.intIn(base + ".glitches.duration-ticks", 8, 1, 100));

        Map<String, ThemeSpec> themes = new LinkedHashMap<>();
        for (String id : reader.keys("themes.list", false)) {
            String path = "themes.list." + id;
            themes.put(id, new ThemeSpec(id,
                    reader.string(path + ".name", id),
                    reader.material(path + ".icon", Material.WHITE_DYE),
                    reader.color(path + ".primary", NamedTextColor.WHITE),
                    reader.color(path + ".secondary", NamedTextColor.GRAY),
                    reader.color(path + ".muted", NamedTextColor.DARK_GRAY),
                    reader.material(path + ".frame", Material.BLACK_STAINED_GLASS_PANE),
                    reader.material(path + ".scanline", Material.GRAY_STAINED_GLASS_PANE),
                    reader.intIn(path + ".background", 0, 0, BACKGROUNDS - 1),
                    reader.intIn(path + ".firmware", 1, 1, 100)));
        }
        if (themes.isEmpty()) {
            themes.put("mono", new ThemeSpec("mono", "mono", Material.WHITE_DYE, NamedTextColor.WHITE,
                    NamedTextColor.GRAY, NamedTextColor.DARK_GRAY, Material.BLACK_STAINED_GLASS_PANE,
                    Material.GRAY_STAINED_GLASS_PANE, 0, 1));
        }

        String g = base + ".gui";
        Map<String, Row> rows = new LinkedHashMap<>();
        for (String id : ROWS) {
            String path = g + ".rows." + id;
            rows.put(id, new Row(reader.requireIcon(path + ".icon", Material.PAPER),
                    reader.config().getStringList(path + ".info"),
                    reader.string(path + ".plus.name", ""),
                    reader.config().getStringList(path + ".plus.lore")));
        }
        Gui gui = new Gui(
                reader.string(g + ".title", "CORE"),
                rows,
                reader.requireIcon(g + ".info", Material.PAPER),
                reader.requireIcon(g + ".plus", Material.LIME_DYE),
                reader.string(g + ".bar", ""),
                reader.string(g + ".upgrade.max", ""),
                reader.string(g + ".upgrade.cost-xp", ""),
                reader.string(g + ".upgrade.cost-item", ""),
                reader.string(g + ".upgrade.action", ""),
                reader.string(g + ".upgrade.disabled", ""),
                reader.button(g + ".keys.themes", 46, size),
                reader.button(g + ".keys.boot", 47, size),
                reader.button(g + ".keys.dossier", 48, size),
                reader.button(g + ".keys.journal", 50, size),
                reader.button(g + ".keys.lumy", 51, size),
                reader.button(g + ".keys.glitches", 52, size),
                reader.string(g + ".status.enabled", ""),
                reader.string(g + ".status.disabled", ""),
                reader.string(g + ".status.locked", ""),
                reader.string("themes.gui.title", "Themes"),
                reader.slots("themes.gui.entry-slots", size),
                reader.config().getStringList("themes.gui.lore"),
                reader.string("themes.gui.selected", ""));

        return new CoreSettings(
                reader.config().getBoolean(base + ".firmware.self-upgrade", true),
                List.copyOf(firmware), glitch, themes, reader.string("themes.default", "terminal"),
                reader.sound(base + ".sounds.upgrade"),
                gui);
    }
}
