package derti.oculus.applications.npc;

import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.world.level.GameType;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Lets a client look through another entity. Paper can do that only for real spectators, and the
 * player must stay what they are: only their own client is told that it is a spectator, which hides
 * the hand, the hotbar and the crosshair. {@link #create()} probes the internals, so on a server
 * where they changed only the conversations are lost, not the plugin.
 */
final class CameraPackets {

    private CameraPackets() {
    }

    /** @return the sender, or {@code null} if this server's internals do not match */
    static @Nullable CameraPackets create() {
        try {
            mode(GameType.SPECTATOR);
            ClientboundSetCameraPacket.class.getConstructor(net.minecraft.world.entity.Entity.class);
            return new CameraPackets();
        } catch (LinkageError | NoSuchMethodException e) {
            return null;
        }
    }

    void look(Player viewer, Entity through) {
        var connection = ((CraftPlayer) viewer).getHandle().connection;
        connection.send(new ClientboundSetCameraPacket(((CraftEntity) through).getHandle()));
        connection.send(mode(GameType.SPECTATOR));
    }

    /** Back to the player's own eyes, game mode and abilities. */
    void restore(Player viewer) {
        var handle = ((CraftPlayer) viewer).getHandle();
        handle.connection.send(new ClientboundSetCameraPacket(handle));
        handle.connection.send(mode(handle.gameMode.getGameModeForPlayer()));
        handle.onUpdateAbilities();
    }

    private static ClientboundGameEventPacket mode(GameType type) {
        return new ClientboundGameEventPacket(ClientboundGameEventPacket.CHANGE_GAME_MODE, type.getId());
    }
}
