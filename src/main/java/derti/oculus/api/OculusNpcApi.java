package derti.oculus.api;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * The NPCs of Oculus for a plugin with dialogues. Get it from the services manager of Bukkit:
 * {@code Bukkit.getServicesManager().load(OculusNpcApi.class)}. Main thread only. A click on an NPC is told by
 * {@link OculusNpcInteractEvent}.
 */
public interface OculusNpcApi {

    /** Grows when something is added. */
    int VERSION = 2;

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

    // ── since version 2 ──────────────────────────────────────────

    /** Whether somebody talks to him now. */
    boolean isTalking(String npcId);

    /**
     * Puts an NPC somewhere else until the restart. Called every tick with small steps it is a walk: his legs
     * follow from the way he goes. After a long way at once he is simply there.
     *
     * @param to feet and the way he looks; in the world of his home
     * @return false when he is talking to somebody or unknown, or the world is another one
     */
    boolean move(String npcId, Location to);

    /**
     * Makes a place his home: he is there after a restart.
     *
     * @return false when he is talking to somebody or unknown
     */
    boolean settle(String npcId, Location home);

    /**
     * Draws a body like that of the NPCs of Oculus in place of a mannequin. Players without the resource pack, or
     * whose pack does not have the skin yet, see the mannequin. A right click on the body becomes a
     * {@link org.bukkit.event.player.PlayerInteractEntityEvent} with the mannequin.
     * <p>
     * Skins other than the usual one need the pack to be given out by Oculus ({@code resource-pack.host}): a new skin
     * is downloaded from Mojang, put into the pack, and players online get the pack again.
     *
     * @param owner when it is disabled, its bodies are removed
     * @return a new body; the one the mannequin had before is removed
     */
    NpcBody dress(Plugin owner, Mannequin mannequin, NpcSkin skin);
}
