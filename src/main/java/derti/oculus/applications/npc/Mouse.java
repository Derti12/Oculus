package derti.oculus.applications.npc;

import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.logging.Level;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.network.protocol.game.ServerboundSpectatorActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * Hears how a player moves the mouse and which button they press while they look through a camera. A client that looks
 * through something else says where its player looks only when they ride, so it is told that they sit on something that
 * nobody else knows about. What it answers is taken out of the connection: for the server and everybody around, the
 * player stands still and looks ahead.
 */
final class Mouse {

    private static final String NAME = "oculus_mouse";
    /** Before the game itself. */
    private static final String GAME = "packet_handler";
    /** A rider sits this far below the point where the vehicle holds them. */
    private static final double SEAT = 0.6;
    /** Ticks. While the right button is held, the client repeats the click. */
    private static final int HELD = 6;

    /** Where the player looks now. */
    record Look(float yaw, float pitch) {
    }

    private final class Ear extends ChannelInboundHandlerAdapter {

        @Override
        public void channelRead(ChannelHandlerContext context, Object message) throws Exception {
            switch (message) {
                case ServerboundMovePlayerPacket moved when moved.hasRotation() -> {
                    look = new Look(moved.getYRot(0), moved.getXRot(0));
                    if (moved.hasPosition()) {
                        super.channelRead(context, message);
                    }
                }
                case ServerboundSpectatorActionPacket ignored -> clicks.add(false);
                case ServerboundAttackPacket ignored -> clicks.add(false);
                case ServerboundInteractPacket ignored -> clicks.add(true);
                case ServerboundUseItemPacket ignored -> clicks.add(true);
                case ServerboundPunchPacket ignored -> { }
                default -> super.channelRead(context, message);
            }
        }
    }

    private final Plugin plugin;
    private final Player player;
    private final Channel channel;
    private final Ear ear = new Ear();
    private final Queue<Boolean> clicks = new ConcurrentLinkedQueue<>();
    private volatile @Nullable Look look;
    private int vehicle;
    private int age;
    private int rightAt = -HELD;

    /** @param feet where the player stands and stays */
    Mouse(Plugin plugin, Player player, Location feet) {
        this.plugin = plugin;
        this.player = player;
        channel = ((CraftPlayer) player).getHandle().connection.connection.channel;
        channel.pipeline().addBefore(GAME, NAME, ear);
        ItemDisplay seat = ((CraftWorld) feet.getWorld()).createEntity(feet, ItemDisplay.class);
        Entity handle = ((CraftEntity) seat).getHandle();
        vehicle = handle.getId();
        send(new ClientboundAddEntityPacket(vehicle, handle.getUUID(), feet.getX(), feet.getY() + SEAT, feet.getZ(), 0, 0, handle.getType(), 0, Vec3.ZERO, 0));
        send(sits(vehicle, player.getEntityId()));
    }

    /** The packet can only be made from a vehicle of the world, or read as a client reads it. */
    private static ClientboundSetPassengersPacket sits(int vehicle, int rider) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeVarInt(vehicle);
            buffer.writeVarIntArray(new int[] {rider});
            return ClientboundSetPassengersPacket.STREAM_CODEC.decode(buffer);
        } finally {
            buffer.release();
        }
    }

    /** {@code null} until the client has said it for the first time. */
    @Nullable Look look() {
        return look;
    }

    void tick() {
        age++;
    }

    /** @return the next click: whether it was the right button; {@code null} when there is none */
    @Nullable Boolean click() {
        for (Boolean right = clicks.poll(); right != null; right = clicks.poll()) {
            if (!right) {
                return false;
            }
            boolean held = age - rightAt < HELD;
            rightAt = age;
            if (!held) {
                return true;
            }
        }
        return null;
    }

    /** The player stands on their own feet again; whoever ends it puts them where they stood. */
    void stop() {
        if (vehicle == 0) {
            return;
        }
        try {
            if (channel.pipeline().get(NAME) == ear) {
                channel.pipeline().remove(ear);
            }
        } catch (RuntimeException e) { // the connection is being closed
            plugin.getLogger().log(Level.FINE, "Nothing to stop listening to", e);
        }
        send(new ClientboundRemoveEntitiesPacket(vehicle));
        vehicle = 0;
    }

    private void send(Packet<?> packet) {
        ((CraftPlayer) player).getHandle().connection.send(packet);
    }
}
