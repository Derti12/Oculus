package derti.oculus.applications.npc;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Lets a player see the world behind an open window as it is: the client darkens it, and only the pack can prevent that.
 * Its shaders know nothing but the age of the world, so this one client is told an age below zero, which no world has;
 * day and night have clocks of their own and stay right. See tools/Glass.java for the other half.
 */
final class Lens {

    enum Kind {
        /** The world is not darkened. */
        CLEAR(-11_000),
        /** Neither is there the chest around the slots, nor the own inventory. */
        HOLOGRAM(-23_000);

        private final long age;

        Kind(long age) {
            this.age = age;
        }
    }

    private static final String NAME = "oculus_lens";
    /** Before the game itself. */
    private static final String GAME = "packet_handler";
    /** Slots of a window with six rows; the ones after them are the player's own. */
    private static final int WINDOW = 54;
    private static final int ALL = 90;
    /** Ticks. The age goes on, and must not leave the range of its kind. */
    private static final int LASTS = 9_000;

    private final class Tint extends ChannelOutboundHandlerAdapter {

        @Override
        public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) throws Exception {
            super.write(context, change(message), promise);
        }
    }

    private final Plugin plugin;
    private final Player player;
    private final Kind kind;
    private final Channel channel;
    private final Tint tint = new Tint();
    private volatile long shift;
    private int age;

    Lens(Plugin plugin, Player player, Kind kind) {
        this.plugin = plugin;
        this.player = player;
        this.kind = kind;
        channel = handle().connection.connection.channel;
        aim();
        channel.pipeline().addBefore(GAME, NAME, tint);
        tell();
    }

    private Object change(Object message) {
        return switch (message) {
            case ClientboundSetTimePacket time -> new ClientboundSetTimePacket(time.gameTime() + shift, time.clockUpdates());
            case ClientboundContainerSetContentPacket all when kind == Kind.HOLOGRAM && all.containerId() != 0 && all.items().size() == ALL -> {
                List<ItemStack> items = new ArrayList<>(all.items());
                items.subList(WINDOW, ALL).replaceAll(own -> ItemStack.EMPTY);
                yield new ClientboundContainerSetContentPacket(all.containerId(), all.stateId(), items, all.carriedItem());
            }
            case ClientboundContainerSetSlotPacket one when kind == Kind.HOLOGRAM && one.getContainerId() != 0 && one.getSlot() >= WINDOW ->
                    new ClientboundContainerSetSlotPacket(one.getContainerId(), one.getStateId(), one.getSlot(), ItemStack.EMPTY);
            default -> message;
        };
    }

    private ServerPlayer handle() {
        return ((CraftPlayer) player).getHandle();
    }

    private void aim() {
        shift = kind.age - handle().level().getGameTime();
    }

    /** With all clocks, so the jump does not move the sun. */
    private void tell() {
        handle().connection.send(handle().level().clockManager().createFullSyncPacket(handle()));
    }

    void tick() {
        if (++age % LASTS == 0) {
            aim();
            tell();
        }
    }

    void stop() {
        try {
            if (channel.pipeline().get(NAME) == tint) {
                channel.pipeline().remove(tint);
            }
        } catch (RuntimeException e) { // the connection is being closed
            plugin.getLogger().log(Level.FINE, "Nothing to clear", e);
        }
        tell();
        if (kind == Kind.HOLOGRAM) {
            player.updateInventory();
        }
    }
}
