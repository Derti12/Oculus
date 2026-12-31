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
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The only inventory listener of the plugin. While an Oculus menu is the top inventory,
 * every click and drag is cancelled, including clicks in the player's own inventory: that
 * blocks shift-click, number-key swaps, offhand swaps, double-click collecting and dragging
 * items into the menu. Only what a menu {@link OculusMenu#carries} may be moved about in the own inventory; it never gets
 * into the menu, which only sees that it hangs on the mouse. Clicks on the menu itself are then forwarded to the menu instance.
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
            if (event.getClickedInventory() != null) {
                move(event, menu, player);
            }
            return;
        }
        menus.click(menu, player, event.getSlot(), event.getClick());
    }

    private static void move(InventoryClickEvent event, OculusMenu menu, Player player) {
        if (!free(menu, event.getCurrentItem()) || !free(menu, event.getCursor())) {
            return;
        }
        switch (event.getAction()) {
            case PICKUP_ALL, PICKUP_HALF, PICKUP_SOME, PICKUP_ONE, PLACE_ALL, PLACE_SOME, PLACE_ONE, SWAP_WITH_CURSOR -> event.setCancelled(false);
            case MOVE_TO_OTHER_INVENTORY -> menu.sent(player, event.getSlot());
            default -> { }
        }
    }

    private static boolean free(OculusMenu menu, @Nullable ItemStack item) {
        return item == null || item.isEmpty() || menu.carries(item);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDrag(InventoryDragEvent event) {
        OculusMenu menu = GuiManager.menuOf(event.getView());
        if (menu != null) {
            int own = event.getView().getTopInventory().getSize();
            event.setCancelled(!menu.carries(event.getOldCursor()) || event.getRawSlots().stream().anyMatch(slot -> slot < own));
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
