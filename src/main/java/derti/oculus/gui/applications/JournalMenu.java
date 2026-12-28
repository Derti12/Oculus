package derti.oculus.gui.applications;

import derti.oculus.applications.core.CoreApp;
import derti.oculus.config.DossierSettings;
import derti.oculus.config.Text;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import derti.oculus.storage.ScanStorage.Scan;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.time.Instant;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Who has read the player's implant and when. */
public final class JournalMenu extends FramedMenu {

    private final CoreApp app;
    private int page;

    public JournalMenu(GuiManager gui, Player viewer, CoreApp app) {
        super(gui, viewer);
        this.app = app;
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(layout().journalTitle());
    }

    @Override
    protected void draw(Player viewer) {
        drawFrame();
        List<Scan> scans = app.dossier().journal(viewer);
        if (scans.isEmpty()) {
            set(layout().empty().slot(), gui.items().build(layout().empty().icon()));
        }
        int perPage = Math.max(1, layout().journalSlots().size());
        int pages = Math.max(1, (scans.size() + perPage - 1) / perPage);
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < layout().journalSlots().size() && page * perPage + i < scans.size(); i++) {
            set(layout().journalSlots().get(i), icon(viewer, scans.get(page * perPage + i)));
        }
        drawPaging(page, pages, target -> {
            page = target;
            render(viewer);
        });
        drawBack(() -> app.open(viewer));
    }

    private ItemStack icon(Player viewer, Scan scan) {
        var format = gui.settings().gui();
        ItemStack item = gui.items().build(layout().reader(),
                Placeholder.unparsed("player", scan.name()),
                Placeholder.unparsed("date", format.dateFormat().format(Instant.ofEpochMilli(scan.lastAt()).atZone(format.zone()))),
                Placeholder.unparsed("ago", settings().age().format(scan.lastAt(), System.currentTimeMillis())),
                Placeholder.unparsed("count", Integer.toString(scan.count())));
        Player online = viewer.getServer().getPlayer(scan.reader());
        if (online != null) {
            item.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(online.getPlayerProfile()));
        }
        return item;
    }

    private DossierSettings settings() {
        return gui.settings().dossier();
    }

    private DossierSettings.Gui layout() {
        return settings().gui();
    }
}
