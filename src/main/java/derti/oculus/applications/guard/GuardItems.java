package derti.oculus.applications.guard;

import derti.oculus.Permissions;
import derti.oculus.config.ConfigManager;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * An ordinary blaze rod or lead looks like a baton or handcuffs while a guard holds it in the main
 * hand. The look is one custom_model_data string that the pack's item models read.
 * <p>
 * The mark must never leave that slot, or the item would not stack with ordinary ones: it is taken
 * off before anything can happen to the item and put back on the next tick.
 */
public final class GuardItems implements Listener {

    private static final String BATON = "oculus_baton";
    private static final String HANDCUFFS = "oculus_handcuffs";
    private static final int SWEEP_TICKS = 20;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private int ticks;

    public GuardItems(JavaPlugin plugin, ConfigManager config) {
        this.plugin = plugin;
        this.config = config;
    }

    static boolean isBaton(ItemStack item) {
        return item.getType() == Material.BLAZE_ROD;
    }

    static boolean isHandcuffs(ItemStack item) {
        return item.getType() == Material.LEAD;
    }

    void tick() {
        boolean sweep = ++ticks % SWEEP_TICKS == 0;
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            dress(player, player.getInventory().getItemInMainHand());
            if (sweep) {
                sweep(player);
            }
        }
    }

    void shutdown() {
        plugin.getServer().getOnlinePlayers().forEach(GuardItems::cleanHand);
    }

    // ── the mark ─────────────────────────────────────────────────

    private void dress(Player player, ItemStack item) {
        if (!isBaton(item) && !isHandcuffs(item)) {
            return;
        }
        if (!mayDress(player, item)) {
            clean(item);
        } else if (!item.hasData(DataComponentTypes.CUSTOM_MODEL_DATA)) { // somebody else's model is left alone
            item.setData(DataComponentTypes.CUSTOM_MODEL_DATA,
                    CustomModelData.customModelData().addString(isBaton(item) ? BATON : HANDCUFFS).build());
        }
    }

    private boolean mayDress(Player player, ItemStack item) {
        var settings = config.settings().guards();
        return settings.enabled() && (isBaton(item) ? settings.baton() : settings.handcuffs())
                && player.hasPermission(Permissions.GUARD);
    }

    /** @return whether there was a mark */
    private static boolean clean(@Nullable ItemStack item) {
        if (item == null || !isBaton(item) && !isHandcuffs(item)) {
            return false;
        }
        CustomModelData data = item.getData(DataComponentTypes.CUSTOM_MODEL_DATA);
        if (data == null || !data.strings().equals(List.of(BATON)) && !data.strings().equals(List.of(HANDCUFFS))) {
            return false;
        }
        item.unsetData(DataComponentTypes.CUSTOM_MODEL_DATA);
        return true;
    }

    private static void cleanHand(Player player) {
        clean(player.getInventory().getItemInMainHand());
    }

    /** Whatever got past the events, e.g. moved by another plugin. */
    private static void sweep(Player player) {
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (slot != inventory.getHeldItemSlot()) {
                clean(inventory.getItem(slot));
            }
        }
    }

    // ── before the item goes somewhere ───────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        PlayerInventory inventory = event.getPlayer().getInventory();
        clean(inventory.getItem(event.getPreviousSlot()));
        ItemStack next = inventory.getItem(event.getNewSlot());
        if (next != null) {
            dress(event.getPlayer(), next);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            cleanHand(player);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            cleanHand(player);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        ItemStack item = event.getOffHandItem();
        if (clean(item)) {
            event.setOffHandItem(item);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack item = event.getItemDrop().getItemStack();
        if (clean(item)) {
            event.getItemDrop().setItemStack(item);
        }
    }

    /** Otherwise picked up leads would not join the ones in the hand. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickupAttempt(PlayerAttemptPickupItemEvent event) {
        if (event.getItem().getItemStack().getType() == event.getPlayer().getInventory().getItemInMainHand().getType()) {
            cleanHand(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickup(EntityPickupItemEvent event) {
        ItemStack item = event.getItem().getItemStack();
        if (clean(item)) {
            event.getItem().setItemStack(item);
        }
    }

    /** Item frames, armor stands and allays take the item itself. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onUseOnEntity(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Player)) {
            cleanHand(event.getPlayer());
        }
    }

    /** So do shelves and decorated pots. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onUseOnBlock(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            cleanHand(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        event.getDrops().forEach(GuardItems::clean);
        cleanHand(event.getEntity());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        cleanHand(event.getPlayer());
    }

    /** After a crash the mark may have been saved. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        cleanHand(event.getPlayer());
        sweep(event.getPlayer());
    }
}
