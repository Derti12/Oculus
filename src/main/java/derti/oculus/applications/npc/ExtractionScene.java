package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Build;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.SoundSpec;
import java.util.Map;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * An implant is taken out of the head of the player; {@link Extraction} knows how. Only that player sees it, with doubles
 * of both: for everybody else he stays where he is.
 */
final class ExtractionScene {

    private static final float TONGS = 0.95f * NpcPose.SCALE;
    private static final Particle.DustOptions BLOOD = new Particle.DustOptions(Color.fromRGB(0x8E1519), 0.35f);
    private static final Particle.DustOptions SMOKE = new Particle.DustOptions(Color.fromRGB(0x3A3D47), 0.5f);

    private final Player viewer;
    private final NpcFigure figure;
    private final TalkCamera camera;
    private final Map<String, SoundSpec> sounds;
    private final Stage stage;
    private final Map<Part, ItemDisplay> broker;
    private final ItemDisplay implant;
    private final ItemDisplay wires;
    private final ItemDisplay glow;
    private final ItemDisplay scar;
    private final ItemDisplay blood;
    private final ItemDisplay knife;
    private final ItemDisplay tongs;
    private final ItemDisplay blade;
    private final Extraction film;
    private boolean alive = true;
    private int shot = -1;

    /** @param models of the player's skin @param stands where he is */
    ExtractionScene(JavaPlugin plugin, Player viewer, NpcFigure figure, TalkCamera camera, SkinLibrary skins, String models,
                    Location stood, Location stands, NpcSettings settings) {
        this.viewer = viewer;
        this.figure = figure;
        this.camera = camera;
        sounds = settings.removal().sounds();
        Location place = stood.clone();
        place.setDirection(camera.way());
        place.setPitch(0);
        stage = new Stage(plugin, viewer, place);
        stage.body(skins, models);
        broker = stage.actor(skins, figure.models(), Part.USUAL);
        implant = own("implant_live");
        wires = stage.thing(SkinLibrary.item("dream/wires"));
        glow = own("glow");
        blood = own("blood");
        scar = own("scar");
        knife = own("knife");
        tongs = own("tongs");
        blade = own("blade");
        film = new Extraction(stage.local(stands.toVector()), stage.local(place.toVector().add(camera.open())).x);
        figure.vanish(viewer, true);
        draw(0);
    }

    private ItemDisplay own(String model) {
        return stage.thing(SkinLibrary.item(SkinLibrary.BROKER + model));
    }

    /** Whether he may say something: his hands are there, and it is not out yet. */
    boolean works() {
        return film.age() >= Extraction.TOUCHES && film.age() < Extraction.OUT;
    }

    /** From then on the player has no implant any more. */
    boolean out() {
        return film.age() >= Extraction.OUT;
    }

    /** @return false when it is over */
    boolean tick() {
        film.tick();
        View view = film.view();
        camera.film(stage.world(view), view.shot() != shot);
        shot = view.shot();
        if (film.alive() != alive) {
            alive = !alive;
            implant.setItemStack(SkinLibrary.item(SkinLibrary.BROKER + (alive ? "implant_live" : "implant")));
        }
        draw(film.sharp() ? 1 : 2);
        happen(film.age());
        return !film.over();
    }

    private void happen(int age) {
        Location at = stage.world(film.implant().at());
        int tug = film.tug();
        if (age == Extraction.CUTS) {
            sound("cut", 1);
        } else if (age == Extraction.GRIPS) {
            sound("grip", 1);
        } else if (tug > 0) {
            sound("tug", 0.85f + 0.12f * tug);
            sparks(at, 5 + 4 * tug);
            drips(5 * tug);
        } else if (age == Extraction.OUT) {
            sound("tear", 1);
            sparks(at, 30);
            drips(22);
        } else if (age == Extraction.DIES) {
            sound("fade", 1);
            viewer.spawnParticle(Particle.DUST, at, 6, 0.04, 0.05, 0.04, 0, SMOKE);
        } else if (age == Extraction.HANGS) {
            sound("hang", 1);
        } else if (age > Extraction.TUGS[0] && age < Extraction.DIES && age % 9 == 0) {
            sparks(at, 2);
        } else if (age > Extraction.CUTS && age < Extraction.LOOKS && age % 7 == 0) {
            drips(1);
        }
    }

    private void drips(int count) {
        viewer.spawnParticle(Particle.DUST, stage.world(film.temple()), count, 0.03, 0.05, 0.03, 0, BLOOD);
    }

    private void sparks(Location at, int count) {
        viewer.spawnParticle(Particle.ELECTRIC_SPARK, at, count, 0.04, 0.04, 0.04, 0.12);
    }

    private void sound(String id, float pitch) {
        SoundSpec sound = sounds.get(id);
        if (sound != null) {
            sound.play(viewer, viewer.getEyeLocation(), sound.pitch() * pitch);
        }
    }

    private void draw(int ticks) {
        stage.pose(film.player(stage.yaw), ticks);
        stage.pose(broker, film.visitor(stage.yaw), Build.HUMAN, ticks);
        put(implant, film.implant(), film.size(), ticks);
        put(glow, film.glow(), film.glows(), ticks);
        put(scar, film.scar(), film.gapes(), ticks);
        put(blood, film.blood(), film.bleeds(), ticks);
        put(knife, film.tool(), TONGS * film.knife(), ticks);
        put(tongs, film.tool(), TONGS * film.tongs(), ticks);
        put(blade, film.blade(), NpcPose.SCALE, ticks);
        Vector3f[] ends = film.wires();
        if (ends == null) {
            stage.move(wires, film.implant().at(), new Quaternionf(), new Vector3f(), ticks);
        } else {
            Vector3f way = new Vector3f(ends[1]).sub(ends[0]);
            stage.move(wires, new Vector3f(ends[0]).lerp(ends[1], 0.5f), new Quaternionf().rotationTo(new Vector3f(1, 0, 0), new Vector3f(way).normalize()),
                    new Vector3f(way.length(), Extraction.SIZE, Extraction.SIZE), ticks);
        }
    }

    private void put(ItemDisplay thing, Placed placed, float size, int ticks) {
        put(thing, placed, new Vector3f(size), ticks);
    }

    private void put(ItemDisplay thing, Placed placed, Vector3f size, int ticks) {
        stage.move(thing, placed.at(), placed.turn(), size, ticks);
    }

    void remove() {
        stage.clear();
        camera.endFilm();
        figure.vanish(viewer, false);
    }
}
