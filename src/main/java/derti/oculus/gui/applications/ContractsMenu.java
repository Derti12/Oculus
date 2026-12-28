package derti.oculus.gui.applications;

import derti.oculus.applications.contracts.Contract;
import derti.oculus.applications.contracts.ContractManager;
import derti.oculus.config.ButtonSpec;
import derti.oculus.config.ContractsSettings;
import derti.oculus.config.IconSpec;
import derti.oculus.config.Text;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

/** Contracts to take and the player's own ones. No real item is ever put into this menu. */
public final class ContractsMenu extends FramedMenu {

    private final ContractManager contracts;
    private boolean mine;
    private int page;

    public ContractsMenu(GuiManager gui, Player viewer, ContractManager contracts) {
        super(gui, viewer);
        this.contracts = contracts;
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(layout().title());
    }

    @Override
    protected void draw(Player viewer) {
        ContractsSettings layout = layout();
        UUID viewerId = viewer.getUniqueId();
        drawFrame();
        drawTab(layout.tabOpen(), false);
        drawTab(layout.tabMine(), true);

        List<Contract> list = mine ? contracts.owned(viewerId) : contracts.available(viewerId);
        int perPage = layout.entrySlots().size();
        int pages = Math.max(1, (list.size() + perPage - 1) / perPage);
        page = Math.clamp(page, 0, pages - 1);
        if (list.isEmpty()) {
            set(layout.empty().slot(), gui.items().build(layout.empty().icon()));
        }
        for (int i = 0; i < perPage && page * perPage + i < list.size(); i++) {
            drawEntry(layout.entrySlots().get(i), list.get(page * perPage + i), layout);
        }

        int waiting = contracts.mailCount(viewerId);
        set(layout.mail().slot(), gui.items().build(layout.mail().icon().withGlint(waiting > 0),
                Placeholder.unparsed("count", Integer.toString(waiting))), click -> {
            click(click.player());
            contracts.collect(click.player());
            render(click.player());
        });
        set(layout.create().slot(), gui.items().build(layout.create().icon()), click -> {
            click(click.player());
            gui.close(click.player());
            gui.messages().send(click.player(), "contract-how-to");
        });
        drawPaging(page, pages, target -> {
            page = target;
            render(viewer);
        });
        drawBack(() -> gui.openMainMenu(viewer));
    }

    private void drawTab(ButtonSpec button, boolean showsMine) {
        set(button.slot(), gui.items().build(button.icon().withGlint(mine == showsMine)), click -> {
            click(click.player());
            mine = showsMine;
            page = 0;
            render(click.player());
        });
    }

    private void drawEntry(int slot, Contract contract, ContractsSettings layout) {
        String action = mine ? (contract.open() ? layout.actionOwnOpen() : layout.actionOwnTaken())
                : contract.open() ? layout.actionAccept() : layout.actionTaken();
        IconSpec icon = new IconSpec(ContractManager.material(contract), layout.entryName(), layout.entryLore(), null,
                List.of(), !contract.open(), false);
        set(slot, gui.items().build(icon, List.of(action.split("\n")), contracts.tags(contract)), click -> {
            Player player = click.player();
            int id = contract.id();
            boolean shift = click.type().isShiftClick();
            if (mine) {
                if (shift) {
                    click(player);
                    contracts.cancel(player, id);
                    render(player);
                }
            } else if (contract.open()) {
                click(player);
                gui.close(player);
                contracts.accept(player, id);
            } else if (shift) {
                click(player);
                contracts.abandon(player, id);
                render(player);
            } else if (click.type().isRightClick()) {
                click(player);
                contracts.deliver(player, id);
                render(player);
            } else {
                click(player);
                gui.close(player);
                contracts.navigate(player, contract);
            }
        });
    }

    private void click(Player player) {
        gui.play(player, gui.settings().gui().clickSound());
    }

    private ContractsSettings layout() {
        return gui.settings().contracts();
    }
}
