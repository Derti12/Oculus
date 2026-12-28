package derti.oculus.applications.notes;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * An admin's note being written or edited. Kept until saved or cancelled, across reconnects and
 * server restarts (see {@link derti.oculus.storage.NoteDraftStorage}).
 */
public final class NoteDraft {

    /** Id of the note being edited, or 0 for a new note. */
    private final int editingId;
    private String title;
    private NoteCategory category;
    private long publishedAt;
    private final List<String> content;

    private NoteDraft(int editingId, String title, NoteCategory category, long publishedAt, List<String> content) {
        this.editingId = editingId;
        this.title = title;
        this.category = category;
        this.publishedAt = publishedAt;
        this.content = new ArrayList<>(content);
    }

    static NoteDraft blank(String title, long now) {
        return new NoteDraft(0, title, NoteCategory.ANNOUNCEMENTS, now, List.of());
    }

    static NoteDraft of(Note note) {
        return new NoteDraft(note.id(), note.title(), note.category(), note.publishedAt(), note.content());
    }

    /** Rebuilds a draft from storage. */
    public static NoteDraft restore(int editingId, String title, NoteCategory category, long publishedAt,
                                    List<String> content) {
        return new NoteDraft(editingId, title, category, publishedAt, content);
    }

    public int editingId() {
        return editingId;
    }

    public String title() {
        return title;
    }

    void title(String title) {
        this.title = title;
    }

    public NoteCategory category() {
        return category;
    }

    void category(NoteCategory category) {
        this.category = category;
    }

    public long publishedAt() {
        return publishedAt;
    }

    void publishedAt(long publishedAt) {
        this.publishedAt = publishedAt;
    }

    /** Mutable content lines, 0-based. */
    public List<String> content() {
        return content;
    }

    /** A note view of the draft, for previewing before saving. */
    Note toPreview(String author, UUID authorId, long now) {
        return new Note(editingId, title, category, content, publishedAt, now, now, author, authorId);
    }
}
