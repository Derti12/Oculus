package derti.oculus.applications.npc;

import derti.oculus.gui.OculusMenu;
import derti.oculus.gui.Pointer;
import derti.oculus.gui.Projection;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** The catalogue that hangs before the camera of a conversation, to the right of the player's face, and a mouse for it. */
final class Shelf {

    private static final double DISTANCE = 0.3;
    /** Pixels the picture is high at the usual field of view. */
    private static final float HIGH = 300;
    private static final float PIXEL = (float) (2 * Math.tan(Math.toRadians(35)) * DISTANCE / HIGH);
    /** The pixel of the booklet that is in the middle of the picture. */
    private static final float MIDDLE_X = -22;
    private static final float MIDDLE_Y = 90;
    private static final float SPEED = 3;
    /** The client has seen where it unfolds from. */
    private static final int SEEN = 3;
    private static final int UNFOLD = 5;
    private static final int TIMEOUT = 3 * 60 * 20;

    private final Projection window;
    private final Pointer pointer = new Pointer(-32, -10, 208, 190, SPEED);
    private final Mouse mouse;
    private int age;
    private int idle;

    /**
     * @param camera where it stands
     * @param feet   where the player stands
     */
    Shelf(JavaPlugin plugin, Player player, Location camera, Location feet, OculusMenu menu) {
        Location spot = camera.clone().add(camera.getDirection().multiply(DISTANCE));
        spot.setRotation(Location.normalizeYaw(camera.getYaw() + 180), -camera.getPitch());
        window = new Projection(plugin, player, spot, PIXEL, MIDDLE_X, MIDDLE_Y, new Projection.Room(-280, -50, 230, 230));
        window.origin(88, 90);
        window.show(menu);
        mouse = new Mouse(plugin, player, feet);
    }

    /** @return false when nobody has touched it for a long time */
    boolean tick() {
        age++;
        mouse.tick();
        if (age == SEEN) {
            window.fold(false, UNFOLD);
        }
        if (age < SEEN + UNFOLD) {
            while (mouse.click() != null) { // it was meant for the words before
                idle = 0;
            }
            return true;
        }
        window.tick();
        Mouse.Look look = mouse.look();
        if (look != null && pointer.look(look.yaw(), look.pitch())) {
            window.point(pointer.x(), pointer.y());
            idle = 0;
        }
        Boolean right = mouse.click();
        if (right != null) {
            idle = 0;
            window.click(right, false);
        }
        return ++idle < TIMEOUT;
    }

    void close() {
        mouse.stop();
        window.remove();
    }
}
