package derti.oculus.applications.npc;

import derti.oculus.config.Text;
import derti.oculus.hud.HoloPanel;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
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
 * A warning right before the eyes of the player: it comes in the middle and goes up to make room for the answers, see
 * {@link TalkScreen}, whose pixels it uses. The camera must stand still. Needs the resource pack. Only an implant can
 * show it; for others see {@link Thoughts}.
 */
final class Warning {

    /** Ticks since the beginning. */
    private static final int UNFOLDS = 3;
    private static final int MOVES = 22;
    private static final int UNFOLD = 5;
    private static final int GLIDE = 8;
    private static final int FLASH = 4;
    private static final int FLASHES = 5;

    private static final Vector3f MIDDLE = new Vector3f(0, 28, 1.2f);
    /** Above the answers, whose left edges are 22 pixels from the middle. */
    private static final Vector3f ABOVE = new Vector3f(22 + HoloPanel.WARNING_WIDTH / 2f, 56, 1);
    /** From the left edge of the plate. */
    private static final int TEXT_X = 33;
    private static final int TEXT_ROOM = HoloPanel.WARNING_WIDTH - TEXT_X - 6;
    private static final int LINES = 1;
    private static final int TITLE_Y = 3;
    private static final int LINE_Y = -9;

    private static final TextColor AMBER = TextColor.color(0xFFC24A);

    private record Piece(TextDisplay display, float x, float y, int layer) {
    }

    private final JavaPlugin plugin;
    private final Player viewer;
    private final Location anchor;
    private final Piece plate;
    private final List<Piece> pieces = new ArrayList<>();
    private int age;
    private boolean folded;

    /** @param camera where the camera stands, turned in steps of {@link Riddles#ANGLE} */
    Warning(JavaPlugin plugin, Player viewer, Location camera, String title, List<String> lines) {
        this.plugin = plugin;
        this.viewer = viewer;
        anchor = camera.clone().add(camera.getDirection().multiply(TalkScreen.DISTANCE));
        anchor.setYaw(Location.normalizeYaw(camera.getYaw() + 180));
        anchor.setPitch(-camera.getPitch());
        plate = piece(HoloPanel.warning(false), 0, 0, 4);
        text(title, AMBER, TITLE_Y);
        for (int i = 0; i < Math.min(LINES, lines.size()); i++) {
            text(lines.get(i), NamedTextColor.WHITE, LINE_Y);
        }
    }

    private void text(String text, TextColor color, int y) {
        String shown = Text.fit(text, TEXT_ROOM);
        piece(Component.text(shown, color), TEXT_X - HoloPanel.WARNING_WIDTH / 2f + TalkText.width(shown) / 2f - 1, y, 5);
    }

    /** Whether all of it can be read. */
    static boolean fits(String text) {
        return TalkText.width(text) <= TEXT_ROOM;
    }

    void tick() {
        age++;
        if (folded) {
            return;
        }
        if (age == UNFOLDS) {
            pieces.forEach(piece -> move(piece, MIDDLE, 1, UNFOLD));
        } else if (age == MOVES) {
            pieces.forEach(piece -> move(piece, ABOVE, 1, GLIDE));
        }
        int flash = (age - UNFOLDS - UNFOLD) / FLASH;
        if (age >= UNFOLDS + UNFOLD && flash <= FLASHES && (age - UNFOLDS - UNFOLD) % FLASH == 0) {
            plate.display().text(HoloPanel.warning(flash % 2 == 0 && flash < FLASHES));
        }
    }

    void fold() {
        if (!folded) {
            folded = true;
            pieces.forEach(piece -> move(piece, ABOVE, 0, UNFOLD));
        }
    }

    void remove() {
        pieces.forEach(piece -> piece.display().remove());
        pieces.clear();
    }

    /** @param at the middle of the plate, and how big it is there @param high from 0, folded to a line, to 1 */
    private static Transformation place(float x, float y, int layer, Vector3f at, float high) {
        float size = at.z * TalkScreen.SCALE;
        return new Transformation(new Vector3f((at.x + x * at.z) * TalkScreen.PIXEL, (at.y + y * at.z * high) * TalkScreen.PIXEL, layer * TalkScreen.LAYER),
                new Quaternionf(), high == 0 ? new Vector3f() : new Vector3f(size, size * high, size), new Quaternionf());
    }

    private static void move(Piece piece, Vector3f at, float high, int ticks) {
        piece.display().setInterpolationDelay(0);
        piece.display().setInterpolationDuration(ticks);
        piece.display().setTransformation(place(piece.x(), piece.y(), piece.layer(), at, high));
    }

    private Piece piece(Component text, float x, float y, int layer) {
        TextDisplay display = anchor.getWorld().spawn(anchor, TextDisplay.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setBillboard(Display.Billboard.FIXED);
            created.setBrightness(new Display.Brightness(15, 15));
            created.setLineWidth(2000);
            created.setDefaultBackground(false);
            created.setBackgroundColor(Color.fromARGB(0));
            created.setTransformation(place(x, y, layer, MIDDLE, 0.03f));
            created.text(text);
        });
        viewer.showEntity(plugin, display);
        Piece piece = new Piece(display, x, y, layer);
        pieces.add(piece);
        return piece;
    }
}
