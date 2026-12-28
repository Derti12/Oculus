package derti.oculus.config;

import java.util.List;
import java.util.Locale;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Color;
import org.bukkit.Material;
import org.jspecify.annotations.Nullable;

/** Map / routes ({@code routes}): progress rules, particle visualization, HUD and GUI. */
public record RoutesSettings(
        int updateIntervalTicks,
        double nearDistance,
        double reachDistance,
        boolean resumeOnJoin,
        int minPoints,
        int maxPoints,
        Marker marker,
        Line line,
        int maxParticles,
        Hud hud,
        @Nullable SoundSpec startSound,
        @Nullable SoundSpec pointSound,
        @Nullable SoundSpec completeSound,
        @Nullable SoundSpec cancelSound,
        OculusSettings.@Nullable TitleSpec completeTitle,
        Gui gui
) {

    /**
     * @param height         marker height above the stored point (the admin's feet)
     * @param renderDistance markers farther than this are not sent at all
     */
    public record Marker(double height, float size, double radius, double renderDistance,
                         Color far, Color near, Color passed, Color preview) {
    }

    public record Line(Color color, float size, double spacing, double renderDistance) {
    }

    /**
     * @param plates           players with the resource pack see terminal plates instead of the boss bar
     * @param completeSubtitle text on the "route completed" plate
     */
    public record Hud(boolean enabled, BossBar.Color color, BossBar.Overlay overlay,
                      String title, String otherWorldTitle, boolean plates, String completeSubtitle) {
    }

    public record Gui(
            String title,
            List<Integer> entrySlots,
            IconSpec entry,
            String statusAvailable,
            String statusActive,
            String statusCompleted,
            String actionStart,
            String actionActive,
            int activeSlot,
            IconSpec active,
            int emptySlot,
            IconSpec empty
    ) {

        public Gui {
            entrySlots = List.copyOf(entrySlots);
        }
    }

    static RoutesSettings parse(ConfigReader reader) {
        String b = "routes";
        int size = FrameSettings.ROWS * ConfigReader.COLUMNS;

        double near = positive(reader, b + ".near-distance", 8.0);
        double reach = positive(reader, b + ".reach-distance", 2.0);
        if (reach > near) {
            reader.warn(b + ".reach-distance", "is larger than near-distance; points will never show yellow");
        }

        Marker marker = new Marker(
                reader.config().getDouble(b + ".marker.height", 1.2),
                (float) Math.clamp(reader.config().getDouble(b + ".marker.size", 1.3), 0.1, 4.0),
                Math.clamp(reader.config().getDouble(b + ".marker.radius", 0.25), 0.0, 2.0),
                positive(reader, b + ".marker.render-distance", 96.0),
                color(reader, b + ".marker.colors.far", 0xFF3B3B),
                color(reader, b + ".marker.colors.near", 0xFFD43B),
                color(reader, b + ".marker.colors.passed", 0x3BFF6A),
                color(reader, b + ".marker.colors.preview", 0xFFFFFF));

        Line line = new Line(
                color(reader, b + ".line.color", 0xFFFFFF),
                (float) Math.clamp(reader.config().getDouble(b + ".line.size", 0.7), 0.1, 4.0),
                Math.clamp(reader.config().getDouble(b + ".line.spacing", 0.5), 0.2, 5.0),
                positive(reader, b + ".line.render-distance", 40.0));

        BossBar.Color barColor = BossBar.Color.NAMES.value(reader.string(b + ".hud.color", "white").toLowerCase(Locale.ROOT));
        if (barColor == null) {
            reader.warn(b + ".hud.color", "unknown boss bar color, using white");
            barColor = BossBar.Color.WHITE;
        }
        BossBar.Overlay overlay = BossBar.Overlay.NAMES.value(reader.string(b + ".hud.overlay", "progress").toLowerCase(Locale.ROOT));
        if (overlay == null) {
            reader.warn(b + ".hud.overlay", "unknown overlay (progress, notched_6, notched_10, notched_12, notched_20), using progress");
            overlay = BossBar.Overlay.PROGRESS;
        }
        Hud hud = new Hud(
                reader.config().getBoolean(b + ".hud.enabled", true),
                barColor, overlay,
                reader.string(b + ".hud.title", "<name>"),
                reader.string(b + ".hud.other-world-title", "<name>"),
                reader.config().getBoolean(b + ".hud.plates", true),
                reader.string(b + ".complete-title.subtitle-resource-pack", "<name>"));

        OculusSettings.TitleSpec title = null;
        if (reader.config().getBoolean(b + ".complete-title.enabled", true)) {
            title = new OculusSettings.TitleSpec(
                    reader.string(b + ".complete-title.title", ""),
                    reader.string(b + ".complete-title.subtitle", ""),
                    Math.max(0, reader.config().getInt(b + ".complete-title.fade-in-ticks", 10)),
                    Math.max(0, reader.config().getInt(b + ".complete-title.stay-ticks", 50)),
                    Math.max(0, reader.config().getInt(b + ".complete-title.fade-out-ticks", 20)));
        }

        String g = b + ".gui";
        List<Integer> entrySlots = reader.slots(g + ".entry-slots", size);
        if (entrySlots.isEmpty()) {
            reader.warn(g + ".entry-slots", "no valid slots, using 19-25, 28-34, 37-43");
            for (int row = 2; row <= 4; row++) {
                for (int column = 1; column <= 7; column++) {
                    entrySlots.add(row * 9 + column);
                }
            }
        }
        Gui gui = new Gui(
                reader.string(g + ".title", "Routes"),
                entrySlots,
                reader.requireIcon(g + ".entry", Material.MAP),
                reader.string(g + ".status.available", ""),
                reader.string(g + ".status.active", ""),
                reader.string(g + ".status.completed", ""),
                reader.string(g + ".action.start", ""),
                reader.string(g + ".action.active", ""),
                reader.slot(g + ".active.slot", 4, size),
                reader.requireIcon(g + ".active.icon", Material.RECOVERY_COMPASS),
                reader.slot(g + ".empty.slot", 31, size),
                reader.requireIcon(g + ".empty.icon", Material.GRAY_DYE));

        return new RoutesSettings(
                reader.intIn(b + ".update-interval-ticks", 10, 2, 100),
                near,
                reach,
                reader.config().getBoolean(b + ".resume-on-join", true),
                reader.intIn(b + ".min-points", 2, 2, 1000),
                reader.intIn(b + ".max-points", 200, 2, 1000),
                marker,
                line,
                reader.intIn(b + ".max-particles-per-update", 600, 50, 5000),
                hud,
                reader.sound(b + ".sounds.start"),
                reader.sound(b + ".sounds.point"),
                reader.sound(b + ".sounds.complete"),
                reader.sound(b + ".sounds.cancel"),
                title,
                gui);
    }

    private static double positive(ConfigReader reader, String path, double fallback) {
        double value = reader.config().getDouble(path, fallback);
        if (value <= 0) {
            reader.warn(path, "must be positive, using " + fallback);
            return fallback;
        }
        return value;
    }

    /** Parses {@code "#RRGGBB"}. */
    private static Color color(ConfigReader reader, String path, int fallback) {
        String value = reader.string(path, "");
        String hex = value.startsWith("#") ? value.substring(1) : value;
        if (hex.length() == 6) {
            try {
                return Color.fromRGB(Integer.parseInt(hex, 16));
            } catch (NumberFormatException e) {
                // fall through to the warning
            }
        }
        if (!value.isEmpty()) {
            reader.warn(path, "'" + value + "' is not a #RRGGBB color");
        }
        return Color.fromRGB(fallback);
    }
}
