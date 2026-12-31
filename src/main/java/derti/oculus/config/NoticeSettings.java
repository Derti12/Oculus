package derti.oculus.config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Holograms that tell a player about their own implant ({@code implant-notices}).
 *
 * @param notices by id: {@link #IDS}
 */
public record NoticeSettings(boolean enabled, int seconds, Map<String, Notice> notices) {

    static final List<String> IDS = List.of("activated", "cured", "nether", "overheat", "malfunction");
    /** What the panel has room for. */
    public static final int MAX_LINES = 2;

    /** @param title Cyrillic letters and spaces, drawn in the letters of the pack */
    public record Notice(String title, List<String> lines) {
    }

    static NoticeSettings parse(ConfigReader reader) {
        String base = "implant-notices";
        Map<String, Notice> notices = new HashMap<>();
        for (String id : IDS) {
            List<String> lines = reader.config().getStringList(base + "." + id + ".lines");
            if (lines.size() > MAX_LINES) {
                reader.warn(base + "." + id + ".lines", "only " + MAX_LINES + " lines fit");
            }
            notices.put(id, new Notice(reader.string(base + "." + id + ".title", ""),
                    List.copyOf(lines.subList(0, Math.min(lines.size(), MAX_LINES)))));
        }
        return new NoticeSettings(
                reader.config().getBoolean(base + ".enabled", true),
                reader.intIn(base + ".seconds", 5, 1, 60),
                Map.copyOf(notices));
    }
}
