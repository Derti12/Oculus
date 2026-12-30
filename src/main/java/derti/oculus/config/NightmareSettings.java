package derti.oculus.config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * What somebody with an implant dreams of ({@code implant-dream}).
 *
 * @param chance   percent of the nights
 * @param name     of the double
 * @param talks    what it says, one a night in their order
 * @param thoughts of the player who has just woken up, one of them
 */
public record NightmareSettings(boolean enabled, int chance, String name, List<MyceliumSettings.Talk> talks, List<String> thoughts, Map<String, SoundSpec> sounds) {

    public static final List<String> SOUNDS = List.of("dark", "lamp", "flicker", "scratch", "tug", "groan", "tear", "give", "throw", "land",
            "clap", "laugh", "voice", "select", "choose", "heart", "squeal");

    public @Nullable SoundSpec sound(String id) {
        return sounds.get(id);
    }

    static NightmareSettings parse(ConfigReader reader) {
        String base = "implant-dream";
        Map<String, SoundSpec> sounds = new HashMap<>();
        for (String id : SOUNDS) {
            SoundSpec sound = reader.sound(base + ".sounds." + id);
            if (sound != null) {
                sounds.put(id, sound);
            }
        }
        return new NightmareSettings(reader.config().getBoolean(base + ".enabled", true), reader.intIn(base + ".chance", 10, 0, 100),
                reader.string(base + ".name", "???"), MyceliumSettings.talks(reader, base + ".talks"),
                List.copyOf(reader.config().getStringList(base + ".thoughts")), Map.copyOf(sounds));
    }
}
