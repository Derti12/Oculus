package derti.oculus.applications.npc;

import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * Where a mechanic stands and which way he looks when nobody is near.
 *
 * @param id never changes; other plugins store it
 */
public record Npc(String id, String world, double x, double y, double z, float yaw) {

    public static Npc at(Location place) {
        return new Npc(newId(), place.getWorld().getName(), round(place.getX()), round(place.getY()), round(place.getZ()),
                Math.round(Location.normalizeYaw(place.getYaw())));
    }

    /** Random, so that a new one does not get the dialogues of one that was removed. */
    public static String newId() {
        return "mechanic-" + "%06x".formatted(ThreadLocalRandom.current().nextInt(1 << 24));
    }

    Npc withId(String other) {
        return new Npc(other, world, x, y, z, yaw);
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    boolean samePlace(Npc other) {
        return world.equals(other.world) && x == other.x && y == other.y && z == other.z;
    }

    /** His feet; the direction is always south, he is turned by the pose. */
    Location feet(World in) {
        return new Location(in, x, y, z);
    }
}
