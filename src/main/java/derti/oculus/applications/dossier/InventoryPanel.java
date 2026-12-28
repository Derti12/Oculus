package derti.oculus.applications.dossier;

import derti.oculus.config.DossierSettings;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.Themes;
import derti.oculus.hud.HoloPanel;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * The inventory of a player as it is right now, next to their dossier. Armor, the second hand, the
 * crafting grid and the cursor are shown as well: otherwise things could be hidden there. Nothing
 * can be taken; the name of the item the reader looks at is written below.
 */
final class InventoryPanel extends Floating {

    private static final int LAUNCH = 2;
    private static final int UNFOLD = LAUNCH + 4;
    private static final int CONTENT = UNFOLD + 4;
    private static final int FOLDED = 4;
    private static final int GONE = FOLDED + 5;

    private static final int COLUMNS = 9;
    /** Above the inventory: four pieces of armor, the second hand and four places for crafting. */
    private static final int HOTBAR = 4 * COLUMNS;
    private static final int CURSOR = 5 * COLUMNS;
    static final int SLOTS = CURSOR + 1;
    private static final float NAME_SIZE = 0.8f;
    private static final Color GLASS = Color.fromARGB(150, 10, 14, 18);

    /** One place for an item and what is written over it. */
    private static final class Slot {

        private final float x;
        private final float y;
        private final ItemDisplay display;
        private ItemStack shown = ItemStack.empty();
        private @Nullable Part count;
        private List<Display> wear = List.of();

        private Slot(float x, float y, ItemDisplay display) {
            this.x = x;
            this.y = y;
            this.display = display;
        }
    }

    private final Player target;
    private final DossierSettings settings;
    private final ThemeSpec theme;
    private final boolean pack;
    private final @Nullable Part panel;
    private final List<Slot> slots = new ArrayList<>();
    private @Nullable Part held;
    private @Nullable Display plainHeld;
    private @Nullable Part name;
    private int heldSlot = -1;
    private Component named = Component.empty();
    private int age;
    private int closingAt = -1;

    /** @param blocks width of the panel in the world */
    InventoryPanel(JavaPlugin plugin, Player viewer, Player target, Location spot, double blocks, DossierSettings settings,
                   ThemeSpec theme, boolean pack) {
        super(plugin, viewer, spot, blocks, HoloPanel.INVENTORY_WIDTH, HoloPanel.INVENTORY_HEIGHT);
        this.target = target;
        this.settings = settings;
        this.theme = theme;
        this.pack = pack;
        this.panel = !pack ? null : glyph(facing(spot), HoloPanel.inventory(theme.primary()), HoloPanel.INVENTORY_WIDTH / 2f,
                HoloPanel.INVENTORY_HEIGHT / 2f, 0, 0.05f);
    }

    boolean closing() {
        return closingAt >= 0;
    }

    void close() {
        if (closing()) {
            return;
        }
        closingAt = age;
        List.copyOf(extras).forEach(this::discard);
        List.copyOf(parts).stream().filter(part -> part != panel).forEach(this::discard);
        slots.clear();
        pose(1, LINE, FOLDED - 1);
    }

    @Override
    boolean tick() {
        age++;
        if (closing()) {
            if (age - closingAt == FOLDED) {
                pose(0.05f, LINE, GONE - FOLDED - 1);
            }
            if (age - closingAt < GONE && pack) {
                return true;
            }
            remove();
            return false;
        }
        if (age == LAUNCH) {
            pose(1, LINE, UNFOLD - LAUNCH - 1);
        } else if (age == UNFOLD) {
            pose(1, 1, CONTENT - UNFOLD - 1);
        } else if (age == CONTENT) {
            addContent();
        }
        if (age % 2 == 0) {
            turnToViewer();
        }
        if (age >= CONTENT) {
            update();
        }
        return true;
    }

    /** @param place where the middle of the panel is now */
    void follow(Location place) {
        if (!closing()) {
            stand(place);
        }
    }

    // ── contents ─────────────────────────────────────────────────

    private void addContent() {
        Location at = facing(spot);
        if (!pack) {
            rectangle(at, HoloPanel.INVENTORY_WIDTH / 2f, HoloPanel.INVENTORY_HEIGHT / 2f, 0, HoloPanel.INVENTORY_WIDTH,
                    HoloPanel.INVENTORY_HEIGHT, GLASS);
            full(line(at, Themes.recolor(Text.parse(settings.inventoryTitle(), Placeholder.unparsed("player", target.getName())), theme),
                    HoloPanel.INVENTORY_WIDTH / 2f, 10, 0.012f, 1));
        }
        for (int slot = 0; slot < SLOTS; slot++) {
            float x = HoloPanel.SLOT_X + (slot == CURSOR ? COLUMNS - 1 : slot % COLUMNS) * HoloPanel.SLOT_STEP;
            float y = slot == CURSOR ? HoloPanel.CURSOR_Y : HoloPanel.SLOT_ROWS.get(slot / COLUMNS);
            slots.add(new Slot(x, y, item(at, x, y, 0.02f, 16)));
        }
        name = full(line(at, hint(), HoloPanel.ITEM_NAME_X, HoloPanel.CURSOR_Y, 0.012f, NAME_SIZE));
        named = hint();
    }

    private Component hint() {
        return Themes.recolor(Text.parse(settings.inventoryHint(), Placeholder.unparsed("player", target.getName())), theme);
    }

    /** Parts are created folded. */
    private Part full(Part part) {
        pose(part, part.x, 1, 1, 0);
        return part;
    }

    private void update() {
        ItemStack[] now = contents(target);
        Location at = facing(spot);
        for (int i = 0; i < SLOTS; i++) {
            Slot slot = slots.get(i);
            if (!now[i].equals(slot.shown)) {
                slot.shown = now[i].clone();
                slot.display.setItemStack(slot.shown);
                decorate(at, slot);
            }
        }
        int holds = target.getInventory().getHeldItemSlot();
        if (holds != heldSlot) {
            heldSlot = holds;
            frameHeld(at, slots.get(HOTBAR + holds));
        }
        if (age % 2 == 0 && name != null) {
            Component text = pointedName();
            if (!text.equals(named)) {
                named = text;
                name.display.text(text);
            }
        }
    }

    /** Every place of the inventory in the order of the panel; no nulls. */
    static ItemStack[] contents(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] result = new ItemStack[SLOTS];
        result[0] = inventory.getHelmet();
        result[1] = inventory.getChestplate();
        result[2] = inventory.getLeggings();
        result[3] = inventory.getBoots();
        result[4] = inventory.getItemInOffHand();
        Inventory crafting = player.getOpenInventory().getTopInventory();
        if (crafting.getType() == InventoryType.CRAFTING) {
            for (int i = 1; i <= 4; i++) { // 0 is the result
                result[4 + i] = crafting.getItem(i);
            }
        }
        for (int i = 0; i < COLUMNS; i++) {
            result[HOTBAR + i] = inventory.getItem(i);
        }
        for (int i = COLUMNS; i < HOTBAR; i++) {
            result[i] = inventory.getItem(i);
        }
        result[CURSOR] = player.getItemOnCursor();
        Arrays.setAll(result, i -> result[i] == null ? ItemStack.empty() : result[i]);
        return result;
    }

    /** The number and the bar of wear, as in a real slot. */
    private void decorate(Location at, Slot slot) {
        if (slot.count != null) {
            discard(slot.count);
            slot.count = null;
        }
        slot.wear.forEach(this::discard);
        slot.wear = List.of();
        ItemStack item = slot.shown;
        if (item.isEmpty()) {
            return;
        }
        if (item.getAmount() > 1) {
            String amount = Integer.toString(item.getAmount());
            slot.count = full(line(at, Component.text(amount, NamedTextColor.WHITE), slot.x + 9.5f - 3 * amount.length(),
                    slot.y + 5, 0.036f, 1));
            slot.count.display.setShadowed(true);
        }
        Integer max = item.getData(DataComponentTypes.MAX_DAMAGE);
        Integer damage = item.getData(DataComponentTypes.DAMAGE);
        if (max != null && damage != null && max > 0 && damage > 0) {
            float left = Math.clamp(1 - damage / (float) max, 0f, 1f);
            float width = Math.max(1, Math.round(13 * left));
            int color = java.awt.Color.HSBtoRGB(left / 3, 1, 1) & 0xFFFFFF;
            slot.wear = List.of(
                    rectangle(at, slot.x + 0.5f, slot.y + 6, 0.034f, 13, 2, Color.fromARGB(0xFF000000)),
                    rectangle(at, slot.x - 6 + width / 2, slot.y + 5.5f, 0.037f, width, 1, Color.fromARGB(0xFF000000 | color)));
        }
    }

    private void frameHeld(Location at, Slot slot) {
        if (pack) {
            if (held != null) {
                discard(held);
            }
            held = full(glyph(at, HoloPanel.heldSlot(theme.primary()), slot.x, slot.y, 0.012f));
            return;
        }
        if (plainHeld != null) {
            discard(plainHeld);
        }
        plainHeld = rectangle(at, slot.x, slot.y, 0.006f, HoloPanel.SLOT + 2, HoloPanel.SLOT + 2, Color.fromARGB(90, 255, 255, 255));
    }

    private Component pointedName() {
        float[] at = pointer();
        if (at != null) {
            for (Slot slot : slots) {
                if (Math.abs(at[0] - slot.x) <= HoloPanel.SLOT_STEP / 2f && Math.abs(at[1] - slot.y) <= HoloPanel.SLOT_STEP / 2f
                        && !slot.shown.isEmpty()) {
                    Component title = slot.shown.effectiveName().colorIfAbsent(theme.primary());
                    return slot.shown.getAmount() == 1 ? title
                            : Component.empty().append(title).append(Component.text(" ×" + slot.shown.getAmount(), theme.secondary()));
                }
            }
        }
        return hint();
    }
}
