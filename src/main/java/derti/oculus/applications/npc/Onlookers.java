package derti.oculus.applications.npc;

import derti.oculus.hud.ResourcePackTracker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Team;

/**
 * What the others see while somebody has Oculus open: they stand there with a hand at the temple, and that is all.
 * <p>
 * Whoever has the pack sees a double made of displays in place of the player, whose own body only their client hides:
 * the player is still there and can be hit. Without the pack, and when the player wears armor that a double cannot wear,
 * the player's own arm is raised instead, as far as the game itself can do it.
 */
final class Onlookers {

    /** What the server says about the player meanwhile would undo it, and somebody may have come. */
    private static final int REFRESH = 5;
    /** The game lets a raised hand down after sixty seconds. */
    private static final int AGAIN = 50 * 20;
    private static final float NAME_Y = 2.12f;

    private enum Way { DOUBLE, ARM }

    private final Player player;
    private final ResourcePackTracker packs;
    private final PosePackets packets;
    private final PlusPath path = new PlusPath(PlusPath.Shot.WHOLE, false);
    private final Stage stage;
    private final Map<UUID, Way> seen = new HashMap<>();

    /** @param place where the player stands, turned the way they look */
    Onlookers(JavaPlugin plugin, Player player, Location place, SkinLibrary skins, String models, ResourcePackTracker packs,
              PosePackets packets, Display.Brightness light) {
        this.player = player;
        this.packs = packs;
        this.packets = packets;
        Location upright = place.clone();
        upright.setPitch(0);
        stage = new Stage(plugin, null, upright);
        stage.body(skins, models);
        stage.brightness(light);
        pose(0);
        if (named()) {
            stage.text(upright.clone().add(0, NAME_Y, 0), player.teamDisplayName());
        }
    }

    /** Whether others can read the name of the player at all. */
    private boolean named() {
        Team team = player.getServer().getScoreboardManager().getMainScoreboard().getEntityTeam(player);
        return team == null || team.getOption(Team.Option.NAME_TAG_VISIBILITY) == Team.OptionStatus.ALWAYS;
    }

    void tick() {
        path.tick(false);
        pose(Stage.GLIDE);
        int age = path.age();
        if (age % REFRESH == 1) {
            look(age);
        }
    }

    private void look(int age) {
        boolean bare = bare();
        Set<Player> here = player.isInvisible() ? Set.of() : player.getTrackedBy().stream().filter(viewer -> !viewer.equals(player)).collect(Collectors.toSet());
        for (Player viewer : here) {
            // Spectators see the invisible.
            Way now = bare && packs.hasOculusPack(viewer) && viewer.getGameMode() != GameMode.SPECTATOR ? Way.DOUBLE : Way.ARM;
            Way before = seen.put(viewer.getUniqueId(), now);
            if (before != null && before != now) {
                back(viewer, before);
            }
            if (now == Way.DOUBLE) {
                if (before != now) {
                    stage.show(viewer);
                }
                packets.vanish(viewer, player);
            } else {
                if (before == now && age % AGAIN == 1) {
                    packets.lower(viewer, player);
                }
                packets.raise(viewer, player);
            }
        }
        List<UUID> gone = new ArrayList<>(seen.keySet());
        here.forEach(viewer -> gone.remove(viewer.getUniqueId()));
        gone.forEach(this::forget);
    }

    private boolean bare() {
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            if (armor != null && !armor.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private void forget(UUID id) {
        Way way = seen.remove(id);
        Player viewer = player.getServer().getPlayer(id);
        if (way != null && viewer != null) {
            back(viewer, way);
        }
    }

    /** What the viewer does not know any more, their client ignores. */
    private void back(Player viewer, Way way) {
        if (way == Way.DOUBLE) {
            stage.hide(viewer);
        }
        packets.restore(viewer, player);
    }

    private void pose(int ticks) {
        var places = path.body();
        Puppet.turn(places, stage.yaw);
        stage.pose(places, ticks);
    }

    /** The hand goes down. */
    void leave() {
        path.go();
    }

    void close() {
        stage.clear(); // first: when the plugin is being disabled, nothing can be hidden any more, only removed
        List.copyOf(seen.keySet()).forEach(this::forget);
    }
}
