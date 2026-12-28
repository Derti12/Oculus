package derti.oculus.gui.applications;

import derti.oculus.Permissions;
import derti.oculus.applications.bank.BankApp;
import derti.oculus.applications.bank.BankApp.Operation;
import derti.oculus.applications.bank.BankManager;
import derti.oculus.applications.bank.BankManager.Party;
import derti.oculus.applications.bank.BankStorage;
import derti.oculus.applications.bank.BankStorage.Donor;
import derti.oculus.applications.bank.BankStorage.Entry;
import derti.oculus.applications.bank.BankStorage.Fine;
import derti.oculus.applications.bank.BankStorage.Invoice;
import derti.oculus.gui.GuiManager;
import derti.oculus.hud.BankPanel;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/** Everything in the bank that is a list: history, invoices, donors, fines. */
public final class BankListMenu extends BankScreen {

    public enum View { HISTORY, TREASURY_HISTORY, INVOICES, DONORS, FINES }

    private record Line(ItemStack item, @Nullable Consumer<Click> action) {
    }

    /** Rows 1-4 of the panel. */
    private static final int ROWS = 4;
    private static final int COLUMNS = 7;
    /** Buttons on the shelf of the panel; without the pack paging is where every window has it. */
    private static final int CREATE = 45;
    private static final int UP = 50;
    private static final int DOWN = 51;
    /** The middle of the grid. */
    private static final int EMPTY = 21;
    private static final int LIMIT = 10 * ROWS * COLUMNS;

    private final View view;
    private int page;

    public BankListMenu(GuiManager gui, Player viewer, BankApp app, View view) {
        super(gui, viewer, app);
        this.view = view;
    }

    @Override
    protected String caption() {
        return view.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    @Override
    protected BankPanel.Kind panel() {
        return ofTreasury() ? BankPanel.Kind.TREASURY_LIST : BankPanel.Kind.LIST;
    }

    @Override
    protected long amount(Player viewer) {
        return ofTreasury() ? app.bank().treasury() : app.bank().balance(viewer);
    }

    /** Opened from the treasury; the donors are open to everyone and must not tell its balance. */
    private boolean ofTreasury() {
        return view == View.TREASURY_HISTORY || view == View.FINES;
    }

    @Override
    protected void drawContent(Player viewer) {
        List<Line> lines = switch (view) {
            case HISTORY -> history(BankManager.owner(viewer));
            case TREASURY_HISTORY -> history(BankStorage.TREASURY);
            case INVOICES -> invoices(BankManager.owner(viewer));
            case DONORS -> donors(viewer);
            case FINES -> fines(viewer);
        };
        int perPage = ROWS * COLUMNS;
        int pages = Math.max(1, (lines.size() + perPage - 1) / perPage);
        page = Math.clamp(page, 0, pages - 1);
        if (lines.isEmpty()) {
            set(slot(EMPTY), item("empty", List.of()));
        }
        for (int i = 0; i < perPage && page * perPage + i < lines.size(); i++) {
            Line line = lines.get(page * perPage + i);
            int slot = slot((1 + i / COLUMNS) * 9 + i % COLUMNS);
            if (line.action() == null) {
                set(slot, line.item());
            } else {
                set(slot, line.item(), line.action());
            }
        }
        drawPages(viewer, pages);
        if (view == View.INVOICES) {
            single(CREATE, lockable("new-invoice", player -> app.openAmounts(player, Operation.INVOICE)));
        }
        drawExit(() -> {
            if (ofTreasury()) {
                app.openTreasury(viewer);
            } else {
                app.open(viewer);
            }
        });
    }

    private void drawPages(Player viewer, int pages) {
        Consumer<Integer> open = target -> {
            page = target;
            app.bank().attempt(viewer, () -> {
                render(viewer);
                return true;
            });
        };
        if (!viewerHasPack()) {
            drawPaging(page, pages, open::accept);
            return;
        }
        TagResolver tags = TagResolver.resolver(Placeholder.unparsed("page", Integer.toString(page + 1)),
                Placeholder.unparsed("pages", Integer.toString(pages)));
        if (page > 0) {
            single(UP, button("up", click -> turn(click.player(), open, page - 1), tags));
        }
        if (page + 1 < pages) {
            single(DOWN, button("down", click -> turn(click.player(), open, page + 1), tags));
        }
    }

    private void turn(Player player, Consumer<Integer> open, int target) {
        gui.play(player, gui.settings().gui().clickSound());
        open.accept(target);
    }

    // ── lines ────────────────────────────────────────────────────

    private List<Line> history(String owner) {
        List<Line> lines = new ArrayList<>();
        for (Entry entry : app.bank().storage().history(owner, LIMIT)) {
            boolean income = entry.amount() >= 0;
            List<String> other = entry.other().isEmpty() ? List.of() : List.of(layout().actions().getOrDefault("other", "<other>"));
            lines.add(new Line(item(income ? "entry-in" : "entry-out", other,
                    Placeholder.unparsed("kind", layout().kinds().getOrDefault(entry.kind(), entry.kind())),
                    Placeholder.unparsed("amount", (income ? "+" : "") + BankManager.format(entry.amount())),
                    Placeholder.unparsed("other", entry.other()), date(entry.created())), null));
        }
        return lines;
    }

    private List<Line> invoices(String owner) {
        List<Line> lines = new ArrayList<>();
        for (Invoice invoice : app.bank().storage().invoices(owner)) {
            boolean incoming = invoice.payer().equals(owner);
            ItemStack item = item(incoming ? "invoice-in" : "invoice-out", List.of(),
                    BankManager.amount("amount", invoice.amount()), date(invoice.created()),
                    Placeholder.unparsed("player", incoming ? invoice.issuerName() : invoice.payerName()));
            lines.add(new Line(item, click -> {
                Player player = click.player();
                if (click.type().isShiftClick()) {
                    app.run(player, () -> app.bank().closeInvoice(player, invoice.id()));
                } else if (incoming) {
                    app.run(player, () -> app.bank().payInvoice(player, invoice.id()));
                } else {
                    return;
                }
                app.openList(player, view);
            }));
        }
        return lines;
    }

    private List<Line> donors(Player viewer) {
        List<Line> lines = new ArrayList<>();
        for (Donor donor : app.bank().storage().donors(LIMIT)) {
            ItemStack item = item("donor", List.of(), Placeholder.unparsed("place", Integer.toString(lines.size() + 1)),
                    Placeholder.unparsed("player", donor.name()), BankManager.amount("amount", donor.amount()));
            showHead(viewer, item, donor.owner());
            lines.add(new Line(item, null));
        }
        return lines;
    }

    private List<Line> fines(Player viewer) {
        List<Line> lines = new ArrayList<>();
        if (!viewer.hasPermission(Permissions.BANK_FINE)) {
            return lines;
        }
        for (Fine fine : app.bank().storage().allFines(LIMIT)) {
            ItemStack item = item("fine-entry", List.of(), Placeholder.unparsed("player", fine.name()),
                    BankManager.amount("amount", fine.amount()), Placeholder.unparsed("reason", fine.reason()),
                    Placeholder.unparsed("issuer", fine.issuer()), date(fine.created()));
            lines.add(new Line(item, click -> {
                if (click.type().isShiftClick()) {
                    Player player = click.player();
                    app.run(player, () -> app.bank().pardon(player, new Party(fine.owner(), fine.name(),
                            onlineOwner(player, fine.owner())), List.of(fine)));
                    app.openList(player, view);
                }
            }));
        }
        return lines;
    }

    private static void showHead(Player viewer, ItemStack item, String owner) {
        Player online = onlineOwner(viewer, owner);
        if (online != null) {
            item.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(online.getPlayerProfile()));
        }
    }

    private static @Nullable Player onlineOwner(Player viewer, String owner) {
        return owner.length() == 36 ? viewer.getServer().getPlayer(UUID.fromString(owner)) : null;
    }

    private TagResolver date(long time) {
        return Placeholder.unparsed("date", gui.settings().gui().dateFormat()
                .format(Instant.ofEpochMilli(time).atZone(gui.settings().gui().zone())));
    }
}
