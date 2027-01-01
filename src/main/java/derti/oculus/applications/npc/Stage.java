package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Where a scene is played for one player: things only they see, and the way from the places of the scene, where +Z is
 * ahead, to those of the world.
 */
final class Stage {

    /** Ticks between two places of a thing. */
    static final int GLIDE = 3;
    /** The camera stays this far from walls. */
    private static final double WALL = 0.3;

    private final JavaPlugin plugin;
    private final @Nullable Player viewer;
    private final Location origin;
    final float yaw;
    private final Quaternionf root;
    private final List<Display> things = new ArrayList<>();
    private final Map<Part, ItemDisplay> body = new EnumMap<>(Part.class);

    private final Map<Display, Transformation> sent = new IdentityHashMap<>();
    /** What is left on the temple where there was an implant, and on which one: 1 is the left. */
    private @Nullable ItemDisplay stain;
    private int stained;

    /** @param viewer {@code null}: nobody yet, see {@link #show} @param origin with the yaw of what is ahead */
    Stage(JavaPlugin plugin, @Nullable Player viewer, Location origin) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.origin = origin.clone();
        yaw = origin.getYaw();
        this.origin.setRotation(0, 0); // things are turned by their transformations
        root = new Quaternionf().rotationY((float) Math.toRadians(-yaw));
    }

    // ── places ───────────────────────────────────────────────────

    Vector3f local(Vector place) {
        return new Quaternionf(root).conjugate().transform(place.clone().subtract(origin.toVector()).toVector3f());
    }

    Location world(Vector3f place) {
        Vector3f turned = root.transform(new Vector3f(place));
        return origin.clone().add(turned.x, turned.y, turned.z);
    }

    /** Of a camera; when there is a wall before what it looks at, it comes nearer. */
    Location world(View view) {
        Location eye = world(view.eye());
        if (!view.own()) {
            Location aim = world(view.aim());
            Vector way = eye.toVector().subtract(aim.toVector());
            double free = free(aim, way);
            if (free < way.length()) {
                eye = aim.add(way.normalize().multiply(Math.max(0.4, free)));
            }
        }
        eye.setRotation(yaw + view.yaw(), view.pitch());
        return eye;
    }

    JavaPlugin plugin() {
        return plugin;
    }

    /** How far one can go this way before a wall, at most as long as it is. */
    static double free(Location from, Vector way) {
        double wanted = way.length();
        if (wanted < 0.01) {
            return wanted;
        }
        RayTraceResult hit = from.getWorld().rayTraceBlocks(from, way, wanted + WALL, FluidCollisionMode.NEVER, true);
        return hit == null ? wanted : Math.max(0, hit.getHitPosition().distance(from.toVector()) - WALL);
    }

    // ── things ───────────────────────────────────────────────────

    ItemDisplay thing(ItemStack item) {
        ItemDisplay display = origin.getWorld().spawn(origin, ItemDisplay.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            created.setItemStack(item);
            created.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(), new Quaternionf()));
        });
        if (viewer != null) {
            viewer.showEntity(plugin, display);
        }
        things.add(display);
        return display;
    }

    /** The name over a head, as the game writes it. */
    void text(Location at, Component text) {
        TextDisplay display = at.getWorld().spawn(at, TextDisplay.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setBillboard(Display.Billboard.CENTER);
            created.text(text);
        });
        if (viewer != null) {
            viewer.showEntity(plugin, display);
        }
        things.add(display);
    }

    /** Somebody else sees all of it too. */
    void show(Player other) {
        things.forEach(thing -> other.showEntity(plugin, thing));
    }

    void hide(Player other) {
        things.forEach(thing -> other.hideEntity(plugin, thing));
    }

    void move(Display thing, Vector3f at, Quaternionf turn, Vector3f size, int ticks) {
        put(thing, root.transform(new Vector3f(at)), new Quaternionf(root).mul(turn), size, ticks);
    }

    /**
     * Only what has changed. A client that is told to begin a movement but not where to begins the last one again: told
     * so in every tick, something that stands still would stay at the beginning of it, small and at the feet.
     */
    private void put(Display display, Vector3f at, Quaternionf turn, Vector3f size, int ticks) {
        Transformation next = new Transformation(new Vector3f(at), new Quaternionf(turn), new Vector3f(size), new Quaternionf());
        if (next.equals(sent.put(display, next))) {
            return;
        }
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(next);
    }

    /** The player as others see them. @param models of their skin, see {@link SkinLibrary#item} */
    void body(SkinLibrary skins, String models) {
        body.putAll(actor(skins, models, Part.USUAL));
    }

    /** There is dried blood on a temple of the player's body. @param side above zero: the left one, as {@link Visit#side} */
    void stain(double side) {
        stain = thing(SkinLibrary.item(SkinLibrary.BROKER + "stain"));
        stained = side < 0 ? -1 : 1;
    }

    /** Somebody else in the scene, for {@link #pose(Map, Map, NpcPose.Build, int)}. Invisible until then. */
    Map<Part, ItemDisplay> actor(SkinLibrary skins, String models, List<Part> parts) {
        Map<Part, ItemDisplay> actor = new EnumMap<>(Part.class);
        parts.forEach(part -> actor.put(part, thing(skins.item(models, part))));
        return actor;
    }

    void pose(Map<Part, ItemDisplay> actor, Map<Part, Placed> places, NpcPose.Build build, int ticks) {
        actor.forEach((part, display) -> {
            Placed placed = places.get(part);
            put(display, placed.at(), placed.turn(), new Vector3f(build.scale(part)), ticks);
        });
    }

    /** @param places turned to {@link #yaw} already */
    void pose(Map<Part, Placed> places, int ticks) {
        places.forEach((part, placed) -> put(body.get(part), placed.at(), placed.turn(), new Vector3f(NpcPose.SCALE), ticks));
        Placed head = places.get(Part.HEAD);
        if (stain != null && head != null) {
            Vector3f temple = new Vector3f(stained * (Visit.TEMPLE_X + 0.38f), Visit.TEMPLE_Y, Visit.TEMPLE_Z).mul(Visit.PIXEL);
            put(stain, head.turn().transform(temple).add(head.at()), new Quaternionf(head.turn()).rotateY(stained > 0 ? (float) Math.PI : 0),
                    new Vector3f(Extraction.FLAT), ticks);
        }
    }

    void brightness(Display.@Nullable Brightness light) {
        things.forEach(thing -> thing.setBrightness(light));
    }

    /** Whoever sees through their own eyes does not see their head. */
    void behead() {
        body.get(Part.HEAD).setItemStack(null);
        if (stain != null) {
            stain.setItemStack(null);
        }
    }

    void clear() {
        things.forEach(Display::remove);
        things.clear();
        stain = null;
        body.clear();
        sent.clear();
    }
}
