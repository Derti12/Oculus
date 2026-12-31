package derti.oculus.gui.applications;

import derti.oculus.applications.bank.BankManager;
import derti.oculus.applications.npc.Offer;
import derti.oculus.applications.npc.Offer.Kind;
import derti.oculus.applications.npc.Offer.State;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.Text;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.OculusMenu;
import derti.oculus.gui.Themes;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * The catalogue of the mechanic: goods on the left page, the chosen one on the right. It is only ever projected; whoever
 * has no pack is asked with the usual answers of a conversation. Places must match tools/Brochure.java.
 */
public final class CatalogMenu extends OculusMenu {

    private static final int ROW = 3;
    /** Firmware has one row of cells, themes have two. */
    private static final int CELLS = 9;
    private static final int BUTTON = 40;
    private static final int CLOSE = 44;
    private static final int CELL = 32;

    private static final TextColor INK = TextColor.color(0x3B332B);
    private static final TextColor FADED = TextColor.color(0x85765C);
    private static final TextColor SPARK = TextColor.color(0xB8520A);
    private static final TextColor LIGHT = TextColor.color(0xFFFFFF);
    private static final TextColor DIM = TextColor.color(0xFFD9AE);

    private static final float PAGE_MIDDLE = 148;
    private static final float ABOUT_LEFT = 101;
    private static final float SMALL = 0.65f;
    private static final int ABOUT_LETTERS = 24;
    private static final int ABOUT_LINES = 7;

    private final Supplier<List<Offer>> goods;
    private final Supplier<Long> balance;
    private final Consumer<Offer> taken;
    private final Runnable closed;
    private final Offer[] cells = new Offer[CELLS];
    private final List<Label> labels = new ArrayList<>();
    private int chosen = -1;

    /** @param taken the button was pressed for something that can be bought or put on */
    public CatalogMenu(GuiManager gui, Player viewer, Supplier<List<Offer>> goods, Supplier<Long> balance, Consumer<Offer> taken, Runnable closed) {
        super(gui, viewer);
        this.goods = goods;
        this.balance = balance;
        this.taken = taken;
        this.closed = closed;
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected Component title(Player viewer) {
        return Component.empty();
    }

    @Override
    protected Themes.Screen screen() {
        return Themes.Screen.CATALOG;
    }

    @Override
    protected boolean hasSideButtons() {
        return false;
    }

    @Override
    protected boolean hasTray() {
        return false;
    }

    @Override
    protected List<Label> labels() {
        return labels;
    }

    @Override
    protected float[] area(int slot) {
        if (slot < CELLS) {
            return new float[] {-20 + slot % ROW * 34, slot < ROW ? 26 : 42 + slot / ROW * 36, CELL, CELL - 6};
        }
        return slot == BUTTON ? new float[] {103, 153, 91, 20} : slot == CLOSE ? new float[] {190, -6, 14, 14} : new float[] {0, 0, 0, 0};
    }

    // ── both pages ───────────────────────────────────────────────

    @Override
    protected void draw(Player viewer) {
        NpcSettings.Brochure texts = gui.settings().npc().catalog();
        labels.clear();
        fill();
        label(texts.title(), LIGHT, -22, -1, 1);
        label(texts.firmware(), FADED, -20, 16, 0.8f);
        label(texts.designs(), FADED, -20, 67, 0.8f);
        label(texts.balance().replace("<price>", BankManager.format(balance.get())), INK, -20, 163, 0.8f);
        for (int slot = 0; slot < CELLS; slot++) {
            if (cells[slot] != null) {
                cell(slot, cells[slot], texts);
            }
        }
        if (chosen >= 0) {
            page(cells[chosen], texts);
        }
        act(CLOSE, click -> closed.run());
    }

    /** Of more firmware than there is room for, the next ones are shown. */
    private void fill() {
        java.util.Arrays.fill(cells, null);
        List<Offer> all = goods.get();
        List<Offer> firmware = all.stream().filter(each -> each.kind() == Kind.FIRMWARE).toList();
        int next = 0;
        while (next < firmware.size() && firmware.get(next).state() == State.IN_USE) {
            next++;
        }
        int from = Math.clamp(next - 1, 0, Math.max(0, firmware.size() - ROW));
        for (int i = from; i < Math.min(firmware.size(), from + ROW); i++) {
            cells[i - from] = firmware.get(i);
        }
        int slot = ROW;
        for (Offer each : all) {
            if (each.kind() == Kind.DESIGN && slot < CELLS) {
                cells[slot++] = each;
            }
        }
        if (chosen < 0 || cells[chosen] == null) {
            chosen = -1;
            for (int i = CELLS - 1; i >= 0; i--) {
                if (cells[i] != null && (chosen < 0 || cells[i].state() == State.FOR_SALE || cells[chosen].state() != State.FOR_SALE)) {
                    chosen = i;
                }
            }
        }
    }

    private void cell(int slot, Offer each, NpcSettings.Brochure texts) {
        ItemStack icon = ItemStack.of(each.icon());
        icon.setData(DataComponentTypes.ITEM_MODEL, Key.key(each.model()));
        icon.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addColor(Color.fromRGB(each.color())).build());
        icon.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay().hideTooltip(true).build());
        set(slot, icon, click -> {
            if (chosen != slot) {
                chosen = slot;
                gui.play(click.player(), gui.settings().npc().select());
                render(click.player());
            }
        });
        String price = switch (each.state()) {
            case FOR_SALE, LATER -> BankManager.format(each.price());
            case OWNED -> texts.owned();
            case IN_USE -> "✔";
        };
        float[] area = area(slot);
        String text = slot == chosen ? "› " + price + " ‹" : price;
        centered(text, slot == chosen ? SPARK : each.state() == State.LATER ? FADED : INK, area[0] + CELL / 2f, area[1] + 24, SMALL);
    }

    private void page(Offer each, NpcSettings.Brochure texts) {
        boolean firmware = each.kind() == Kind.FIRMWARE;
        int wide = firmware ? 56 : Themes.miniatureWidth(each.background());
        labels.add(new Label(firmware ? Themes.cartridge(each.level()) : Themes.miniature(each.background()), PAGE_MIDDLE - wide / 2f, 3.5f, 1));
        centered(each.name(), INK, PAGE_MIDDLE, 76, 1);
        int line = 0;
        for (String about : each.about()) {
            for (String part : Text.wrap(about, ABOUT_LETTERS)) {
                if (line < ABOUT_LINES) {
                    label(part, INK, ABOUT_LEFT, 88 + 7 * line++, SMALL);
                }
            }
        }
        if (each.state() == State.FOR_SALE || each.state() == State.LATER) {
            centered(BankManager.format(each.price()), SPARK, PAGE_MIDDLE, 142, 1);
        }
        boolean works = each.state() == State.FOR_SALE || each.state() == State.OWNED;
        String button = switch (each.state()) {
            case FOR_SALE -> texts.buy();
            case LATER -> texts.later().replace("<level>", Integer.toString(firmware ? each.level() - 1 : each.level()));
            case OWNED -> texts.wear();
            case IN_USE -> firmware ? texts.installed() : texts.worn();
        };
        centered(button, works ? LIGHT : DIM, PAGE_MIDDLE + 0.5f, 159, 1);
        if (works) {
            act(BUTTON, click -> {
                gui.play(click.player(), gui.settings().npc().confirm());
                taken.accept(each);
            });
        }
    }

    private void label(String text, TextColor color, float x, float y, float size) {
        labels.add(new Label(Component.text(text, color), x, y, size));
    }

    private void centered(String text, TextColor color, float middle, float y, float size) {
        label(text, color, middle - (Text.width(text) - 1) * size / 2, y, size);
    }
}
