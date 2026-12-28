package derti.oculus.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/** Reads data files; an unreadable one is kept under another name before it is written over. */
final class YamlFiles {

    private YamlFiles() {
    }

    /** @return an empty configuration when there is no file or it cannot be read */
    static YamlConfiguration load(Path file, Logger logger) {
        YamlConfiguration yaml = new YamlConfiguration();
        if (!Files.exists(file)) {
            return yaml;
        }
        try {
            yaml.load(file.toFile());
            return yaml;
        } catch (IOException | InvalidConfigurationException e) {
            Path copy = file.resolveSibling(file.getFileName() + ".broken-" + System.currentTimeMillis());
            try {
                Files.copy(file, copy);
                logger.log(Level.SEVERE, file.getFileName() + " is unreadable; a copy was saved as " + copy.getFileName(), e);
            } catch (IOException failed) {
                logger.log(Level.SEVERE, file.getFileName() + " is unreadable and could not be backed up", failed);
            }
            return new YamlConfiguration();
        }
    }
}
