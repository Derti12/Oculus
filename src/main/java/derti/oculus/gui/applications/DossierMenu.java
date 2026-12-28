package derti.oculus.gui.applications;

import derti.oculus.applications.core.CoreApp;
import derti.oculus.config.DossierSettings;
import derti.oculus.config.IconSpec;
import derti.oculus.config.Text;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import derti.oculus.storage.PlayerProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

/** What others see in the player's dossier: which rows are open, the player's own words, a preview. */
public final class DossierMenu extends FramedMenu {

    private final CoreApp app;

    public DossierMenu(GuiManager gui, Player viewer, CoreApp app) {
        super(gui, viewer);
        this.app = app;
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(layout().title());
    }

    @Override
    protected void draw(Player viewer) {
        drawFrame();
        drawRows(viewer);
        drawMotto(viewer);
        set(layout().preview().slot(), gui.items().build(layout().preview().icon()), click -> {
            click(click.player());
            app.dossier().preview(click.player());
        });
        drawBack(() -> app.open(viewer));
    }

    private void drawRows(Player viewer) {
        PlayerProfile profile = app.storage().profile(viewer.getUniqueId());
        for (int i = 0; i < Math.min(settings().rows().size(), layout().rowSlots().size()); i++) {
            DossierSettings.Row row = settings().rows().get(i);
            int slot = layout().rowSlots().get(i);
            boolean locked = !settings().privacy().canHide(row);
            IconSpec icon = locked ? layout().locked()
                    : profile.hiddenRows().contains(row.id()) ? layout().hidden() : layout().shown();
            var item = gui.items().build(icon, Placeholder.unparsed("label", row.label()));
            if (locked) {
                set(slot, item);
            } else {
                set(slot, item, click -> {
                    click(click.player());
                    app.dossier().toggleRow(click.player(), row.id());
                    render(click.player());
                });
            }
        }
    }

    private void drawMotto(Player viewer) {
        if (!settings().motto().enabled()) {
            return;
        }
        String motto = app.storage().profile(viewer.getUniqueId()).motto();
        Component shown = motto == null ? Text.item(layout().mottoNone()) : Component.text("«" + motto + "»");
        set(layout().motto().slot(), gui.items().build(layout().motto().icon(), Placeholder.component("motto", shown)), click -> {
            click(click.player());
            if (click.type().isShiftClick()) {
                app.dossier().clearMotto(click.player().getUniqueId());
                render(click.player());
            } else {
                app.dossier().askMotto(click.player());
            }
        });
    }

    private void click(Player player) {
        gui.play(player, gui.settings().gui().clickSound());
    }

    private DossierSettings settings() {
        return gui.settings().dossier();
    }

    private DossierSettings.Gui layout() {
        return settings().gui();
    }
}
