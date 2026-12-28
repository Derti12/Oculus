package derti.oculus.applications.notes;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.IconSpec;
import derti.oculus.config.NotesSettings;
import derti.oculus.config.OculusSettings;
import derti.oculus.config.Text;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.Material;

/** Presentation helpers shared by the notes GUI and the chat editor. */
public final class NotesFormat {

    private static final IconSpec FALLBACK_ICON =
            new IconSpec(Material.PAPER, "", List.of(), null, List.of(), false, false);

    private final ConfigManager config;

    public NotesFormat(ConfigManager config) {
        this.config = config;
    }

    public NotesSettings settings() {
        return config.settings().notes();
    }

    public String categoryName(NoteCategory category) {
        NotesSettings.Category spec = settings().categories().get(category.name());
        return spec != null ? spec.name() : category.name();
    }

    public IconSpec categoryIcon(NoteCategory category) {
        NotesSettings.Category spec = settings().categories().get(category.name());
        return spec != null ? spec.icon() : FALLBACK_ICON;
    }

    public String date(long epochMillis) {
        if (epochMillis <= 0) {
            return "—";
        }
        OculusSettings.Gui gui = config.settings().gui();
        return gui.dateFormat().format(Instant.ofEpochMilli(epochMillis).atZone(gui.zone()));
    }

    /** The first configured input format, shown to admins as an example. */
    public String inputFormatHint() {
        return String.join(" | ", settings().dateInputPatterns());
    }

    /** Parses {@code now} or a date in one of {@code notes.date-input-formats}. */
    public Optional<Long> parseDate(String input, long now) {
        String trimmed = input.trim();
        if (trimmed.equalsIgnoreCase("now") || trimmed.equalsIgnoreCase("сейчас")) {
            return Optional.of(now);
        }
        for (DateTimeFormatter format : settings().dateInputFormats()) {
            try {
                TemporalAccessor parsed = format.parse(trimmed);
                LocalDateTime dateTime = parsed.isSupported(ChronoField.HOUR_OF_DAY)
                        ? LocalDateTime.from(parsed)
                        : LocalDate.from(parsed).atStartOfDay();
                return Optional.of(dateTime.atZone(config.settings().gui().zone()).toInstant().toEpochMilli());
            } catch (DateTimeException e) {
                // not this format (or a date-only value), try the next one
            }
        }
        return Optional.empty();
    }

    /**
     * Content split into pages for the GUI. Long plain-text lines are word-wrapped to
     * {@code notes.wrap-width}; lines containing MiniMessage tags are kept whole so tags are
     * never cut apart.
     */
    public List<List<String>> pages(Note note) {
        List<String> lines = new ArrayList<>();
        for (String line : note.content()) {
            lines.addAll(wrap(line, settings().wrapWidth()));
        }
        List<List<String>> pages = new ArrayList<>();
        int perPage = settings().linesPerPage();
        for (int i = 0; i < lines.size(); i += perPage) {
            pages.add(List.copyOf(lines.subList(i, Math.min(lines.size(), i + perPage))));
        }
        if (pages.isEmpty()) {
            pages.add(List.of());
        }
        return pages;
    }

    /** First lines of the note for list previews, wrapped like the full view. */
    public List<String> preview(Note note) {
        List<String> lines = new ArrayList<>();
        for (String line : note.content()) {
            if (lines.size() >= settings().previewLines()) {
                break;
            }
            if (!line.isBlank()) {
                lines.addAll(wrap(line, settings().wrapWidth()));
            }
        }
        return lines.subList(0, Math.min(lines.size(), settings().previewLines()));
    }

    static List<String> wrap(String line, int width) {
        if (line.length() <= width || line.indexOf('<') >= 0) {
            return List.of(line);
        }
        return Text.wrap(line, width);
    }
}
