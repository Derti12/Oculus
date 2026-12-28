package derti.oculus.gui;

import derti.oculus.config.FrameSettings;
import java.util.function.IntConsumer;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

/**
 * Base of application screens: 6 rows, the shared {@code gui.app-frame} grid and the shared
 * navigation buttons, so every application looks and navigates the same way.
 */
public abstract class FramedMenu extends OculusMenu {

    protected FramedMenu(GuiManager gui, Player viewer) {
        super(gui, viewer);
    }

    @Override
    protected final int rows() {
        return FrameSettings.ROWS;
    }

    protected final FrameSettings frame() {
        return gui.settings().frame();
    }

    protected final void drawFrame() {
        drawPattern(frame().pattern());
    }

    protected final void drawBack(Runnable action) {
        set(frame().backSlot(), gui.items().build(frame().back()), click -> {
            gui.play(click.player(), gui.settings().gui().clickSound());
            action.run();
        });
    }

    /**
     * Draws previous/next buttons for a zero-based {@code page} of {@code pages}. A button is
     * only drawn when there is somewhere to go; {@code onPage} receives the target page.
     */
    protected final void drawPaging(int page, int pages, IntConsumer onPage) {
        var pageTag = Placeholder.unparsed("page", Integer.toString(page + 1));
        var pagesTag = Placeholder.unparsed("pages", Integer.toString(Math.max(1, pages)));
        if (page > 0) {
            set(frame().previousSlot(), gui.items().build(frame().previous(), pageTag, pagesTag), click -> {
                gui.play(click.player(), gui.settings().gui().clickSound());
                onPage.accept(page - 1);
            });
        }
        if (page + 1 < pages) {
            set(frame().nextSlot(), gui.items().build(frame().next(), pageTag, pagesTag), click -> {
                gui.play(click.player(), gui.settings().gui().clickSound());
                onPage.accept(page + 1);
            });
        }
    }
}
