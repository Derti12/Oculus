package derti.oculus.storage;

import derti.oculus.applications.map.Route;
import derti.oculus.applications.map.RoutePoint;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * routes.yml. Read once at startup; each admin change is serialized on the main thread and
 * written in the background by {@link AsyncFileWriter}.
 */
public final class RouteStorage {

    private static final String FILE_NAME = "routes.yml";
    private static final int FORMAT_VERSION = 1;

    private final File file;
    private final AsyncFileWriter writer;
    private final Logger logger;

    public RouteStorage(File dataFolder, AsyncFileWriter writer, Logger logger) {
        this.file = new File(dataFolder, FILE_NAME);
        this.writer = writer;
        this.logger = logger;
    }

    public List<Route> load() {
        if (!file.exists()) {
            return List.of();
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException e) {
            backupBrokenFile(e);
            return List.of();
        }
        List<Route> routes = new ArrayList<>();
        ConfigurationSection section = yaml.getConfigurationSection("routes");
        if (section == null) {
            return routes;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(id);
            String world = entry == null ? null : entry.getString("world");
            if (entry == null || world == null || !Route.ID_PATTERN.matcher(id).matches()) {
                logger.warning(FILE_NAME + ": skipping invalid route '" + id + "'");
                continue;
            }
            List<RoutePoint> points = new ArrayList<>();
            for (Map<?, ?> raw : entry.getMapList("points")) {
                if (raw.get("x") instanceof Number x && raw.get("y") instanceof Number y && raw.get("z") instanceof Number z) {
                    points.add(new RoutePoint(x.doubleValue(), y.doubleValue(), z.doubleValue()));
                } else {
                    logger.warning(FILE_NAME + ": route '" + id + "' has an invalid point, skipped");
                }
            }
            UUID authorId;
            try {
                authorId = UUID.fromString(entry.getString("author-uuid", ""));
            } catch (IllegalArgumentException e) {
                authorId = new UUID(0L, 0L);
            }
            routes.add(new Route(id, entry.getString("name", id), world, points,
                    entry.getBoolean("published", false), entry.getLong("created-at", 0L),
                    entry.getString("author", "?"), authorId));
        }
        return routes;
    }

    /** Serializes now (main thread) and writes in the background. */
    public void save(Collection<Route> routes) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("format-version", FORMAT_VERSION);
        for (Route route : routes) {
            String path = "routes." + route.id();
            yaml.set(path + ".name", route.name());
            yaml.set(path + ".world", route.world());
            yaml.set(path + ".published", route.published());
            yaml.set(path + ".created-at", route.createdAt());
            yaml.set(path + ".author", route.author());
            yaml.set(path + ".author-uuid", route.authorId().toString());
            List<Map<String, Object>> points = new ArrayList<>();
            for (RoutePoint point : route.points()) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("x", point.x());
                map.put("y", point.y());
                map.put("z", point.z());
                points.add(map);
            }
            yaml.set(path + ".points", points);
        }
        writer.write(file.toPath(), yaml.saveToString());
    }

    private void backupBrokenFile(Exception cause) {
        File backup = new File(file.getParentFile(), FILE_NAME + ".broken-" + System.currentTimeMillis());
        try {
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            logger.log(Level.SEVERE, FILE_NAME + " is unreadable; a copy was saved as "
                    + backup.getName() + ". Starting with no routes.", cause);
        } catch (IOException e) {
            logger.log(Level.SEVERE, FILE_NAME + " is unreadable and could not be backed up", e);
        }
    }
}
