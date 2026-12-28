package derti.oculus.app;

import derti.oculus.gui.GuiManager;
import derti.oculus.gui.OculusMenu;
import org.bukkit.entity.Player;

/** What an application receives on launch: the player and navigation helpers. */
public record AppContext(Player player, GuiManager gui) {

    /** Opens one of the application's own menus. */
    public void open(OculusMenu menu) {
        gui.open(player, menu);
    }

    /** Returns to the Oculus main menu. */
    public void backToMain() {
        gui.openMainMenu(player);
    }

    /** Closes Oculus, e.g. before handing control to another plugin. */
    public void close() {
        gui.close(player);
    }

    /** Closes Oculus, then runs {@code after} (on the main thread, next tick). */
    public void closeThen(Runnable after) {
        gui.closeThen(player, after);
    }
}
