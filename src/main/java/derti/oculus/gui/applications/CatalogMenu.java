package derti.oculus.gui.applications;

import derti.oculus.applications.bank.BankManager;
import derti.oculus.applications.npc.Offer;
import derti.oculus.applications.npc.Offer.Kind;
import derti.oculus.applications.npc.Offer.State;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.OculusMenu;
import derti.oculus.gui.Themes;
import derti.oculus.hud.HudPlates;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * The catalogue of the mechanic, a hologram: goods on the left, the chosen one on the right, what it is good for below.
 * All of it but the icons is the title of the window, so another choice is another window. Whoever has no pack is asked
 * with the usual answers of a conversation. Places must match tools/Brochure.java.
 */
public final class CatalogMenu extends OculusMenu {

    /** Cells in a row. */
    static final int ROW = 4;
    static final int FIRMWARE = 9;
    static final int DESIGNS = 27;
    private static final int DESIGN_ROWS = 2;
    private static final int CLOSE = 8;
    /** The button is four slots wide. */
    private static final int BUTTON = 50;
    private static final int BUTTON_SLOTS = 4;

    private static final TextColor BRIGHT = TextColor.color(0xD9F8FF);
    private static final TextColor FADED = TextColor.color(0x7CC4DC);
    private static final TextColor SPARK = TextColor.color(0xFFC06A);
    private static final TextColor DIM = TextColor.color(0x6F8C98);

    /** Where a title begins, and the upper edge of its letters. */
    private static final int LEFT = 8;
    private static final int PAGE_MIDDLE = 133;
    private static final int PICTURE_MIDDLE = 120;
    /** Pixels for a line of the text below, and how many of them there are. */
    public static final int ABOUT_WIDTH = 184;
    public static final int ABOUT_LINES = 5;
    private static final int ABOUT_LETTERS = 30;

    /** Lines of text: the fonts {@code oculus:talk/holo_<n>} differ in their height only. */
    private enum Line { TITLE, FIRMWARE, DESIGNS, NAME, PRICE, BUTTON, ABOUT, ABOUT_2, ABOUT_3, ABOUT_4, ABOUT_5, HINT }

    private final Supplier<List<Offer>> goods;
    private final Supplier<Long> balance;
    private final Consumer<Offer> taken;
    private final Runnable closed;
    private final Offer[] cells = new Offer[54];
    private int chosen;

    /** @param taken the button was pressed for something that can be bought or put on */
    public CatalogMenu(GuiManager gui, Player viewer, Supplier<List<Offer>> goods, Supplier<Long> balance, Consumer<Offer> taken, Runnable closed) {
        this(gui, viewer, goods, balance, taken, closed, -1);
    }

    private CatalogMenu(GuiManager gui, Player viewer, Supplier<List<Offer>> goods, Supplier<Long> balance, Consumer<Offer> taken,
                        Runnable closed, int chosen) {
        super(gui, viewer);
        this.goods = goods;
        this.balance = balance;
        this.taken = taken;
        this.closed = closed;
        this.chosen = chosen;
        fill();
    }

    @Override
    protected int rows() {
        return 6;
    }

    @Override
    protected Themes.Screen screen() {
        return Themes.Screen.CATALOG;
    }

    @Override
    protected boolean hasSideButtons() {
        return false;
    }

    /** Of more goods than there is room for, the next ones are shown. */
    private void fill() {
        List<Offer> all = goods.get();
        List<Offer> firmware = all.stream().filter(each -> each.kind() == Kind.FIRMWARE).toList();
        int next = 0;
        while (next < firmware.size() && firmware.get(next).state() == State.IN_USE) {
            next++;
        }
        int from = Math.clamp(next - 1, 0, Math.max(0, firmware.size() - ROW));
        for (int i = from; i < Math.min(firmware.size(), from + ROW); i++) {
            cells[FIRMWARE + i - from] = firmware.get(i);
        }
        List<Offer> designs = all.stream().filter(each -> each.kind() == Kind.DESIGN).limit(ROW * DESIGN_ROWS).toList();
        for (int i = 0; i < designs.size(); i++) {
            cells[DESIGNS + i / ROW * 9 + i % ROW] = designs.get(i);
        }
        if (chosen < 0 || cells[chosen] == null) {
            chosen = -1;
            for (int i = cells.length - 1; i >= 0; i--) {
                if (cells[i] != null && (chosen < 0 || cells[i].state() == State.FOR_SALE || cells[chosen].state() != State.FOR_SALE)) {
                    chosen = i;
                }
            }
        }
    }

    // ── what can be clicked ──────────────────────────────────────

    @Override
    protected void draw(Player viewer) {
        NpcSettings.Brochure texts = gui.settings().npc().catalog();
        for (int slot = 0; slot < cells.length; slot++) {
            if (cells[slot] != null) {
                cell(slot, cells[slot], texts);
            }
        }
        act(CLOSE, click -> {
            gui.play(click.player(), gui.settings().gui().clickSound());
            closed.run();
        });
        if (chosen >= 0 && works(cells[chosen])) {
            for (int i = 0; i < BUTTON_SLOTS; i++) {
                act(BUTTON + i, click -> {
                    gui.play(click.player(), gui.settings().npc().oculus().confirm());
                    taken.accept(cells[chosen]);
                });
            }
        }
    }

    private static boolean works(Offer each) {
        return each.state() == State.FOR_SALE || each.state() == State.OWNED;
    }

    private void cell(int slot, Offer each, NpcSettings.Brochure texts) {
        ItemStack icon = ItemStack.of(each.icon() == Material.AIR ? Material.PAPER : each.icon());
        icon.setData(DataComponentTypes.ITEM_MODEL, Key.key(each.model()));
        icon.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addColor(Color.fromRGB(each.color())).build());
        icon.setData(DataComponentTypes.ITEM_NAME, Component.text(each.name(), BRIGHT));
        icon.setData(DataComponentTypes.LORE, io.papermc.paper.datacomponent.item.ItemLore.lore(List.of(
                Component.text(state(each, texts), each.state() == State.FOR_SALE ? SPARK : FADED)
                        .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false))));
        set(slot, icon, click -> {
            if (chosen != slot) {
                gui.play(click.player(), gui.settings().npc().oculus().select());
                CatalogMenu next = new CatalogMenu(gui, click.player(), goods, balance, taken, closed, slot);
                next.render(click.player());
                gui.open(click.player(), next);
            }
        });
    }

    private static String state(Offer each, NpcSettings.Brochure texts) {
        return switch (each.state()) {
            case FOR_SALE, LATER -> BankManager.format(each.price());
            case OWNED -> texts.owned();
            case IN_USE -> each.kind() == Kind.FIRMWARE ? texts.installed() : texts.worn();
        };
    }

    // ── what is drawn ────────────────────────────────────────────

    @Override
    protected Component title(Player viewer) {
        NpcSettings.Brochure texts = gui.settings().npc().catalog();
        TextComponent.Builder title = Component.text();
        line(title, Line.TITLE, texts.title(), BRIGHT, -2);
        String money = texts.balance().replace("<price>", BankManager.format(balance.get()));
        line(title, Line.TITLE, money, SPARK, 180 - Text.width(money));
        line(title, Line.FIRMWARE, texts.firmware(), FADED, LEFT);
        line(title, Line.DESIGNS, texts.designs(), FADED, LEFT);
        line(title, Line.HINT, texts.hint(), DIM, 88 - Text.width(texts.hint()) / 2);
        if (chosen >= 0) {
            page(title, cells[chosen], texts);
        }
        return title.build();
    }

    /** The hologram is his, whatever design the player wears. */
    @Override
    protected Component packTitle(Player viewer, Component title, ThemeSpec colors) {
        return title;
    }

    private void page(TextComponent.Builder title, Offer each, NpcSettings.Brochure texts) {
        boolean firmware = each.kind() == Kind.FIRMWARE;
        int wide = firmware ? 56 : Themes.miniatureWidth(each.background());
        glyph(title, Themes.chosen(chosen / 9), LEFT + chosen % 9 * 18 - 3, Themes.CHOSEN_WIDTH);
        glyph(title, firmware ? Themes.cartridge(each.level()) : Themes.miniature(each.background()), PICTURE_MIDDLE - wide / 2, wide);
        centered(title, Line.NAME, each.name(), BRIGHT);
        centered(title, Line.PRICE, state(each, texts), each.state() == State.FOR_SALE ? SPARK : FADED);
        String button = switch (each.state()) {
            case FOR_SALE -> texts.buy();
            case LATER -> texts.later().replace("<level>", Integer.toString(firmware ? each.level() - 1 : each.level()));
            case OWNED -> texts.wear();
            case IN_USE -> "—";
        };
        centered(title, Line.BUTTON, button, works(each) ? TextColor.color(0xFFFFFF) : DIM);
        List<String> about = about(each.about());
        for (int i = 0; i < Math.min(about.size(), ABOUT_LINES); i++) {
            line(title, Line.values()[Line.ABOUT.ordinal() + i], about.get(i), BRIGHT, -4);
        }
    }

    /** In lines as they are shown; the font has no bullet. */
    public static List<String> about(List<String> texts) {
        return texts.stream().flatMap(text -> Text.wrap(text.replace('•', '-'), ABOUT_LETTERS).stream()).toList();
    }

    private static void centered(TextComponent.Builder title, Line line, String text, TextColor color) {
        line(title, line, text, color, PAGE_MIDDLE - Text.width(text) / 2);
    }

    /** Every piece ends where the title began, so the next one does not depend on it. */
    private static void line(TextComponent.Builder title, Line line, String text, TextColor color, int x) {
        title.append(Component.text(HudPlates.shift(x - LEFT) + text + HudPlates.shift(LEFT - x - Text.width(text)), color)
                .font(Key.key("oculus", "talk/holo_" + line.ordinal())));
    }

    private static void glyph(TextComponent.Builder title, Component glyph, int x, int width) {
        Key font = Key.key("oculus", "talk/holo_0");
        title.append(Component.text(HudPlates.shift(x - LEFT), NamedTextColor.WHITE).font(font)).append(glyph)
                .append(Component.text(HudPlates.shift(LEFT - x - width - 1), NamedTextColor.WHITE).font(font));
    }
}
