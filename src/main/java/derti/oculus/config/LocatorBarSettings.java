package derti.oculus.config;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.jspecify.annotations.Nullable;

/**
 * PULSE ({@code locator-bar}): the vanilla locator bar and what players may change about it.
 *
 * @param invisibleSeconds         how long invisibility lasts, 0 for no limit
 * @param invisibleCooldownSeconds pause after it ends before it can be used again
 * @param routePointColor          RGB of the VECTOR route point, or {@code null} when it is not shown
 */
public record LocatorBarSettings(
        int updateIntervalTicks,
        int invisibleSeconds,
        int invisibleCooldownSeconds,
        @Nullable Integer routePointColor,
        boolean includeTeam,
        int maxFriends,
        List<MarkerColor> colors,
        Gui gui
) {

    public LocatorBarSettings {
        colors = List.copyOf(colors);
    }

    /** A marker color players can choose. */
    public record MarkerColor(int rgb, String name, Material material) {
    }

    public record Gui(
            String title,
            int statusSlot, IconSpec status,
            int toggleSlot, IconSpec toggleShown, IconSpec toggleHidden, String worldDisabled,
            int modeSlot, IconSpec modeAll, IconSpec modeFriends,
            int friendsSlot, IconSpec friends,
            int colorSlot, IconSpec color,
            int invisibleSlot, IconSpec invisibleOff, IconSpec invisibleOn, IconSpec invisibleCooldown,
            String unlimited,
            String colorsTitle, List<Integer> colorSlots, IconSpec colorEntry, int colorAutoSlot, IconSpec colorAuto,
            String autoName, String selected,
            String friendsTitle, List<Integer> friendSlots, IconSpec friendEntry, IconSpec candidateEntry,
            int friendsEmptySlot, IconSpec friendsEmpty
    ) {

        public Gui {
            colorSlots = List.copyOf(colorSlots);
            friendSlots = List.copyOf(friendSlots);
        }
    }

    static LocatorBarSettings parse(ConfigReader reader) {
        String b = "locator-bar";
        String g = b + ".gui";
        int size = FrameSettings.ROWS * ConfigReader.COLUMNS;

        Integer routeColor = reader.config().getBoolean(b + ".route-point.enabled", true)
                ? rgb(reader, b + ".route-point.color", reader.string(b + ".route-point.color", "#46C46E"))
                : null;

        List<MarkerColor> colors = new ArrayList<>();
        ConfigurationSection section = reader.config().getConfigurationSection(b + ".colors");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                String path = b + ".colors." + id;
                Integer rgb = rgb(reader, path + ".color", reader.string(path + ".color", ""));
                Material material = Material.matchMaterial(reader.string(path + ".material", "PAPER"));
                if (material == null || !material.isItem() || material.isAir()) {
                    reader.warn(path + ".material", "is not an item, using PAPER");
                    material = Material.PAPER;
                }
                if (rgb != null) {
                    colors.add(new MarkerColor(rgb, reader.string(path + ".name", id), material));
                }
            }
        }

        Gui gui = new Gui(
                reader.string(g + ".title", "Radar"),
                reader.slot(g + ".status.slot", 4, size),
                reader.requireIcon(g + ".status.icon", Material.RECOVERY_COMPASS),
                reader.slot(g + ".toggle.slot", 22, size),
                reader.requireIcon(g + ".toggle.shown", Material.ENDER_EYE),
                reader.requireIcon(g + ".toggle.hidden", Material.ENDER_PEARL),
                reader.string(g + ".world-disabled", ""),
                reader.slot(g + ".mode.slot", 28, size),
                reader.requireIcon(g + ".mode.everyone", Material.SPYGLASS),
                reader.requireIcon(g + ".mode.friends", Material.NAME_TAG),
                reader.slot(g + ".friends.slot", 30, size),
                reader.requireIcon(g + ".friends.icon", Material.PLAYER_HEAD),
                reader.slot(g + ".color.slot", 32, size),
                reader.requireIcon(g + ".color.icon", Material.BRUSH),
                reader.slot(g + ".invisible.slot", 34, size),
                reader.requireIcon(g + ".invisible.inactive", Material.GLASS_BOTTLE),
                reader.requireIcon(g + ".invisible.active", Material.POTION),
                reader.requireIcon(g + ".invisible.cooldown", Material.CLOCK),
                reader.string(g + ".invisible.unlimited", "∞"),
                reader.string(g + ".color-menu.title", "Color"),
                reader.slots(g + ".color-menu.entry-slots", size),
                reader.requireIcon(g + ".color-menu.entry", Material.PAPER),
                reader.slot(g + ".color-menu.auto.slot", 40, size),
                reader.requireIcon(g + ".color-menu.auto.icon", Material.BUCKET),
                reader.string(g + ".color-menu.auto-name", ""),
                reader.string(g + ".color-menu.selected", ""),
                reader.string(g + ".friends-menu.title", "Friends"),
                reader.slots(g + ".friends-menu.entry-slots", size),
                reader.requireIcon(g + ".friends-menu.friend", Material.PLAYER_HEAD),
                reader.requireIcon(g + ".friends-menu.candidate", Material.PLAYER_HEAD),
                reader.slot(g + ".friends-menu.empty.slot", 31, size),
                reader.requireIcon(g + ".friends-menu.empty.icon", Material.GRAY_DYE));

        return new LocatorBarSettings(
                reader.intIn(b + ".update-interval-ticks", 5, 1, 100),
                reader.intIn(b + ".invisible.duration-seconds", 300, 0, 86_400),
                reader.intIn(b + ".invisible.cooldown-seconds", 900, 0, 604_800),
                routeColor,
                reader.config().getBoolean(b + ".friends.include-team", true),
                reader.intIn(b + ".friends.max", 50, 1, 500),
                colors,
                gui);
    }

    private static @Nullable Integer rgb(ConfigReader reader, String path, String value) {
        if (value.matches("#[0-9a-fA-F]{6}")) {
            return Integer.parseInt(value.substring(1), 16);
        }
        reader.warn(path, "'" + value + "' is not a color like #46C46E");
        return null;
    }
}
