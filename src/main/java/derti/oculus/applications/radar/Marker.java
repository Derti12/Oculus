package derti.oculus.applications.radar;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A locator bar marker Oculus sends to one player. Two equal markers look the same on the
 * client, so only changed ones are sent again.
 *
 * @param x     block x, or chunk x for {@link Kind#CHUNK}
 * @param y     block y, only for {@link Kind#BLOCK}
 * @param z     block z, or chunk z for {@link Kind#CHUNK}
 * @param angle direction in {@link #ANGLE_STEP} units, only for {@link Kind#DIRECTION}
 * @param color RGB, or {@code null} to let the client derive a color from the id
 */
public record Marker(UUID id, Kind kind, int x, int y, int z, int angle, @Nullable Integer color, boolean routePoint) {

    /** Half a degree, the step at which the vanilla server resends a direction. */
    static final double ANGLE_STEP = Math.PI / 360.0;
    /** Beyond this many blocks the vanilla server reveals only the direction. */
    static final double FAR = 332.0;

    /** How precisely the position is revealed, same rules as the vanilla server. */
    public enum Kind { BLOCK, CHUNK, DIRECTION }

    static Marker block(UUID id, double x, double y, double z, @Nullable Integer color, boolean routePoint) {
        return new Marker(id, Kind.BLOCK, floor(x), floor(y), floor(z), 0, color, routePoint);
    }

    /**
     * @param dx            viewer x minus target x
     * @param dy            viewer y minus target y
     * @param dz            viewer z minus target z
     * @param chunkSent whether the target's chunk is loaded on the viewer's client
     */
    static Marker player(UUID id, double x, double y, double z, double dx, double dy, double dz,
                         boolean chunkSent, @Nullable Integer color) {
        if (dx * dx + dy * dy + dz * dz > FAR * FAR) {
            // Vanilla: atan2 of the difference rotated clockwise by 90 degrees, (x, z) -> (-z, x).
            int angle = (int) Math.round(Math.atan2(dx, -dz) / ANGLE_STEP);
            return new Marker(id, Kind.DIRECTION, 0, 0, 0, angle, color, false);
        }
        if (!chunkSent) {
            return new Marker(id, Kind.CHUNK, floor(x) >> 4, 0, floor(z) >> 4, 0, color, false);
        }
        return block(id, x, y, z, color, false);
    }

    float angleRadians() {
        return (float) (angle * ANGLE_STEP);
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
