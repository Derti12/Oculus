package derti.oculus.storage;

import derti.oculus.applications.npc.Npc;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

/** npcs.yml: where the mechanics stand. */
public final class NpcStorage {

    private final Path file;
    private final AsyncFileWriter writer;
    private final Logger logger;

    public NpcStorage(Path dataFolder, AsyncFileWriter writer, Logger logger) {
        this.file = dataFolder.resolve("npcs.yml");
        this.writer = writer;
        this.logger = logger;
    }

    /** Those that were saved without an id, or twice with the same one, get one that stays. */
    public List<Npc> load() {
        List<Npc> npcs = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        boolean changed = false;
        for (Map<?, ?> entry : YamlFiles.load(file, logger).getMapList("npcs")) {
            if (entry.get("world") instanceof String world && entry.get("x") instanceof Number x
                    && entry.get("y") instanceof Number y && entry.get("z") instanceof Number z
                    && entry.get("yaw") instanceof Number yaw) {
                String id = entry.get("id") instanceof String known && !known.isBlank() ? known : Npc.newId();
                while (!ids.add(id)) {
                    id = Npc.newId();
                }
                changed |= !id.equals(entry.get("id"));
                npcs.add(new Npc(id, world, x.doubleValue(), y.doubleValue(), z.doubleValue(), yaw.floatValue()));
            } else {
                logger.warning("npcs.yml: skipping invalid entry " + entry);
            }
        }
        if (changed) {
            save(npcs);
        }
        return npcs;
    }

    public void save(Collection<Npc> npcs) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("npcs", npcs.stream().map(npc -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", npc.id());
            entry.put("world", npc.world());
            entry.put("x", npc.x());
            entry.put("y", npc.y());
            entry.put("z", npc.z());
            entry.put("yaw", (double) npc.yaw());
            return entry;
        }).toList());
        writer.write(file, yaml.saveToString());
    }
}
