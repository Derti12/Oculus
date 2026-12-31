package derti.oculus.applications.npc;

import derti.oculus.config.BootSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.OculusMenu;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.ResourcePackTracker;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * One player with their Oculus open: they really stand where they stood, only their client sees them from the front.
 * The window is a usual one, so the mouse is the player's own; the camera leaves them the place to the right of it.
 */
final class PlusScene {

    /** The client learns about the things before it looks at them. */
    private static final int WARM_UP = 3;
    /** The window lights the player. */
    private static final int GLOW = 11;
    private static final Particle.DustOptions SPORES = new Particle.DustOptions(Color.fromRGB(0x7FE3FF), 0.5f);

    private final Player player;
    private final GuiManager gui;
    private final ActionBar actionBar;
    private final CameraPackets packets;
    private final BootSettings.Plus settings;
    private final Location stood;
    private final int slot;
    private final Stage stage;
    private final FilmCamera camera;
    private final @Nullable Letterbox bars;
    private final PlusPath path;
    private final @Nullable Onlookers onlookers;
    private final List<Runnable> afterwards = new ArrayList<>();
    /** The window that is opened first. */
    private final OculusMenu menu;
    private @Nullable Lens lens;
    private boolean opened;

    /** @param yaw where the player turns to */
    PlusScene(JavaPlugin plugin, Player player, OculusMenu menu, float yaw, PlusPath.Shot shot, GuiManager gui, SkinLibrary skins,
              ActionBar actionBar, CameraPackets packets, ResourcePackTracker packs, @Nullable PosePackets poses) {
        this.player = player;
        this.menu = menu;
        this.gui = gui;
        this.actionBar = actionBar;
        this.packets = packets;
        path = new PlusPath(shot);
        settings = gui.settings().boot().plus();
        stood = player.getLocation();
        slot = player.getInventory().getHeldItemSlot();

        player.closeInventory();
        player.clearActiveItem();
        player.getInventory().setHeldItemSlot(Conversation.NEUTRAL_SLOT);
        actionBar.hold(player);
        actionBar.held(player, Component.empty());

        Location place = stood.clone();
        place.setRotation(yaw, 0);
        stage = new Stage(plugin, player, place);
        String models = skins.wear(Conversation.skin(player));
        String worn = skins.ready(models) ? models : SkinLibrary.USUAL;
        stage.body(skins, worn);
        int near = stood.getBlock().getLightFromBlocks();
        int sky = stood.getBlock().getLightFromSky();
        stage.brightness(new Display.Brightness(Math.min(15, Math.max(GLOW, near)), sky));
        onlookers = settings.others() && poses != null
                ? new Onlookers(plugin, player, stood, skins, worn, packs, poses, new Display.Brightness(near, sky)) : null;
        camera = new FilmCamera(player, packets);
        bars = settings.bars() ? new Letterbox(player, actionBar) : null;
    }

    /** Whether nothing is between the camera and what it shows of the player: in a wide shot also their legs. */
    static boolean fits(Location place, PlusPath.Shot shot) {
        Location eye = world(place, shot.eye());
        if (eye.getBlock().isSolid()) {
            return false;
        }
        for (Vector3f part : shot.seen()) {
            Location from = world(place, part);
            Vector way = eye.toVector().subtract(from.toVector());
            if (Stage.free(from, way) < way.length() - 0.001) {
                return false;
            }
        }
        return true;
    }

    private static Location world(Location place, Vector3f at) {
        Vector ahead = Seat.way(place.getYaw());
        Vector left = new Vector(ahead.getZ(), 0, -ahead.getX());
        return place.clone().add(left.multiply(at.x)).add(ahead.multiply(at.z)).add(0, at.y, 0);
    }

    // ── what is shown ────────────────────────────────────────────

    Player player() {
        return player;
    }

    Location stood() {
        return stood;
    }

    private boolean leaving() {
        return path.gone() > 0;
    }

    /** @param after when the player is back */
    void leave(Runnable after) {
        afterwards.add(after);
        if (!leaving()) {
            path.go();
            if (onlookers != null) {
                onlookers.leave();
            }
            if (!menu.ofMycelium()) {
                play(settings.close());
            }
            shut();
        }
    }

    List<Runnable> afterwards() {
        return afterwards;
    }

    private @Nullable OculusMenu window() {
        return GuiManager.menuOf(player.getOpenInventory());
    }

    private void shut() {
        if (window() != null) {
            player.closeInventory();
        }
    }

    /** @return false when it is over */
    boolean tick() {
        OculusMenu window = window();
        path.tick(window != null && window.ofMycelium());
        if (onlookers != null) {
            onlookers.tick();
        }
        int age = path.age();
        if (age >= WARM_UP && age <= PlusPath.STILL + 1) {
            camera.move(stage.world(path.view()), age == WARM_UP);
        }
        if (age == WARM_UP) {
            lens = new Lens(stage.plugin(), player, Lens.Kind.CLEAR);
        } else if (lens != null) {
            lens.tick();
        }
        if (age >= WARM_UP - 1) { // before that the player looks out of the middle of it
            pose(age <= WARM_UP ? 0 : Stage.GLIDE);
        }
        if (bars != null) {
            bars.tick(path.bars());
        } else if (age % 20 == 0) {
            actionBar.held(player, Component.empty());
        }
        if (age == PlusPath.TOUCHES) {
            if (menu.ofMycelium()) { // no machine: its own sound was there already
                player.spawnParticle(Particle.DUST, stage.world(PlusPath.temple()), 6, 0.04, 0.04, 0.04, 0, SPORES);
            } else {
                play(settings.touch());
                player.spawnParticle(Particle.ELECTRIC_SPARK, stage.world(PlusPath.temple()), 7, 0.03, 0.03, 0.03, 0.12);
            }
        }
        if (age == PlusPath.OPENS && !leaving()) {
            opened = true;
            player.openInventory(menu.getInventory());
            if (!menu.ofMycelium()) {
                play(gui.settings().gui().openSound());
            }
            gui.load(player, menu);
        } else if (opened && window == null && !leaving()) { // the player has closed it
            leave(() -> { });
        }
        return path.gone() < PlusPath.OVER;
    }

    private void pose(int ticks) {
        var places = path.body();
        Puppet.turn(places, stage.yaw);
        stage.pose(places, ticks);
    }

    /** The player looks at the slot they have clicked, and presses the temple once more. */
    void clicked(int slot) {
        path.tap((slot % 9 - 4) / 4.0, (slot / 9 - 2.5) / 2.5);
    }

    private void play(@Nullable SoundSpec sound) {
        if (sound != null) {
            sound.play(player);
        }
    }

    // ── the end ──────────────────────────────────────────────────

    /** Gives the player everything back. @param connected false when they have just left the server */
    void close(boolean connected) {
        if (connected) {
            shut();
        }
        player.getInventory().setHeldItemSlot(slot);
        actionBar.release(player);
        if (lens != null) {
            lens.stop();
        }
        if (bars != null) {
            bars.remove();
        }
        if (connected) {
            if (path.age() >= WARM_UP) {
                packets.restore(player);
            }
            camera.remove();
            player.sendActionBar(Component.empty());
        }
        stage.clear();
        if (onlookers != null) {
            onlookers.close(); // after the hand has got back what it held
        }
    }
}
