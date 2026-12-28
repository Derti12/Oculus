package derti.oculus.applications.dossier;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.NoticeSettings;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.Themes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Shows a {@link Notice} to a player whose implant has started or was repaired. */
public final class NoticeManager implements Listener {

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final GuiManager gui;
    private final Map<UUID, Notice> open = new HashMap<>();

    public NoticeManager(JavaPlugin plugin, ConfigManager config, GuiManager gui) {
        this.plugin = plugin;
        this.config = config;
        this.gui = gui;
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            if (!open.isEmpty()) {
                open.values().removeIf(notice -> !notice.tick());
            }
        }, 1L, 1L);
    }

    public void shutdown() {
        open.values().forEach(Notice::remove);
        open.clear();
    }

    /**
     * @param id see {@link NoticeSettings#notices()}
     * @return whether it is shown
     */
    public boolean show(Player player, String id) {
        NoticeSettings settings = config.settings().notices();
        NoticeSettings.Notice notice = settings.notices().get(id);
        if (!settings.enabled() || notice == null || player.isDead()) {
            return false;
        }
        ThemeSpec theme = gui.theme(player);
        List<Component> lines = notice.lines().stream().map(line -> Themes.recolor(
                Text.parse(line, Placeholder.unparsed("player", player.getName())), theme)).toList();
        Notice old = open.put(player.getUniqueId(), new Notice(plugin, player, notice.title(), lines, theme,
                gui.packs().hasOculusPack(player), settings.seconds()));
        if (old != null) {
            old.remove();
        }
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Notice notice = open.remove(event.getPlayer().getUniqueId());
        if (notice != null) {
            notice.remove();
        }
    }
}
