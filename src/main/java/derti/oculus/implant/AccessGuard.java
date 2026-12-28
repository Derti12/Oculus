package derti.oculus.implant;

import derti.oculus.Permissions;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.SoundSpec;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Single place that decides whether a player may use Oculus. Every entry point (command,
 * menu click, application launch) goes through it, so revoking an implant takes effect
 * immediately, even in an already open menu.
 */
public final class AccessGuard {

    public enum Denial {
        NO_PERMISSION("no-permission"),
        NO_IMPLANT("no-implant"),
        ACTIVATING("implant-activating");

        private final String messageKey;

        Denial(String messageKey) {
            this.messageKey = messageKey;
        }

        public String messageKey() {
            return messageKey;
        }
    }

    private final ImplantManager implants;
    private final Messages messages;
    private final ConfigManager config;

    public AccessGuard(ImplantManager implants, Messages messages, ConfigManager config) {
        this.implants = implants;
        this.messages = messages;
        this.config = config;
    }

    /** @return the reason access is denied, or {@code null} when access is granted */
    public @Nullable Denial check(Player player) {
        if (!player.hasPermission(Permissions.USE)) {
            return Denial.NO_PERMISSION;
        }
        if (!implants.hasImplant(player.getUniqueId())) {
            return Denial.NO_IMPLANT;
        }
        if (implants.isActivationPending(player.getUniqueId())) {
            return Denial.ACTIVATING;
        }
        return null;
    }

    /** Checks access and, if denied, tells the player why. */
    public boolean ensure(Player player) {
        Denial denial = check(player);
        if (denial == null) {
            return true;
        }
        messages.send(player, denial.messageKey());
        SoundSpec deny = config.settings().gui().denySound();
        if (deny != null) {
            deny.play(player);
        }
        return false;
    }
}
