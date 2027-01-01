package derti.oculus.applications.npc;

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
import org.jspecify.annotations.Nullable;

/**
 * The answers of the player: see-through plates right in front of a camera that stands still, which unfold one after
 * another, and a bright one that slides to the chosen answer. Places are pixels from the middle of the screen as they
 * are with the usual field of view (70) and 270 pixels of height; Y goes up. Things that are created later lie on
 * top. Without the resource pack the plates are plain rectangles.
 */
final class TalkScreen {

    static final double DISTANCE = 0.3;
    static final float PIXEL = (float) (2 * Math.tan(Math.toRadians(35)) * DISTANCE / 270);
    /** Pixels of a text display are this big by themselves. */
    static final float SCALE = PIXEL / 0.025f;
    /** Blocks between two layers. */
    static final float LAYER = 0.0004f;

    private static final Color DARK = Color.fromARGB(190, 11, 13, 19);
    private static final int LEFT = 22;
    private static final int ROW = 16;
    /** From the left edge of a plate. */
    private static final int NUMBER_X = 6;
    private static final int ANSWER_X = 20;
    private static final int MARGIN = 5;
    /** Of a capital letter, above the lower edge of its line. */
    private static final float LETTER_MIDDLE = 5.5f;

    /** Ticks in which the bright plate goes to another answer. */
    private static final int STEP = 2;
    /** The client has seen where a plate begins. */
    private static final int SEEN = 3;
    private static final int UNFOLD = 4;
    private static final float FOLDED = 0.02f;
    /** Ticks a chosen answer stays. */
    private static final int KEPT = 12;

    private final JavaPlugin plugin;
    private final Player viewer;
    private final Location anchor;
    private final TalkLook look;
    private final boolean pack;

    private final List<TextDisplay> plates = new ArrayList<>();
    private final List<TextDisplay> bright = new ArrayList<>();
    private final List<TextDisplay> numbers = new ArrayList<>();
    private final List<TextDisplay> answers = new ArrayList<>();
    private List<String> options = List.of();
    /** Answers the player has heard already. */
    private List<Boolean> known = List.of();
    /** Ticks since one was chosen; 0: none is yet. */
    private int kept;
    private int width;
    private int selected;
    private int age;
    /** When the bright plate unfolds. */
    private int brightAt;

    /** @param camera where the camera stands */
    TalkScreen(JavaPlugin plugin, Player viewer, Location camera, TalkLook look, boolean pack) {
        this.look = look;
        this.plugin = plugin;
        this.viewer = viewer;
        this.pack = pack;
        anchor = camera.clone().add(camera.getDirection().multiply(DISTANCE));
        anchor.setYaw(Location.normalizeYaw(camera.getYaw() + 180));
        anchor.setPitch(-camera.getPitch());
    }

    void openMenu(List<String> texts, int choice) {
        openMenu(texts, texts.stream().map(text -> false).toList(), choice);
    }

    /** @param heard for every answer whether the player knows already what follows: such a one is dim */
    void openMenu(List<String> texts, List<Boolean> heard, int choice) {
        closeMenu();
        options = texts;
        known = heard;
        selected = choice;
        age = 0;
        brightAt = SEEN + choice;
        int size = HoloPanel.optionSize(ANSWER_X + MARGIN + texts.stream().mapToInt(TalkText::width).max().orElse(0));
        width = HoloPanel.OPTION_WIDTHS.get(size);
        for (int i = 0; i < texts.size(); i++) {
            plates.add(spawn(pack ? HoloPanel.option(look.glyph(), size, false, look.style().set) : Component.space(), plate(i, FOLDED, 0), DARK));
        }
        bright.add(spawn(pack ? HoloPanel.option(look.glyph(), size, true, look.style().set) : Component.space(), plate(selected, FOLDED, 1), solid(look.plain())));
        for (int i = 0; i < texts.size(); i++) {
            numbers.add(line(NUMBER_X, i, Integer.toString(i + 1)));
            answers.add(line(ANSWER_X, i, texts.get(i)));
        }
    }

    void tick() {
        if (kept > 0 && ++kept == KEPT - UNFOLD) {
            write(numbers.get(selected), Component.empty());
            write(answers.get(selected), Component.empty());
            move(bright.getFirst(), plate(selected, FOLDED, 1), UNFOLD);
            move(plates.get(selected), plate(selected, FOLDED, 0), UNFOLD);
        }
        if (kept > 0 || options.isEmpty() || age > SEEN + UNFOLD + options.size()) {
            return;
        }
        age++;
        if (age >= SEEN && age - SEEN < options.size()) {
            move(plates.get(age - SEEN), plate(age - SEEN, 1, 0), UNFOLD);
        }
        if (age == brightAt) {
            move(bright.getFirst(), plate(selected, 1, 1), UNFOLD);
        }
        paint();
    }

    void select(int choice) {
        selected = Math.floorMod(choice, options.size());
        if (age >= brightAt) {
            move(bright.getFirst(), plate(selected, 1, 1), STEP);
        }
        paint();
    }

    int selected() {
        return selected;
    }

    /** It is chosen: all the others go away, and a moment later this one, too. */
    void keep() {
        kept = 1;
        for (int i = 0; i < options.size(); i++) {
            if (i != selected) {
                write(numbers.get(i), Component.empty());
                write(answers.get(i), Component.empty());
                move(plates.get(i), plate(i, FOLDED, 0), UNFOLD);
            }
        }
    }

    /** Whether nothing is left to be seen of it. */
    boolean gone() {
        return kept >= KEPT;
    }

    /** Whether all answers can be read: a click that was meant for the words before must not choose one. */
    boolean open() {
        return !options.isEmpty() && age >= SEEN + UNFOLD + options.size() - 1;
    }

    /** Only what is on a plate that has unfolded. */
    private void paint() {
        for (int i = 0; i < Math.min(options.size(), age - SEEN - UNFOLD + 1); i++) {
            boolean chosen = i == selected && age >= brightAt + UNFOLD;
            boolean dim = known.get(i);
            TextColor number = pack ? look.accent() : look.plain();
            TextColor text = pack ? look.answer() : NamedTextColor.WHITE;
            TextColor faint = pack ? look.hint() : NamedTextColor.GRAY;
            write(numbers.get(i), Component.text(i + 1, chosen ? look.chosen() : dim ? faint : number));
            write(answers.get(i), Component.text(options.get(i), chosen ? look.chosen() : dim ? faint : text));
        }
    }

    private static void write(TextDisplay display, Component text) {
        if (!display.text().equals(text)) {
            display.text(text);
        }
    }

    void closeMenu() {
        for (List<TextDisplay> pieces : List.of(plates, bright, numbers, answers)) {
            pieces.forEach(TextDisplay::remove);
            pieces.clear();
        }
        options = List.of();
        known = List.of();
        kept = 0;
    }

    // ── pieces ───────────────────────────────────────────────────

    private float row(int option) {
        return look.style().answersY + ((options.size() - 1) / 2f - option) * ROW;
    }

    /** The plate of an answer. @param part of its width that has unfolded, from the left */
    private Transformation plate(int option, float part, int layer) {
        if (pack) { // a glyph whose middle is where the entity is
            float x = LEFT + part * (width / 2f - 0.5f);
            return new Transformation(new Vector3f(x * PIXEL, row(option) * PIXEL, layer * LAYER), new Quaternionf(),
                    new Vector3f(part * SCALE, SCALE, SCALE), new Quaternionf());
        }
        // The background of a text that is only a space: 5 by 10 pixels.
        float wide = width * part / 5;
        float high = HoloPanel.OPTION_HEIGHT / 10f;
        return new Transformation(new Vector3f((LEFT + width * part / 2 - 0.5f * wide) * PIXEL,
                (row(option) - HoloPanel.OPTION_HEIGHT / 2f) * PIXEL, layer * LAYER),
                new Quaternionf(), new Vector3f(wide * SCALE, high * SCALE, SCALE), new Quaternionf());
    }

    private TextDisplay line(int left, int option, String text) {
        float x = LEFT + left + TalkText.width(text) / 2f - 1;
        return spawn(Component.empty(), new Transformation(new Vector3f(x * PIXEL, (row(option) - LETTER_MIDDLE) * PIXEL, 3 * LAYER),
                new Quaternionf(), new Vector3f(SCALE), new Quaternionf()), null);
    }

    private static Color solid(TextColor color) {
        return Color.fromARGB(255, color.red(), color.green(), color.blue());
    }

    private static void move(TextDisplay display, Transformation to, int ticks) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(to);
    }

    /** @param rectangle color of the background for players without the pack */
    private TextDisplay spawn(Component text, Transformation place, @Nullable Color rectangle) {
        TextDisplay display = anchor.getWorld().spawn(anchor, TextDisplay.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setBillboard(Display.Billboard.FIXED);
            created.setBrightness(new Display.Brightness(15, 15));
            created.setAlignment(TextDisplay.TextAlignment.LEFT);
            created.setLineWidth(2000);
            created.setDefaultBackground(false);
            created.setBackgroundColor(pack || rectangle == null ? Color.fromARGB(0) : rectangle);
            created.setTransformation(place);
            created.text(text);
        });
        viewer.showEntity(plugin, display);
        return display;
    }
}
