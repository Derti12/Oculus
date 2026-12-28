package derti.oculus.applications.notes;

import java.util.List;
import java.util.UUID;

/**
 * A published note. Immutable: edits replace the whole record, which makes notes safe to read
 * from tab-completion threads and from menus that are already open.
 *
 * @param id          positive, unique, never reused
 * @param content     MiniMessage lines; empty strings are blank lines
 * @param publishedAt epoch millis; with {@code notes.hide-scheduled} players see the note from then on
 */
public record Note(
        int id,
        String title,
        NoteCategory category,
        List<String> content,
        long publishedAt,
        long createdAt,
        long updatedAt,
        String author,
        UUID authorId
) {

    public Note {
        content = List.copyOf(content);
    }

    public boolean isScheduled(long now) {
        return publishedAt > now;
    }
}
