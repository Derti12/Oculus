package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.SoundSpec;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The film in which the merchant throws the player what they have just bought; {@link Toss} knows how everybody moves
 * and what the camera sees. Only the player sees it, with a double of theirs whose arms can move. The deal itself is
 * done before, so nothing is lost when it stops in the middle.
 */
final class TossScene {

    /** How far the player comes, at most, and the least that is worth to be shown. */
    private static final double FAR = 3;
    private static final double NEAR = 0.8;
    /** What the thing in the fist is above the middle of it. */
    private static final double ABOVE = 0.24;
    private static final String MUSHROOM = "oculus_mushroom";
    private static final Particle.DustOptions BRIGHT = new Particle.DustOptions(Color.fromRGB(0x86CCFF), 0.45f);
    private static final Particle.DustOptions DEEP = new Particle.DustOptions(Color.fromRGB(0x3F7BE6), 0.6f);

    private final Player viewer;
    private final NpcFigure merchant;
    private final TalkCamera camera;
    private final NpcSettings settings;
    private final Location stood;
    private final Stage stage;
    private final Toss toss;
    private final ItemDisplay thing;
    /** The blue mushroom glows and drops spores; anything else does not. */
    private final boolean spores;
    private int shot = -1;

    /** @param models of the player's skin, see {@link SkinLibrary#item} */
    TossScene(JavaPlugin plugin, Player viewer, NpcFigure merchant, TalkCamera camera, SkinLibrary skins, String models,
              ItemStack bought, Location stood, NpcSettings settings) {
        this.viewer = viewer;
        this.merchant = merchant;
        this.camera = camera;
        this.settings = settings;
        this.stood = stood.clone();
        Vector way = camera.way();
        stage = new Stage(plugin, viewer, stood.clone().setDirection(way));
        double far = behind(stood, way.clone().multiply(-1));
        toss = new Toss(far < NEAR ? 0 : far, stage.local(camera.eyesOfOther()), stage.local(stood.toVector().add(camera.open())).x);
        stage.body(skins, models);
        thing = stage.thing(bought.asOne());
        var marks = bought.getData(DataComponentTypes.CUSTOM_MODEL_DATA);
        spores = marks != null && marks.strings().contains(MUSHROOM);
        merchant.perform(viewer, Gesture.LOOK_AROUND);
        draw(0, true);
    }

    /** How far one can come from there on even ground. */
    private static double behind(Location stood, Vector back) {
        double free = 0;
        while (free < FAR) {
            Location next = stood.clone().add(back.clone().multiply(free + 0.5));
            boolean floor = stood.getWorld().rayTraceBlocks(next.clone().add(0, 0.3, 0), new Vector(0, -1, 0), 0.5, FluidCollisionMode.ALWAYS, true) != null;
            if (!floor || next.getBlock().isLiquid()
                    || stood.getWorld().rayTraceBlocks(stood.clone().add(0, 1, 0), back, free + 0.9, FluidCollisionMode.NEVER, true) != null) {
                return free;
            }
            free += 0.5;
        }
        return FAR;
    }

    /** @return false when it is over */
    boolean tick() {
        Vector fist = merchant.fist();
        if (fist == null) { // his chunk is gone
            return false;
        }
        toss.tick(stage.local(fist.setY(fist.getY() + ABOVE)));
        int age = toss.age();
        switch (age) {
            case Toss.NOTICES -> merchant.perform(viewer, Gesture.TOSS);
            case Toss.SHOWN -> sound("shine", 1);
            case Toss.FIRST -> sound("fumble", 1);
            case Toss.HEAD -> sound("fumble", 0.75f);
            case Toss.SECOND -> sound("fumble", 1.25f);
            case Toss.CAUGHT -> sound("catch", 1);
            case Toss.OWN -> stage.behead();
            case Toss.LOOMS -> merchant.perform(viewer, Gesture.LOOM);
            default -> { }
        }
        if (age > Toss.OWN && age < Toss.GAZE && (age - Toss.OWN) % 20 == 6) {
            sound("heart", 1);
        }
        View view = toss.view();
        boolean cut = view.shot() != shot;
        shot = view.shot();
        camera.film(stage.world(view), cut);
        draw(age == Toss.OWN ? 0 : toss.sharp() ? 1 : 2, cut);
        if (spores && toss.shown()) {
            glow(age);
        }
        return age < Toss.END;
    }

    private void glow(int age) {
        Location at = stage.world(toss.thing());
        boolean hit = age == Toss.FIRST || age == Toss.HEAD || age == Toss.SECOND || age == Toss.CAUGHT;
        if (hit || age == Toss.SHOWN) {
            viewer.spawnParticle(Particle.DUST, at, 14, 0.14, 0.12, 0.14, 0, BRIGHT);
            viewer.spawnParticle(Particle.DUST, at, 10, 0.18, 0.15, 0.18, 0, DEEP);
        } else if (age > Toss.THROWN && age < Toss.CAUGHT) { // its trail
            viewer.spawnParticle(Particle.DUST, at, 2, 0.05, 0.05, 0.05, 0, DEEP);
        } else if (age % 4 == 0) {
            viewer.spawnParticle(Particle.DUST, at.add(0, 0.1, 0), 1, 0.16, 0.12, 0.16, 0, age % 8 == 0 ? BRIGHT : DEEP);
        }
    }

    private void sound(String id, float pitch) {
        @Nullable SoundSpec sound = settings.merchant().get(id);
        if (sound != null) {
            sound.play(viewer, stood.clone().add(0, 1.3, 0), sound.pitch() * pitch);
        }
    }

    /** @param cut the thing turns to another camera, and nobody may see that */
    private void draw(int ticks, boolean cut) {
        stage.pose(toss.place(stage.yaw), ticks);
        if (toss.shown()) {
            // As quick as the fist it is in, or it would slip out of it.
            stage.move(thing, toss.thing(), toss.facing(), new Vector3f(toss.size()), cut ? 0 : ticks > 0 && toss.age() <= Toss.THROWN ? merchant.glide() : ticks);
        }
    }

    void remove() {
        stage.clear();
        camera.endFilm();
        merchant.perform(viewer, Gesture.STAND);
    }
}
