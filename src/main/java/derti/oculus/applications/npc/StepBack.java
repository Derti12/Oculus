package derti.oculus.applications.npc;

import java.util.Set;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jspecify.annotations.Nullable;

/**
 * Who comes right up to the mechanic would stand inside of him in the picture. Finds a place a step
 * or two away: straight back or, when there is a wall, a hole or a fire, to the side.
 */
final class StepBack {

    /** The first place is this much farther than it must be. */
    private static final double SPARE = 0.4;
    private static final double[] ANGLES = {0, 25, -25, 50, -50, 80, -80};
    /** The highest step up or down. */
    private static final double STEP = 0.6;
    private static final Set<Material> BAD = Set.of(Material.FIRE, Material.SOUL_FIRE, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.MAGMA_BLOCK, Material.CACTUS, Material.SWEET_BERRY_BUSH, Material.WITHER_ROSE, Material.COBWEB,
            Material.POWDER_SNOW, Material.TRIPWIRE, Material.NETHER_PORTAL, Material.END_PORTAL, Material.END_GATEWAY,
            Material.POINTED_DRIPSTONE);

    private StepBack() {
    }

    /** @param frame how much room he needs @return where to stand, looking at the mechanic; null when the player may stay or has nowhere to go */
    static @Nullable Location find(Player player, Location npc, TalkCamera.Frame frame) {
        Location feet = player.getLocation();
        Vector away = feet.toVector().subtract(npc.toVector()).setY(0);
        if (away.length() >= frame.near()) {
            return null;
        }
        if (away.length() < 0.1) {
            away = feet.getDirection().setY(0).multiply(-1);
        }
        away = away.lengthSquared() < 0.0001 ? new Vector(0, 0, 1) : away.normalize();
        for (double distance : new double[] {frame.near() + SPARE, frame.near()}) {
            for (double angle : ANGLES) {
                Vector way = away.clone().rotateAroundY(Math.toRadians(angle)).multiply(distance);
                Location spot = ground(player, new Location(feet.getWorld(), npc.getX() + way.getX(), feet.getY(), npc.getZ() + way.getZ()));
                if (spot != null) {
                    spot.setDirection(npc.toVector().subtract(spot.toVector()).setY(0));
                    return spot;
                }
            }
        }
        return null;
    }

    private static @Nullable Location ground(Player player, Location spot) {
        World world = spot.getWorld();
        RayTraceResult floor = world.rayTraceBlocks(spot.clone().add(0, STEP, 0), new Vector(0, -1, 0), STEP * 2, FluidCollisionMode.ALWAYS, true);
        if (floor == null || floor.getHitBlock() == null || bad(floor.getHitBlock())) {
            return null;
        }
        spot.setY(floor.getHitPosition().getY());
        BoundingBox now = player.getBoundingBox();
        BoundingBox body = BoundingBox.of(spot.clone().add(0, now.getHeight() / 2 + 0.01, 0), now.getWidthX() / 2, now.getHeight() / 2, now.getWidthZ() / 2);
        if (bad(spot.getBlock()) || world.hasCollisionsIn(body)) {
            return null;
        }
        // Not through a thin wall.
        Location chest = player.getLocation().add(0, 1, 0);
        Vector way = spot.clone().add(0, 1, 0).toVector().subtract(chest.toVector());
        return way.lengthSquared() > 0.01 && world.rayTraceBlocks(chest, way, way.length(), FluidCollisionMode.NEVER, true) != null ? null : spot;
    }

    private static boolean bad(Block block) {
        return block.isLiquid() || BAD.contains(block.getType()) || Tag.PRESSURE_PLATES.isTagged(block.getType());
    }
}
