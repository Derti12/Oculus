package derti.oculus.applications.npc;

import java.util.Objects;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * A camera for scenes, in which it moves all the time. It is no entity of the world, only one client is told about it:
 * the server would send angles in steps of more than a degree, and what turns slowly would jerk. For every cut there
 * is another one, so nothing is smeared between two pictures.
 */
final class FilmCamera {

    private static final int SMOOTH = 2;

    private final Player viewer;
    private final CameraPackets packets;
    private @Nullable ItemDisplay display;

    FilmCamera(Player viewer, CameraPackets packets) {
        this.viewer = viewer;
        this.packets = packets;
    }

    /** @param cut it is there at once */
    void move(Location place, boolean cut) {
        ItemDisplay before = display;
        if (!cut && before != null) {
            send(viewer, sync(handle(before), place));
            return;
        }
        ItemDisplay next = ((CraftWorld) place.getWorld()).createEntity(place, ItemDisplay.class);
        Entity handle = handle(next);
        send(viewer, new ClientboundAddEntityPacket(handle.getId(), handle.getUUID(), place.getX(), place.getY(), place.getZ(),
                place.getPitch(), place.getYaw(), handle.getType(), 0, Vec3.ZERO, 0));
        send(viewer, sync(handle, place)); // the exact angles, before it learns to be smooth
        next.setTeleportDuration(SMOOTH);
        send(viewer, new ClientboundSetEntityDataPacket(handle.getId(), Objects.requireNonNull(handle.getEntityData().getNonDefaultValues())));
        packets.look(viewer, next);
        display = next;
        if (before != null) {
            send(viewer, new ClientboundRemoveEntitiesPacket(handle(before).getId()));
        }
    }

    /** The viewer must see through something else already. */
    void remove() {
        if (display != null) {
            send(viewer, new ClientboundRemoveEntitiesPacket(handle(display).getId()));
            display = null;
        }
    }

    /** Tells one client that an entity is somewhere else than it is. */
    static void pretend(Player viewer, org.bukkit.entity.Entity entity, Location place) {
        send(viewer, sync(handle(entity), place));
    }

    private static ClientboundEntityPositionSyncPacket sync(Entity entity, Location place) {
        return new ClientboundEntityPositionSyncPacket(entity.getId(), PositionPath.of(new Vec3(place.getX(), place.getY(), place.getZ())),
                place.getYaw(), place.getPitch(), false);
    }

    private static Entity handle(org.bukkit.entity.Entity entity) {
        return ((CraftEntity) entity).getHandle();
    }

    private static void send(Player viewer, Packet<?> packet) {
        ((CraftPlayer) viewer).getHandle().connection.send(packet);
    }
}
