package derti.oculus.storage;

import derti.oculus.applications.contracts.Board;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

/** boards.yml: where the contract boards hang. */
public final class BoardStorage {

    private final Path file;
    private final AsyncFileWriter writer;
    private final Logger logger;

    public BoardStorage(Path dataFolder, AsyncFileWriter writer, Logger logger) {
        this.file = dataFolder.resolve("boards.yml");
        this.writer = writer;
        this.logger = logger;
    }

    public List<Board> load() {
        List<Board> boards = new ArrayList<>();
        for (Map<?, ?> entry : YamlFiles.load(file, logger).getMapList("boards")) {
            if (entry.get("world") instanceof String world && entry.get("x") instanceof Number x
                    && entry.get("y") instanceof Number y && entry.get("z") instanceof Number z) {
                boards.add(new Board(world, x.intValue(), y.intValue(), z.intValue()));
            } else {
                logger.warning("boards.yml: skipping invalid entry " + entry);
            }
        }
        return boards;
    }

    public void save(Collection<Board> boards) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("boards", boards.stream().map(board -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("world", board.world());
            entry.put("x", board.x());
            entry.put("y", board.y());
            entry.put("z", board.z());
            return entry;
        }).toList());
        writer.write(file, yaml.saveToString());
    }
}
