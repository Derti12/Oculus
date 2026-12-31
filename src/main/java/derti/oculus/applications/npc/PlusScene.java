package derti.oculus.applications.npc;

import derti.oculus.config.BootSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.OculusMenu;
import derti.oculus.gui.Pointer;
import derti.oculus.gui.Projection;
import derti.oculus.hud.ActionBar;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * One player with their Oculus open: they really stand where they stood, only their client sees them from the front,
 * with the window beside them. All windows that are opened meanwhile unfold in the same place.
 */
final class PlusScene {

    /** The client learns about the things before it looks at them. */
    private static final int WARM_UP = 3;
    /** Pixels of the window that the picture is high at the usual field of view, and how far its middle is from the left edge of the picture. */
    private static final float HIGH = 300;
    private static final float LEFT = 130;
    /** The middle of the window. */
    private static final float MIDDLE_X = 88;
    private static final float MIDDLE_Y = 101;
    /** Pixels for one degree of the mouse. */
    private static final float SPEED = 3;
    /** Whoever sneaks for longer wanted to click with it, and has changed their mind. */
    private static final int SHORT = 12;
    /** The window is lit, and it lights the player. */
    private static final int GLOW = 11;

    /** Blocks from the camera to the window; the nearer, the smaller it is, and it looks the same. */
    static final double[] DISTANCES = {0.9, 0.5, 0.28};

    private final Player player;
    private final GuiManager gui;
    private final ActionBar actionBar;
    private final CameraPackets packets;
    private final BootSettings.Plus settings;
    private final SkinLibrary skins;
    private final Location stood;
    private final int slot;
    private final Stage stage;
    private final FilmCamera camera;
    private final Location eye;
    private final Projection window;
    private final Pointer pointer;
    private final Interaction clicks;
    private final @Nullable Letterbox bars;
    private final PlusPath path = new PlusPath();
    private final List<Runnable> afterwards = new ArrayList<>();
    private @Nullable Mouse mouse;
    private OculusMenu menu;
    private boolean unfolded;
    private boolean looking;
    private boolean sneak;
    private int sneakAt;
    /** A click while sneaking is another one; then it does not close the window. */
    private boolean sneakUsed;

    /**
     * @param yaw      where the player turns to
     * @param distance one of {@link #DISTANCES}
     */
    PlusScene(JavaPlugin plugin, Player player, OculusMenu menu, float yaw, double distance, GuiManager gui, SkinLibrary skins,
              ActionBar actionBar, CameraPackets packets) {
        this.player = player;
        this.menu = menu;
        this.gui = gui;
        this.skins = skins;
        this.actionBar = actionBar;
        this.packets = packets;
        settings = gui.settings().boot().plus();
        stood = player.getLocation();
        slot = player.getInventory().getHeldItemSlot();
        sneak = player.getCurrentInput().isSneak();
        sneakUsed = true;

        player.closeInventory();
        player.clearActiveItem();
        player.getInventory().setHeldItemSlot(Conversation.NEUTRAL_SLOT);
        player.setRotation(stood.getYaw(), 0); // from here the arrow can go up and down
        actionBar.hold(player);
        actionBar.held(player, Component.empty());

        Location place = stood.clone();
        place.setRotation(yaw, 0);
        stage = new Stage(plugin, player, place);
        String models = skins.wear(Conversation.skin(player));
        stage.body(skins, skins.ready(models) ? models : SkinLibrary.USUAL);
        int light = Math.max(GLOW, stood.getBlock().getLightFromBlocks());
        stage.brightness(new Display.Brightness(Math.min(15, light), stood.getBlock().getLightFromSky()));
        pose(0);
        camera = new FilmCamera(player, packets);
        eye = eye(place);

        float size = settings.size() / 100f;
        float pixel = pixel(distance) * size;
        Vector3f middle = new Vector3f(PlusPath.EYE).add(shift(distance), 0, (float) -distance);
        Location spot = stage.world(middle);
        spot.setRotation(yaw, 0); // towards the camera, which looks the other way
        float width = HIGH * 16 / 9;
        float right = MIDDLE_X + LEFT / size + width / 2 / size;
        window = new Projection(plugin, player, spot, pixel, MIDDLE_X, MIDDLE_Y,
                new Projection.Room(-34, MIDDLE_Y - 120 / size, right - 12, MIDDLE_Y + 120 / size));
        Vector3f temple = PlusPath.temple().sub(PlusPath.EYE);
        float near = (float) (distance / -temple.z / pixel);
        window.origin(MIDDLE_X + (temple.x * near - shift(distance) / pixel), MIDDLE_Y - temple.y * near);
        window.show(menu);
        pointer = new Pointer(-33, -23, 208, 228, SPEED * settings.cursor() / 100f);

        // Near the player; their client believes that it is around the camera, so every click hits it.
        clicks = stood.getWorld().spawn(stood, Interaction.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setInteractionWidth(3);
            created.setInteractionHeight(3);
        });
        player.showEntity(plugin, clicks);
        bars = settings.bars() ? new Letterbox(player, actionBar) : null;
    }

    // ── places ───────────────────────────────────────────────────

    private static float pixel(double distance) {
        return (float) (2 * Math.tan(Math.toRadians(35)) * distance / HIGH);
    }

    /** From the middle of the picture to that of the window. */
    private static float shift(double distance) {
        return -LEFT * pixel(distance);
    }

    /** Where the camera stands for a player who stands here and is turned like this. */
    private static Location eye(Location place) {
        Vector ahead = Seat.way(place.getYaw());
        Vector left = new Vector(ahead.getZ(), 0, -ahead.getX());
        return place.clone().add(left.multiply(PlusPath.EYE.x)).add(ahead.multiply(PlusPath.EYE.z)).add(0, PlusPath.EYE.y, 0);
    }

    /** Whether nothing is in the way of the camera, and between it and the window. */
    static boolean fits(Location place, double distance) {
        Location eye = eye(place);
        Vector ahead = Seat.way(place.getYaw());
        Vector left = new Vector(ahead.getZ(), 0, -ahead.getX());
        if (eye.getBlock().isSolid() || !free(place.clone().add(0, 1.6, 0), eye) || !free(place.clone().add(0, 1.1, 0), eye)) {
            return false;
        }
        float pixel = pixel(distance);
        for (int x : new int[] {-126, 0, 126}) {
            for (int y : new int[] {-124, 0, 124}) {
                Location corner = eye.clone().subtract(ahead.clone().multiply(distance))
                        .add(left.clone().multiply(shift(distance) + x * pixel)).add(0, y * pixel, 0);
                if (!free(eye, corner)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean free(Location from, Location to) {
        Vector way = to.toVector().subtract(from.toVector());
        return Stage.free(from, way) >= way.length() - 0.001;
    }

    // ── what is shown ────────────────────────────────────────────

    Player player() {
        return player;
    }

    Location stood() {
        return stood;
    }

    OculusMenu menu() {
        return menu;
    }

    boolean leaving() {
        return path.gone() > 0;
    }

    /** @return false when only the inventory screen can show it */
    boolean show(OculusMenu next) {
        if (leaving() || !window.show(next)) {
            return false;
        }
        menu = next;
        return true;
    }

    /** @param after when the player is back */
    void leave(Runnable after) {
        afterwards.add(after);
        if (!leaving()) {
            path.go();
            play(settings.close());
        }
    }

    List<Runnable> afterwards() {
        return afterwards;
    }

    /** @return false when it is over */
    boolean tick() {
        path.tick(pointer.across(), pointer.down());
        int age = path.age();
        if (age >= WARM_UP) {
            film();
        }
        pose(Stage.GLIDE);
        if (bars != null) {
            bars.tick(path.bars());
        } else if (age % 20 == 0) {
            actionBar.held(player, Component.empty());
        }
        if (age == PlusPath.TOUCHES) {
            play(settings.touch());
            player.spawnParticle(Particle.ELECTRIC_SPARK, stage.world(PlusPath.temple()), 7, 0.03, 0.03, 0.03, 0.12);
        }
        if (age == PlusPath.UNFOLDS && !leaving()) {
            window.fold(false, PlusPath.UNFOLDED - PlusPath.UNFOLDS);
            unfolded = true;
            play(gui.settings().gui().openSound());
            gui.load(player, menu);
        }
        if (path.gone() == 1 && unfolded) {
            window.fold(true, PlusPath.FOLDS);
        }
        if (path.gone() == PlusPath.FOLDS + 1) {
            window.remove();
        }
        if (unfolded && !leaving()) {
            window.tick();
            listen();
        }
        return path.gone() < PlusPath.OVER;
    }

    private void film() {
        boolean first = !looking;
        looking = true;
        if (path.age() <= PlusPath.STILL + 1 || first) {
            camera.move(path.age() >= PlusPath.STILL ? exact() : stage.world(path.view()), first);
        }
        if (first) {
            mouse = new Mouse(stage.plugin(), player, stood);
            actionBar.held(player, Component.empty()); // the game explains how to get off a vehicle
        }
        if (path.age() % 10 == WARM_UP) {
            FilmCamera.pretend(player, clicks, eye.clone().subtract(0, 1.5, 0));
        }
    }

    private Location exact() {
        Location still = eye.clone();
        still.setRotation(Location.normalizeYaw(stage.yaw + 180), 0);
        return still;
    }

    private void pose(int ticks) {
        var places = path.body();
        Puppet.turn(places, stage.yaw);
        stage.pose(places, ticks);
    }

    // ── input ────────────────────────────────────────────────────

    private void listen() {
        if (mouse == null) {
            return;
        }
        mouse.tick();
        Mouse.Look look = mouse.look();
        if (look != null && pointer.look(look.yaw(), look.pitch())) {
            window.point(pointer.x(), pointer.y());
        }
        for (Boolean right = mouse.click(); right != null && !leaving(); right = mouse.click()) {
            sneakUsed |= sneak;
            path.tap();
            window.click(right, sneak);
        }
    }

    /** A short bow closes the window; with a click it is what the shift key is in an inventory. */
    void input(Input input) {
        boolean now = input.isSneak();
        if (now && !sneak) {
            sneakAt = path.age();
            sneakUsed = false;
        } else if (!now && sneak && !sneakUsed && path.age() - sneakAt <= SHORT) {
            leave(() -> { });
        }
        sneak = now;
    }

    private void play(@Nullable SoundSpec sound) {
        if (sound != null) {
            sound.play(player);
        }
    }

    // ── the end ──────────────────────────────────────────────────

    /** Gives the player everything back. @param connected false when they have just left the server */
    void close(boolean connected) {
        player.getInventory().setHeldItemSlot(slot);
        actionBar.release(player);
        if (mouse != null) {
            mouse.stop();
        }
        if (bars != null) {
            bars.remove();
        }
        if (connected) {
            if (looking) {
                packets.restore(player);
            }
            camera.remove();
            player.sendActionBar(Component.empty());
        }
        window.remove();
        stage.clear();
        clicks.remove();
    }
}
