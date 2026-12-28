package derti.oculus.applications.map;

import derti.oculus.app.AppContext;
import derti.oculus.app.OculusApp;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.applications.MapMenu;
import org.bukkit.entity.Player;

/** VECTOR: browse published routes, start or cancel following one. */
public final class MapApp implements OculusApp {

    public static final String ID = "map";

    private final MapManager maps;
    private final RouteTracker tracker;
    private final GuiManager gui;

    public MapApp(MapManager maps, RouteTracker tracker, GuiManager gui) {
        this.maps = maps;
        this.tracker = tracker;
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

    /** Opens the route list (access must already be verified by the caller). */
    public void open(Player player) {
        MapMenu menu = new MapMenu(gui, player, maps, tracker);
        menu.render(player);
        gui.open(player, menu);
    }
}
