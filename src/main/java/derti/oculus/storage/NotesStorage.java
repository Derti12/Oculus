package derti.oculus.storage;

import derti.oculus.applications.notes.Note;
import derti.oculus.applications.notes.NoteCategory;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * notes.yml. Read once at startup; every change is serialized on the main thread and written
 * by {@link AsyncFileWriter}, so a published note is on disk within moments.
 */
public final class NotesStorage {

    private static final String FILE_NAME = "notes.yml";
    private static final int FORMAT_VERSION = 1;

    public record Loaded(int nextId, List<Note> notes) {
    }

    private final File file;
    private final AsyncFileWriter writer;
    private final Logger logger;

    public NotesStorage(File dataFolder, AsyncFileWriter writer, Logger logger) {
        this.file = new File(dataFolder, FILE_NAME);
        this.writer = writer;
        this.logger = logger;
    }

    public Loaded load() {
        if (!file.exists()) {
            return new Loaded(1, List.of());
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException e) {
            backupBrokenFile(e);
            return new Loaded(1, List.of());
        }
        List<Note> notes = new ArrayList<>();
        int maxId = 0;
        ConfigurationSection section = yaml.getConfigurationSection("notes");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection entry = section.getConfigurationSection(key);
                Optional<Note> note = entry == null ? Optional.empty() : read(key, entry);
                if (note.isEmpty()) {
                    logger.warning(FILE_NAME + ": skipping invalid note '" + key + "'");
                    continue;
                }
                notes.add(note.get());
                maxId = Math.max(maxId, note.get().id());
            }
        }
        int nextId = Math.max(yaml.getInt("next-id", 1), maxId + 1);
        return new Loaded(nextId, notes);
    }

    /** Serializes now (main thread) and writes in the background. */
    public void save(int nextId, Collection<Note> notes) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("format-version", FORMAT_VERSION);
        yaml.set("next-id", nextId);
        for (Note note : notes) {
            String path = "notes." + note.id();
            yaml.set(path + ".title", note.title());
            yaml.set(path + ".category", note.category().name());
            yaml.set(path + ".published-at", note.publishedAt());
            yaml.set(path + ".created-at", note.createdAt());
            yaml.set(path + ".updated-at", note.updatedAt());
            yaml.set(path + ".author", note.author());
            yaml.set(path + ".author-uuid", note.authorId().toString());
            yaml.set(path + ".content", note.content());
        }
        writer.write(file.toPath(), yaml.saveToString());
    }

    private static Optional<Note> read(String key, ConfigurationSection entry) {
        int id;
        try {
            id = Integer.parseInt(key);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        Optional<NoteCategory> category = NoteCategory.parse(entry.getString("category", ""));
        String title = entry.getString("title");
        if (id <= 0 || category.isEmpty() || title == null) {
            return Optional.empty();
        }
        UUID authorId;
        try {
            authorId = UUID.fromString(entry.getString("author-uuid", ""));
        } catch (IllegalArgumentException e) {
            authorId = new UUID(0L, 0L);
        }
        return Optional.of(new Note(
                id,
                title,
                category.get(),
                entry.getStringList("content"),
                entry.getLong("published-at", 0L),
                entry.getLong("created-at", 0L),
                entry.getLong("updated-at", 0L),
                entry.getString("author", "?"),
                authorId));
    }

    private void backupBrokenFile(Exception cause) {
        File backup = new File(file.getParentFile(), FILE_NAME + ".broken-" + System.currentTimeMillis());
        try {
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            logger.log(Level.SEVERE, FILE_NAME + " is unreadable; a copy was saved as "
                    + backup.getName() + ". Starting with no notes.", cause);
        } catch (IOException e) {
            logger.log(Level.SEVERE, FILE_NAME + " is unreadable and could not be backed up", e);
        }
    }
}
