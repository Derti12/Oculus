package derti.oculus.applications.map;

import derti.oculus.storage.RouteStorage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Route catalogue and admin editing rules. Mutations run on the main thread; the concurrent
 * map lets tab completion read route ids from any thread.
 */
public final class MapManager {

    public enum Result {
        OK,
        INVALID_ID,
        ALREADY_EXISTS,
        NOT_FOUND,
        PUBLISHED,
        NOT_PUBLISHED,
        WRONG_WORLD,
        TOO_MANY_POINTS,
        TOO_FEW_POINTS,
        POINT_OUT_OF_RANGE
    }

    private final RouteStorage storage;
    private final ConcurrentSkipListMap<String, Route> routes = new ConcurrentSkipListMap<>();

    public MapManager(RouteStorage storage) {
        this.storage = storage;
    }

    public void load() {
        routes.clear();
        storage.load().forEach(route -> routes.put(route.id(), route));
    }

    public Optional<Route> find(String id) {
        return Optional.ofNullable(routes.get(id));
    }

    public Collection<String> ids() {
        return routes.keySet();
    }

    public List<Route> all() {
        return List.copyOf(routes.values());
    }

    /** Routes players can choose, by name. */
    public List<Route> published() {
        return routes.values().stream()
                .filter(Route::published)
                .sorted(Comparator.comparing(Route::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public Result create(String id, String name, Player admin) {
        if (!Route.ID_PATTERN.matcher(id).matches()) {
            return Result.INVALID_ID;
        }
        if (routes.containsKey(id)) {
            return Result.ALREADY_EXISTS;
        }
        routes.put(id, new Route(id, name.strip(), admin.getWorld().getName(), List.of(), false,
                System.currentTimeMillis(), admin.getName(), admin.getUniqueId()));
        persist();
        return Result.OK;
    }

    public Result addPoint(String id, Location location, int maxPoints) {
        Route route = routes.get(id);
        if (route == null) {
            return Result.NOT_FOUND;
        }
        if (route.published()) {
            return Result.PUBLISHED;
        }
        if (!route.world().equals(location.getWorld().getName())) {
            return Result.WRONG_WORLD;
        }
        if (route.points().size() >= maxPoints) {
            return Result.TOO_MANY_POINTS;
        }
        routes.put(id, route.withPoint(RoutePoint.of(location)));
        persist();
        return Result.OK;
    }

    /** Removes the 1-based point {@code number}. */
    public Result removePoint(String id, int number) {
        Route route = routes.get(id);
        if (route == null) {
            return Result.NOT_FOUND;
        }
        if (route.published()) {
            return Result.PUBLISHED;
        }
        if (number < 1 || number > route.points().size()) {
            return Result.POINT_OUT_OF_RANGE;
        }
        List<RoutePoint> points = new ArrayList<>(route.points());
        points.remove(number - 1);
        routes.put(id, route.withPoints(points));
        persist();
        return Result.OK;
    }

    public Result finish(String id, int minPoints) {
        Route route = routes.get(id);
        if (route == null) {
            return Result.NOT_FOUND;
        }
        if (route.published()) {
            return Result.PUBLISHED;
        }
        if (route.points().size() < minPoints) {
            return Result.TOO_FEW_POINTS;
        }
        routes.put(id, route.withPublished(true));
        persist();
        return Result.OK;
    }

    /** Withdraws a route for editing. Callers must stop everyone following it. */
    public Result unpublish(String id) {
        Route route = routes.get(id);
        if (route == null) {
            return Result.NOT_FOUND;
        }
        if (!route.published()) {
            return Result.NOT_PUBLISHED;
        }
        routes.put(id, route.withPublished(false));
        persist();
        return Result.OK;
    }

    /** Callers must stop everyone following it. */
    public Result delete(String id) {
        if (routes.remove(id) == null) {
            return Result.NOT_FOUND;
        }
        persist();
        return Result.OK;
    }

    private void persist() {
        storage.save(routes.values());
    }
}
