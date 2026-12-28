package derti.oculus.applications.notes;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.implant.AccessGuard;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Tells implanted players about unread notes on join and about new ones as they come out. New
 * notes are found by comparing with what was already public, so scheduled ones are announced
 * when their time comes.
 */
public final class UnreadNotifier implements Listener {

    private static final long JOIN_DELAY_TICKS = 80L;
    private static final long CHECK_TICKS = 200L;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final AccessGuard access;
    private final NotesApp notes;
    private final Set<Integer> known = new HashSet<>();

    public UnreadNotifier(JavaPlugin plugin, ConfigManager config, Messages messages, AccessGuard access, NotesApp notes) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.access = access;
        this.notes = notes;
    }

    public void start() {
        published().forEach(note -> known.add(note.id()));
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::check, CHECK_TICKS, CHECK_TICKS);
    }

    private List<Note> published() {
        return notes.manager().visible(null, config.settings().notes().gui().allTabExcludes(), false,
                System.currentTimeMillis());
    }

    private void check() {
        for (Note note : published()) {
            if (!known.add(note.id()) || !config.settings().unread().announce()) {
                continue;
            }
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                if (access.check(player) == null && notes.isUnread(player, note)) {
                    messages.send(player, "notes-new", Placeholder.unparsed("title", note.title()));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || access.check(player) != null) {
                return;
            }
            int unread = notes.unread(player).size();
            if (unread > 0) {
                messages.send(player, "notes-unread", Placeholder.unparsed("count", Integer.toString(unread)));
            }
        }, JOIN_DELAY_TICKS);
    }
}
