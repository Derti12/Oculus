package derti.oculus.applications.npc;

import derti.oculus.config.SoundSpec;
import derti.oculus.hud.ActionBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.WeatherType;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Something a player sees in their sleep. They stand beside the bed all the time; what they see is in a black box high
 * above the world, where nothing else is, and only their client looks there. When it is over, they simply are awake.
 */
abstract class Vision {

    /** Above the highest block, so that neither clouds nor buildings are in the box. */
    private static final int ABOVE = 70;
    /** The client learns about the things before it looks at them. */
    private static final int WARM_UP = 3;
    /** The box is a model of three blocks. */
    private static final float BOX = 7.5f;

    final JavaPlugin plugin;
    final Player player;
    final ActionBar actionBar;
    final FilmCamera camera;
    /** The place up there. */
    final Location place;
    final Stage dark;
    private final CameraPackets packets;
    private final Location stood;
    private final int slot;
    private final boolean ignored;
    private int age;
    /** Whether the client sees through the camera already. */
    boolean looking;
    private boolean left;
    private boolean sneak;

    /** @param middle of the darkness, from the place up there */
    Vision(JavaPlugin plugin, Player player, float yaw, Vector3f middle, ActionBar actionBar, CameraPackets packets) {
        this.plugin = plugin;
        this.player = player;
        this.actionBar = actionBar;
        this.packets = packets;
        stood = player.getLocation();
        slot = player.getInventory().getHeldItemSlot();
        ignored = player.isSleepingIgnored();
        sneak = player.getCurrentInput().isSneak();

        player.closeInventory();
        player.clearActiveItem();
        player.getInventory().setHeldItemSlot(Conversation.NEUTRAL_SLOT);
        player.setSleepingIgnored(true); // the others can still sleep through the night
        player.setPlayerWeather(WeatherType.CLEAR); // rain falls up there too
        actionBar.hold(player);
        actionBar.held(player, Component.empty());

        place = stood.clone();
        place.setY(Math.max(stood.getWorld().getMaxHeight(), stood.getY()) + ABOVE);
        place.setRotation(yaw, 0);
        dark = new Stage(plugin, player, place);
        dark.move(dark.thing(SkinLibrary.item("dream/void")), middle, new Quaternionf(), new Vector3f(BOX), 0);
        dark.brightness(new Display.Brightness(15, 15));
        camera = new FilmCamera(player, packets);
    }

    final Player player() {
        return player;
    }

    final Location stood() {
        return stood;
    }

    final int age() {
        return age;
    }

    /** @return false when it is over */
    final boolean tick() {
        return !left && (++age < WARM_UP || film());
    }

    /** One tick of what is seen. @return false when it is over */
    abstract boolean film();

    abstract @Nullable SoundSpec sound(String id);

    /** Where the player hears it: their ears are at the camera. */
    final void play(String id, Vector3f from, float pitch) {
        SoundSpec sound = sound(id);
        if (sound != null) {
            sound.play(player, dark.world(from), sound.pitch() * pitch);
        }
    }

    // ── input ────────────────────────────────────────────────────

    void click() {
    }

    /** The wheel or a number key. */
    void slot(int wanted) {
    }

    /** Whoever sneaks wakes up. */
    void input(Input input) {
        left |= input.isSneak() && !sneak;
        sneak = input.isSneak();
    }

    // ── the end ──────────────────────────────────────────────────

    /** Gives the player everything back. @param connected false when they have just left the server */
    void close(boolean connected) {
        player.getInventory().setHeldItemSlot(slot);
        player.setSleepingIgnored(ignored);
        actionBar.release(player);
        if (connected) {
            player.resetPlayerWeather();
            if (looking) {
                packets.restore(player);
            }
            camera.remove();
            player.sendActionBar(Component.empty());
        }
        dark.clear();
    }
}
