package derti.oculus.gui.applications;

import derti.oculus.applications.radar.LocatorBarManager;
import derti.oculus.config.LocatorBarSettings;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import org.bukkit.entity.Player;

/** Shared base of the radar screens. They are open to players without an implant. */
abstract class RadarScreen extends FramedMenu {

    protected final LocatorBarManager locatorBar;

    RadarScreen(GuiManager gui, Player viewer, LocatorBarManager locatorBar) {
        super(gui, viewer);
        this.locatorBar = locatorBar;
    }

    @Override
    protected final boolean requiresAccess() {
        return false;
    }

    protected final LocatorBarSettings settings() {
        return gui.settings().locatorBar();
    }

    protected final LocatorBarSettings.Gui layout() {
        return settings().gui();
    }

    protected final void click(Player player) {
        gui.play(player, gui.settings().gui().clickSound());
    }

    protected final void deny(Player player) {
        gui.play(player, gui.settings().gui().denySound());
    }

    protected final void show(Player player, RadarScreen screen) {
        screen.render(player);
        gui.open(player, screen);
    }
}