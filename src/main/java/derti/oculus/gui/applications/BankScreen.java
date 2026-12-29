package derti.oculus.gui.applications;

import derti.oculus.applications.bank.BankApp;
import derti.oculus.applications.bank.BankManager;
import derti.oculus.config.BankSettings;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.Themes;
import derti.oculus.hud.BankPanel;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Base of the bank screens. There are two interfaces with the same buttons in the same slots: a player
 * with a working implant sees the bank as an application of the Oculus terminal, everyone else comes to
 * an ordinary bank office, from which nothing of Oculus can be reached.
 * <p>
 * Without the pack the buttons are in the common frame, whose left column is taken, so there everything
 * is one slot further right.
 */
abstract class BankScreen extends FramedMenu {

    private static final int PLAIN_BALANCE = 4;
    /** On the strip of the bank's casing; without the pack the button is where every window has it. */
    private static final int BACK = 53;

    /** Glass panes around the office without the pack. */
    private static final Material OFFICE_FRAME = Material.ORANGE_STAINED_GLASS_PANE;
    private static final Material OFFICE_FILL = Material.WHITE_STAINED_GLASS_PANE;
    /** Darkens the parts of an icon that have their own colors. */
    private static final Color LOCKED = Color.fromRGB(0x6E6A66);

    protected final BankApp app;
    /** The viewer has no working implant. Every screen is a new window, so this cannot become outdated for long. */
    private final boolean office;
    /** Sum of the viewer's unpaid fines as of the last render. */
    private long owed;

    BankScreen(GuiManager gui, Player viewer, BankApp app) {
        super(gui, viewer);
        this.app = app;
        this.office = gui.access().check(viewer) != null;
    }

    protected final boolean office() {
        return office;
    }

    /** Home, themes and Lumi are parts of the implant. */
    @Override
    protected final boolean hasSideButtons() {
        return !office;
    }

    /** Id of the caption in {@code bank.gui.captions}. */
    protected abstract String caption();

    protected abstract BankPanel.Kind panel();

    /** The number on the panel. */
    protected abstract long amount(Player viewer);

    /** Which of the eight buttons this viewer gets. */
    protected List<Integer> sockets(Player viewer) {
        return List.of();
    }

    protected BankPanel.Extras extras(Player viewer) {
        return BankPanel.Extras.NONE;
    }

    @Override
    protected final boolean requiresAccess() {
        return settings().requireImplant();
    }

    @Override
    protected final Themes.Screen screen() {
        return office ? Themes.Screen.OFFICE : Themes.Screen.BANK;
    }

    @Override
    protected final ThemeSpec theme(Player viewer) {
        ThemeSpec casing = gui.theme(viewer);
        BankSettings.Palette colors = palette();
        if (office) { // the number of the background is the kind of the panel
            return new ThemeSpec(casing.id(), casing.name(), casing.icon(), colors.primary(), colors.secondary(), colors.muted(),
                    OFFICE_FRAME, OFFICE_FILL, panel().ordinal(), casing.firmware());
        }
        return new ThemeSpec(casing.id(), casing.name(), casing.icon(), colors.primary(), colors.secondary(), colors.muted(),
                Material.BLACK_STAINED_GLASS_PANE, Material.BROWN_STAINED_GLASS_PANE, casing.background(), casing.firmware());
    }

    private BankSettings.Palette palette() {
        BankSettings.Gui layout = layout();
        return office ? panel().treasury() ? layout.office().treasury() : layout.office().account()
                : panel().treasury() ? layout.treasury() : layout.account();
    }

    @Override
    protected final Component title(Player viewer) {
        return Text.parse(office ? layout().office().title() : layout().title(), Placeholder.unparsed("caption", captionText()));
    }

    @Override
    protected final Component packTitle(Player viewer, Component title, ThemeSpec colors) {
        return BankPanel.title(office, panel(), sockets(viewer), extras(viewer), captionText(), amount(viewer), colors.primary());
    }

    private String captionText() {
        return layout().captions().getOrDefault(caption(), caption());
    }

    @Override
    protected final void draw(Player viewer) {
        owed = app.bank().owed(viewer);
        if (!viewerHasPack()) { // with the pack all of this is on the panel, and nothing lies over it
            drawFrame();
            set(PLAIN_BALANCE, item(panel().treasury() ? "treasury-balance" : "balance", List.of(),
                    BankManager.amount("amount", amount(viewer))));
        }
        drawContent(viewer);
    }

    protected abstract void drawContent(Player viewer);

    // ── buttons ──────────────────────────────────────────────────

    /** What stands on a button and what it does. */
    protected record Button(ItemStack item, Consumer<Click> action) {
    }

    protected final Button button(String icon, Consumer<Click> action, TagResolver... tags) {
        return new Button(item(icon, List.of(), tags), action);
    }

    /** A button that is dark and dead until the fine is paid. */
    protected final Button lockable(String icon, Consumer<Player> action, TagResolver... tags) {
        if (owed == 0) {
            return button(icon, click -> {
                gui.play(click.player(), gui.settings().gui().clickSound());
                action.accept(click.player());
            }, tags);
        }
        ItemStack item = item(icon, List.of(layout().locked()), tags);
        if (viewerHasPack()) {
            item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
                    .addColor(Color.fromRGB(palette().muted().value())).addColor(LOCKED).build());
        }
        return new Button(item, click -> {
            gui.play(click.player(), gui.settings().gui().denySound());
            gui.messages().send(click.player(), "bank-fined", BankManager.amount("amount", owed));
        });
    }

    /** Puts a button into one of the eight sockets; it must be listed in {@link #sockets}. */
    protected final void socket(int index, Button button) {
        single(BankPanel.SOCKETS.get(index), button);
    }

    /** @param slot on the panel */
    protected final void single(int slot, Button button) {
        set(slot(slot), button.item(), button.action());
    }

    /** Where a slot of the panel is in this viewer's window. */
    protected final int slot(int slot) {
        return viewerHasPack() ? slot : slot + 1;
    }

    /** The button that leaves the screen. */
    protected final void drawExit(ItemStack item, Runnable action) {
        set(viewerHasPack() ? BACK : frame().backSlot(), item, click -> {
            gui.play(click.player(), gui.settings().gui().clickSound());
            action.run();
        });
    }

    protected final void drawExit(Runnable action) {
        drawExit(gui.items().build(frame().back()), action);
    }

    protected final ItemStack item(String icon, List<String> extraLore, TagResolver... tags) {
        return gui.items().build(layout().icon(icon), extraLore, tags);
    }

    protected final BankSettings settings() {
        return gui.settings().bank();
    }

    protected final BankSettings.Gui layout() {
        return settings().gui();
    }
}
