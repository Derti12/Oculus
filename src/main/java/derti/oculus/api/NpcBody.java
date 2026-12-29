package derti.oculus.api;

import org.bukkit.entity.Player;

/**
 * A body with elbows and knees that is drawn in place of a mannequin of another plugin, see
 * {@link OculusNpcApi#dress}. It goes where the mannequin goes and walks by itself while that moves; when it
 * stands, it breathes, looks at players and gets bored like the NPCs of Oculus. Main thread only.
 */
public interface NpcBody {

    /**
     * Somebody talks to him: he looks at them and is not bored. He turns only when the mannequin is turned.
     * May be called for several players and more than once for the same.
     */
    void listen(Player player);

    /** That player does not talk to him any more. */
    void dismiss(Player player);

    /**
     * Shows a gesture until the next one; those that end by themselves end. For somebody who listens: without that he
     * may get bored, and the first {@link #listen} begins with standing.
     *
     * @param gestureId id from {@link OculusNpcApi#gestures()}, blank: he just stands
     * @return false when the id is unknown
     */
    boolean perform(String gestureId);

    /** @return false after {@link #remove()} or when the mannequin is gone */
    boolean isValid();

    /** Everybody sees the mannequin again. May be called more than once. */
    void remove();
}
