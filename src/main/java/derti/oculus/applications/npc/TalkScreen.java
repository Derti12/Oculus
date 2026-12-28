package derti.oculus.applications.npc;

import derti.oculus.config.ThemeSpec;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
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
 * What hangs right in front of a camera that stands still: the answers of the player and the plate
 * on the left. Places are pixels from the middle of the screen as they are with the usual field of
 * view (70) and 270 pixels of height; Y goes up. Things that are created later lie on top. Drawn like
 * the holograms of Oculus: a thin rail with numbered lines, in the colors of the player's theme.
 */
final class TalkScreen {

    private static final double DISTANCE = 0.3;
    private static final float PIXEL = (float) (2 * Math.tan(Math.toRadians(35)) * DISTANCE / 270);
    /** Pixels of a text display are this big by themselves. */
    private static final float SCALE = PIXEL / 0.025f;
    /** Blocks between two layers. */
    private static final float LAYER = 0.0004f;

    private static final Color DARK = Color.fromARGB(205, 11, 13, 19);
    /** Under all answers, so that a dim theme can be read before a bright sky. */
    private static final Color SHADE = Color.fromARGB(105, 11, 13, 19);
    /** The rail; the numbers and the answers are to the right of it. */
    private static final int RAIL = 20;
    private static final int MENU_X = 38;
    /** Of the first answer when there are four; more of them begin higher. */
    private static final int MENU_Y = -34;
    private static final int ROW = 13;
    /** Ticks in which the mark goes to another answer. */
    private static final int STEP = 2;

    private static final int PLATE_LEFT = -330;
    private static final int PLATE_RIGHT = -84;
    private static final int PLATE_TOP = 4;
    private static final int PLATE_TEXT = -207;
    private static final float PLATE_LETTERS = 0.85f;
    private static final int SLIDE = 8;

    private final JavaPlugin plugin;
    private final Player viewer;
    private final Location anchor;
    private final ThemeSpec theme;

    /** One thing and where it is. */
    private record Piece(TextDisplay display, float x, float y, float width, float height, int layer) {
    }

    private final List<Piece> menu = new ArrayList<>();
    private final List<TextDisplay> answers = new ArrayList<>();
    private final List<TextDisplay> numbers = new ArrayList<>();
    private final List<Piece> plate = new ArrayList<>();
    private List<String> options = List.of();
    private int selected;
    private int plateAge;
    private int plateTicks;

    /** @param camera where the camera stands */
    TalkScreen(JavaPlugin plugin, Player viewer, Location camera, ThemeSpec theme) {
        this.theme = theme;
        this.plugin = plugin;
        this.viewer = viewer;
        anchor = camera.clone().add(camera.getDirection().multiply(DISTANCE));
        anchor.setYaw(Location.normalizeYaw(camera.getYaw() + 180));
        anchor.setPitch(-camera.getPitch());
    }

    // ── answers ──────────────────────────────────────────────────

    /** @param texts the last one ends the conversation */
    void openMenu(List<String> texts, int choice) {
        closeMenu();
        options = texts;
        selected = choice;
        int top = row(0) + 6;
        int bottom = row(texts.size() - 1) - 5;
        int widest = texts.stream().mapToInt(TalkText::width).max().orElse(0);
        menu.add(rectangle(RAIL, 0, 10, 11, DARK, 1));
        menu.add(rectangle(RAIL, top, 1, top - bottom, solid(theme.muted()), 2));
        menu.add(rectangle(RAIL, 0, 2, 11, solid(theme.primary()), 3));
        menu.add(rectangle(RAIL, 0, 1, 11, solid(theme.muted()), 2));
        menu.add(rectangle(RAIL, top + 2, MENU_X - RAIL + widest + 8, top - bottom + 4, SHADE, 0));
        for (int i = 0; i < texts.size(); i++) {
            numbers.add(line(RAIL + 7, i, Integer.toString(i + 1)));
            answers.add(line(MENU_X, i, texts.get(i)));
        }
        paint(0);
    }

    private TextDisplay line(int left, int option, String text) {
        float x = left + TalkText.width(text) / 2f - 1;
        TextDisplay display = spawn(Component.empty(), new Transformation(new Vector3f(x * PIXEL, (row(option) - 5.5f) * PIXEL, 4 * LAYER),
                new Quaternionf(), new Vector3f(SCALE), new Quaternionf()), Color.fromARGB(0));
        display.setShadowed(true);
        return display;
    }

    private static Color solid(TextColor color) {
        return Color.fromARGB(255, color.red(), color.green(), color.blue());
    }
    private int row(int option) {
        return MENU_Y + (Math.max(4, options.size()) - 4 - option) * ROW;
    }

    void select(int choice) {
        selected = Math.floorMod(choice, options.size());
        paint(STEP);
    }

    int selected() {
        return selected;
    }

    private void paint(int ticks) {
        for (int i = 0; i < answers.size(); i++) {
            TextColor color = i == selected ? theme.primary() : i == answers.size() - 1 ? TextColor.lerp(0.5f, theme.muted(), theme.secondary()) : theme.secondary();
            answers.get(i).text(Component.text(options.get(i), color));
            numbers.get(i).text(Component.text(i + 1, i == selected ? theme.primary() : theme.muted()));
        }
        float width = MENU_X - RAIL + TalkText.width(options.get(selected)) + 4;
        float top = row(selected) + 6;
        place(menu.get(0), RAIL, top, width, 11, ticks);
        place(menu.get(2), RAIL, top, 2, 11, ticks);
        place(menu.get(3), RAIL + width, top, 1, 11, ticks);
    }
    void closeMenu() {
        menu.forEach(piece -> piece.display().remove());
        menu.clear();
        answers.forEach(TextDisplay::remove);
        answers.clear();
        numbers.forEach(TextDisplay::remove);
        numbers.clear();
    }

    // ── the plate ────────────────────────────────────────────────

    void showPlate(String title, List<String> lines, int seconds) {
        removePlate();
        float height = 15 + lines.size() * 10 * PLATE_LETTERS + 4;
        int width = PLATE_RIGHT - PLATE_LEFT;
        plate.add(rectangle(PLATE_LEFT, PLATE_TOP, width, height, DARK, 0));
        plate.add(rectangle(PLATE_LEFT, PLATE_TOP + 1, width, 1, solid(theme.muted()), 1));
        plate.add(rectangle(PLATE_LEFT, PLATE_TOP + 1, width, 1, solid(theme.primary()), 2));
        plate.add(rectangle(PLATE_RIGHT - 1, PLATE_TOP, 1, height, solid(theme.muted()), 1));
        plate.add(rectangle(PLATE_RIGHT - 2, PLATE_TOP - height + 9, 2, 9, solid(theme.primary()), 2));
        plate.add(text(Component.text(title, theme.primary(), TextDecoration.BOLD), 1, PLATE_TEXT,
                PLATE_TOP - 14, TalkText.width(title) + title.length(), 1));
        int longest = lines.stream().mapToInt(TalkText::width).max().orElse(1);
        plate.add(text(Component.text(String.join("\n", lines), NamedTextColor.WHITE), 1, PLATE_TEXT,
                PLATE_TOP - 13 - lines.size() * 10 * PLATE_LETTERS - 1, longest, PLATE_LETTERS));
        plateAge = 0;
        plateTicks = seconds * 20;
        plate.forEach(piece -> shift(piece, PLATE_LEFT / 2f, 0)); // beyond the edge of the screen
    }

    void tick() {
        if (plate.isEmpty()) {
            return;
        }
        plateAge++;
        if (plateAge == 3) { // the client has seen where it begins
            plate.forEach(piece -> shift(piece, 0, SLIDE));
        } else if (plateAge == 3 + SLIDE + 1) {
            // The bright line shrinks by itself until the plate goes; its left part is outside of the screen.
            Piece line = plate.get(2);
            place(line, PLATE_LEFT, PLATE_TOP + 1, -240 - PLATE_LEFT, 1, plateTicks - plateAge);
        } else if (plateAge == plateTicks) {
            plate.forEach(piece -> shift(piece, PLATE_LEFT / 2f, SLIDE));
        } else if (plateAge > plateTicks + SLIDE + 2) {
            removePlate();
        }
    }

    boolean plateShown() {
        return !plate.isEmpty() && plateAge < plateTicks;
    }

    private void removePlate() {
        plate.forEach(piece -> piece.display().remove());
        plate.clear();
    }

    void remove() {
        closeMenu();
        removePlate();
    }

    // ── pieces ───────────────────────────────────────────────────

    /** The background of a text that is only a space: 5 by 10 pixels. {@code x, y} is the upper left corner. */
    private Piece rectangle(float x, float y, float width, float height, Color color, int layer) {
        TextDisplay display = spawn(Component.space(), stretched(x, y, width, height, layer), color);
        return new Piece(display, x, y, width, height, layer);
    }

    private static Transformation stretched(float x, float y, float width, float height, int layer) {
        float wide = width / 5;
        float high = height / 10;
        return new Transformation(new Vector3f((x + width / 2 - 0.5f * wide) * PIXEL, (y - height) * PIXEL, layer * LAYER),
                new Quaternionf(), new Vector3f(wide * SCALE, high * SCALE, SCALE), new Quaternionf());
    }

    /** Lines that begin at {@code x}; {@code y} is the lower edge. Marked by a width of zero. */
    private Piece text(Component text, int layer, float x, float y, int width, float size) {
        float middle = x + size * (width / 2f - 1);
        TextDisplay display = spawn(text, letters(middle, y, size, layer), Color.fromARGB(0));
        return new Piece(display, middle, y, 0, size, layer);
    }

    private static Transformation letters(float x, float y, float size, int layer) {
        return new Transformation(new Vector3f(x * PIXEL, y * PIXEL, layer * LAYER + LAYER), new Quaternionf(),
                new Vector3f(size * SCALE), new Quaternionf());
    }

    private static void place(Piece piece, float x, float y, float width, float height, int ticks) {
        move(piece.display(), stretched(x, y, width, height, piece.layer()), ticks);
    }

    private static void shift(Piece piece, float by, int ticks) {
        move(piece.display(), piece.width() == 0 ? letters(piece.x() + by, piece.y(), piece.height(), piece.layer())
                : stretched(piece.x() + by, piece.y(), piece.width(), piece.height(), piece.layer()), ticks);
    }

    private static void move(TextDisplay display, Transformation to, int ticks) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(to);
    }

    private TextDisplay spawn(Component text, Transformation place, Color background) {
        TextDisplay display = anchor.getWorld().spawn(anchor, TextDisplay.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setBillboard(Display.Billboard.FIXED);
            created.setBrightness(new Display.Brightness(15, 15));
            created.setAlignment(TextDisplay.TextAlignment.LEFT);
            created.setLineWidth(2000);
            created.setDefaultBackground(false);
            created.setBackgroundColor(background);
            created.setTransformation(place);
            created.text(text);
        });
        viewer.showEntity(plugin, display);
        return display;
    }
}
