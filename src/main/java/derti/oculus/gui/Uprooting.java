package derti.oculus.gui;

import derti.oculus.config.IconSpec;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * A mushroom that is pulled off a tile. It hangs on the mouse of the player, so it follows it at once; there it stretches
 * for a moment, comes off and falls down. Only a picture: it never gets into an inventory.
 */
public final class Uprooting {

    /** Pictures of the pack, two ticks each: first it is stretched, then it falls. */
    static final int STRETCHED = 4;
    static final int FALLS = 7;
    private static final int TICKS = 2;
    private static final String MODEL = "mycel/pulled_";

    private Uprooting() {
    }

    /** @param off runs when it comes off the tile */
    static void start(JavaPlugin plugin, GuiManager gui, Player player, OculusMenu menu, Runnable off) {
        player.setItemOnCursor(picture(0));
        int[] step = {0};
        player.getServer().getScheduler().runTaskTimer(plugin, task -> {
            step[0]++;
            if (step[0] == STRETCHED) {
                off.run();
            }
            if (!gui.isOpen(player, menu) || !isPicture(player.getItemOnCursor())) {
                task.cancel(); // whoever closes the window takes it away, see clear
                return;
            }
            boolean over = step[0] >= STRETCHED + FALLS;
            player.setItemOnCursor(over ? null : picture(step[0]));
            if (over) {
                task.cancel();
            }
        }, TICKS, TICKS);
    }

    private static ItemStack picture(int step) {
        ItemStack item = ItemStack.of(Material.WARPED_FUNGUS);
        item.setData(DataComponentTypes.ITEM_MODEL, Key.key("oculus", MODEL + step));
        return item;
    }

    /** What stays on the tile while it is stretched. */
    static IconSpec rooted(IconSpec covered) {
        return new IconSpec(covered.material(), covered.name(), covered.lore(), Key.key("oculus", "mycel/rooted"),
                covered.customModelData(), covered.glint(), covered.hideTooltip());
    }

    private static boolean isPicture(ItemStack item) {
        Key model = item.getData(DataComponentTypes.ITEM_MODEL);
        return model != null && model.namespace().equals("oculus") && model.value().startsWith(MODEL);
    }

    /** A window is being closed: what hangs on the mouse then would be dropped or put into the inventory. */
    public static void clear(InventoryView view) {
        if (isPicture(view.getCursor())) {
            view.setCursor(null);
        }
    }
}
