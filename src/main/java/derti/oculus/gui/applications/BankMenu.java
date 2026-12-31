package derti.oculus.gui.applications;

import derti.oculus.Permissions;
import derti.oculus.applications.bank.BankApp;
import derti.oculus.applications.bank.BankApp.Operation;
import derti.oculus.applications.bank.BankManager;
import derti.oculus.gui.GuiManager;
import derti.oculus.hud.BankPanel;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** The player's account: the balance and everything that can be done with it. */
public final class BankMenu extends BankScreen {

    public BankMenu(GuiManager gui, Player viewer, BankApp app) {
        super(gui, viewer, app);
    }

    /** Ore can be carried to the button for deposits. */
    @Override
    public boolean carries(ItemStack item) {
        return BankManager.isMoney(item);
    }

    @Override
    public void sent(Player player, int slot) {
        if (requiresAccess() && gui.access().check(player) != null) {
            return; // the next click on a button tells it
        }
        app.run(player, () -> app.bank().depositSlot(player, slot));
        app.open(player);
    }

    @Override
    protected String caption() {
        return "bank";
    }

    @Override
    protected BankPanel.Kind panel() {
        return BankPanel.Kind.ACCOUNT;
    }

    @Override
    protected long amount(Player viewer) {
        return app.bank().balance(viewer);
    }

    @Override
    protected List<Integer> sockets(Player viewer) {
        return viewer.hasPermission(Permissions.TREASURY) ? List.of(0, 1, 2, 3, 4, 5, 6, 7) : List.of(0, 1, 2, 3, 4, 5, 6);
    }

    @Override
    protected BankPanel.Extras extras(Player viewer) {
        return new BankPanel.Extras(app.bank().owed(viewer) > 0, viewer.hasPermission(Permissions.BANK_FINE));
    }

    @Override
    protected void drawContent(Player viewer) {
        String drag = layout().actions().getOrDefault("deposit-drag", "");
        socket(0, new Button(item("deposit", drag.isEmpty() ? List.of() : List.of(drag)), click -> {
            Player player = click.player();
            app.run(player, () -> app.bank().carries(player) ? app.bank().depositCarried(player, click.type().isRightClick())
                    : app.bank().deposit(player, click.type().isShiftClick()));
            app.open(player);
        }));
        socket(1, lockable("withdraw", player -> app.openAmounts(player, Operation.WITHDRAW)));
        socket(2, lockable("transfer", player -> app.openAmounts(player, Operation.TRANSFER)));
        socket(3, lockable("donate", player -> app.openAmounts(player, Operation.DONATE)));
        socket(4, lockable("history", player -> app.openList(player, BankListMenu.View.HISTORY)));
        String owner = BankManager.owner(viewer);
        long invoices = app.bank().storage().invoices(owner).stream().filter(invoice -> invoice.payer().equals(owner)).count();
        socket(5, lockable("invoices", player -> app.openList(player, BankListMenu.View.INVOICES),
                Placeholder.unparsed("count", Long.toString(invoices))));
        socket(6, lockable("donors", player -> app.openList(player, BankListMenu.View.DONORS)));
        if (viewer.hasPermission(Permissions.TREASURY)) {
            socket(7, lockable("treasury", app::openTreasury));
        }
        long owed = app.bank().owed(viewer);
        if (owed > 0) {
            single(BankPanel.FINE_SLOT, button("fine", click -> {
                app.run(click.player(), () -> app.bank().payFines(click.player()));
                app.open(click.player());
            }, BankManager.amount("amount", owed)));
        }
        if (viewer.hasPermission(Permissions.BANK_FINE)) {
            single(BankPanel.OFFICER_SLOT, lockable("fine-player", app::askFine));
        }
        if (!office()) {
            drawExit(() -> gui.openMainMenu(viewer));
        } else { // there is nowhere to go back to
            drawExit(gui.items().build(gui.settings().mainMenu().closeIcon().withText(layout().close(), List.of())),
                    () -> gui.close(viewer));
        }
    }
}
