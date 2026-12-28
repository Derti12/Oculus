package derti.oculus.applications.notes;

import derti.oculus.storage.NotesStorage;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Notes business logic: storage, visibility and ordering. Mutations happen on the main thread;
 * the concurrent map lets tab completion read the titles from any thread.
 */
public final class NotesManager {

    /** Newest publication first, then newest id. */
    public static final Comparator<Note> NEWEST_FIRST =
            Comparator.comparingLong(Note::publishedAt).reversed().thenComparing(Comparator.comparingInt(Note::id).reversed());

    private static final Pattern NUMBER = Pattern.compile("(?:(.*)#|)(\\d+)");

    private final NotesStorage storage;
    private final ConcurrentSkipListMap<Integer, Note> notes = new ConcurrentSkipListMap<>();
    private int nextId = 1;

    public NotesManager(NotesStorage storage) {
        this.storage = storage;
    }

    public void load() {
        NotesStorage.Loaded loaded = storage.load();
        notes.clear();
        loaded.notes().forEach(note -> notes.put(note.id(), note));
        nextId = loaded.nextId();
    }

    public Optional<Note> find(int id) {
        return Optional.ofNullable(notes.get(id));
    }

    public Collection<Integer> ids() {
        return notes.keySet();
    }

    /** How a note is called in commands: its title, with the number only when others have the same title. */
    public String reference(Note note) {
        boolean unique = notes.values().stream().filter(other -> other.title().equalsIgnoreCase(note.title())).count() < 2;
        return unique && !NUMBER.matcher(note.title()).matches() ? note.title() : note.title() + " #" + note.id();
    }

    /** Names of all notes for tab completion; called from any thread. */
    public List<String> references() {
        return notes.values().stream().map(this::reference).toList();
    }

    /** Finds a note by {@link #reference}, by "#number" or by a title that only one note has. */
    public Optional<Note> find(String reference) {
        String text = reference.trim();
        List<Note> titled = titled(text);
        if (titled.size() == 1) {
            return Optional.of(titled.getFirst());
        }
        Matcher number = NUMBER.matcher(text);
        if (!number.matches() || number.group(2).length() > 9) {
            return Optional.empty();
        }
        String title = number.group(1) == null ? "" : number.group(1).trim();
        return find(Integer.parseInt(number.group(2))).filter(note -> title.isEmpty() || note.title().equalsIgnoreCase(title));
    }

    /** Notes with this title. */
    public List<Note> titled(String title) {
        return notes.values().stream().filter(note -> note.title().equalsIgnoreCase(title.trim())).toList();
    }

    /** All notes, including scheduled ones, newest first (admin view). */
    public List<Note> all() {
        return notes.values().stream().sorted(NEWEST_FIRST).toList();
    }

    /**
     * Notes a viewer may see, newest first.
     *
     * @param category        a single category, or {@code null} for every category not in {@code excluded}
     * @param includeScheduled whether notes with a future publication date are included
     */
    public List<Note> visible(@Nullable NoteCategory category, Set<String> excluded, boolean includeScheduled, long now) {
        return notes.values().stream()
                .filter(note -> includeScheduled || !note.isScheduled(now))
                .filter(note -> category != null ? note.category() == category : !excluded.contains(note.category().name()))
                .sorted(NEWEST_FIRST)
                .toList();
    }

    /** Creates a new note or replaces the one the draft was editing. Returns the saved note. */
    Note save(NoteDraft draft, String author, UUID authorId, long now) {
        Note previous = draft.editingId() > 0 ? notes.get(draft.editingId()) : null;
        Note note = previous == null
                ? new Note(nextId++, draft.title(), draft.category(), draft.content(), draft.publishedAt(),
                        now, now, author, authorId)
                : new Note(previous.id(), draft.title(), draft.category(), draft.content(), draft.publishedAt(),
                        previous.createdAt(), now, previous.author(), previous.authorId());
        notes.put(note.id(), note);
        persist();
        return note;
    }

    public boolean delete(int id) {
        if (notes.remove(id) == null) {
            return false;
        }
        persist();
        return true;
    }

    private void persist() {
        storage.save(nextId, notes.values());
    }
}
