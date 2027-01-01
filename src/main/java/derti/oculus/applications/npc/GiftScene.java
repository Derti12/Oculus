package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.SoundSpec;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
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
 * The film in which the merchant holds out what the player wants to buy; {@link Gift} knows how everybody moves and what
 * the camera sees. Only the player sees it, with a double of theirs whose arms can move. Nothing is paid before
 * {@link #decide}: until then whoever leaves has bought nothing.
 */
final class GiftScene {

    /** He reaches no farther, so the double of the player stands this near to him, if there is a floor. */
    private static final double NEAR = NpcPose.Build.MERCHANT.frame.near();
    /** What the thing in the fist is above the middle of it. */
    private static final double ABOVE = 0.24;
    private static final String MUSHROOM = "oculus_mushroom";
    private static final Particle.DustOptions BRIGHT = new Particle.DustOptions(Color.fromRGB(0x86CCFF), 0.45f);
    private static final Particle.DustOptions DEEP = new Particle.DustOptions(Color.fromRGB(0x3F7BE6), 0.6f);

    private final JavaPlugin plugin;
    private final Player viewer;
    private final NpcFigure merchant;
    private final TalkCamera camera;
    private final NpcSettings settings;
    private final Stage stage;
    private final Gift gift;
    private final ItemDisplay thing;
    /** The blue mushroom glows, drops spores and is warned of; anything else does not. */
    private final boolean spores;
    private final boolean implant;
    private @Nullable Warning warning;
    private @Nullable Thoughts thoughts;
    private int shot = -1;

    /** @param models of the player's skin, see {@link SkinLibrary#item} */
    GiftScene(JavaPlugin plugin, Player viewer, NpcFigure merchant, TalkCamera camera, SkinLibrary skins, String models,
              ItemStack bought, Location stood, NpcSettings settings, boolean implant, boolean scarred) {
        this.implant = implant;
        this.plugin = plugin;
        this.viewer = viewer;
        this.merchant = merchant;
        this.camera = camera;
        this.settings = settings;
        Location place = near(stood, camera.way(), camera.apart() - NEAR);
        place.setDirection(camera.way());
        place.setYaw(Math.round(place.getYaw() / Riddles.ANGLE) * Riddles.ANGLE); // the answers will hang there
        stage = new Stage(plugin, viewer, place);
        gift = new Gift(stage.local(camera.eyesOfOther()), stage.local(place.toVector().add(camera.open())).x);
        stage.body(skins, models);
        if (scarred) {
            stage.stain(stage.local(place.toVector().add(camera.open())).x);
        }
        thing = stage.thing(bought.asOne());
        var marks = bought.getData(DataComponentTypes.CUSTOM_MODEL_DATA);
        spores = marks != null && marks.strings().contains(MUSHROOM);
        merchant.perform(viewer, Gesture.LOOK_AROUND);
        draw(0, true);
    }

    private static Location near(Location stood, Vector way, double farther) {
        Location place = stood.clone();
        if (farther > 0) {
            Location next = stood.clone().add(way.multiply(farther));
            boolean floor = stood.getWorld().rayTraceBlocks(next.clone().add(0, 0.3, 0), new Vector(0, -1, 0), 0.5, FluidCollisionMode.ALWAYS, true) != null;
            if (floor && !next.getBlock().isLiquid()) {
                return next;
            }
        }
        return place;
    }

    /** The answers may hang before the camera now. */
    boolean asks() {
        return gift.asks();
    }

    /** Where the camera stands then. */
    Location place() {
        Location place = stage.world(gift.view());
        place.setYaw(Math.round(place.getYaw() / Riddles.ANGLE) * Riddles.ANGLE);
        place.setPitch(Math.round(place.getPitch() / Riddles.ANGLE) * Riddles.ANGLE);
        return place;
    }

    void decide(boolean takes) {
        gift.decide(takes);
        if (warning != null) {
            warning.fold();
        }
        if (thoughts != null) {
            thoughts.fade();
        }
    }

    boolean decided() {
        return gift.since() > 0;
    }

    /** Ticks since he began to look at the player with narrow eyes; below zero: he does not. */
    int squints() {
        return decided() && !gift.taken() ? gift.since() - Gift.SQUINTS : -1;
    }

    /** @return false when it is over; it may be called after that */
    boolean tick() {
        Vector fist = merchant.fist();
        if (fist == null) { // his chunk is gone
            return false;
        }
        gift.tick(stage.local(fist.setY(fist.getY() + ABOVE)));
        int age = gift.age();
        switch (age) {
            case Gift.REACHES -> merchant.perform(viewer, Gesture.OFFER);
            case Gift.SHOWN -> sound("shine", 1);
            case Gift.OWN -> stage.behead();
            case Gift.WARNS -> warn();
            default -> { }
        }
        if (decided()) {
            decided(gift.since());
        }
        if (implant && age > Gift.OWN && (age - Gift.OWN) % 22 == 8 && (gift.since() == 0 || gift.taken() && gift.since() < Gift.GLAD)) {
            sound("heart", 1);
        }
        View view = gift.view();
        boolean cut = view.shot() != shot;
        shot = view.shot();
        camera.film(gift.still() ? place() : stage.world(view), cut);
        if (warning != null) {
            warning.tick();
        }
        if (thoughts != null) {
            thoughts.tick();
        }
        draw(age == Gift.OWN ? 0 : 2, cut);
        if (spores && gift.shown()) {
            glow(age);
        }
        return !gift.over();
    }

    private void decided(int since) {
        if (!gift.taken()) {
            if (since == Gift.SQUINTS) {
                merchant.perform(viewer, Gesture.WITHDRAW);
            }
            return;
        }
        switch (since) {
            case Gift.GRABS -> sound("catch", 1);
            case Gift.LETS_GO -> merchant.perform(viewer, Gesture.STAND);
            case Gift.GLAD -> merchant.perform(viewer, Gesture.GLAD);
            default -> { }
        }
    }

    /** An implant knows what it is; whoever has none only has their own thoughts about it. */
    private void warn() {
        if (!spores) {
            return;
        }
        if (!implant) {
            List<List<String>> all = settings.thoughts();
            if (!all.isEmpty()) {
                thoughts = new Thoughts(plugin, viewer, place(), all.get(ThreadLocalRandom.current().nextInt(all.size())));
                sound("thought", 1);
            }
            return;
        }
        NpcSettings.Toast text = settings.toasts().get(NpcSettings.MUTATION);
        if (text != null && !text.title().isEmpty()) {
            warning = new Warning(plugin, viewer, place(), text.title(), text.lines());
            sound("warning", 1);
        }
    }

    private void glow(int age) {
        Location at = stage.world(gift.thing());
        if (age == Gift.SHOWN || gift.taken() && gift.since() == Gift.GRABS) {
            viewer.spawnParticle(Particle.DUST, at, 14, 0.14, 0.12, 0.14, 0, BRIGHT);
            viewer.spawnParticle(Particle.DUST, at, 10, 0.18, 0.15, 0.18, 0, DEEP);
        } else if (age % 4 == 0) {
            viewer.spawnParticle(Particle.DUST, at.add(0, 0.1, 0), 1, 0.16, 0.12, 0.16, 0, age % 8 == 0 ? BRIGHT : DEEP);
        }
    }

    private void sound(String id, float pitch) {
        @Nullable SoundSpec sound = settings.merchant().get(id);
        if (sound != null) {
            sound.play(viewer, stage.world(new Vector3f(0, 1.3f, 0)), sound.pitch() * pitch);
        }
    }

    /** @param cut the thing turns to another camera, and nobody may see that */
    private void draw(int ticks, boolean cut) {
        stage.pose(gift.place(stage.yaw), ticks);
        boolean his = gift.since() < Gift.GRABS || !gift.taken();
        // As quick as the fist it is in, or it would slip out of it.
        stage.move(thing, gift.thing(), gift.facing(), new Vector3f(gift.shown() ? gift.size() : 0), cut ? 0 : his ? merchant.glide() : ticks);
    }

    void remove() {
        if (warning != null) {
            warning.remove();
        }
        if (thoughts != null) {
            thoughts.remove();
        }
        stage.clear();
        camera.endFilm();
        merchant.perform(viewer, Gesture.STAND);
    }
}
