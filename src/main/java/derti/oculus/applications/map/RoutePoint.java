package derti.oculus.applications.map;

import org.bukkit.Location;

/** One route point: the admin's feet position when {@code addpoint} was run. */
public record RoutePoint(double x, double y, double z) {

    public static RoutePoint of(Location location) {
        return new RoutePoint(round(location.getX()), round(location.getY()), round(location.getZ()));
    }

    public double distanceSquared(double px, double py, double pz) {
        double dx = x - px;
        double dy = y - py;
        double dz = z - pz;
        return dx * dx + dy * dy + dz * dz;
    }

    public double distance(RoutePoint other) {
        return Math.sqrt(distanceSquared(other.x, other.y, other.z));
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
