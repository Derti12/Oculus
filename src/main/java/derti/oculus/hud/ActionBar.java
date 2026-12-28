package derti.oculus.hud;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * The line above the hotbar. The client shows one text there at a time, so everything short goes
 * through {@link #send}, and what is shown all the time ({@link #background}) waits until it was read.
 * A conversation takes the line for itself ({@link #hold}); nothing else is shown until it ends.
 */
public final class ActionBar {

    /** The client begins to fade a text after two seconds. */
    private static final long READING_MILLIS = 2500;

    private final Map<UUID, Long> busyUntil = new HashMap<>();
    private final Set<UUID> held = new HashSet<>();

    public void send(Player player, Component message) {
        if (held.contains(player.getUniqueId())) {
            return;
        }
        long now = System.currentTimeMillis();
        busyUntil.values().removeIf(until -> until <= now);
        busyUntil.put(player.getUniqueId(), now + READING_MILLIS);
        player.sendActionBar(message);
    }

    /** Shows something that is sent again every second; does nothing while a message is being read. */
    public void background(Player player, Component content) {
        if (!held.contains(player.getUniqueId())
                && busyUntil.getOrDefault(player.getUniqueId(), 0L) <= System.currentTimeMillis()) {
            player.sendActionBar(content);
        }
    }

    public void hold(Player player) {
        held.add(player.getUniqueId());
    }

    /** A line of the one who holds it. */
    public void held(Player player, Component content) {
        player.sendActionBar(content);
    }

    public void release(Player player) {
        held.remove(player.getUniqueId());
    }
}
