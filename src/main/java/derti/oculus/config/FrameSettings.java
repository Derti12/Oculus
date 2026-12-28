package derti.oculus.config;

import java.util.List;
import org.bukkit.Material;

/**
 * Shared look of application screens ({@code gui.app-frame}): a 6-row decorative grid and the
 * navigation buttons every application uses, so all apps keep one visual style.
 */
public record FrameSettings(
        List<String> pattern,
        int backSlot, IconSpec back,
        int previousSlot, IconSpec previous,
        int nextSlot, IconSpec next
) {

    public static final int ROWS = 6;

    public FrameSettings {
        pattern = List.copyOf(pattern);
    }

    static FrameSettings parse(ConfigReader reader) {
        String base = "gui.app-frame";
        int size = ROWS * ConfigReader.COLUMNS;
        return new FrameSettings(
                reader.pattern(base + ".pattern", ROWS),
                reader.slot(base + ".navigation.back.slot", 49, size),
                reader.requireIcon(base + ".navigation.back.icon", Material.ARROW),
                reader.slot(base + ".navigation.previous.slot", 48, size),
                reader.requireIcon(base + ".navigation.previous.icon", Material.ARROW),
                reader.slot(base + ".navigation.next.slot", 50, size),
                reader.requireIcon(base + ".navigation.next.icon", Material.ARROW));
    }
}
