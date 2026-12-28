package derti.oculus.applications.radar;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Vec3i;
import net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.waypoints.Waypoint;
import net.minecraft.world.waypoints.WaypointStyleAssets;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Sends locator bar markers to a single player. Paper has no API for that, so this class uses
 * server internals, like CameraPackets. {@link #create()} probes them, so on a server version where
 * they changed only the features built on markers are lost, not the plugin.
 */
final class PacketMarkerSender {

    private PacketMarkerSender() {
    }

    /** @return the sender, or {@code null} if this server's internals do not match */
    static @Nullable PacketMarkerSender create() {
        try {
            PacketMarkerSender sender = new PacketMarkerSender();
            UUID id = new UUID(0L, 0L);
            for (Marker.Kind kind : Marker.Kind.values()) {
                packet(new Marker(id, kind, 0, 0, 0, 0, 0, true));
            }
            ClientboundTrackedWaypointPacket.removeWaypoint(id);
            return sender;
        } catch (LinkageError e) {
            return null;
        }
    }

    /** Adds the marker, or replaces the one with the same id. */
    void show(Player viewer, Marker marker) {
        ((CraftPlayer) viewer).getHandle().connection.send(packet(marker));
    }

    void remove(Player viewer, UUID markerId) {
        ((CraftPlayer) viewer).getHandle().connection.send(ClientboundTrackedWaypointPacket.removeWaypoint(markerId));
    }

    /** The color other players see for this player: their own, else their team's, else none. */
    @Nullable Integer color(Player player) {
        var handle = ((CraftPlayer) player).getHandle();
        return handle.waypointIcon().cloneAndAssignStyle(handle).color.orElse(null);
    }

    private static ClientboundTrackedWaypointPacket packet(Marker marker) {
        Waypoint.Icon icon = new Waypoint.Icon();
        icon.color = Optional.ofNullable(marker.color()).map(rgb -> rgb | 0xFF000000);
        if (marker.routePoint()) {
            icon.style = WaypointStyleAssets.BOWTIE;
        }
        return switch (marker.kind()) {
            case BLOCK -> ClientboundTrackedWaypointPacket.addWaypointPosition(marker.id(), icon,
                    new Vec3i(marker.x(), marker.y(), marker.z()));
            case CHUNK -> ClientboundTrackedWaypointPacket.addWaypointChunk(marker.id(), icon,
                    new ChunkPos(marker.x(), marker.z()));
            case DIRECTION -> ClientboundTrackedWaypointPacket.addWaypointAzimuth(marker.id(), icon,
                    marker.angleRadians());
        };
    }
}
