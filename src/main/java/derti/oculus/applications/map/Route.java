package derti.oculus.applications.map;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * A prepared route. Immutable; every admin change produces a new instance.
 * <p>
 * Only published routes can be followed, and only unpublished routes can have their points
 * changed, so point indices stored in players' progress always stay valid.
 *
 * @param id     lowercase identifier used in commands and storage
 * @param name   display name (plain text)
 * @param world  name of the world all points belong to
 * @param points ordered points; players pass them in this order
 */
public record Route(
        String id,
        String name,
        String world,
        List<RoutePoint> points,
        boolean published,
        long createdAt,
        String author,
        UUID authorId
) {

    public static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_-]{1,32}");

    public Route {
        points = List.copyOf(points);
    }

    public Route withPoints(List<RoutePoint> newPoints) {
        return new Route(id, name, world, newPoints, published, createdAt, author, authorId);
    }

    public Route withPoint(RoutePoint point) {
        List<RoutePoint> copy = new ArrayList<>(points);
        copy.add(point);
        return withPoints(copy);
    }

    public Route withPublished(boolean value) {
        return new Route(id, name, world, points, value, createdAt, author, authorId);
    }

    /** Sum of straight segments between consecutive points, in blocks. */
    public double length() {
        double total = 0;
        for (int i = 1; i < points.size(); i++) {
            total += points.get(i - 1).distance(points.get(i));
        }
        return total;
    }
}
