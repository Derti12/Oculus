package derti.oculus.applications.notes;

import java.util.Locale;
import java.util.Optional;

/** Note categories. Display names and icons come from {@code notes.categories} in config.yml. */
public enum NoteCategory {
    EVENTS,
    LORE,
    ANNOUNCEMENTS,
    ARCHIVE;

    public static Optional<NoteCategory> parse(String input) {
        try {
            return Optional.of(valueOf(input.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
