package derti.oculus.applications.npc;

import derti.oculus.config.Text;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What the player thinks to themselves, before their eyes: only words. One thought comes quietly after another, each
 * below the one before, and they float a little. They hang above the answers, see {@link TalkScreen}, whose pixels
 * they use. The camera must stand still.
 */
final class Thoughts {

    /** Ticks between two thoughts, until one can be read, and for one way up or down. */
    private static final int NEXT = 30;
    private static final int COMES = 16;
    private static final int FLOATS = 34;
    private static final int SEEN = 3;
    private static final int LEAVES = 8;

    /** The middle of the lines is above that of the answers. */
    private static final float X = 118;
    private static final float TOP = 88;
    private static final float ROW = 15;
    private static final int ROOM = 190;
    /** Opacity as the game counts it; less than this counts as all of it. */
    private static final byte FAINT = 27;
    private static final byte WHOLE = -1;
    private static final byte OLDER = (byte) 170;
    private static final TextColor COLOR = TextColor.color(0xEDE6D8);

    private final List<TextDisplay> lines = new ArrayList<>();
    private final List<Component> texts = new ArrayList<>();
    private int age;
    private boolean fading;

    /** @param camera where the camera stands, turned in steps of {@link Riddles#ANGLE} */
    Thoughts(JavaPlugin plugin, Player viewer, Location camera, List<String> thoughts) {
        Location anchor = camera.clone().add(camera.getDirection().multiply(TalkScreen.DISTANCE));
        anchor.setYaw(Location.normalizeYaw(camera.getYaw() + 180));
        anchor.setPitch(-camera.getPitch());
        for (int i = 0; i < thoughts.size(); i++) {
            String text = Text.fit(thoughts.get(i), ROOM);
            Transformation place = place(i, -5);
            TextDisplay line = anchor.getWorld().spawn(anchor, TextDisplay.class, created -> {
                created.setVisibleByDefault(false);
                created.setPersistent(false);
                created.setBillboard(Display.Billboard.FIXED);
                created.setBrightness(new Display.Brightness(15, 15));
                created.setLineWidth(2000);
                created.setDefaultBackground(false);
                created.setBackgroundColor(Color.fromARGB(0));
                created.setShadowed(true);
                created.setTextOpacity(FAINT);
                created.setTransformation(place);
                created.text(Component.empty());
            });
            viewer.showEntity(plugin, line);
            lines.add(line);
            texts.add(Component.text(text, COLOR, TextDecoration.ITALIC));
        }
    }

    /** Whether all of it can be read. */
    static boolean fits(String text) {
        return TalkText.width(text) <= ROOM;
    }

    void tick() {
        age++;
        if (fading) {
            return;
        }
        for (int i = 0; i < lines.size(); i++) {
            TextDisplay line = lines.get(i);
            int since = age - SEEN - i * NEXT;
            if (since == 0) {
                line.text(texts.get(i));
                move(line, place(i, 0), WHOLE, COMES);
            } else if (since > 0 && since % FLOATS == 0) { // the newest thought is the loudest one
                boolean older = i + 1 < lines.size() && since > NEXT;
                move(line, place(i, since / FLOATS % 2 == 0 ? 0 : 1.6f), older ? OLDER : WHOLE, FLOATS);
            }
        }
    }

    void fade() {
        if (!fading) {
            fading = true;
            for (int i = 0; i < lines.size(); i++) {
                move(lines.get(i), place(i, 5), FAINT, LEAVES);
            }
        }
    }

    void remove() {
        lines.forEach(TextDisplay::remove);
        lines.clear();
    }

    private static Transformation place(int line, float higher) {
        return new Transformation(new Vector3f(X * TalkScreen.PIXEL, (TOP - line * ROW + higher) * TalkScreen.PIXEL, 4 * TalkScreen.LAYER),
                new Quaternionf(), new Vector3f(TalkScreen.SCALE), new Quaternionf());
    }

    private static void move(TextDisplay line, Transformation to, byte opacity, int ticks) {
        line.setInterpolationDelay(0);
        line.setInterpolationDuration(ticks);
        line.setTransformation(to);
        line.setTextOpacity(opacity);
    }
}
