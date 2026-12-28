package derti.oculus.applications.dossier;

import derti.oculus.hud.HoloPanel;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * A see-through panel in the air in front of one player. It is made of text displays that only this
 * player's client knows about: nobody else sees them, they have no hitbox and are never saved.
 * <p>
 * All parts stand at the same point and turn together; their places are translations. Places are
 * given in pixels of the panel from its upper left corner. Later parts must not be behind earlier
 * ones: the game draws them in this order.
 */
abstract class Floating {

    /** Height of a folded panel. */
    static final float LINE = 0.02f;
    /** Ticks a panel takes to turn. The client uses the glide time it knew before the movement. */
    static final int TURN = 3;
    /** From the entity to the middle of capital letters. */
    private static final float TEXT_MIDDLE = 5.5f;

    /** {@code x, y} in pixels from the middle of the panel, {@code z} in blocks. */
    static final class Part {

        final TextDisplay display;
        float x;
        float y;
        private final float z;
        private final float size;

        private Part(TextDisplay display, float x, float y, float z, float size) {
            this.display = display;
            this.x = x;
            this.y = y;
            this.z = z;
            this.size = size;
        }
    }

    protected final JavaPlugin plugin;
    protected final Player viewer;
    protected final Location spot;
    /** Size of the panel; 1 means that a pixel of it is {@link HoloPanel#PIXEL}. */
    protected final float scale;
    private final float middleX;
    private final float middleY;
    protected final List<Part> parts = new ArrayList<>();
    /** Things that do not fold with the panel: items and plain rectangles. */
    protected final List<Display> extras = new ArrayList<>();
    protected Vector readFrom;

    /**
     * @param distance from the eyes to the panel
     * @param blocks   width of the panel in the world
     * @param width    the same in pixels
     */
    Floating(JavaPlugin plugin, Player viewer, double distance, double blocks, float width, float height) {
        this(plugin, viewer, inFront(viewer.getEyeLocation(), distance), blocks, width, height);
    }

    /** @param spot where the middle of the panel is */
    Floating(JavaPlugin plugin, Player viewer, Location spot, double blocks, float width, float height) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.spot = spot;
        readFrom = viewer.getEyeLocation().toVector();
        scale = (float) (blocks / width / HoloPanel.PIXEL);
        middleX = width / 2f;
        middleY = height / 2f;
    }

    /** The place this far along a look, which is not taken too high or too low. */
    protected static Location inFront(Location look, double distance) {
        Location level = look.clone();
        level.setPitch(Math.clamp(look.getPitch(), -30f, 30f));
        return look.clone().add(level.getDirection().multiply(distance));
    }

    /** Called every tick. @return false when nothing is left */
    abstract boolean tick();

    void remove() {
        parts.forEach(part -> part.display.remove());
        parts.clear();
        extras.forEach(Display::remove);
        extras.clear();
    }

    /** A direction for parts at {@code from}, so that they face the player. */
    protected final Location facing(Location from) {
        Location result = from.clone();
        result.setDirection(readFrom.clone().subtract(spot.toVector()));
        return result;
    }

    // ── parts ────────────────────────────────────────────────────

    /** @param width part of the full width the glyph has at first */
    protected final Part glyph(Location at, Component glyph, float x, float y, float z, float width) {
        return add(at, glyph, x - middleX - 0.5f, middleY - y, z, 1, width);
    }

    protected final Part glyph(Location at, Component glyph, float x, float y, float z) {
        return glyph(at, glyph, x, y, z, 1);
    }

    /** One line of text around the point. */
    protected final Part line(Location at, Component text, float x, float y, float z, float size) {
        return add(at, text, x - middleX - 0.5f * size, middleY - y - TEXT_MIDDLE * size, z, size, 1);
    }

    /** Lines whose first letter is at the point. */
    protected final Part block(Location at, List<Component> lines, float x, float y, float z, float size) {
        int height = (lines.size() + 1) * 10 - 1;
        return add(at, block(lines), x - middleX + size * (HoloPanel.BLOCK / 2f - 1), middleY - y - size * (height - 10), z, size, 1);
    }

    protected static Component block(List<Component> lines) {
        Component text = HoloPanel.block();
        for (Component line : lines) {
            text = Component.empty().append(text).appendNewline().append(line);
        }
        return text;
    }

    protected final Part add(Location at, Component text, float x, float y, float z, float size, float width) {
        TextDisplay display = at.getWorld().spawn(at, TextDisplay.class, created -> {
            prepare(created);
            created.setAlignment(TextDisplay.TextAlignment.LEFT);
            created.setLineWidth(2000);
            created.setDefaultBackground(false);
            created.setBackgroundColor(Color.fromARGB(0));
            created.text(text);
            created.setTransformation(HoloPanel.place(x, y, z, size, scale, width, LINE));
        });
        viewer.showEntity(plugin, display);
        Part part = new Part(display, x, y, z, size);
        parts.add(part);
        return part;
    }

    /** An item as it looks in a slot; {@code pixels} is the size of its picture. */
    protected final ItemDisplay item(Location at, float x, float y, float z, float pixels) {
        float pixel = HoloPanel.PIXEL * scale;
        ItemDisplay display = at.getWorld().spawn(at, ItemDisplay.class, created -> {
            prepare(created);
            created.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI);
            // Items are drawn from behind, hence the half turn; almost flat, so that blocks stay in their slot.
            created.setTransformation(new Transformation(new Vector3f((x - middleX) * pixel, (middleY - y) * pixel, z),
                    new Quaternionf(), new Vector3f(pixels * pixel, pixels * pixel, 0.01f),
                    new Quaternionf().rotateY((float) Math.PI)));
        });
        viewer.showEntity(plugin, display);
        extras.add(display);
        return display;
    }

    /** A plain rectangle: the background of a text that is only a space, 5 by 10 pixels. */
    protected final Display rectangle(Location at, float x, float y, float z, float width, float height, Color color) {
        float pixel = HoloPanel.PIXEL * scale;
        float wide = width / 5;
        float high = height / 10;
        TextDisplay display = at.getWorld().spawn(at, TextDisplay.class, created -> {
            prepare(created);
            created.setDefaultBackground(false);
            created.setBackgroundColor(color);
            created.text(Component.space());
            created.setTransformation(new Transformation(
                    new Vector3f((x - middleX - 0.5f * wide) * pixel, (middleY - y - 5 * high) * pixel, z), new Quaternionf(),
                    new Vector3f(wide * scale, high * scale, scale), new Quaternionf()));
        });
        viewer.showEntity(plugin, display);
        extras.add(display);
        return display;
    }

    protected final void discard(Display extra) {
        extra.remove();
        extras.remove(extra);
    }

    protected final void discard(Part part) {
        part.display.remove();
        parts.remove(part);
    }

    private static void prepare(Display display) {
        display.setVisibleByDefault(false);
        display.setPersistent(false);
        display.setBillboard(Display.Billboard.FIXED);
        display.setBrightness(new Display.Brightness(15, 15));
        display.setTeleportDuration(TURN);
    }

    // ── movement ─────────────────────────────────────────────────

    /** Stretches the whole panel around its middle. */
    protected final void pose(float width, float height, int ticks) {
        parts.forEach(part -> pose(part, part.x, width, height, ticks));
    }

    protected final void pose(Part part, float x, float width, float height, int ticks) {
        part.display.setInterpolationDelay(0);
        part.display.setInterpolationDuration(ticks);
        part.display.setTransformation(HoloPanel.place(x, part.y, part.z, part.size, scale, width, height));
    }

    /** From pixels of the panel down from its upper edge to {@link Part#y}. */
    protected final float fromTop(float y) {
        return middleY - y;
    }

    protected final void move(Location to) {
        parts.forEach(part -> part.display.teleport(to));
        extras.forEach(extra -> extra.teleport(to));
    }

    protected final void glide(int ticks) {
        parts.forEach(part -> part.display.setTeleportDuration(ticks));
    }

    /** Takes the panel to another place in the same world. */
    protected final void stand(Location place) {
        spot.set(place.getX(), place.getY(), place.getZ());
        readFrom = viewer.getEyeLocation().toVector();
        move(facing(spot));
    }

    /**
     * The panel keeps its place and turns after the player.
     *
     * @return whether it had to
     */
    protected final boolean turnToViewer() {
        Vector eye = viewer.getEyeLocation().toVector();
        if (eye.distanceSquared(readFrom) < 0.0016 || eye.distanceSquared(spot.toVector()) < 0.04) {
            return false;
        }
        readFrom = eye;
        move(facing(spot));
        return true;
    }

    // ── geometry ─────────────────────────────────────────────────

    /** Where a point of the panel is in the world. */
    protected final Vector world(float x, float y) {
        float pixel = HoloPanel.PIXEL * scale;
        Vector[] axes = axes();
        return spot.toVector().add(axes[0].multiply((x - middleX) * pixel)).add(axes[1].multiply((middleY - y) * pixel));
    }

    /** Whether the player looks at this rectangle of the panel. */
    protected final boolean looksAt(float x, float y, float width, float height) {
        float[] at = pointer();
        return at != null && Math.abs(at[0] - x) <= width / 2 && Math.abs(at[1] - y) <= height / 2;
    }

    /** The point of the panel the player looks at, or null. */
    protected final float @Nullable [] pointer() {
        Vector[] axes = axes();
        Vector eye = viewer.getEyeLocation().toVector();
        Vector look = viewer.getEyeLocation().getDirection();
        double along = look.dot(axes[2]);
        if (along > -0.05) {
            return null; // looks away or along the panel
        }
        Vector hit = eye.clone().add(look.multiply(spot.toVector().subtract(eye).dot(axes[2]) / along)).subtract(spot.toVector());
        double pixel = HoloPanel.PIXEL * scale;
        return new float[] {(float) (hit.dot(axes[0]) / pixel) + middleX, middleY - (float) (hit.dot(axes[1]) / pixel)};
    }

    /** Right, up and towards the player. */
    private Vector[] axes() {
        Vector forward = facing(spot).getDirection();
        Vector right = new Vector(0, 1, 0).crossProduct(forward).normalize();
        return new Vector[] {right, forward.clone().crossProduct(right), forward};
    }
}
