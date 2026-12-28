package derti.oculus.applications.virus;

import derti.oculus.Permissions;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.IconSpec;
import derti.oculus.config.Messages;
import derti.oculus.config.Text;
import derti.oculus.config.VirusSettings;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.applications.RepairMenu;
import derti.oculus.storage.PlayerStorage;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * The mechanic: a role given by an admin (or by permission). With the repair tool in hand they
 * right-click an infected player and solve {@link RepairMenu} to remove the virus.
 */
public final class MechanicManager implements Listener {

    private static final long CHECK_TICKS = 5L;
    private static final long TOOL_CHECK_TICKS = 20L;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final PlayerStorage storage;
    private final VirusManager virus;
    private final GuiManager gui;
    private final NamespacedKey toolKey;
    /** Repairs in progress by mechanic. */
    private final Map<UUID, RepairMenu> repairs = new HashMap<>();
    private final Map<UUID, Long> readyAt = new HashMap<>();
    private final Map<UUID, Long> callAllowedAt = new HashMap<>();

    public MechanicManager(JavaPlugin plugin, ConfigManager config, Messages messages, PlayerStorage storage,
                           VirusManager virus, GuiManager gui) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.storage = storage;
        this.virus = virus;
        this.gui = gui;
        this.toolKey = new NamespacedKey(plugin, "repair_tool");
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, CHECK_TICKS, CHECK_TICKS);
        plugin.getServer().getScheduler().runTaskTimer(plugin,
                () -> plugin.getServer().getOnlinePlayers().forEach(this::checkTool), TOOL_CHECK_TICKS, TOOL_CHECK_TICKS);
    }

    // ── role and tool ────────────────────────────────────────────

    public boolean isMechanic(Player player) {
        return player.hasPermission(Permissions.MECHANIC) || storage.profile(player.getUniqueId()).mechanic();
    }

    /**
     * Appoints or dismisses. The tool comes and goes with the role: right away for a player online,
     * after joining for the others.
     *
     * @return false when nothing changed
     */
    public boolean setMechanic(UUID playerId, boolean mechanic) {
        if (storage.profile(playerId).mechanic() == mechanic) {
            return false;
        }
        storage.updateProfile(playerId, profile -> {
            profile.mechanic(mechanic);
            profile.toolOwed(mechanic);
        });
        Player player = plugin.getServer().getPlayer(playerId);
        if (player == null) {
            return true;
        }
        player.updateCommands();
        if (mechanic) {
            messages.send(player, "mechanic-welcome");
            giveTool(player);
        } else if (!isMechanic(player)) { // the permission alone makes a mechanic too
            messages.send(player, "mechanic-dismissed");
            checkTool(player);
        }
        return true;
    }

    /** Gives one tool. With a full inventory it is owed and arrives once a slot is free. */
    public void giveTool(Player player) {
        if (hasTool(player)) {
            owe(player, false);
            messages.send(player, "mechanic-tool-have");
            return;
        }
        boolean given = player.getInventory().addItem(createTool()).isEmpty();
        owe(player, !given);
        messages.send(player, given ? "mechanic-tool" : "mechanic-tool-full");
    }

    private void owe(Player player, boolean owed) {
        if (storage.profile(player.getUniqueId()).toolOwed() != owed) {
            storage.updateProfile(player.getUniqueId(), profile -> profile.toolOwed(owed));
        }
    }

    /** Hands over a tool that is owed, and takes tools from everyone who is not a mechanic. */
    private void checkTool(Player player) {
        if (player.isDead()) {
            return;
        }
        if (!isMechanic(player)) {
            RepairMenu repair = repairs.get(player.getUniqueId());
            if (repair != null) {
                interrupt(player, repair);
            }
            owe(player, false);
            if (takeTools(player)) {
                messages.send(player, "mechanic-tool-taken");
            }
        } else if (storage.profile(player.getUniqueId()).toolOwed()
                && (hasTool(player) || player.getInventory().firstEmpty() >= 0)) {
            giveTool(player);
        }
    }

    private boolean hasTool(Player player) {
        return isTool(player.getItemOnCursor())
                || Stream.of(player.getInventory(), player.getEnderChest())
                .flatMap(inventory -> Arrays.stream(inventory.getContents()))
                .anyMatch(this::isTool);
    }

    /** @return whether there was anything to take */
    private boolean takeTools(Player player) {
        boolean taken = false;
        for (Inventory inventory : List.of(player.getInventory(), player.getEnderChest())) {
            for (int slot = 0; slot < inventory.getSize(); slot++) {
                if (isTool(inventory.getItem(slot))) {
                    inventory.setItem(slot, null);
                    taken = true;
                }
            }
        }
        if (isTool(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
            taken = true;
        }
        return taken;
    }

    private ItemStack createTool() {
        IconSpec spec = settings().tool();
        ItemStack tool = ItemStack.of(spec.material());
        tool.setData(DataComponentTypes.ITEM_NAME, Text.item(spec.name()));
        tool.setData(DataComponentTypes.LORE, ItemLore.lore(spec.lore().stream().map(line -> Text.item(line)).toList()));
        tool.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        // Read by the pack's debug_stick model; without the pack it stays an ordinary stick.
        tool.setData(DataComponentTypes.CUSTOM_MODEL_DATA,
                CustomModelData.customModelData().addStrings(spec.customModelData()).build());
        tool.editPersistentDataContainer(data -> data.set(toolKey, PersistentDataType.BOOLEAN, true));
        return tool;
    }

    private boolean isTool(@Nullable ItemStack item) {
        return item != null && !item.isEmpty() && item.getPersistentDataContainer().has(toolKey);
    }

    /** The tool is not a debug stick: it never touches blocks. */
    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent event) {
        if (isTool(event.getItem())) {
            event.setCancelled(true);
        }
    }

    // ── repairing ────────────────────────────────────────────────

    @EventHandler(ignoreCancelled = true)
    public void onUseOnPlayer(PlayerInteractEntityEvent event) {
        Player mechanic = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !(event.getRightClicked() instanceof Player patient)
                || !isTool(mechanic.getInventory().getItemInMainHand())) {
            return;
        }
        event.setCancelled(true);
        TagResolver name = Placeholder.unparsed("player", patient.getName());
        long wait = readyAt.getOrDefault(mechanic.getUniqueId(), 0L) - System.currentTimeMillis();
        if (!isMechanic(mechanic)) {
            messages.send(mechanic, "mechanic-not");
        } else if (!virus.infected(patient.getUniqueId())) {
            messages.send(mechanic, "repair-healthy", name);
        } else if (wait > 0) {
            messages.send(mechanic, "repair-cooldown", Placeholder.unparsed("left", Long.toString((wait + 999) / 1000)));
        } else if (repairs.values().stream().anyMatch(repair -> repair.patient().equals(patient.getUniqueId()))) {
            messages.send(mechanic, "repair-busy", name);
        } else {
            RepairMenu menu = new RepairMenu(gui, mechanic, patient, this);
            menu.render(mechanic);
            gui.open(mechanic, menu);
            messages.send(patient, "repair-started", Placeholder.unparsed("mechanic", mechanic.getName()));
            // Registered once the window is really open (gui.open waits for the next tick).
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (mechanic.isOnline() && GuiManager.menuOf(mechanic.getOpenInventory()) == menu) {
                    repairs.put(mechanic.getUniqueId(), menu);
                }
            }, 2L);
        }
    }

    private void tick() {
        for (Map.Entry<UUID, RepairMenu> entry : List.copyOf(repairs.entrySet())) {
            Player mechanic = plugin.getServer().getPlayer(entry.getKey());
            RepairMenu menu = entry.getValue();
            Player patient = plugin.getServer().getPlayer(menu.patient());
            if (mechanic == null || GuiManager.menuOf(mechanic.getOpenInventory()) != menu) {
                repairs.remove(entry.getKey());
                if (patient != null) {
                    messages.send(patient, "repair-interrupted");
                }
            } else if (patient == null || !virus.infected(menu.patient()) || !near(mechanic, patient)) {
                interrupt(mechanic, menu);
            } else if (menu.expired()) {
                failed(mechanic, menu);
            } else {
                menu.tick(mechanic);
            }
        }
    }

    private boolean near(Player mechanic, Player patient) {
        double range = settings().repair().range();
        return mechanic.getWorld().equals(patient.getWorld())
                && mechanic.getLocation().distanceSquared(patient.getLocation()) <= range * range;
    }

    /** Called by the menu after every right step. */
    public void progressed(RepairMenu menu, int step, int total) {
        Player patient = plugin.getServer().getPlayer(menu.patient());
        if (patient != null) {
            messages.actionBar(patient, "repair-progress", Placeholder.unparsed("step", Integer.toString(step)),
                    Placeholder.unparsed("total", Integer.toString(total)));
            patient.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, patient.getEyeLocation(), 12, 0.25, 0.25, 0.25, 0.05);
        }
    }

    public void solved(Player mechanic, RepairMenu menu) {
        Player patient = plugin.getServer().getPlayer(menu.patient());
        stop(mechanic);
        if (patient == null || !near(mechanic, patient) || !virus.cure(menu.patient())) {
            messages.send(mechanic, "repair-interrupted");
            return;
        }
        gui.play(mechanic, settings().repair().done());
        gui.play(patient, settings().repair().done());
        messages.send(mechanic, "repair-done", Placeholder.unparsed("player", patient.getName()));
    }

    public void failed(Player mechanic, RepairMenu menu) {
        stop(mechanic);
        readyAt.put(mechanic.getUniqueId(), System.currentTimeMillis() + settings().repair().cooldownSeconds() * 1000L);
        gui.play(mechanic, settings().repair().wrong());
        messages.send(mechanic, "repair-failed");
        Player patient = plugin.getServer().getPlayer(menu.patient());
        if (patient != null) {
            messages.send(patient, "repair-failed");
        }
    }

    private void interrupt(Player mechanic, RepairMenu menu) {
        stop(mechanic);
        messages.send(mechanic, "repair-interrupted");
        Player patient = plugin.getServer().getPlayer(menu.patient());
        if (patient != null) {
            messages.send(patient, "repair-interrupted");
        }
    }

    private void stop(Player mechanic) {
        repairs.remove(mechanic.getUniqueId());
        gui.close(mechanic);
    }

    // ── calling for help ─────────────────────────────────────────

    /** Tells every mechanic online where the player is. */
    public void call(Player player) {
        long now = System.currentTimeMillis();
        long wait = callAllowedAt.getOrDefault(player.getUniqueId(), 0L) - now;
        if (wait > 0) {
            messages.send(player, "mechanic-call-cooldown", Placeholder.unparsed("left", Long.toString((wait + 999) / 1000)));
            return;
        }
        List<Player> mechanics = plugin.getServer().getOnlinePlayers().stream()
                .filter(other -> !other.equals(player) && isMechanic(other)).map(Player.class::cast).toList();
        if (mechanics.isEmpty()) {
            messages.send(player, "mechanic-none-online");
            return;
        }
        callAllowedAt.put(player.getUniqueId(), now + settings().callCooldownSeconds() * 1000L);
        Location at = player.getLocation();
        for (Player mechanic : mechanics) {
            messages.send(mechanic, "mechanic-call",
                    Placeholder.unparsed("player", player.getName()),
                    Placeholder.unparsed("world", at.getWorld().getName()),
                    Placeholder.unparsed("x", Integer.toString(at.getBlockX())),
                    Placeholder.unparsed("y", Integer.toString(at.getBlockY())),
                    Placeholder.unparsed("z", Integer.toString(at.getBlockZ())));
        }
        messages.send(player, "mechanic-called", Placeholder.unparsed("count", Integer.toString(mechanics.size())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        long now = System.currentTimeMillis();
        readyAt.values().removeIf(time -> time < now); // running cooldowns outlive a rejoin
        callAllowedAt.values().removeIf(time -> time < now);
    }

    private VirusSettings settings() {
        return config.settings().virus();
    }
}
