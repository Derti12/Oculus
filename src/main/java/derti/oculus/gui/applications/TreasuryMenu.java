package derti.oculus.gui.applications;

import derti.oculus.Permissions;
import derti.oculus.applications.bank.BankApp;
import derti.oculus.applications.bank.BankApp.Operation;
import derti.oculus.gui.GuiManager;
import derti.oculus.hud.BankPanel;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.Player;

/** The treasury: everyone who may open it sees the balance, admins can also pay from it. */
public final class TreasuryMenu extends BankScreen {

    public TreasuryMenu(GuiManager gui, Player viewer, BankApp app) {
        super(gui, viewer, app);
    }

    @Override
    protected String caption() {
        return "treasury";
    }

    @Override
    protected BankPanel.Kind panel() {
        return BankPanel.Kind.TREASURY;
    }

    @Override
    protected long amount(Player viewer) {
        return app.bank().treasury();
    }

    @Override
    protected List<Integer> sockets(Player viewer) {
        List<Integer> sockets = new ArrayList<>(List.of(0, 1, 2));
        if (viewer.hasPermission(Permissions.BANK_FINE)) {
            sockets.add(3);
        }
        if (viewer.hasPermission(Permissions.BANK_ADMIN)) {
            sockets.addAll(List.of(5, 6));
        }
        return sockets;
    }

    @Override
    protected void drawContent(Player viewer) {
        socket(0, lockable("donate", player -> app.openAmounts(player, Operation.DONATE)));
        socket(1, lockable("treasury-history", player -> app.openList(player, BankListMenu.View.TREASURY_HISTORY)));
        socket(2, lockable("donors", player -> app.openList(player, BankListMenu.View.DONORS)));
        if (viewer.hasPermission(Permissions.BANK_FINE)) {
            socket(3, lockable("fines", player -> app.openList(player, BankListMenu.View.FINES)));
        }
        if (viewer.hasPermission(Permissions.BANK_ADMIN)) {
            socket(5, lockable("issue", player -> app.openAmounts(player, Operation.ISSUE)));
            socket(6, lockable("grant", player -> app.openAmounts(player, Operation.GRANT)));
        }
        drawExit(() -> app.open(viewer));
    }
}
