package derti.oculus.app;

import org.bukkit.entity.Player;

/**
 * An application of the Oculus main menu.
 * <p>
 * The main menu knows nothing about concrete applications: it reads tile layout from
 * {@code apps.<id>} in config.yml and launches whatever is registered under that id in
 * {@link AppRegistry}. Adding an application means implementing this interface, registering
 * it, and adding a config section; the main menu itself does not change.
 */
public interface OculusApp {

    /** Identifier matching the {@code apps.<id>} section in config.yml. Lowercase, stable. */
    String id();

    /**
     * Called on the main thread when the player clicks the application's tile.
     * Access (permission + implant) has already been verified.
     */
    void launch(AppContext context);

    /** Number shown on the tile, e.g. unread notes; 0 for none. */
    default int badge(Player player) {
        return 0;
    }
}
