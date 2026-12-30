package derti.oculus.gui;

import derti.oculus.config.MyceliumSettings;
import org.bukkit.entity.Player;

/** What the windows of the implant know about the mycelium that shares the head with it. */
public interface Overgrowth {

    /** How much has grown on the windows: 0 nothing, 3 everywhere. */
    int level(Player player);

    /** Whether there is a way from the main screen to the window of the mycelium. */
    boolean hasInterface(Player player);

    void open(Player player);

    void play(Player player, String sound);

    MyceliumSettings settings();
}
