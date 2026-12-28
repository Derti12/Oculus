package derti.oculus.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class RadarPrefsTest {

    private static RadarPrefs reload(RadarPrefs prefs) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        prefs.write(yaml, "p");
        YamlConfiguration copy = new YamlConfiguration();
        copy.loadFromString(yaml.saveToString());
        return RadarPrefs.read(copy.getConfigurationSection("p"));
    }

    @Test
    void everythingSurvivesSaving() throws Exception {
        RadarPrefs prefs = RadarPrefs.DEFAULT.withHidden(true).withFriendsOnly(true)
                .withFriend(new UUID(1, 2), "Derti_1").withFriend(new UUID(3, 4), "123")
                .withColor(0xFFFFFF).withInvisible(Long.MAX_VALUE, 1_798_282_647_235L);
        assertEquals(prefs, reload(prefs));
    }

    @Test
    void defaultsWriteNothing() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        RadarPrefs.DEFAULT.write(yaml, "p");
        assertFalse(yaml.contains("p"));
        assertEquals(RadarPrefs.DEFAULT, reload(RadarPrefs.DEFAULT));
    }

    @Test
    void blackIsAColor() throws Exception {
        assertEquals(0, reload(RadarPrefs.DEFAULT.withColor(0)).color());
    }
}