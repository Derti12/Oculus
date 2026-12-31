package derti.oculus.storage;

import derti.oculus.applications.npc.Npc;
import derti.oculus.applications.npc.NpcCard;
import derti.oculus.applications.npc.Talks;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

/** npcs.yml: where the NPCs stand and what was set up for them. */
public final class NpcStorage {

    /** Which questions of our own are in the dialogues already. */
    private static final String DIALOGUES = "dialogues";

    private final Path file;
    private final AsyncFileWriter writer;
    private final Logger logger;

    public NpcStorage(Path dataFolder, AsyncFileWriter writer, Logger logger) {
        this.file = dataFolder.resolve("npcs.yml");
        this.writer = writer;
        this.logger = logger;
    }

    /** Those that were saved without an id, or twice with the same one, get one that stays. */
    public Map<Npc, NpcCard> load() {
        Map<Npc, NpcCard> npcs = new LinkedHashMap<>();
        Set<String> ids = new HashSet<>();
        YamlConfiguration yaml = YamlFiles.load(file, logger);
        boolean old = yaml.getInt(DIALOGUES) < Talks.VERSION;
        boolean changed = false;
        for (Map<?, ?> entry : yaml.getMapList("npcs")) {
            if (entry.get("world") instanceof String world && entry.get("x") instanceof Number x
                    && entry.get("y") instanceof Number y && entry.get("z") instanceof Number z
                    && entry.get("yaw") instanceof Number yaw) {
                String id = entry.get("id") instanceof String known && !known.isBlank() ? known : Npc.newId();
                while (!ids.add(id)) {
                    id = Npc.newId();
                }
                changed |= !id.equals(entry.get("id"));
                NpcCard card = NpcCard.read(entry);
                NpcCard now = old ? Talks.renew(card) : card;
                changed |= now != card;
                npcs.put(new Npc(id, world, x.doubleValue(), y.doubleValue(), z.doubleValue(), yaw.floatValue()), now);
            } else {
                logger.warning("npcs.yml: skipping invalid entry " + entry);
            }
        }
        if (changed) {
            save(npcs);
        }
        return npcs;
    }

    public void save(Map<Npc, NpcCard> npcs) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set(DIALOGUES, Talks.VERSION);
        yaml.set("npcs", npcs.entrySet().stream().map(each -> {
            Npc npc = each.getKey();
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", npc.id());
            entry.put("world", npc.world());
            entry.put("x", npc.x());
            entry.put("y", npc.y());
            entry.put("z", npc.z());
            entry.put("yaw", (double) npc.yaw());
            each.getValue().write(entry);
            return entry;
        }).toList());
        writer.write(file, yaml.saveToString());
    }
}
