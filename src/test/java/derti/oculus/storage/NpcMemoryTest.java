package derti.oculus.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class NpcMemoryTest {

    /** Marks are typed by admins: dots, colons and spaces must not break the file. */
    @Test
    void whatNpcsKnowIsKept() throws Exception {
        PlayerProfile profile = new PlayerProfile();
        profile.npcMemory().put("met:npc-1", 1_700_000_000_000L);
        profile.npcMemory().put("mark:деталь v.2: сдал", 5L);
        YamlConfiguration yaml = new YamlConfiguration();
        profile.write(yaml, "a");
        YamlConfiguration again = new YamlConfiguration();
        again.loadFromString(yaml.saveToString());
        assertEquals(profile.npcMemory(), PlayerProfile.read(again.getConfigurationSection("a")).npcMemory());
        again.set("a.npc.memory", java.util.List.of("broken", "x y", " z"));
        assertEquals(Map.of(), PlayerProfile.read(again.getConfigurationSection("a")).npcMemory());
        assertTrue(PlayerProfile.read(null).npcMemory().isEmpty());
    }
}
