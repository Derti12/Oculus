package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.SoundSpec;
import java.util.EnumMap;
import java.util.Map;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The little film in which the merchant throws the player what they have just bought; {@link Toss} knows how everybody
 * moves. Only the player sees it, with a double of theirs whose arms can move. The deal itself is done before, so
 * nothing is lost when it stops in the middle.
 */
final class TossScene {

    /** How far the player comes, at most, and the least that is worth to be shown. */
    private static final double FAR = 3;
    private static final double NEAR = 0.8;
    /** Ticks before something happens that the picture changes. */
    private static final int MERCHANT_AT = Toss.NOTICES - 14;
    private static final int BOTH_AT = Toss.THROWN - 9;
    private static final int CATCH_AT = Toss.FIRST + 3;
    /** The camera needs so long for a cut. */
    private static final int CUT = 2;
    private static final int GLIDE = 3;

    private final JavaPlugin plugin;
    private final Player viewer;
    private final NpcFigure merchant;
    private final TalkCamera camera;
    private final NpcSettings settings;
    private final Location stood;
    private final float yaw;
    /** From the south to the way the player looks. */
    private final Quaternionf root;
    /** On which side of the player the cameras are: 1 to the left. */
    private final double side;
    private final Toss toss;
    private final Map<Part, ItemDisplay> body = new EnumMap<>(Part.class);
    private final ItemDisplay thing;

    /** @param models of the player's skin, see {@link SkinLibrary#item} */
    TossScene(JavaPlugin plugin, Player viewer, NpcFigure merchant, TalkCamera camera, SkinLibrary skins, String models,
              ItemStack bought, Location stood, NpcSettings settings) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.merchant = merchant;
        this.camera = camera;
        this.settings = settings;
        this.stood = stood.clone();
        this.stood.setRotation(0, 0); // the bodies are turned by their poses
        Vector way = camera.way();
        yaw = new Location(stood.getWorld(), 0, 0, 0).setDirection(way).getYaw();
        root = new Quaternionf().rotationY((float) Math.toRadians(-yaw));
        side = local(camera.both().toVector()).x < 0 ? -1 : 1;
        double far = behind(stood, way.clone().multiply(-1));
        toss = new Toss(far < NEAR ? 0 : far, local(camera.eyesOfOther()));
        for (Part part : Part.USUAL) {
            body.put(part, display(skins.item(models, part)));
        }
        thing = display(bought.asOne());
        merchant.perform(viewer, Gesture.LOOK_AROUND);
        camera.cut(camera.approach(), true);
        draw(0);
    }

    private ItemDisplay display(ItemStack item) {
        ItemDisplay display = stood.getWorld().spawn(stood, ItemDisplay.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            created.setItemStack(item);
            created.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(), new Quaternionf()));
        });
        viewer.showEntity(plugin, display);
        return display;
    }

    /** A place in the world as {@link Toss} counts. */
    private Vector3f local(Vector place) {
        return new Quaternionf(root).conjugate().transform(place.clone().subtract(stood.toVector()).toVector3f());
    }

    /** How far one can come from there on even ground. */
    private static double behind(Location stood, Vector back) {
        double free = 0;
        while (free < FAR) {
            Location next = stood.clone().add(back.clone().multiply(free + 0.5));
            Block feet = next.getBlock();
            boolean floor = stood.getWorld().rayTraceBlocks(next.clone().add(0, 0.3, 0), new Vector(0, -1, 0), 0.5, FluidCollisionMode.ALWAYS, true) != null;
            if (!floor || feet.isLiquid() || stood.getWorld().rayTraceBlocks(stood.clone().add(0, 1, 0), back, free + 0.9, FluidCollisionMode.NEVER, true) != null) {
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
        toss.tick(local(fist.setY(fist.getY() + 0.24)));
        int age = toss.age();
        switch (age) {
            case MERCHANT_AT - CUT -> camera.cut(camera.merchant(), true);
            case Toss.NOTICES -> merchant.perform(viewer, Gesture.TOSS);
            case BOTH_AT - CUT -> camera.cut(camera.both(), true);
            case Toss.FIRST -> sound("fumble", 1);
            case CATCH_AT - CUT -> camera.cut(camera.catching(), true);
            case Toss.SECOND -> sound("fumble", 1.2f);
            case Toss.CAUGHT -> sound("catch", 1);
            case Toss.OWN - CUT -> camera.cut(camera.own(world(Toss.HELD)), false);
            case Toss.GAZE -> camera.glide(camera.own(camera.eyesOfOther()), Toss.GAZE_TICKS);
            default -> { }
        }
        if (age == Toss.OWN) { // from inside of it
            body.get(Part.HEAD).setItemStack(null);
        }
        draw(age == Toss.OWN ? 0 : GLIDE);
        return age < Toss.END;
    }

    private Vector world(Vector3f pixels) {
        Vector3f place = root.transform(new Vector3f(pixels).mul(NpcPose.SCALE / 16));
        return stood.toVector().add(new Vector(place.x, place.y, place.z));
    }

    private void sound(String id, float pitch) {
        @Nullable SoundSpec sound = settings.merchant().get(id);
        if (sound != null) {
            sound.play(viewer, stood.clone().add(0, 1.3, 0), sound.pitch() * pitch);
        }
    }

    private void draw(int ticks) {
        toss.place(yaw).forEach((part, placed) -> put(body.get(part), placed, NpcPose.SCALE, ticks));
        if (toss.shown()) {
            put(thing, new Placed(root.transform(toss.thing()), new Quaternionf(root).mul(toss.facing(side))), Toss.SIZE, ticks);
        }
    }

    private static void put(Display display, Placed placed, float scale, int ticks) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(new Transformation(placed.at(), placed.turn(), new Vector3f(scale), new Quaternionf()));
    }

    void remove() {
        body.values().forEach(ItemDisplay::remove);
        thing.remove();
        merchant.perform(viewer, Gesture.STAND);
    }
}
