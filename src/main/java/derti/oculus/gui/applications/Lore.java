package derti.oculus.gui.applications;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

/** Adds ready-made lines to an icon, for text that is not a single MiniMessage template. */
final class Lore {

    private Lore() {
    }

    static ItemStack append(ItemStack item, List<Component> lines) {
        ItemLore current = item.getData(DataComponentTypes.LORE);
        List<Component> all = new ArrayList<>(current == null ? List.of() : current.lines());
        all.addAll(lines);
        item.setData(DataComponentTypes.LORE, ItemLore.lore(all));
        return item;
    }
}
