package derti.oculus.gui;

import org.bukkit.entity.Player;

/** The scene in which a player opens Oculus: the camera shows them, and the usual windows are beside them. */
public interface Projector {

    /** Whether the scene can be played for this player just now. */
    boolean possible(Player player);

    /** Begins the scene; it opens the window. Only after {@link #possible}. */
    void begin(Player player, OculusMenu menu);

    boolean playing(Player player);

    /** Closes the window and ends the scene. @param after runs when the player looks through their own eyes again */
    void hide(Player player, Runnable after);

    /** Ends all scenes at once. */
    void clear();
}
