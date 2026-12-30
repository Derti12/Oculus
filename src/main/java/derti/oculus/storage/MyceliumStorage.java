package derti.oculus.storage;

import derti.oculus.applications.mycelium.Memory;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

/** mycelium.yml: the marks and the memory all infected share. Who is infected is in players.yml. */
public final class MyceliumStorage {

    /** @param memory the newest first */
    public record Content(List<Memory.Entry> memory, List<Memory.Mark> marks) {
    }

    private final Path file;
    private final AsyncFileWriter writer;
    private final Logger logger;

    public MyceliumStorage(Path dataFolder, AsyncFileWriter writer, Logger logger) {
        this.file = dataFolder.resolve("mycelium.yml");
        this.writer = writer;
        this.logger = logger;
    }

    public Content load() {
        YamlConfiguration yaml = YamlFiles.load(file, logger);
        List<Memory.Entry> memory = new ArrayList<>();
        for (Map<?, ?> entry : yaml.getMapList("memory")) {
            Memory.Kind kind = Memory.Kind.of(text(entry, "kind"));
            if (kind == null) {
                logger.warning("mycelium.yml: skipping invalid entry " + entry);
                continue;
            }
            memory.add(new Memory.Entry(kind, text(entry, "name"), text(entry, "text"), number(entry, "at").longValue()));
        }
        List<Memory.Mark> marks = new ArrayList<>();
        for (Map<?, ?> entry : yaml.getMapList("marks")) {
            try {
                marks.add(new Memory.Mark(UUID.fromString(text(entry, "id")), text(entry, "world"), number(entry, "x").doubleValue(),
                        number(entry, "y").doubleValue(), number(entry, "z").doubleValue(), UUID.fromString(text(entry, "author")),
                        text(entry, "name"), text(entry, "text"), number(entry, "at").longValue()));
            } catch (IllegalArgumentException broken) {
                logger.warning("mycelium.yml: skipping invalid mark " + entry);
            }
        }
        return new Content(memory, marks);
    }

    public void save(Collection<Memory.Entry> memory, Collection<Memory.Mark> marks) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("memory", memory.stream().map(each -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("kind", each.kind().id());
            entry.put("name", each.name());
            entry.put("text", each.text());
            entry.put("at", each.at());
            return entry;
        }).toList());
        yaml.set("marks", marks.stream().map(each -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", each.id().toString());
            entry.put("world", each.world());
            entry.put("x", each.x());
            entry.put("y", each.y());
            entry.put("z", each.z());
            entry.put("author", each.author().toString());
            entry.put("name", each.name());
            entry.put("text", each.text());
            entry.put("at", each.at());
            return entry;
        }).toList());
        writer.write(file, yaml.saveToString());
    }

    private static String text(Map<?, ?> from, String key) {
        Object value = from.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private static Number number(Map<?, ?> from, String key) {
        return from.get(key) instanceof Number number ? number : 0;
    }
}
