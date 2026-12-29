package derti.oculus.applications.npc;

import derti.oculus.api.NpcBody;
import derti.oculus.api.NpcInfo;
import derti.oculus.api.NpcOption;
import derti.oculus.api.NpcSession;
import derti.oculus.api.NpcSkin;
import derti.oculus.api.OculusNpcApi;
import derti.oculus.applications.npc.NpcPose.Gesture;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** What {@link NpcManager} can do for other plugins. */
public final class NpcApi implements OculusNpcApi {

    private final NpcManager npcs;

    public NpcApi(NpcManager npcs) {
        this.npcs = npcs;
    }

    /** The same as {@link #gestures()}, for commands. */
    public static List<NpcOption> emotions() {
        return Catalog.GESTURE_OPTIONS;
    }

    /** Pictures on a plate. */
    public static List<NpcOption> signs() {
        return Catalog.SIGNS;
    }

    public static List<NpcOption> deeds() {
        return Catalog.ACTION_OPTIONS;
    }

    @Override
    public Collection<NpcInfo> npcs() {
        return npcs.infos();
    }

    @Override
    public List<NpcOption> gestures() {
        return Catalog.GESTURE_OPTIONS;
    }

    @Override
    public List<NpcOption> shots() {
        return Catalog.SHOT_OPTIONS;
    }

    @Override
    public List<NpcOption> actions() {
        return Catalog.ACTION_OPTIONS;
    }

    @Override
    public List<NpcOption> tags() {
        return Catalog.TAG_OPTIONS;
    }

    @Override
    public boolean preview(Player player, String npcId, String gestureId) {
        thread();
        Gesture gesture = Catalog.GESTURES.get(gestureId);
        return gesture != null && npcs.preview(player, npcId, gesture);
    }

    @Override
    public Optional<NpcSession> open(Plugin owner, Player player, String npcId) {
        thread();
        return Optional.ofNullable(npcs.open(owner, player, npcId));
    }

    @Override
    public boolean isTalking(String npcId) {
        thread();
        return npcs.talking(npcId);
    }

    @Override
    public boolean move(String npcId, Location to) {
        thread();
        return npcs.move(npcId, to);
    }

    @Override
    public boolean settle(String npcId, Location home) {
        thread();
        return npcs.settle(npcId, home);
    }

    @Override
    public NpcBody dress(Plugin owner, Mannequin mannequin, NpcSkin skin) {
        thread();
        return npcs.dress(owner, mannequin, skin);
    }

    private static void thread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("only from the main thread");
        }
    }
}
