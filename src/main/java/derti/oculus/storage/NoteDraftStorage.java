package derti.oculus.storage;

import derti.oculus.applications.notes.NoteCategory;
import derti.oculus.applications.notes.NoteDraft;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * note-drafts.yml: unfinished notes, one per admin. Written after every edit rather than on
 * shutdown, so drafts also survive the server process being killed.
 */
public final class NoteDraftStorage {

    private static final String FILE_NAME = "note-drafts.yml";
    private static final int FORMAT_VERSION = 1;

    private final File file;
    private final AsyncFileWriter writer;
    private final Logger logger;

    public NoteDraftStorage(File dataFolder, AsyncFileWriter writer, Logger logger) {
        this.file = new File(dataFolder, FILE_NAME);
        this.writer = writer;
        this.logger = logger;
    }

    public Map<UUID, NoteDraft> load() {
        Map<UUID, NoteDraft> drafts = new HashMap<>();
        if (!file.exists()) {
            return drafts;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException e) {
            backupBrokenFile(e);
            return drafts;
        }
        ConfigurationSection section = yaml.getConfigurationSection("drafts");
        if (section == null) {
            return drafts;
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(key);
            try {
                if (entry == null) {
                    throw new IllegalArgumentException("not a section");
                }
                drafts.put(UUID.fromString(key), read(entry));
            } catch (IllegalArgumentException e) {
                logger.warning(FILE_NAME + ": skipping invalid draft '" + key + "'");
            }
        }
        return drafts;
    }

    /** Serializes now (main thread) and writes in the background. */
    public void save(Map<UUID, NoteDraft> drafts) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("format-version", FORMAT_VERSION);
        drafts.forEach((admin, draft) -> {
            String path = "drafts." + admin;
            yaml.set(path + ".editing-id", draft.editingId());
            yaml.set(path + ".title", draft.title());
            yaml.set(path + ".category", draft.category().name());
            yaml.set(path + ".published-at", draft.publishedAt());
            yaml.set(path + ".content", draft.content());
        });
        writer.write(file.toPath(), yaml.saveToString());
    }

    private static NoteDraft read(ConfigurationSection entry) {
        return NoteDraft.restore(
                Math.max(0, entry.getInt("editing-id", 0)),
                entry.getString("title", ""),
                NoteCategory.parse(entry.getString("category", "")).orElse(NoteCategory.ANNOUNCEMENTS),
                entry.getLong("published-at", System.currentTimeMillis()),
                entry.getStringList("content"));
    }

    private void backupBrokenFile(Exception cause) {
        File backup = new File(file.getParentFile(), FILE_NAME + ".broken-" + System.currentTimeMillis());
        try {
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            logger.log(Level.SEVERE, FILE_NAME + " is unreadable; a copy was saved as "
                    + backup.getName() + ". Starting with no drafts.", cause);
        } catch (IOException e) {
            logger.log(Level.SEVERE, FILE_NAME + " is unreadable and could not be backed up", e);
        }
    }
}
