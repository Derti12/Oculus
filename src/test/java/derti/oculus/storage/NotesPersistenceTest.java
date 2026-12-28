package derti.oculus.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.notes.Note;
import derti.oculus.applications.notes.NoteCategory;
import derti.oculus.applications.notes.NoteDraft;
import derti.oculus.applications.notes.NotesManager;
import derti.oculus.config.Text;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Writes with one storage instance and reads with a fresh one, as across a server restart. */
class NotesPersistenceTest {

    private static final Logger LOGGER = Logger.getLogger("test");
    private static final List<String> LINES = List.of("Первая: строка", "", "123", "<red># теги</red>");

    @TempDir
    File folder;

    @Test
    void draftsSurviveRestart() {
        UUID admin = new UUID(1, 2);
        UUID other = new UUID(3, 4);
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            new NoteDraftStorage(folder, writer, LOGGER).save(Map.of(
                    admin, NoteDraft.restore(7, "1", NoteCategory.LORE, 1_798_280_216_878L, LINES),
                    other, NoteDraft.restore(0, "", NoteCategory.EVENTS, 5L, List.of())));
        }
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            NoteDraftStorage storage = new NoteDraftStorage(folder, writer, LOGGER);
            Map<UUID, NoteDraft> loaded = storage.load();
            assertEquals(2, loaded.size());
            NoteDraft draft = loaded.get(admin);
            assertEquals(7, draft.editingId());
            assertEquals("1", draft.title());
            assertEquals(NoteCategory.LORE, draft.category());
            assertEquals(1_798_280_216_878L, draft.publishedAt());
            assertEquals(LINES, draft.content());
            draft.content().add("ещё"); // a restored draft stays editable
            assertEquals("", loaded.get(other).title());
            storage.save(Map.of());
        }
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            assertTrue(new NoteDraftStorage(folder, writer, LOGGER).load().isEmpty());
        }
    }

    /** The title of an open note stays on the screen of the terminal. */
    @Test
    void longTitlesAreCutToTheScreen() {
        assertEquals("Встреча у ратуши", Text.fit("Встреча у ратуши", 95));
        assertEquals("ЭКСТРЕННОЕ СОБ…", Text.fit("ЭКСТРЕННОЕ СОБРАНИЕ ЖИТЕЛЕЙ", 95));
        assertEquals("", Text.fit("", 95));
    }

    /** Notes are called by their titles; the number is needed only when two have the same one. */
    @Test
    void notesAreFoundByTitle() {
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            NotesStorage storage = new NotesStorage(folder, writer, LOGGER);
            List<Note> notes = new ArrayList<>();
            for (String title : List.of("Встреча у ратуши", "Рынок", "рынок", "42")) {
                notes.add(new Note(notes.size() + 1, title, NoteCategory.LORE, List.of(), 10L, 11L, 12L, "Admin", new UUID(1, 2)));
            }
            storage.save(5, notes);
            writer.flushAll();
            NotesManager manager = new NotesManager(storage);
            manager.load();
            assertEquals(List.of("Встреча у ратуши", "Рынок #2", "рынок #3", "42 #4"), manager.references());
            for (Note note : notes) {
                assertEquals(note, manager.find(manager.reference(note)).orElseThrow());
                assertEquals(note, manager.find("#" + note.id()).orElseThrow());
            }
            assertEquals(notes.get(0), manager.find("встреча у РАТУШИ ").orElseThrow());
            assertEquals(notes.get(3), manager.find("42").orElseThrow());
            assertTrue(manager.find("Рынок").isEmpty()); // which one?
            assertEquals(2, manager.titled("Рынок").size());
            assertTrue(manager.find("Рынок #1").isEmpty());
            assertTrue(manager.find("Нет такой").isEmpty());
        }
    }

    @Test
    void publishedNotesSurviveRestart() {
        Note note = new Note(4, "1", NoteCategory.LORE, LINES, 10L, 11L, 12L, "Admin", new UUID(1, 2));
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            new NotesStorage(folder, writer, LOGGER).save(9, List.of(note));
        }
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            NotesStorage.Loaded loaded = new NotesStorage(folder, writer, LOGGER).load();
            assertEquals(9, loaded.nextId());
            assertEquals(List.of(note), loaded.notes());
        }
    }
}
