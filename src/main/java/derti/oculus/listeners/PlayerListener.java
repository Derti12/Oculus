package derti.oculus.listeners;

import derti.oculus.commands.PlayerTargets;
import derti.oculus.config.ConfigManager;
import derti.oculus.implant.ImplantActivation;
import derti.oculus.implant.ImplantManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Join/quit handling: replays an unfinished implant activation on join, removes a stale
 * Oculus post effect, cancels a running sequence on quit, and keeps the online-name
 * snapshot used for tab completion.
 */
public final class PlayerListener implements Listener {

    private final ImplantManager implants;
    private final ImplantActivation activation;
    private final ConfigManager config;
    private final PlayerTargets targets;

    public PlayerListener(ImplantManager implants, ImplantActivation activation, ConfigManager config,
                          PlayerTargets targets) {
        this.implants = implants;
        this.activation = activation;
        this.config = config;
        this.targets = targets;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        targets.joined(player);
        activation.cleanupStaleEffect(player);
        if (implants.isActivationPending(player.getUniqueId())) {
            activation.start(player, config.settings().implant().joinDelayTicks());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        targets.left(player);
        // Activation stays pending in players.yml and is replayed on the next join.
        activation.cancel(player);
    }
}
