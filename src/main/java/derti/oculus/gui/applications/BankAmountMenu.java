package derti.oculus.gui.applications;

import derti.oculus.applications.bank.BankApp;
import derti.oculus.applications.bank.BankApp.Operation;
import derti.oculus.applications.bank.BankManager;
import derti.oculus.applications.bank.BankManager.Party;
import derti.oculus.gui.GuiManager;
import derti.oculus.hud.BankPanel;
import java.util.List;
import java.util.stream.IntStream;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/** How much: the usual amounts as stacks of ore, and one button to type any other. */
public final class BankAmountMenu extends BankScreen {

    private static final int OTHER = 7;

    private final Operation operation;
    private final @Nullable Party to;

    public BankAmountMenu(GuiManager gui, Player viewer, BankApp app, Operation operation) {
        this(gui, viewer, app, operation, null);
    }

    /** @param to who gets a transfer; null to ask after the amount */
    public BankAmountMenu(GuiManager gui, Player viewer, BankApp app, Operation operation, @Nullable Party to) {
        super(gui, viewer, app);
        this.operation = operation;
        this.to = to;
    }

    @Override
    protected String caption() {
        return operation.id();
    }

    @Override
    protected BankPanel.Kind panel() {
        return operation.treasury() ? BankPanel.Kind.TREASURY : BankPanel.Kind.ACCOUNT;
    }

    @Override
    protected long amount(Player viewer) {
        return operation.treasury() ? app.bank().treasury() : app.bank().balance(viewer);
    }

    @Override
    protected List<Integer> sockets(Player viewer) {
        return IntStream.concat(IntStream.range(0, settings().amounts().size()), IntStream.of(OTHER)).boxed().toList();
    }

    @Override
    protected void drawContent(Player viewer) {
        List<String> action = List.of(to == null ? layout().actions().getOrDefault(operation.id(), "")
                : layout().actions().getOrDefault("transfer-to", ""));
        TagResolver name = Placeholder.unparsed("player", to == null ? "" : to.name());
        List<Integer> amounts = settings().amounts();
        for (int i = 0; i < amounts.size(); i++) {
            int amount = amounts.get(i);
            ItemStack ore = item("amount", action, BankManager.amount("amount", amount), name);
            ore.setAmount(Math.min(amount, ore.getMaxStackSize()));
            socket(i, new Button(ore, click -> {
                if (to == null) {
                    app.choose(click.player(), operation, amount);
                } else {
                    app.transfer(click.player(), to, amount);
                }
            }));
        }
        socket(OTHER, button("other-amount", click -> {
            gui.play(click.player(), gui.settings().gui().clickSound());
            if (to == null) {
                app.chooseOther(click.player(), operation);
            } else {
                app.askTransfer(click.player(), to);
            }
        }));
        drawExit(() -> {
            if (to != null) {
                gui.close(viewer); // came from a hologram, there is nowhere to go back to
            } else if (operation.treasury()) {
                app.openTreasury(viewer);
            } else if (operation == Operation.INVOICE) {
                app.openList(viewer, BankListMenu.View.INVOICES);
            } else {
                app.open(viewer);
            }
        });
    }
}
