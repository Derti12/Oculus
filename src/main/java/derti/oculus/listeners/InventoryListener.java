package derti.oculus.listeners;

import derti.oculus.gui.GuiManager;
import derti.oculus.gui.MenuEvents;
import derti.oculus.gui.OculusMenu;
import derti.oculus.gui.Uprooting;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;

/**
 * The only inventory listener of the plugin. While an Oculus menu is the top inventory,
 * every click and drag is cancelled, including clicks in the player's own inventory: that
 * blocks shift-click, number-key swaps, offhand swaps, double-click collecting and dragging
 * items into the menu. Clicks on the menu itself are then forwarded to the menu instance.
 */
public final class InventoryListener implements Listener {

    private final MenuEvents menus;

    public InventoryListener(GuiManager gui) {
        this.menus = new MenuEvents(gui);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onClick(InventoryClickEvent event) {
        OculusMenu menu = GuiManager.menuOf(event.getView());
        if (menu == null) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        menus.click(menu, player, event.getSlot(), event.getClick());
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDrag(InventoryDragEvent event) {
        if (GuiManager.menuOf(event.getView()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        OculusMenu menu = GuiManager.menuOf(event.getView());
        if (menu != null && event.getPlayer() instanceof Player player) {
            menus.opened(menu, player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        OculusMenu menu = GuiManager.menuOf(event.getView());
        if (menu != null && event.getPlayer() instanceof Player player) {
            Uprooting.clear(event.getView());
            menus.closed(menu, player);
        }
    }
}
