package derti.oculus.gui.applications;

import derti.oculus.applications.bank.BankManager;
import derti.oculus.applications.core.CoreApp;
import derti.oculus.config.CoreSettings;
import derti.oculus.config.IconSpec;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

/** Color theme picker. */
public final class ThemeMenu extends FramedMenu {

    private final CoreApp app;

    public ThemeMenu(GuiManager gui, Player viewer, CoreApp app) {
        super(gui, viewer);
        this.app = app;
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(gui.settings().core().gui().themesTitle());
    }

    @Override
    protected void draw(Player viewer) {
        CoreSettings settings = gui.settings().core();
        CoreSettings.Gui layout = settings.gui();
        drawFrame();
        List<ThemeSpec> themes = List.copyOf(settings.themes().values());
        for (int i = 0; i < Math.min(themes.size(), layout.themeSlots().size()); i++) {
            ThemeSpec theme = themes.get(i);
            boolean selected = theme.equals(gui.theme(viewer));
            boolean old = app.firmware().level(viewer.getUniqueId()) < theme.firmware();
            boolean forSale = !app.storage().profile(viewer.getUniqueId()).owns(theme);
            boolean locked = old || forSale;
            String color = theme.primary().asHexString();
            IconSpec icon = new IconSpec(theme.icon(), "<" + color + ">" + theme.name() + "</" + color + ">",
                    locked ? List.of() : layout.themeLore(), theme.model(), List.of(), selected, false);
            set(layout.themeSlots().get(i), gui.items().build(icon,
                    selected ? List.of(layout.themeSelected()) : old ? List.of(layout.locked()) : forSale ? List.of(layout.forSale()) : List.of(),
                    Placeholder.unparsed("level", Integer.toString(theme.firmware())),
                    Placeholder.unparsed("price", BankManager.format(theme.price()))), click -> {
                Player player = click.player();
                if (locked) {
                    gui.play(player, gui.settings().gui().denySound());
                    return;
                }
                gui.play(player, gui.settings().gui().clickSound());
                app.storage().updateProfile(player.getUniqueId(), profile -> profile.theme(theme.id()));
                // A new window: the background is part of the title, which cannot change in place.
                ThemeMenu menu = new ThemeMenu(gui, player, app);
                menu.render(player);
                gui.open(player, menu);
            });
        }
        drawBack(() -> gui.openMainMenu(viewer));
    }
}
