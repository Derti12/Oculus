package derti.oculus.applications.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RouteGeometryTest {

    @Test
    void fastMovementPastAPointIsDetected() {
        RoutePoint point = new RoutePoint(10, 64, 0.5);
        // Player moved from x=0 to x=30 in one update, never standing near the point.
        double distanceSquared = RouteTracker.sweepDistanceSquared(point, 0, 64, 0, 30, 64, 0);
        assertTrue(distanceSquared <= 2.0 * 2.0, "point 0.5 blocks off the path must count as reached");
    }

    @Test
    void pointBesideThePathIsNotReached() {
        RoutePoint point = new RoutePoint(10, 64, 5);
        assertTrue(RouteTracker.sweepDistanceSquared(point, 0, 64, 0, 30, 64, 0) > 2.0 * 2.0);
    }

    @Test
    void standingStillUsesCurrentPosition() {
        RoutePoint point = new RoutePoint(1, 64, 0);
        assertEquals(1.0, RouteTracker.sweepDistanceSquared(point, 0, 64, 0, 0, 64, 0), 1e-9);
    }

    @Test
    void lengthSumsSegments() {
        Route route = new Route("r", "R", "world",
                List.of(new RoutePoint(0, 0, 0), new RoutePoint(3, 4, 0), new RoutePoint(3, 4, 10)),
                true, 0L, "a", new UUID(0, 0));
        assertEquals(15.0, route.length(), 1e-9);
    }
}
