package derti.oculus.applications.contracts;

import derti.oculus.app.AppContext;
import derti.oculus.app.OculusApp;
import derti.oculus.config.OculusSettings;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.applications.ContractsMenu;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

/** NEXUS: the contract board. */
public final class ContractsApp implements OculusApp {

    public static final String ID = "contracts";

    private final ContractManager contracts;
    private final GuiManager gui;

    public ContractsApp(ContractManager contracts, GuiManager gui) {
        this.contracts = contracts;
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

    @Override
    public int badge(Player player) {
        return contracts.mailCount(player.getUniqueId());
    }

    /** Whether the player may use contracts; tells them if not. For entrances other than the main menu. */
    public boolean allowed(Player player) {
        OculusSettings.App tile = gui.settings().apps().get(ID);
        if (tile != null && !tile.enabled()) {
            gui.messages().send(player, "app-disabled", Placeholder.parsed("app", tile.icon().name()));
            return false;
        }
        return gui.access().ensure(player);
    }

    /** Opens the board after checking the access. */
    public void enter(Player player) {
        if (allowed(player)) {
            open(player);
        }
    }

    /** Access must already be verified by the caller. */
    public void open(Player player) {
        ContractsMenu menu = new ContractsMenu(gui, player, contracts);
        menu.render(player);
        gui.open(player, menu);
    }
}
