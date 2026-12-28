package derti.oculus.api;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * One conversation of one player with one NPC. Main thread only.
 * <p>
 * One thing at a time: {@code say}, {@code ask} and {@code run} throw an {@link IllegalStateException} until the
 * callback of the one before was called; the next one may be started from within that callback. A callback is
 * never called from inside of the method it was given to. Once the session is closing, no callback comes any
 * more except {@link #onClose}, and all methods do nothing.
 */
public interface NpcSession {

    /** The largest number of answers. */
    int MAX_OPTIONS = 9;

    Player player();

    String npcId();

    /** @return false from the moment it begins to close */
    boolean isOpen();

    /** @param onEnd the player has read it: clicked when it was complete, or waited for a few seconds */
    void say(NpcLine line, Runnable onEnd);

    /**
     * Shows answers beside the player's face.
     *
     * @param prompt  the question, shown meanwhile; {@code null} or blank: a hint which keys to use. Tags are left out
     * @param options 1 to {@value #MAX_OPTIONS} plain texts, about 30 letters fit
     * @param onPick  gets the index, from 0
     */
    void ask(@Nullable String prompt, List<String> options, IntConsumer onPick);

    /**
     * The NPC does his work, with its animation, price and consequences.
     *
     * @param actionId id from {@link OculusNpcApi#actions()}
     */
    void run(String actionId, Consumer<ActionResult> onResult);

    /** What {@link #run} would give now; nothing is changed. */
    ActionResult check(String actionId);

    /** Ends it; the camera goes back to the player's eyes first. May be called at any time and more than once. */
    void close();

    /**
     * Called exactly once, whatever the reason, also after {@link #close()}: when the player has their
     * camera, slot and place back, so another conversation may begin right there. There is one listener; if
     * the session is over already, it is called at once.
     */
    void onClose(Consumer<CloseReason> listener);
}
