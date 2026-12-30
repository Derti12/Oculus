package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcCard.Point;
import derti.oculus.applications.npc.NpcCard.Route;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Leads an NPC along his route. He goes straight from point to point and keeps his feet on the ground. */
final class Stroll {

    /** How high a step may be, and how deep he looks for the ground. */
    private static final double STEP = 1.1;
    private static final double DEEP = 3.5;
    /** Blocks up or down in a tick. */
    private static final double CLIMB = 0.3;
    /** Seconds at a point for which it is worth sitting down. */
    private static final int SETTLES = 8;

    private final Route route;
    private int target;
    private int direction = 1;
    private int pause;

    Stroll(Route route) {
        this.route = route;
    }

    /** One tick; only for somebody who has a body now and talks to nobody. */
    void tick(NpcFigure figure, World world) {
        if (!route.on() || route.points().isEmpty()) {
            return;
        }
        if (pause > 0) {
            pause--;
            return;
        }
        Point point = route.points().get(target);
        if (step(figure, world, point, route.speed())) {
            arrive(figure, figure.feet(world), point);
        }
    }

    /** Goes straight towards a point for a tick. @return whether he is there */
    static boolean step(NpcFigure figure, World world, Point point, double speed) {
        Location now = figure.feet(world);
        double x = point.x() - now.getX();
        double z = point.z() - now.getZ();
        double left = Math.hypot(x, z);
        double step = Math.min(left, speed / 20);
        if (left < 0.02) {
            return true;
        }
        if (!figure.ready()) {
            return false; // he gets up first
        }
        Location to = now.clone().add(x / left * step, 0, z / left * step);
        if (!world.isChunkLoaded(to.getBlockX() >> 4, to.getBlockZ() >> 4)) {
            return false;
        }
        // Without ground he goes straight to the height of the point.
        double wanted = ground(world, to, now.getY() + (point.y() - now.getY()) * step / left);
        to.setY(now.getY() + Math.clamp(wanted - now.getY(), -CLIMB, CLIMB));
        to.setDirection(new Vector(x, 0, z));
        figure.move(to);
        return false;
    }

    private void arrive(NpcFigure figure, Location now, Point point) {
        if (point.stay() > 0) {
            pause = point.stay() * 20;
            if (point.stay() < SETTLES && route.points().size() > 1) {
                figure.stay(pause);
            }
            now.setYaw(point.yaw());
            figure.move(now);
        }
        int size = route.points().size();
        if (size == 1) {
            pause = Math.max(pause, 20);
            return;
        }
        if (route.circle()) {
            target = (target + 1) % size;
            return;
        }
        if (target + direction < 0 || target + direction >= size) {
            direction = -direction;
        }
        target += direction;
    }

    private static double ground(World world, Location place, double otherwise) {
        Vector start = new Vector(place.getX(), place.getY() + STEP, place.getZ());
        RayTraceResult hit = world.rayTraceBlocks(start.toLocation(world), new Vector(0, -1, 0), STEP + DEEP, FluidCollisionMode.NEVER, true);
        if (hit == null || start.getY() - hit.getHitPosition().getY() < 0.001) { // nothing there, or he is inside of a wall
            return otherwise;
        }
        return hit.getHitPosition().getY();
    }
}
