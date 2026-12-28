package derti.oculus.config;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Notes application ({@code notes}): limits, date input, categories and GUI layout.
 * Categories are keyed by the upper-case name of {@code NoteCategory}.
 */
public record NotesSettings(
        boolean hideScheduled,
        int maxTitleLength,
        int maxLines,
        int maxLineLength,
        int linesPerPage,
        int previewLines,
        int wrapWidth,
        List<DateTimeFormatter> dateInputFormats,
        List<String> dateInputPatterns,
        Map<String, Category> categories,
        Gui gui
) {

    public record Category(String name, int tabSlot, IconSpec icon) {
    }

    public record Gui(
            String listTitle,
            String viewTitle,
            int allTabSlot,
            IconSpec allTab,
            Set<String> allTabExcludes,
            String tabSelected,
            String tabUnselected,
            List<Integer> entrySlots,
            String entryName,
            List<String> entryLore,
            String scheduledMarker,
            int emptySlot,
            IconSpec empty,
            int headerSlot,
            String headerName,
            List<String> headerLore,
            int contentSlot,
            IconSpec content,
            int chatSlot,
            IconSpec chat
    ) {

        public Gui {
            allTabExcludes = Set.copyOf(allTabExcludes);
            entrySlots = List.copyOf(entrySlots);
            entryLore = List.copyOf(entryLore);
            headerLore = List.copyOf(headerLore);
        }
    }

    public NotesSettings {
        dateInputFormats = List.copyOf(dateInputFormats);
        dateInputPatterns = List.copyOf(dateInputPatterns);
        categories = Map.copyOf(categories);
    }

    static NotesSettings parse(ConfigReader reader) {
        int size = FrameSettings.ROWS * ConfigReader.COLUMNS;

        List<DateTimeFormatter> formats = new ArrayList<>();
        List<String> patterns = new ArrayList<>();
        for (String pattern : reader.config().getStringList("notes.date-input-formats")) {
            try {
                formats.add(DateTimeFormatter.ofPattern(pattern, Locale.ROOT));
                patterns.add(pattern);
            } catch (IllegalArgumentException e) {
                reader.warn("notes.date-input-formats", "invalid pattern '" + pattern + "'");
            }
        }
        if (formats.isEmpty()) {
            for (String pattern : List.of("dd.MM.yyyy HH:mm", "dd.MM.yyyy")) {
                formats.add(DateTimeFormatter.ofPattern(pattern, Locale.ROOT));
                patterns.add(pattern);
            }
        }

        Map<String, Category> categories = new LinkedHashMap<>();
        ConfigurationSection section = reader.config().getConfigurationSection("notes.categories");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                String path = "notes.categories." + key;
                categories.put(key.toUpperCase(Locale.ROOT), new Category(
                        reader.string(path + ".name", key),
                        reader.slot(path + ".tab-slot", 0, size),
                        reader.requireIcon(path + ".icon", Material.PAPER)));
            }
        }

        String g = "notes.gui";
        Set<String> excludes = new HashSet<>();
        for (String name : reader.config().getStringList(g + ".all-tab.exclude")) {
            excludes.add(name.toUpperCase(Locale.ROOT));
        }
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
                reader.string(g + ".list-title", "Notes"),
                reader.string(g + ".view-title", "Note"),
                reader.slot(g + ".all-tab.slot", 2, size),
                reader.requireIcon(g + ".all-tab.icon", Material.COMPASS),
                excludes,
                reader.string(g + ".tab-selected", ""),
                reader.string(g + ".tab-unselected", ""),
                entrySlots,
                reader.string(g + ".entry.name", "<title>"),
                reader.config().getStringList(g + ".entry.lore"),
                reader.string(g + ".entry.scheduled-marker", ""),
                reader.slot(g + ".empty.slot", 31, size),
                reader.requireIcon(g + ".empty.icon", Material.GRAY_DYE),
                reader.slot(g + ".view.header.slot", 4, size),
                reader.string(g + ".view.header.name", "<title>"),
                reader.config().getStringList(g + ".view.header.lore"),
                reader.slot(g + ".view.content.slot", 22, size),
                reader.requireIcon(g + ".view.content.icon", Material.PAPER),
                reader.slot(g + ".view.chat.slot", 40, size),
                reader.requireIcon(g + ".view.chat.icon", Material.OAK_SIGN));

        return new NotesSettings(
                reader.config().getBoolean("notes.hide-scheduled", true),
                reader.intIn("notes.limits.title-length", 64, 8, 256),
                reader.intIn("notes.limits.lines", 100, 1, 250),
                reader.intIn("notes.limits.line-length", 256, 16, 1024),
                reader.intIn("notes.lines-per-page", 12, 1, 30),
                reader.intIn("notes.preview-lines", 2, 0, 10),
                reader.intIn("notes.wrap-width", 48, 16, 200),
                formats,
                patterns,
                categories,
                gui);
    }
}
