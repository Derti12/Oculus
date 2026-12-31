package derti.oculus.gui;

import derti.oculus.config.IconSpec;
import derti.oculus.config.ThemeSpec;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Base class of every Oculus inventory screen.
 * <p>
 * The menu is the {@link InventoryHolder} of its own inventory, which is how
 * {@code InventoryListener} recognises Oculus screens without name matching. Click actions
 * are stored per slot on the menu instance, so there is exactly one global listener no matter
 * how many menus are opened, and a discarded menu takes its actions with it.
 * <p>
 * Every click re-checks access (permission + active implant), so revoking an implant takes
 * effect immediately in any open Oculus screen.
 */
public abstract class OculusMenu implements InventoryHolder {

    public record Click(Player player, int slot, ClickType type) {
    }

    protected final GuiManager gui;
    private final UUID viewerId;
    private final Map<Integer, Consumer<Click>> actions = new HashMap<>();
    private @Nullable Inventory inventory;
    private long lastClickAt;
    private boolean packIcons;
    private @Nullable ThemeSpec theme;

    protected OculusMenu(GuiManager gui, Player viewer) {
        this.gui = gui;
        this.viewerId = viewer.getUniqueId();
    }

    protected abstract int rows();

    protected abstract Component title(Player viewer);

    /** Fills the inventory using {@link #set}. Called on every {@link #render}. */
    protected abstract void draw(Player viewer);

    /**
     * Whether clicks require Oculus access. Only admin tools (e.g. a note preview) that are
     * not part of the player-facing interface return false.
     */
    protected boolean requiresAccess() {
        return true;
    }

    /** Whether the player may carry this about in their own inventory while the window is open. Nothing by default. */
    public boolean carries(ItemStack item) {
        return false;
    }

    /** They have clicked it there with Shift. */
    public void sent(Player player, int slot) {
    }

    /** Which background of the resource pack the window uses. */
    protected Themes.Screen screen() {
        return Themes.Screen.APP;
    }

    /** Whether it is the mycelium that speaks here. */
    public final boolean ofMycelium() {
        return screen() == Themes.Screen.MYCELIUM;
    }

    /** Colors of everything in the menu; {@link ThemeSpec#background()} is the casing around it. */
    protected ThemeSpec theme(Player viewer) {
        return gui.theme(viewer);
    }

    /** What a client with the pack sees in place of {@link #title}. Must not move the background. */
    protected Component packTitle(Player viewer, Component title, ThemeSpec colors) {
        return Themes.recolor(title, colors);
    }

    /**
     * Whether the buttons on the right edge of the terminal are drawn. They belong to the implant, so
     * a viewer without one never gets them, whatever the window.
     */
    protected boolean hasSideButtons() {
        return true;
    }

    /** (Re)builds the menu contents in place; creates the inventory on first call. */
    public final void render(Player viewer) {
        packIcons = gui.packs().hasOculusPack(viewer);
        theme = theme(viewer);
        if (inventory == null) {
            // The vanilla window is light: there the title keeps its own, darker colors.
            Component title = title(viewer);
            boolean casing = packIcons && rows() == 6;
            inventory = Bukkit.createInventory(this, rows() * 9, casing ? Themes.title(packTitle(viewer, title, theme), theme, screen(), gui.growth(viewer)) : title);
        }
        inventory.clear();
        actions.clear();
        draw(viewer);
        if (hasSideButtons() && rows() == 6 && gui.access().check(viewer) == null) {
            gui.settings().sideButtons().forEach((id, button) -> {
                ItemStack icon = gui.items().build(button.icon());
                set(button.slot(), icon, click -> {
                    if (!gui.access().ensure(click.player())) { // the implant was removed meanwhile
                        gui.close(click.player());
                        return;
                    }
                    gui.play(click.player(), gui.settings().gui().clickSound());
                    gui.sideAction(id, click.player());
                });
            });
        }
        drawn(viewer);
    }

    /** Called at the end of every {@link #render}, after everything is drawn. */
    protected void drawn(Player viewer) {
    }

    /**
     * Whether this viewer's client confirmed the Oculus pack loaded, as of the current render.
     * Use it for anything drawn by the pack (font glyphs in titles, item models).
     */
    protected final boolean viewerHasPack() {
        return packIcons;
    }

    protected final void set(int slot, ItemStack item) {
        requireInventory().setItem(slot, forViewer(item));
        actions.remove(slot);
    }

    protected final void set(int slot, ItemStack item, Consumer<Click> action) {
        requireInventory().setItem(slot, forViewer(item));
        actions.put(slot, action);
    }

    /** A place that can be clicked though nothing lies there: the picture of the window shows it. */
    protected final void act(int slot, Consumer<Click> action) {
        actions.put(slot, action);
    }

    /**
     * A viewer without the loaded pack would see a missing-model cube for a pack item model, so
     * the icon falls back to its material's vanilla model. {@code resetData} restores the
     * material default (unlike {@code unsetData}, which would remove the model entirely).
     * custom_model_data stays: without the pack it changes nothing.
     */
    private ItemStack forViewer(ItemStack item) {
        if (!packIcons && item.isDataOverridden(DataComponentTypes.ITEM_MODEL)) {
            item.resetData(DataComponentTypes.ITEM_MODEL);
        }
        if (theme == null) {
            return item;
        }
        ThemeSpec colors = theme;
        if (item.isDataOverridden(DataComponentTypes.ITEM_NAME)) {
            item.setData(DataComponentTypes.ITEM_NAME,
                    Themes.recolor(item.getData(DataComponentTypes.ITEM_NAME), colors));
        }
        if (item.isDataOverridden(DataComponentTypes.LORE)) {
            item.setData(DataComponentTypes.LORE, ItemLore.lore(item.getData(DataComponentTypes.LORE).lines().stream()
                    .map(line -> Themes.recolor(line, colors)).toList()));
        }
        if (packIcons && item.isDataOverridden(DataComponentTypes.ITEM_MODEL)) {
            // The first custom_model_data color tints the pack icons; one that is set already wins.
            CustomModelData data = item.getData(DataComponentTypes.CUSTOM_MODEL_DATA);
            if (data != null && !data.colors().isEmpty()) {
                return item;
            }
            item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
                    .addStrings(data == null ? List.of() : data.strings())
                    .addColor(Color.fromRGB(colors.primary().value())).build());
        }
        return item;
    }

    protected final void clear(int slot) {
        requireInventory().setItem(slot, null);
        actions.remove(slot);
    }

    /** Garbles a few icons for a moment; the next {@link #render} puts everything back. */
    final void corrupt() {
        Inventory contents = requireInventory();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 9; i++) {
            int slot = random.nextInt(contents.getSize());
            ItemStack item = ItemStack.of(random.nextBoolean()
                    ? Material.RED_STAINED_GLASS_PANE : Material.MAGENTA_STAINED_GLASS_PANE);
            item.setData(DataComponentTypes.ITEM_NAME, Component.text("ERR0R", NamedTextColor.RED, TextDecoration.OBFUSCATED));
            if (packIcons) {
                item.setData(DataComponentTypes.ITEM_MODEL, Key.key("oculus", "core/glitch"));
            }
            contents.setItem(slot, item);
        }
    }

    /** Draws a decorative grid: one character per slot, looked up in {@code gui.decor}. */
    protected final void drawPattern(List<String> pattern) {
        Map<Character, IconSpec> decor = gui.settings().decor();
        for (int row = 0; row < Math.min(pattern.size(), rows()); row++) {
            String line = pattern.get(row);
            for (int column = 0; column < Math.min(line.length(), 9); column++) {
                IconSpec spec = decor.get(line.charAt(column));
                if (spec != null && theme != null) {
                    spec = switch (line.charAt(column)) {
                        case 'B' -> spec.withMaterial(theme.frame());
                        case '-' -> spec.withMaterial(theme.scanline());
                        default -> spec;
                    };
                    set(row * 9 + column, gui.items().build(spec));
                }
            }
        }
    }

    /** Dispatches a click on the top inventory. The event itself is already cancelled. */
    final void handleClick(Player player, int slot, ClickType type) {
        if (!player.getUniqueId().equals(viewerId)) {
            return;
        }
        Consumer<Click> action = actions.get(slot);
        if (action == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastClickAt < gui.settings().gui().clickCooldownMs()) {
            return;
        }
        lastClickAt = now;
        if (requiresAccess() && gui.access().check(player) != null) {
            gui.play(player, gui.settings().gui().denySound());
            gui.messages().send(player, "access-lost");
            gui.close(player);
            return;
        }
        action.accept(new Click(player, slot, type));
    }

    @Override
    public final Inventory getInventory() {
        return requireInventory();
    }

    private Inventory requireInventory() {
        if (inventory == null) {
            throw new IllegalStateException(getClass().getSimpleName() + " has not been rendered yet");
        }
        return inventory;
    }
}
