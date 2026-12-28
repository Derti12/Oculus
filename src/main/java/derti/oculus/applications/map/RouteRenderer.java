package derti.oculus.applications.map;

import derti.oculus.config.RoutesSettings;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

/**
 * Draws a route for one player with {@link Particle#DUST} sent only to that player
 * ({@link Player#spawnParticle}), so no entities are created and other players see nothing.
 * <ul>
 *     <li>Each point is a small floating diamond of particles above the stored position:
 *         red (far), yellow (within {@code near-distance}), green (passed). Markers use the
 *         particle "force" flag so they stay visible from far away.</li>
 *     <li>Consecutive points are joined by a white dotted line, drawn only for the part of each
 *         segment within {@code line.render-distance} of the player.</li>
 *     <li>A per-update particle budget caps the cost; the active target and the segments around
 *         it are drawn first so they never get cut.</li>
 * </ul>
 */
public final class RouteRenderer {

    /** Marker for a preview: every point in the preview color, no progress. */
    public static final int PREVIEW = -1;

    /**
     * @param nextPoint index of the active target, or {@link #PREVIEW}
     */
    public void render(Player player, Route route, int nextPoint, RoutesSettings settings) {
        List<RoutePoint> points = route.points();
        if (points.isEmpty()) {
            return;
        }
        Location eye = player.getLocation();
        double px = eye.getX();
        double py = eye.getY();
        double pz = eye.getZ();
        RoutesSettings.Marker marker = settings.marker();
        int[] budget = {settings.maxParticles()};

        // Active target first, then the rest.
        if (nextPoint >= 0 && nextPoint < points.size()) {
            drawMarker(player, points.get(nextPoint), nextPoint, nextPoint, px, py, pz, settings, budget);
        }
        for (int i = 0; i < points.size(); i++) {
            if (i != nextPoint) {
                drawMarker(player, points.get(i), i, nextPoint, px, py, pz, settings, budget);
            }
        }

        Particle.DustOptions lineDust = new Particle.DustOptions(settings.line().color(), settings.line().size());
        int segments = points.size() - 1;
        int start = Math.clamp(nextPoint - 1, 0, Math.max(0, segments - 1));
        for (int offset = 0; offset < segments && budget[0] > 0; offset++) {
            int i = (start + offset) % segments;
            drawSegment(player, points.get(i), points.get(i + 1), marker.height(), px, py, pz, settings, lineDust, budget);
        }
    }

    private void drawMarker(Player player, RoutePoint point, int index, int nextPoint,
                            double px, double py, double pz, RoutesSettings settings, int[] budget) {
        RoutesSettings.Marker marker = settings.marker();
        double distanceSquared = point.distanceSquared(px, py, pz);
        if (distanceSquared > marker.renderDistance() * marker.renderDistance() || budget[0] <= 0) {
            return;
        }
        Color color;
        if (nextPoint == PREVIEW) {
            color = marker.preview();
        } else if (index < nextPoint) {
            color = marker.passed();
        } else if (distanceSquared <= settings.nearDistance() * settings.nearDistance()) {
            color = marker.near();
        } else {
            color = marker.far();
        }
        Particle.DustOptions dust = new Particle.DustOptions(color, marker.size());
        double x = point.x();
        double y = point.y() + marker.height();
        double z = point.z();
        double r = marker.radius();
        spawn(player, x, y, z, dust, true, budget);
        if (r > 0) {
            spawn(player, x + r, y, z, dust, true, budget);
            spawn(player, x - r, y, z, dust, true, budget);
            spawn(player, x, y, z + r, dust, true, budget);
            spawn(player, x, y, z - r, dust, true, budget);
            spawn(player, x, y + r * 1.6, z, dust, true, budget);
            spawn(player, x, y - r * 1.6, z, dust, true, budget);
        }
    }

    /** Samples only the part of segment a→b that lies within the line render distance. */
    private void drawSegment(Player player, RoutePoint a, RoutePoint b, double height,
                             double px, double py, double pz, RoutesSettings settings,
                             Particle.DustOptions dust, int[] budget) {
        double ax = a.x();
        double ay = a.y() + height;
        double az = a.z();
        double dx = b.x() - a.x();
        double dy = b.y() - a.y();
        double dz = b.z() - a.z();
        double lengthSquared = dx * dx + dy * dy + dz * dz;
        if (lengthSquared < 1.0E-6) {
            return;
        }
        double length = Math.sqrt(lengthSquared);
        double t = Math.clamp(((px - ax) * dx + (py - ay) * dy + (pz - az) * dz) / lengthSquared, 0.0, 1.0);
        double cx = ax + dx * t - px;
        double cy = ay + dy * t - py;
        double cz = az + dz * t - pz;
        double range = settings.line().renderDistance();
        double closestSquared = cx * cx + cy * cy + cz * cz;
        if (closestSquared > range * range) {
            return;
        }
        double half = Math.sqrt(range * range - closestSquared) / length;
        double from = Math.max(0.0, t - half);
        double to = Math.min(1.0, t + half);
        double step = settings.line().spacing() / length;
        // Align samples to a fixed grid along the segment so dots don't shimmer as the player moves.
        for (double s = Math.ceil(from / step) * step; s <= to && budget[0] > 0; s += step) {
            spawn(player, ax + dx * s, ay + dy * s, az + dz * s, dust, false, budget);
        }
    }

    private static void spawn(Player player, double x, double y, double z, Particle.DustOptions dust,
                              boolean force, int[] budget) {
        if (budget[0] <= 0) {
            return;
        }
        budget[0]--;
        player.spawnParticle(Particle.DUST, x, y, z, 1, 0.0, 0.0, 0.0, 0.0, dust, force);
    }
}
