package derti.oculus.applications.lumy;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import derti.oculus.config.ConfigManager;
import derti.oculus.storage.PlayerStorage;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.weather.ThunderChangeEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Watches the world and tells {@link LumyApp} when there is something to comment on. */
public final class LumyMoods implements Listener {

    private static final long DAY_MILLIS = 86_400_000L;
    private static final long JOIN_DELAY_TICKS = 60L;
    private static final long NIGHT_CHECK_TICKS = 100L;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final PlayerStorage storage;
    private final LumyApp lumy;
    private final Map<UUID, Boolean> night = new HashMap<>();

    public LumyMoods(JavaPlugin plugin, ConfigManager config, PlayerStorage storage, LumyApp lumy) {
        this.plugin = plugin;
        this.config = config;
        this.storage = storage;
        this.lumy = lumy;
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::checkNight, NIGHT_CHECK_TICKS, NIGHT_CHECK_TICKS);
    }

    private void checkNight() {
        for (World world : plugin.getServer().getWorlds()) {
            if (world.getEnvironment() != World.Environment.NORMAL) {
                continue;
            }
            long time = world.getTime();
            boolean dark = time >= 13_000L && time < 23_000L;
            Boolean before = night.put(world.getUID(), dark);
            if (dark && Boolean.FALSE.equals(before)) {
                world.getPlayers().forEach(player -> lumy.react(player, "night"));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        long lastSeen = storage.profile(id).lastSeen();
        long days = lastSeen == 0L ? 0L : (now - lastSeen) / DAY_MILLIS;
        storage.touchProfile(id, profile -> profile.lastSeen(now));
        String reaction = days >= config.settings().lumy().absenceDays() ? "return" : "join";
        later(player, JOIN_DELAY_TICKS, reaction, Placeholder.unparsed("days", Long.toString(days)));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        long now = System.currentTimeMillis();
        storage.touchProfile(event.getPlayer().getUniqueId(), profile -> profile.lastSeen(now));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerPostRespawnEvent event) {
        later(event.getPlayer(), 20L, "death");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE
                && config.settings().lumy().findBlocks().contains(event.getBlock().getType())) {
            lumy.react(event.getPlayer(), "find",
                    Placeholder.component("block", Component.translatable(event.getBlock().getType())));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onThunder(ThunderChangeEvent event) {
        if (event.toThunderState() && event.getWorld().getEnvironment() == World.Environment.NORMAL) {
            event.getWorld().getPlayers().forEach(player -> lumy.react(player, "storm"));
        }
    }

    private void later(Player player, long ticks, String event, TagResolver... tags) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                lumy.react(player, event, tags);
            }
        }, ticks);
    }
}
