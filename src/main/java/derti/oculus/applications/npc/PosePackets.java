package derti.oculus.applications.npc;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.key.Key;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import org.bukkit.Material;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Tells single clients that another player looks different; the player really stays as they are and can be hit. Paper has
 * no API for that. {@link #create()} probes the internals, so where they changed only this is lost, not the plugin.
 */
final class PosePackets {

    /** Numbers of the two bytes among the data of an entity: what it is like, and what a living one does with its hands. */
    private static final int FLAGS = 0;
    private static final int HANDS = 8;
    private static final byte INVISIBLE = 0x20;
    private static final byte USES = 1;
    private static final EquipmentSlot[] WORN = {EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private PosePackets() {
    }

    /** @return the sender, or {@code null} if this server's internals do not match */
    static @Nullable PosePackets create() {
        try {
            packet(0, FLAGS, (byte) 0);
            return new PosePackets();
        } catch (LinkageError e) {
            return null;
        }
    }

    /** Nothing of the player is seen. */
    void vanish(Player viewer, Player player) {
        Map<EquipmentSlot, ItemStack> nothing = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : WORN) {
            nothing.put(slot, ItemStack.empty());
        }
        viewer.sendEquipmentChange(player, nothing);
        send(viewer, player, FLAGS, (byte) (value(player, FLAGS) | INVISIBLE));
    }

    /** The right hand is raised to the eye, as with a spyglass, but nothing is in it. */
    void raise(Player viewer, Player player) {
        ItemStack unseen = ItemStack.of(Material.SPYGLASS);
        unseen.setData(DataComponentTypes.ITEM_MODEL, Key.key("minecraft", "air"));
        viewer.sendEquipmentChange(player, EquipmentSlot.HAND, unseen);
        send(viewer, player, HANDS, USES);
    }

    /** The client counts how long a thing is used, and lets the hand down after a minute. */
    void lower(Player viewer, Player player) {
        send(viewer, player, HANDS, (byte) 0);
    }

    /** What the player really looks like. */
    void restore(Player viewer, Player player) {
        send(viewer, player, HANDS, value(player, HANDS));
        send(viewer, player, FLAGS, value(player, FLAGS));
        Map<EquipmentSlot, ItemStack> real = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : WORN) {
            real.put(slot, player.getInventory().getItem(slot));
        }
        viewer.sendEquipmentChange(player, real);
    }

    private static byte value(Player player, int number) {
        var known = ((CraftPlayer) player).getHandle().getEntityData().getNonDefaultValues();
        if (known != null) {
            for (SynchedEntityData.DataValue<?> each : known) {
                if (each.id() == number && each.value() instanceof Byte value) {
                    return value;
                }
            }
        }
        return 0;
    }

    private static void send(Player viewer, Player player, int number, byte value) {
        ((CraftPlayer) viewer).getHandle().connection.send(packet(player.getEntityId(), number, value));
    }

    private static ClientboundSetEntityDataPacket packet(int entity, int number, byte value) {
        return new ClientboundSetEntityDataPacket(entity, List.of(new SynchedEntityData.DataValue<>(number, EntityDataSerializers.BYTE, value)));
    }
}
