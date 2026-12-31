package derti.oculus.gui.applications;

import derti.oculus.applications.mycelium.MyceliumManager;
import derti.oculus.config.MyceliumSettings;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.Themes;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * What the infected see, beside Oculus or without it: the three things it lets them do. It needs no implant and looks
 * the same with one.
 */
public final class MyceliumMenu extends FramedMenu {

    /** Where roots of the background lead; repeated in tools/Mycel.java. */
    private static final int COUGH = 20;
    private static final int WHISPER = 22;
    private static final int SENSE = 24;
    private static final int CLOSE = 49;

    private final MyceliumManager mycelium;

    public MyceliumMenu(GuiManager gui, Player viewer, MyceliumManager mycelium) {
        super(gui, viewer);
        this.mycelium = mycelium;
    }

    /** Every button asks {@link MyceliumManager#ensure} instead. */
    @Override
    protected boolean requiresAccess() {
        return false;
    }

    @Override
    protected boolean hasSideButtons() {
        return false;
    }

    @Override
    protected Themes.Screen screen() {
        return Themes.Screen.MYCELIUM;
    }

    @Override
    protected ThemeSpec theme(Player viewer) {
        MyceliumSettings.Gui colors = layout();
        return new ThemeSpec("mycelium", "", Material.BLUE_DYE, colors.primary(), colors.secondary(), colors.muted(),
                Material.BLUE_STAINED_GLASS_PANE, Material.CYAN_STAINED_GLASS_PANE, 0, 1);
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(layout().title(), Placeholder.unparsed("percent", Integer.toString((int) mycelium.percent(viewer.getUniqueId()))));
    }

    @Override
    protected Component packTitle(Player viewer, Component title, ThemeSpec colors) {
        return title.colorIfAbsent(colors.primary());
    }

    @Override
    protected void draw(Player viewer) {
        drawFrame();
        MyceliumSettings settings = mycelium.settings();
        deed(viewer, COUGH, "cough", settings.cough().food(), mycelium::cough);
        deed(viewer, WHISPER, "whisper", settings.whisper().food(), mycelium::whisper);
        deed(viewer, SENSE, "sense", settings.sense().food(), mycelium::sense);
        boolean implant = gui.access().check(viewer) == null;
        set(CLOSE, gui.items().build(implant ? frame().back() : layout().icon("close")), click -> {
            mycelium.play(click.player(), "click");
            if (implant) {
                gui.openMainMenu(click.player());
            } else {
                gui.close(click.player());
            }
        });
    }

    /** Something that is done outside of the window, while the mycelium answers. */
    private void deed(Player viewer, int slot, String icon, int food, Consumer<Player> action) {
        set(slot, gui.items().build(layout().icon(icon), Placeholder.unparsed("food", Integer.toString(mycelium.price(viewer, food)))), click -> {
            if (!mycelium.ensure(click.player())) {
                gui.close(click.player());
                return;
            }
            mycelium.play(click.player(), "click");
            gui.closeThen(click.player(), () -> action.accept(click.player()));
        });
    }

    private MyceliumSettings.Gui layout() {
        return mycelium.settings().gui();
    }
}
