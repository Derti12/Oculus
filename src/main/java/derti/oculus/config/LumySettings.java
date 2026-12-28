package derti.oculus.config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Lumi assistant ({@code lumy}). Each reaction has a weight and any combination of phrases
 * and sounds; on every click one reaction is drawn by weight, then one of its phrases and one
 * of its sounds at random. New reactions are added in config only.
 */
public record LumySettings(Display display, String format, long cooldownMs, List<Reaction> reactions,
                           Map<String, Event> events, Set<Material> findBlocks, int absenceDays) {

    public enum Display { CHAT, ACTION_BAR }

    public record Reaction(String id, int weight, List<String> phrases, List<SoundSpec> sounds) {

        public Reaction {
            phrases = List.copyOf(phrases);
            sounds = List.copyOf(sounds);
        }
    }

    /** Something Lumi comments on by herself. {@code chance} is 0..1. */
    public record Event(double chance, long cooldownMs, Reaction reaction) {
    }

    public LumySettings {
        events = Map.copyOf(events);
        findBlocks = Set.copyOf(findBlocks);
        reactions = List.copyOf(reactions);
    }

    static LumySettings parse(ConfigReader reader) {
        Display display;
        String displayName = reader.string("lumy.display", "chat");
        try {
            display = Display.valueOf(displayName.toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            reader.warn("lumy.display", "must be chat or action-bar, using chat");
            display = Display.CHAT;
        }

        List<Reaction> reactions = new ArrayList<>();
        ConfigurationSection section = reader.config().getConfigurationSection("lumy.reactions");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                String path = "lumy.reactions." + id;
                int weight = reader.intIn(path + ".weight", 1, 0, 1000);
                List<String> phrases = reader.config().getStringList(path + ".phrases");
                List<SoundSpec> sounds = reader.soundList(path + ".sounds");
                if (phrases.isEmpty() && sounds.isEmpty()) {
                    reader.warn(path, "has neither phrases nor sounds, skipped");
                    continue;
                }
                if (weight > 0) {
                    reactions.add(new Reaction(id, weight, phrases, sounds));
                }
            }
        }
        if (reactions.isEmpty()) {
            reader.warn("lumy.reactions", "no usable reactions; Lumi will stay silent");
        }
        Map<String, Event> events = new HashMap<>();
        for (String id : reader.keys("lumy.events", true)) {
            String path = "lumy.events." + id;
            events.put(id, new Event(
                    reader.doubleIn(path + ".chance", 1.0, 0.0, 1.0),
                    reader.intIn(path + ".cooldown-seconds", 60, 0, 86_400) * 1000L,
                    new Reaction(id, 1, reader.config().getStringList(path + ".phrases"), reader.soundList(path + ".sounds"))));
        }
        Set<Material> findBlocks = new HashSet<>();
        for (String name : reader.config().getStringList("lumy.find-blocks")) {
            Material material = Material.matchMaterial(name);
            if (material == null) {
                reader.warn("lumy.find-blocks", "unknown block '" + name + "'");
            } else {
                findBlocks.add(material);
            }
        }
        return new LumySettings(
                display,
                reader.string("lumy.format", "<text>"),
                Math.max(0L, reader.config().getLong("lumy.cooldown-ms", 1500L)),
                reactions,
                events,
                findBlocks,
                reader.intIn("lumy.absence-days", 3, 1, 3650));
    }
}
