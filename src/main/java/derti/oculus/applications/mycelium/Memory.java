package derti.oculus.applications.mycelium;

import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** What the network keeps: something that happened to one of the infected, or a mark somebody has left. */
public final class Memory {

    private Memory() {
    }

    /** Ids are stored: never rename. */
    public enum Kind {
        WHISPER, DEATH, JOINED;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static @Nullable Kind of(@Nullable String id) {
            for (Kind kind : values()) {
                if (kind.id().equals(id)) {
                    return kind;
                }
            }
            return null;
        }
    }

    /** @param text a whisper, or where somebody has died */
    public record Entry(Kind kind, String name, String text, long at) {
    }

    /** Words that only the infected can see at a place. */
    public record Mark(UUID id, String world, double x, double y, double z, UUID author, String name, String text, long at) {
    }
}
