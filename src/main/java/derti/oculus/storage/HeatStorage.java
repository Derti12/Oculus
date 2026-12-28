package derti.oculus.storage;

import java.nio.file.Path;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

/** nether-heat.yml: whether the heat of the Nether was switched off with the command. */
public final class HeatStorage {

    private final Path file;
    private final AsyncFileWriter writer;
    private final Logger logger;

    public HeatStorage(Path dataFolder, AsyncFileWriter writer, Logger logger) {
        this.file = dataFolder.resolve("nether-heat.yml");
        this.writer = writer;
        this.logger = logger;
    }

    /** On until somebody switches it off. */
    public boolean loadEnabled() {
        return YamlFiles.load(file, logger).getBoolean("enabled", true);
    }

    public void saveEnabled(boolean enabled) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("enabled", enabled);
        writer.write(file, yaml.saveToString());
    }
}
