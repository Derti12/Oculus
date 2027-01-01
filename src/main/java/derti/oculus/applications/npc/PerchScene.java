package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Build;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.SoundSpec;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Gerbi on the shoulders of the player for a whole conversation; {@link Perch} knows how. Only that player sees it, with
 * a double of theirs and one of his: for everybody else he stands where he always does. At the beginning and at the end
 * the camera belongs to it, between them to the conversation.
 */
final class PerchScene {

    private final JavaPlugin plugin;
    private final Player viewer;
    private final NpcFigure figure;
    private final TalkCamera camera;
    private final NpcSettings settings;
    private final Stage stage;
    private final Map<Part, ItemDisplay> stump;
    private final Perch perch;
    private int shot = -1;
    private boolean filmed;

    /** @param models of the player's skin @param stood where the player stands @param home the feet of Gerbi */
    PerchScene(JavaPlugin plugin, Player viewer, NpcFigure figure, TalkCamera camera, SkinLibrary skins, String models,
               Location stood, Location home, NpcSettings settings, boolean scarred) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.figure = figure;
        this.camera = camera;
        this.settings = settings;
        Location place = stood.clone();
        place.setDirection(camera.way());
        place.setPitch(0);
        stage = new Stage(plugin, viewer, place);
        stage.body(skins, models);
        if (scarred) {
            stage.stain(stage.local(place.toVector().add(camera.open())).x);
        }
        stump = stage.actor(skins, figure.models(), Part.STUMP);
        perch = new Perch(stage.local(home.toVector()), Location.normalizeYaw(figure.ahead() - stage.yaw),
                stage.local(place.toVector().add(camera.open())).x, ThreadLocalRandom.current());
    }

    /** Whether the conversation has to wait. */
    boolean films() {
        return perch.films();
    }

    boolean hangs() {
        return perch.hangs();
    }

    boolean over() {
        return perch.over();
    }

    void onward() {
        perch.onward();
    }

    void act(Gesture gesture) {
        perch.act(gesture.by(Build.STUMP));
    }

    void speaker(boolean player) {
        perch.speaker(player);
    }

    void part() {
        perch.part();
        shot = -1;
    }

    void tick() {
        if (perch.age() == 0) {
            figure.vanish(viewer, true);
        }
        perch.tick(figure.beat());
        if (perch.films()) {
            View view = perch.view();
            camera.film(stage.world(view), view.shot() != shot);
            shot = view.shot();
            filmed = true;
        } else if (filmed) {
            filmed = false;
            camera.endFilm();
        }
        int ticks = perch.age() == 1 ? 0 : 2;
        stage.pose(perch.player(stage.yaw), ticks);
        stage.pose(stump, perch.stump(stage.yaw), Build.STUMP, ticks);
        for (Perch.Cue cue : perch.heard()) {
            sound(cue);
        }
    }

    private void sound(Perch.Cue cue) {
        Location at = stage.world(perch.spot());
        SoundSpec sound = settings.stump().get(cue.name().toLowerCase(Locale.ROOT));
        if (sound != null) {
            sound.play(viewer, at, sound.pitch() * (float) ThreadLocalRandom.current().nextDouble(0.9, 1.12));
        }
        if (cue != Perch.Cue.STEP) {
            viewer.spawnParticle(Particle.BLOCK, at, 6, 0.1, 0.03, 0.1, 0, Material.OAK_LEAVES.createBlockData());
        }
    }

    void remove() {
        stage.clear();
        camera.endFilm();
        figure.vanish(viewer, false);
    }
}
