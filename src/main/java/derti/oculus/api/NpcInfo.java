package derti.oculus.api;

import org.bukkit.Location;
import org.jspecify.annotations.Nullable;

/**
 * An NPC of Oculus.
 *
 * @param id    stays the same after a restart
 * @param place where his feet are now, {@code null} while the world is not loaded
 * @param home  where he stands after a restart and which way he looks there, {@code null} while the world is not
 *              loaded; since version 2
 */
public record NpcInfo(String id, String name, @Nullable Location place, @Nullable Location home) {
}
