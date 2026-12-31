package derti.oculus.applications.npc;

import java.util.List;
import org.bukkit.Material;

/**
 * Something in the catalogue of the mechanic.
 *
 * @param id    of the theme; empty for a firmware
 * @param level of the firmware, or the one a theme needs
 * @param about lines that praise it
 * @param color of its icon
 */
public record Offer(Kind kind, String id, int level, String name, List<String> about, int price, State state,
                    Material icon, String model, int background, int color) {

    public enum Kind { FIRMWARE, DESIGN }

    public enum State {
        FOR_SALE,
        /** Another firmware has to be installed before. */
        LATER,
        /** It was bought, but another theme is chosen. */
        OWNED,
        IN_USE
    }
}
