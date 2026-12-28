package derti.oculus.applications.bank;

import derti.oculus.Permissions;
import derti.oculus.app.AppContext;
import derti.oculus.app.OculusApp;
import derti.oculus.applications.bank.BankManager.Party;
import derti.oculus.config.OculusSettings;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.OculusMenu;
import derti.oculus.gui.applications.BankAmountMenu;
import derti.oculus.gui.applications.BankListMenu;
import derti.oculus.gui.applications.BankMenu;
import derti.oculus.gui.applications.TreasuryMenu;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

/** VAULT: screens of the bank and the way between them. The operations are in {@link BankManager}. */
public final class BankApp implements OculusApp {

    public static final String ID = "bank";

    /** What an amount is chosen for. */
    public enum Operation {
        WITHDRAW, DONATE, TRANSFER, INVOICE, ISSUE, GRANT;

        /** Name used in the config. */
        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Works with the treasury instead of the player's account. */
        public boolean treasury() {
            return this == ISSUE || this == GRANT;
        }
    }

    private final GuiManager gui;
    private final BankManager bank;
    private final ChatPrompt prompt;

    public BankApp(GuiManager gui, BankManager bank, ChatPrompt prompt) {
        this.gui = gui;
        this.bank = bank;
        this.prompt = prompt;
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
        return bank.waiting(player);
    }

    public BankManager bank() {
        return bank;
    }

    // ── screens ──────────────────────────────────────────────────

    public void open(Player player) {
        show(player, () -> new BankMenu(gui, player, this));
    }

    public void openTreasury(Player player) {
        if (!player.hasPermission(Permissions.TREASURY)) {
            gui.play(player, gui.settings().gui().denySound());
            gui.messages().send(player, "no-permission");
            return;
        }
        show(player, () -> new TreasuryMenu(gui, player, this));
    }

    public void openAmounts(Player player, Operation operation) {
        show(player, () -> new BankAmountMenu(gui, player, this, operation));
    }

    /** Whether the player can send money without the bank refusing at once. */
    public boolean available(Player player) {
        OculusSettings.App tile = gui.settings().apps().get(ID);
        return bank.isOpen() && player.hasPermission(Permissions.BANK) && (tile == null || tile.enabled())
                && (!gui.settings().bank().requireImplant() || gui.access().check(player) == null);
    }

    /** Asks only for the amount. */
    public void openTransfer(Player player, Player to) {
        show(player, () -> new BankAmountMenu(gui, player, this, Operation.TRANSFER, Party.of(to)));
    }

    /** The end of {@link #openTransfer}. */
    public void transfer(Player player, Party to, long amount) {
        if (run(player, () -> bank.transfer(player, to, amount))) {
            gui.close(player);
        }
    }

    public void askTransfer(Player player, Party to) {
        askAmount(player, "bank-ask-amount", gui.settings().bank().maxAmount(), amount -> transfer(player, to, amount));
    }

    public void openList(Player player, BankListMenu.View view) {
        show(player, () -> new BankListMenu(gui, player, this, view));
    }

    /** Opens a new window every time: the balance is part of the title, which cannot change in place. */
    private void show(Player player, Supplier<OculusMenu> screen) {
        if (gui.settings().bank().requireImplant() && !gui.access().ensure(player)) {
            return;
        }
        boolean shown = bank.attempt(player, () -> {
            OculusMenu menu = screen.get();
            menu.render(player);
            gui.open(player, menu);
            return true;
        });
        if (!shown) {
            gui.play(player, gui.settings().gui().denySound());
        }
    }

    // ── operations ───────────────────────────────────────────────

    /** Runs an operation with its sound. */
    public boolean run(Player player, BooleanSupplier operation) {
        boolean done = bank.attempt(player, operation);
        gui.play(player, done ? gui.settings().bank().doneSound() : gui.settings().gui().denySound());
        return done;
    }

    /** The amount is known; operations with another player still need the nick. */
    public void choose(Player player, Operation operation, long amount) {
        switch (operation) {
            case WITHDRAW -> run(player, () -> bank.withdraw(player, amount));
            case DONATE -> run(player, () -> bank.donate(player, amount));
            case ISSUE -> run(player, () -> bank.issue(player, amount));
            case TRANSFER, INVOICE, GRANT -> {
                askPlayer(player, "bank-ask-" + operation.id(), amount, party -> switch (operation) {
                    case TRANSFER -> bank.transfer(player, party, amount);
                    case INVOICE -> bank.sendInvoice(player, party, amount);
                    default -> bank.grant(player, party, amount);
                });
                return;
            }
        }
        openAmounts(player, operation);
    }

    public void chooseOther(Player player, Operation operation) {
        askAmount(player, "bank-ask-amount", gui.settings().bank().maxAmount(), amount -> choose(player, operation, amount));
    }

    /** Nick, amount and reason, one after another. */
    public void askFine(Player player) {
        askPlayer(player, "bank-ask-fine", 0, party -> {
            askAmount(player, "bank-ask-fine-amount", gui.settings().bank().maxFine(), amount ->
                    prompt.ask(player, "bank-ask-reason", reason -> {
                        run(player, () -> bank.fine(player, party, amount, reason.equals("0") ? "" : reason));
                        return true;
                    }));
            return true;
        });
    }

    private void askPlayer(Player player, String key, long amount, Predicate<Party> action) {
        gui.closeThen(player, () -> prompt.ask(player, key, text -> {
            Optional<Party> party = bank.lookup(player, text);
            if (party.isEmpty()) {
                gui.play(player, gui.settings().gui().denySound());
                return false;
            }
            run(player, () -> action.test(party.get()));
            return true;
        }, BankManager.amount("amount", amount)));
    }

    private void askAmount(Player player, String key, int max, LongConsumer action) {
        gui.closeThen(player, () -> prompt.ask(player, key, text -> {
            OptionalLong amount = BankManager.parseAmount(text, max);
            if (amount.isEmpty()) {
                gui.play(player, gui.settings().gui().denySound());
                gui.messages().send(player, "bank-ask-number", Placeholder.unparsed("max", Integer.toString(max)));
                return false;
            }
            action.accept(amount.getAsLong());
            return true;
        }));
    }
}
