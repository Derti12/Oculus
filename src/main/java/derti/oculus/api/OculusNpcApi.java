package derti.oculus.api;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * The NPCs of Oculus for a plugin with dialogues. Get it from the services manager of Bukkit:
 * {@code Bukkit.getServicesManager().load(OculusNpcApi.class)}. Main thread only. A click on an NPC is told by
 * {@link OculusNpcInteractEvent}.
 */
public interface OculusNpcApi {

    /** Grows when something is added. */
    int VERSION = 1;

    default int version() {
        return VERSION;
    }

    Collection<NpcInfo> npcs();

    /** What he can do with his body, for {@link NpcLine#gesture()} and {@link #preview}. */
    List<NpcOption> gestures();

    /** Places of the camera, for {@link NpcLine#shot()}. */
    List<NpcOption> shots();

    /** What he can do for a player, for {@link NpcSession#run}. */
    List<NpcOption> actions();

    /**
     * Tags for texts; the id is what stands between the brackets, ready to be put in: {@code "[" + id + "]"}. All
     * gestures are tags too. {@code [pause:20]} stops for 20 ticks (1 to 200), {@code [slow]}, {@code [fast]} and
     * {@code [normal]} change the speed until the end of the line. {@code [[} is a bracket. Whatever is no known
     * tag stays a part of the text.
     */
    List<NpcOption> tags();

    /** Makes a text safe that must not contain tags, such as something a player has written. */
    static String escape(String text) {
        return text.replace("[", "[[");
    }

    /**
     * Shows a gesture for about three seconds to everybody near.
     *
     * @param player he looks at them
     * @return false when he talks to somebody, nobody is near him or an id is unknown
     */
    boolean preview(Player player, String npcId, String gestureId);

    /**
     * Begins a conversation. The dialogue of Oculus itself does not start then.
     *
     * @param owner when it is disabled, its sessions end
     * @return empty when the player is in another conversation, in the air, dead, stunned, more than six blocks away,
     *         or the NPC is unknown
     */
    Optional<NpcSession> open(Plugin owner, Player player, String npcId);
}
