package derti.oculus.applications.map;

import net.kyori.adventure.bossbar.BossBar;
import org.jspecify.annotations.Nullable;

/**
 * A player's run through a route: points before {@link #nextPoint()} are passed (green), the
 * one at {@code nextPoint} is the active target. Also holds the transient tracking state
 * (last position for sweep detection, the HUD bar); only routeId, nextPoint and startedAt are
 * persisted.
 */
public final class RouteProgress {

    private final String routeId;
    private final long startedAt;
    private int nextPoint;
    private boolean hasLastPosition;
    private double lastX;
    private double lastY;
    private double lastZ;
    private @Nullable BossBar bar;

    RouteProgress(String routeId, int nextPoint, long startedAt) {
        this.routeId = routeId;
        this.nextPoint = nextPoint;
        this.startedAt = startedAt;
    }

    public String routeId() {
        return routeId;
    }

    public int nextPoint() {
        return nextPoint;
    }

    public long startedAt() {
        return startedAt;
    }

    void advance() {
        nextPoint++;
    }

    boolean hasLastPosition() {
        return hasLastPosition;
    }

    double lastX() {
        return lastX;
    }

    double lastY() {
        return lastY;
    }

    double lastZ() {
        return lastZ;
    }

    void rememberPosition(double x, double y, double z) {
        hasLastPosition = true;
        lastX = x;
        lastY = y;
        lastZ = z;
    }

    /** Forget the last position, e.g. after a world change or teleport-like jump. */
    void resetPosition() {
        hasLastPosition = false;
    }

    @Nullable BossBar bar() {
        return bar;
    }

    void bar(@Nullable BossBar bar) {
        this.bar = bar;
    }
}
