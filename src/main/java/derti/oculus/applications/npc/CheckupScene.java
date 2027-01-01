package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Build;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.SoundSpec;
import java.util.Map;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The mechanic examines the temple of the player; {@link Checkup} knows how. Only that player sees it, with doubles of
 * both: for everybody else he stays where he is.
 */
final class CheckupScene {

    /** What he finds. The names are parts of the ids of his words. */
    enum Finding {
        /** Neither an implant nor anything else; an implant that is well; one with a virus; one that fights the mycelium. */
        CLEAN, IMPLANT, VIRUS, FIGHT,
        /** Mycelium he can cut out; too much of it; it sleeps because of a tincture. */
        EARLY, LATE, CALM;

        boolean sparks() {
            return this == VIRUS || this == FIGHT;
        }

        boolean spores() {
            return ordinal() >= FIGHT.ordinal();
        }
    }

    private static final Particle.DustOptions BRIGHT = new Particle.DustOptions(Color.fromRGB(0x7FE3FF), 0.4f);
    private static final Particle.DustOptions DEEP = new Particle.DustOptions(Color.fromRGB(0x2F62E8), 0.45f);
    private static final Particle.DustOptions ASLEEP = new Particle.DustOptions(Color.fromRGB(0x8D93A3), 0.4f);
    private static final float MUSHROOM = 0.2f;

    private final Player viewer;
    private final NpcFigure figure;
    private final TalkCamera camera;
    private final NpcSettings settings;
    private final Finding finding;
    private final Stage stage;
    private final Map<Part, ItemDisplay> mechanic;
    /** What has grown out of the temple already. */
    private final @Nullable ItemDisplay mushroom;
    private final Checkup checkup;
    private int shot = -1;

    /** @param models of the player's skin @param stands where he is @param mushroom that may have grown there @param scarred see {@link Stage#stain} */
    CheckupScene(JavaPlugin plugin, Player viewer, NpcFigure figure, TalkCamera camera, SkinLibrary skins, String models,
                 Location stood, Location stands, NpcSettings settings, Finding finding, ItemStack mushroom, boolean scarred) {
        this.viewer = viewer;
        this.figure = figure;
        this.camera = camera;
        this.settings = settings;
        this.finding = finding;
        Location place = stood.clone();
        place.setDirection(camera.way());
        place.setPitch(0);
        stage = new Stage(plugin, viewer, place);
        stage.body(skins, models);
        mechanic = stage.actor(skins, figure.models(), Part.USUAL);
        this.mushroom = finding == Finding.LATE ? stage.thing(mushroom) : null;
        checkup = new Checkup(stage.local(stands.toVector()), stage.local(place.toVector().add(camera.open())).x);
        if (scarred) {
            stage.stain(checkup.side);
        }
        figure.vanish(viewer, true);
        draw(0);
    }

    /** Whether he has begun to look, so he may say something. */
    boolean looks() {
        return checkup.age() >= Checkup.TOUCHES;
    }

    /** @return false when it is over */
    boolean tick() {
        checkup.tick();
        View view = checkup.view();
        camera.film(stage.world(view), view.shot() != shot);
        shot = view.shot();
        draw(2);
        int age = checkup.age();
        if (age < Checkup.GOES && age > Checkup.TOUCHES && (age - Checkup.TOUCHES) % 18 == 0) {
            sound(settings.oculus().select(), 0.8f);
        }
        if (age == Checkup.SEES) {
            sound(finding.spores() ? settings.grim() : settings.oculus().confirm(), 1);
        }
        if (age >= Checkup.SEES && age < Checkup.THINKS) {
            shows(age - Checkup.SEES);
        }
        return !checkup.over();
    }

    private void shows(int since) {
        Location at = stage.world(checkup.temple());
        if (finding.sparks() && since % 11 == 2) {
            viewer.spawnParticle(Particle.ELECTRIC_SPARK, at, 5, 0.03, 0.03, 0.03, 0.1);
        }
        if (finding.spores() && since % (finding == Finding.LATE ? 2 : 5) == 0) {
            boolean sleeps = finding == Finding.CALM;
            viewer.spawnParticle(Particle.DUST, at, 1, 0.05, 0.05, 0.05, 0, sleeps ? ASLEEP : since % 4 == 0 ? BRIGHT : DEEP);
        }
    }

    private void sound(@Nullable SoundSpec sound, float pitch) {
        if (sound != null) {
            sound.play(viewer, viewer.getEyeLocation(), sound.pitch() * pitch);
        }
    }

    private void draw(int ticks) {
        stage.pose(checkup.player(stage.yaw), ticks);
        stage.pose(mechanic, checkup.visitor(stage.yaw), Build.HUMAN, ticks);
        if (mushroom != null) {
            float size = MUSHROOM * (float) checkup.seen();
            var turn = checkup.temples();
            // The lower corner of the picture is what grows out of the skin.
            Vector3f foot = turn.transform(new Vector3f(0, size * 0.42f, 0));
            stage.move(mushroom, checkup.temple().add(foot), turn, new Vector3f(size), ticks);
        }
    }

    void remove() {
        stage.clear();
        camera.endFilm();
        figure.vanish(viewer, false);
    }
}
