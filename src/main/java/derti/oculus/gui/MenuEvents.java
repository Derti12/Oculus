package derti.oculus.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

/**
 * Narrow bridge from the event listener into the GUI package, so click dispatch and
 * open-menu tracking stay package-private and cannot be triggered from application code.
 */
public final class MenuEvents {

    private final GuiManager gui;

    public MenuEvents(GuiManager gui) {
        this.gui = gui;
    }

    public void click(OculusMenu menu, Player player, int slot, ClickType type) {
        menu.handleClick(player, slot, type);
    }

    public void opened(OculusMenu menu, Player player) {
        gui.track(player, menu);
    }

    public void closed(OculusMenu menu, Player player) {
        gui.untrack(player, menu);
    }
}
