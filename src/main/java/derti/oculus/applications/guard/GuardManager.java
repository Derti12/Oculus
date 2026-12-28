package derti.oculus.applications.guard;

import com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent;
import derti.oculus.Permissions;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.GuardSettings;
import derti.oculus.config.Messages;
import derti.oculus.config.SoundSpec;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.jspecify.annotations.Nullable;

/**
 * Guards: players with {@link Permissions#GUARD}. A lead in their main hand works as handcuffs, a
 * blaze rod as a baton.
 * <p>
 * A detained player follows the guard who put the handcuffs on and can do nothing else. Leaving the
 * server does not take the handcuffs off while that guard is online.
 */
public final class GuardManager implements Listener {

    /** The game may report one click twice. */
    private static final long CLICK_COOLDOWN_MS = 300L;
    private static final long TELL_COOLDOWN_MS = 1500L;
    /** Blocks past the allowed distance from which pulling is no longer enough. */
    private static final double STRAYED = 1.5;
    private static final double LOST = 6;
    /** For how long a wall may be between them before the detained player is brought to the guard. */
    private static final int STRAYED_TICKS = 20;

    private record Handcuffs(UUID guard, String guardName) {
    }

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final GuardItems items;
    private final NamespacedKey stunKey;
    /** By detained player. */
    private final Map<UUID, Handcuffs> detained = new HashMap<>();
    private final Map<UUID, Integer> strayed = new HashMap<>();
    /** Ticks left. */
    private final Map<UUID, Integer> stunned = new HashMap<>();
    private final Map<UUID, Long> clickedAt = new HashMap<>();
    private final Map<UUID, Long> toldAt = new HashMap<>();
    /** Players this class is teleporting right now. */
    private final Set<UUID> brought = new HashSet<>();

    public GuardManager(JavaPlugin plugin, ConfigManager config, Messages messages, GuardItems items) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.items = items;
        this.stunKey = new NamespacedKey(plugin, "stun");
    }

    public GuardItems items() {
        return items;
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            items.tick();
            List.copyOf(detained.keySet()).forEach(this::hold);
            List.copyOf(stunned.keySet()).forEach(this::wearOff);
        }, 1L, 1L);
    }

    public void shutdown() {
        detained.clear();
        List.copyOf(stunned.keySet()).forEach(this::endStun);
        items.shutdown();
    }

    private static boolean isGuard(Player player) {
        return player.hasPermission(Permissions.GUARD);
    }

    public boolean isDetained(Player player) {
        return detained.containsKey(player.getUniqueId());
    }

    public boolean isStunned(Player player) {
        return stunned.containsKey(player.getUniqueId());
    }

    // ── handcuffs ────────────────────────────────────────────────

    /** Sneaking is for the dossier, also with handcuffs in the hand. */
    @EventHandler(ignoreCancelled = true)
    public void onUseOnPlayer(PlayerInteractEntityEvent event) {
        Player guard = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !settings().enabled() || !settings().handcuffs()
                || !(event.getRightClicked() instanceof Player target) || target.hasMetadata("NPC")
                || !GuardItems.isHandcuffs(guard.getInventory().getItemInMainHand()) || !isGuard(guard)
                || guard.isSneaking() && config.settings().dossier().enabled()) {
            return;
        }
        event.setCancelled(true);
        long now = System.currentTimeMillis();
        if (now - clickedAt.getOrDefault(guard.getUniqueId(), 0L) < CLICK_COOLDOWN_MS) {
            return;
        }
        clickedAt.put(guard.getUniqueId(), now);
        if (isDetained(target)) {
            free(target.getUniqueId());
            play(target, settings().takeOff());
            messages.send(target, "guard-released", Placeholder.unparsed("guard", guard.getName()));
            messages.send(guard, "guard-released-done", Placeholder.unparsed("player", target.getName()));
        } else {
            detain(guard, target);
        }
    }

    private void detain(Player guard, Player target) {
        target.leaveVehicle();
        target.closeInventory();
        target.clearActiveItem();
        target.setGliding(false);
        detained.put(target.getUniqueId(), new Handcuffs(guard.getUniqueId(), guard.getName()));
        play(target, settings().putOn());
        messages.send(target, "guard-cuffed", Placeholder.unparsed("guard", guard.getName()));
        messages.send(guard, "guard-cuffed-done", Placeholder.unparsed("player", target.getName()));
    }

    private void free(UUID player) {
        detained.remove(player);
        strayed.remove(player);
    }

    /** The guard is not there any more. */
    private void freeAll(UUID guard) {
        for (Map.Entry<UUID, Handcuffs> entry : List.copyOf(detained.entrySet())) {
            if (entry.getValue().guard().equals(guard)) {
                free(entry.getKey());
                Player player = plugin.getServer().getPlayer(entry.getKey());
                if (player != null) {
                    messages.send(player, "guard-lost", Placeholder.unparsed("guard", entry.getValue().guardName()));
                }
            }
        }
    }

    /** Keeps a detained player near the guard. */
    private void hold(UUID id) {
        Handcuffs handcuffs = detained.get(id);
        if (handcuffs == null) {
            return;
        }
        Player guard = plugin.getServer().getPlayer(handcuffs.guard());
        if (guard == null || !settings().enabled() || !settings().handcuffs() || !isGuard(guard)) {
            freeAll(handcuffs.guard());
            return;
        }
        Player player = plugin.getServer().getPlayer(id);
        if (player == null || player.isDead()) {
            return;
        }
        if (!player.getWorld().equals(guard.getWorld())) {
            bring(player, guard);
            return;
        }
        Vector way = guard.getLocation().toVector().subtract(player.getLocation().toVector());
        double beyond = way.length() - settings().distance();
        if (beyond <= 0) {
            strayed.remove(id);
            return;
        }
        int ticks = beyond > STRAYED ? strayed.merge(id, 1, Integer::sum) : 0;
        if (beyond > LOST || ticks > STRAYED_TICKS) {
            bring(player, guard);
            return;
        }
        Vector pull = way.clone().normalize().multiply(Math.min(1.2, 0.25 + beyond * 0.35));
        if (((Entity) player).isOnGround() && way.getY() > 0.4) {
            pull.setY(0.45); // up a step
        } else if (Math.abs(way.getY()) <= 0.5) {
            pull.setY(player.getVelocity().getY());
        }
        player.setVelocity(pull);
    }

    private void bring(Player player, Player guard) {
        Location to = guard.getLocation();
        to.setRotation(player.getYaw(), player.getPitch());
        brought.add(player.getUniqueId());
        try {
            player.leaveVehicle();
            player.setFallDistance(0);
            player.teleport(to);
        } finally {
            brought.remove(player.getUniqueId());
        }
        strayed.remove(player.getUniqueId());
    }

    // ── what a detained player cannot do ─────────────────────────

    private void deny(Cancellable event, Entity entity) {
        if (!(entity instanceof Player player) || !isDetained(player)) {
            return;
        }
        event.setCancelled(true);
        long now = System.currentTimeMillis();
        if (now - toldAt.getOrDefault(player.getUniqueId(), 0L) >= TELL_COOLDOWN_MS) {
            toldAt.put(player.getUniqueId(), now);
            messages.actionBar(player, "guard-blocked");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onOpen(InventoryOpenEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        deny(event, event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        deny(event, event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRecipe(PlayerRecipeBookClickEvent event) {
        deny(event, event.getPlayer());
    }

    /** Nothing is said about items on the ground: the player only stands on them. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickupAttempt(PlayerAttemptPickupItemEvent event) {
        if (isDetained(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && isDetained(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickupArrow(PlayerPickupArrowEvent event) {
        if (isDetained(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageByEntityEvent event) {
        deny(event, event.getDamager());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMount(EntityMountEvent event) {
        deny(event, event.getEntity());
        if (event.getEntity() instanceof Player player && isStunned(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onTeleport(PlayerTeleportEvent event) {
        if (brought.contains(event.getPlayer().getUniqueId())) {
            return;
        }
        deny(event, event.getPlayer());
        switch (event.getCause()) { // a pearl thrown before the hit
            case ENDER_PEARL, CONSUMABLE_EFFECT -> {
                if (isStunned(event.getPlayer())) {
                    event.setCancelled(true);
                }
            }
            default -> { }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPortal(PlayerPortalEvent event) {
        deny(event, event.getPlayer());
    }

    // ── baton ────────────────────────────────────────────────────

    /** Before the game decides whether players may hurt each other here: the baton hurts nobody. */
    @EventHandler(ignoreCancelled = true)
    public void onHit(PrePlayerAttackEntityEvent event) {
        Player guard = event.getPlayer();
        GuardSettings settings = settings();
        if (!settings.enabled() || !settings.baton() || !(event.getAttacked() instanceof Player target)
                || target.hasMetadata("NPC") || target.getGameMode() == GameMode.SPECTATOR
                || !GuardItems.isBaton(guard.getInventory().getItemInMainHand()) || !isGuard(guard)) {
            return;
        }
        event.setCancelled(true);
        if (guard.hasCooldown(Material.BLAZE_ROD)) {
            return;
        }
        guard.setCooldown(Material.BLAZE_ROD, settings.cooldownSeconds() * 20);
        stun(target, settings.stunSeconds() * 20);
        play(target, settings.hit());
        target.getWorld().spawnParticle(Particle.CRIT, target.getLocation().add(0, target.getHeight() * 0.75, 0), 14, 0.2, 0.25, 0.2, 0.25);
        String seconds = Integer.toString(settings.stunSeconds());
        messages.actionBar(target, "guard-stunned", Placeholder.unparsed("guard", guard.getName()),
                Placeholder.unparsed("seconds", seconds));
        messages.actionBar(guard, "guard-stunned-done", Placeholder.unparsed("player", target.getName()),
                Placeholder.unparsed("seconds", seconds));
    }

    /** The client itself does not let the player walk or jump, so nothing twitches. */
    private void stun(Player player, int ticks) {
        player.leaveVehicle();
        player.setSprinting(false);
        player.setGliding(false);
        stunned.put(player.getUniqueId(), ticks);
        for (Attribute attribute : List.of(Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH)) {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance != null) {
                instance.removeModifier(stunKey);
                instance.addTransientModifier(new AttributeModifier(stunKey, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
            }
        }
    }

    private void wearOff(UUID id) {
        if (stunned.merge(id, -1, Integer::sum) <= 0) {
            endStun(id);
        }
    }

    private void endStun(UUID id) {
        stunned.remove(id);
        Player player = plugin.getServer().getPlayer(id);
        if (player != null) {
            for (Attribute attribute : List.of(Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH)) {
                AttributeInstance instance = player.getAttribute(attribute);
                if (instance != null) {
                    instance.removeModifier(stunKey);
                }
            }
        }
    }

    /** Swimming, flying and climbing do not depend on the walking speed. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!isStunned(player) || isDetained(player)
                || !(player.isInWater() || player.isInLava() || player.isFlying() || player.isGliding() || player.isClimbing())) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getX() != to.getX() || from.getZ() != to.getZ() || to.getY() > from.getY()) {
            event.setCancelled(true);
        }
    }

    // ── leaving ──────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        endStun(player.getUniqueId());
        Handcuffs handcuffs = detained.get(player.getUniqueId());
        if (handcuffs != null) {
            free(player.getUniqueId());
            Player guard = plugin.getServer().getPlayer(handcuffs.guard());
            if (guard != null) {
                messages.send(guard, "guard-died", Placeholder.unparsed("player", player.getName()));
            }
        }
        freeAll(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        endStun(id);
        freeAll(id);
        clickedAt.remove(id);
        toldAt.remove(id);
        strayed.remove(id);
    }

    private GuardSettings settings() {
        return config.settings().guards();
    }

    /** Everybody near hears it. */
    private static void play(Player at, @Nullable SoundSpec sound) {
        if (sound != null) {
            Location place = at.getLocation();
            at.getWorld().playSound(Sound.sound(sound.key(), sound.source(), sound.volume(), sound.pitch()),
                    place.getX(), place.getY() + 1, place.getZ());
        }
    }
}
