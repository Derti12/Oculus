package derti.oculus.gui;

import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** Shows windows of Oculus in the world instead of in the inventory screen of the client. */
public interface Projector {

    /** Whether the scene can be played for this player just now. */
    boolean possible(Player player);

    /** Begins the scene; the window unfolds in it. Only after {@link #possible}. */
    void begin(Player player, OculusMenu menu);

    /** The window the player sees there, or {@code null} when nothing is projected for them. */
    @Nullable OculusMenu shown(Player player);

    /**
     * Another window in the scene that goes on.
     *
     * @return false when there is none, or it cannot show this window
     */
    boolean show(Player player, OculusMenu menu);

    /** Ends the scene. @param after runs when the player looks through their own eyes again */
    void hide(Player player, Runnable after);

    /** Ends all scenes at once. */
    void clear();
}
