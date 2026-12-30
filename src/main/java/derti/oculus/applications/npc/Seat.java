package derti.oculus.applications.npc;

import derti.oculus.applications.npc.Stance.Manner;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * Where exactly he sits or leans, and where he stands when he gets up from there. In pixels of his body from his place:
 * forward, the way he looks, and up.
 *
 * @param climbs he sits on an edge and gets up behind it, not in front of it
 * @param found  whether there was a wall or an edge, if he needs one
 * @param passing it is only for sitting down there
 * @param turn    degrees he is turned by to have the wall or the edge exactly behind or before him
 */
record Seat(double sitZ, double sitY, double standZ, double standY, boolean climbs, boolean found, boolean passing, float turn) {

    Seat(double sitZ, double sitY, double standZ, double standY, boolean climbs, boolean found) {
        this(sitZ, sitY, standZ, standY, climbs, found, false, 0);
    }

    static final Seat NONE = new Seat(0, 0, 0, 0, false, true);

    /** Blocks in a pixel. */
    static final double PIXEL = NpcPose.SCALE / 16.0;
    /** How far a wall may be behind him, and an edge before him, in blocks. */
    private static final double BEHIND = 1.6;
    private static final double AHEAD = 1.6;
    /** From the edge to his hips and to his feet when he stands in front of it, in pixels. */
    static final double KNEES = 3.6;
    private static final double BEFORE = 6;
    /** What his legs need to hang, and the deepest floor he slides down to. */
    private static final double LEGS = 0.38;
    private static final double LOW = 1.3;
    /** Nobody puts him exactly straight: up to so many degrees he does it himself. */
    private static final float CROOKED = 35;

    /** @param home his feet, with the way he looks */
    static Seat find(World world, Location home, Manner manner) {
        float turn = Location.normalizeYaw(Math.round(home.getYaw() / 90) * 90 - home.getYaw());
        if ((manner.stance() == Stance.WALL || manner.stance() == Stance.EDGE) && Math.abs(turn) <= CROOKED) {
            Location straight = home.clone();
            straight.setYaw(home.getYaw() + turn);
            Seat seat = search(world, straight, manner);
            if (seat.found) {
                return new Seat(seat.sitZ, seat.sitY, seat.standZ, seat.standY, seat.climbs, true, false, turn);
            }
        }
        return search(world, home, manner);
    }

    private static Seat search(World world, Location home, Manner manner) {
        double z = manner.forward() / 100.0 / PIXEL;
        double y = manner.up() / 100.0 / PIXEL;
        Vector way = way(home.getYaw());
        return switch (manner.stance()) {
            case STAND, GUARD, CROSSED -> new Seat(z, y, z, y, false, true);
            case GROUND, SQUAT, MEDITATE -> new Seat(z, y, 0, floor(world, home, way, 0, y), false, true);
            case WALL -> {
                double chest = wall(world, home, way, 1.1);
                double hips = wall(world, home, way, 0.6);
                boolean found = chest <= BEHIND;
                double place = found ? StancePose.WALL - Math.min(chest, hips) / PIXEL : 0;
                yield new Seat(place + z, y, place + z, floor(world, home, way, place + z, y), false, found);
            }
            case EDGE -> edge(world, home, way, z, y);
        };
    }

    static Vector way(float yaw) {
        double turn = Math.toRadians(yaw);
        return new Vector(-Math.sin(turn), 0, Math.cos(turn));
    }

    private static double wall(World world, Location home, Vector way, double height) {
        RayTraceResult hit = world.rayTraceBlocks(home.clone().add(0, height, 0), way.clone().multiply(-1), BEHIND, FluidCollisionMode.NEVER, true);
        return hit == null ? BEHIND + 1 : hit.getHitPosition().distance(home.toVector().add(new Vector(0, height, 0)));
    }

    private static Seat edge(World world, Location home, Vector way, double z, double y) {
        for (double ahead = 0; ahead <= AHEAD; ahead += 0.05) {
            Location over = home.clone().add(way.clone().multiply(ahead)).add(0, 0.3, 0);
            RayTraceResult hit = world.rayTraceBlocks(over, new Vector(0, -1, 0), 0.3 + LEGS, FluidCollisionMode.NEVER, true);
            if (hit != null) {
                if (hit.getHitPosition().getY() > home.getY() + 0.15) {
                    break; // something stands there
                }
                continue;
            }
            double sit = ahead / PIXEL - KNEES;
            Location before = home.clone().add(way.clone().multiply(ahead + BEFORE * PIXEL)).add(0, 0.2, 0);
            RayTraceResult floor = world.rayTraceBlocks(before, new Vector(0, -1, 0), 0.2 + LOW, FluidCollisionMode.ALWAYS, true);
            if (floor != null && floor.getHitBlock() != null && !floor.getHitBlock().isLiquid()) {
                double deep = home.getY() - floor.getHitPosition().getY();
                Vector feet = floor.getHitPosition();
                BoundingBox body = new BoundingBox(feet.getX() - 0.28, feet.getY() + 0.02, feet.getZ() - 0.28,
                        feet.getX() + 0.28, feet.getY() + 1.8, feet.getZ() + 0.28);
                if (deep >= LEGS && !world.hasCollisionsIn(body)) {
                    return new Seat(sit + z, y, ahead / PIXEL + BEFORE, -deep / PIXEL, false, true);
                }
            }
            return new Seat(sit + z, y, sit + StancePose.CLIMBED, floor(world, home, way, sit + StancePose.CLIMBED, y), true, true);
        }
        return new Seat(z, y, z + StancePose.CLIMBED, floor(world, home, way, z + StancePose.CLIMBED, y), true, false);
    }

    /**
     * Where his feet are when he gets up there. Who was put above the ground and moved down to it must not rise into
     * the air again. All in pixels, @param y how far up he was moved
     */
    private static double floor(World world, Location home, Vector way, double z, double y) {
        if (y >= 0) {
            return 0;
        }
        double above = 0.1;
        Location from = home.clone().add(way.clone().multiply(z * PIXEL)).add(0, above, 0);
        RayTraceResult hit = world.rayTraceBlocks(from, new Vector(0, -1, 0), above - y * PIXEL + 0.05, FluidCollisionMode.NEVER, true);
        return hit == null ? y : Math.min(0, (hit.getHitPosition().getY() - home.getY()) / PIXEL);
    }

    /** The same place for somebody whose feet are not where the search began. @param blocks how much lower they are */
    Seat above(double blocks) {
        double up = blocks / PIXEL;
        return new Seat(sitZ, sitY + up, standZ, standY + up, climbs, found, passing, turn);
    }

    /** How far the ground is below, in blocks; 0 when there is none near. */
    static double gap(World world, Location feet) {
        RayTraceResult hit = world.rayTraceBlocks(feet.clone().add(0, 0.1, 0), new Vector(0, -1, 0), 0.1 + LOW, FluidCollisionMode.NEVER, true);
        return hit == null ? 0 : Math.max(0, feet.getY() - hit.getHitPosition().getY());
    }

    /** The same for somebody who sits down from another place than where he gets up. */
    Seat from(double z, double y) {
        return new Seat(sitZ, sitY, z, y, true, found, true, turn);
    }
}
