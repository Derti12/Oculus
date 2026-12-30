package derti.oculus.gui.applications;

import derti.oculus.applications.mycelium.MyceliumManager;
import derti.oculus.config.MyceliumSettings;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.Themes;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Base of the windows of the mycelium. They have nothing to do with the implant: whoever has them has none. */
abstract class MyceliumScreen extends FramedMenu {

    /** Numbers of the backgrounds in the pack. */
    static final int MAIN = 0;
    static final int LIST = 1;

    protected final MyceliumManager mycelium;

    MyceliumScreen(GuiManager gui, Player viewer, MyceliumManager mycelium) {
        super(gui, viewer);
        this.mycelium = mycelium;
    }

    protected abstract int background();

    /** Every button asks {@link MyceliumManager#ensure} instead. */
    @Override
    protected final boolean requiresAccess() {
        return false;
    }

    @Override
    protected final boolean hasSideButtons() {
        return false;
    }

    @Override
    protected final Themes.Screen screen() {
        return Themes.Screen.MYCELIUM;
    }

    @Override
    protected final ThemeSpec theme(Player viewer) {
        MyceliumSettings.Gui colors = layout();
        return new ThemeSpec("mycelium", "", Material.BLUE_DYE, colors.primary(), colors.secondary(), colors.muted(),
                Material.BLUE_STAINED_GLASS_PANE, Material.CYAN_STAINED_GLASS_PANE, background(), 1);
    }

    @Override
    protected final Component packTitle(Player viewer, Component title, ThemeSpec colors) {
        return title.colorIfAbsent(colors.primary());
    }

    /** A button that works only while the mycelium answers. */
    protected final void button(int slot, ItemStack item, Consumer<Player> action) {
        set(slot, item, click -> {
            if (!mycelium.ensure(click.player())) {
                gui.close(click.player());
                return;
            }
            mycelium.play(click.player(), "click");
            action.accept(click.player());
        });
    }

    protected final MyceliumSettings.Gui layout() {
        return mycelium.settings().gui();
    }
}
