package derti.oculus.api;

import org.bukkit.Location;
import org.jspecify.annotations.Nullable;

/**
 * An NPC of Oculus.
 *
 * @param id    stays the same after a restart
 * @param place its feet, {@code null} while the world is not loaded
 */
public record NpcInfo(String id, String name, @Nullable Location place) {
}
