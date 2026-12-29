package derti.oculus.applications.radar;

import derti.oculus.app.AppContext;
import derti.oculus.app.OculusApp;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.applications.RadarMenu;
import org.bukkit.entity.Player;

/** PULSE: the player's own locator bar settings. Also opened by {@code /radar}; needs an implant either way. */
public final class RadarApp implements OculusApp {

    public static final String ID = "radar";

    private final LocatorBarManager locatorBar;
    private final GuiManager gui;

    public RadarApp(LocatorBarManager locatorBar, GuiManager gui) {
        this.locatorBar = locatorBar;
        this.gui = gui;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void launch(AppContext context) {
        open(context.player());
    }

    public void open(Player player) {
        if (!gui.access().ensure(player)) {
            return;
        }
        RadarMenu menu = new RadarMenu(gui, player, locatorBar);
        menu.render(player);
        gui.open(player, menu);
    }
}
