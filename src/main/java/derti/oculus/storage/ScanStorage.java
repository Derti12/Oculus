package derti.oculus.storage;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * scans/&lt;uuid&gt;.yml: who has read a player's implant. A file is read once, when it is needed, and
 * written in the background after every change. Main thread only.
 */
public final class ScanStorage {

    /** @param count how many times this player has read the implant */
    public record Scan(UUID reader, String name, long lastAt, int count) {
    }

    private final Path folder;
    private final AsyncFileWriter writer;
    private final Logger logger;
    private final Map<UUID, List<Scan>> loaded = new HashMap<>();

    public ScanStorage(Path dataFolder, AsyncFileWriter writer, Logger logger) {
        this.folder = dataFolder.resolve("scans");
        this.writer = writer;
        this.logger = logger;
    }

    /** The newest first. */
    public List<Scan> scans(UUID target) {
        return loaded.computeIfAbsent(target, this::load);
    }

    /** @param limit how many readers are remembered */
    public void add(UUID target, UUID reader, String name, long time, int limit) {
        List<Scan> scans = new ArrayList<>(scans(target));
        int before = scans.stream().filter(scan -> scan.reader().equals(reader)).mapToInt(Scan::count).sum();
        scans.removeIf(scan -> scan.reader().equals(reader));
        scans.addFirst(new Scan(reader, name, time, before + 1));
        List<Scan> kept = List.copyOf(scans.subList(0, Math.min(scans.size(), limit)));
        loaded.put(target, kept);

        YamlConfiguration yaml = new YamlConfiguration();
        for (Scan scan : kept) {
            String path = "readers." + scan.reader();
            yaml.set(path + ".name", scan.name());
            yaml.set(path + ".last-at", scan.lastAt());
            yaml.set(path + ".count", scan.count());
        }
        writer.write(file(target), yaml.saveToString());
    }

    private List<Scan> load(UUID target) {
        ConfigurationSection readers = YamlFiles.load(file(target), logger).getConfigurationSection("readers");
        List<Scan> scans = new ArrayList<>();
        if (readers != null) {
            for (String key : readers.getKeys(false)) {
                try {
                    scans.add(new Scan(UUID.fromString(key), readers.getString(key + ".name", "?"),
                            readers.getLong(key + ".last-at"), readers.getInt(key + ".count", 1)));
                } catch (IllegalArgumentException e) {
                    logger.warning("scans/" + target + ".yml: skipping invalid entry '" + key + "'");
                }
            }
        }
        return List.copyOf(scans); // written in this order
    }

    private Path file(UUID target) {
        return folder.resolve(target + ".yml");
    }
}
