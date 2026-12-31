package derti.oculus.gui;

import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.hud.HoloPanel;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * A window of Oculus that hangs in the world before a camera: the same casing, title, icons and own inventory as in the
 * inventory screen, and an arrow that points at them. It is made of displays that only its viewer sees.
 * <p>
 * All places are pixels of the window, counted like those of an inventory: 0, 0 is the upper left corner of the 176x222
 * window, and the casing sticks out of it. Every kind of thing has a layer of its own; the panel must hang exactly
 * across the camera, or the layers would shift.
 */
public final class Projection {

    /** How small it is while it is folded. */
    private static final float THIN = 0.02f;
    /** Between two layers, in pixels: little, or what is above would seem to lie elsewhere at the edge of the picture. */
    private static final float LAYER = 0.04f;
    /** Of the letters of a title: the same for all casings. */
    private static final int TITLE_X = 8;
    private static final int TITLE_TOP = 6;
    private static final int TITLE_BASE = 13;
    private static final int CAPTION_TOP = 128;
    /** Slots after those of the window: the own inventory, the hotbar last. */
    private static final int TRAY = 54;
    private static final int TRAY_SLOTS = 36;
    private static final int GLIDE = 2;

    private static final int CASING = 0;
    private static final int GROWTH = 1;
    private static final int TITLE = 2;
    /** The title of the bank has up to thirteen parts that lie on each other. */
    private static final int MARK = 18;
    private static final int ITEMS = 19;
    private static final int COUNTS = 21;
    private static final int LABELS = 22;
    private static final int TIP = 23;
    private static final int ARROW = 27;

    private static final Color LIGHT = Color.fromARGB(105, 255, 255, 255);
    private static final Color TIP_FILL = Color.fromARGB(244, 16, 10, 20);
    private static final TextColor INK = TextColor.color(0x404040);

    /** What the picture around the window leaves free, for tooltips. */
    public record Room(float left, float top, float right, float bottom) {
    }

    /** One display. The place is that of the entity, not of the picture. */
    private static final class Piece {

        private final Display display;
        private final int layer;
        private float x;
        private float y;
        private float wide;
        private float high;

        private Piece(Display display, int layer, float x, float y, float wide, float high) {
            this.display = display;
            this.layer = layer;
            this.x = x;
            this.y = y;
            this.wide = wide;
            this.high = high;
        }
    }

    private final JavaPlugin plugin;
    private final Player viewer;
    private final Location spot;
    private final float pixel;
    private final float middleX;
    private final float middleY;
    private final Room room;

    private final List<Piece> frame = new ArrayList<>();
    private final Map<Integer, Piece> icons = new HashMap<>();
    private final Map<Integer, Piece> counts = new HashMap<>();
    private final Map<Integer, ItemStack> contents = new HashMap<>();
    private final List<Piece> labels = new ArrayList<>();
    private List<OculusMenu.Label> written = List.of();
    private final List<Piece> tip = new ArrayList<>();
    private float tipWidth;
    private float tipHeight;
    private @Nullable Piece mark;
    private @Nullable Piece arrow;
    private @Nullable OculusMenu menu;
    /** -1: no slot that can be pointed at. */
    private int pointed = -1;
    private float x;
    private float y;
    /** Things lie on it only while it is open. */
    private boolean open;
    private int age;
    /** The point it unfolds from and folds back to. */
    private float foldX;
    private float foldY;

    /**
     * @param spot    where the pixel {@code middleX, middleY} of the window is, with the yaw and pitch towards the reader
     * @param pixel   size of a pixel in blocks
     */
    public Projection(JavaPlugin plugin, Player viewer, Location spot, float pixel, float middleX, float middleY, Room room) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.spot = spot;
        this.pixel = pixel;
        this.middleX = middleX;
        this.middleY = middleY;
        this.room = room;
        foldX = middleX;
        foldY = middleY;
    }

    public @Nullable OculusMenu menu() {
        return menu;
    }

    // ── the window ───────────────────────────────────────────────

    /**
     * Shows this window; the one before it is gone.
     *
     * @return false when there is no casing for it: only the inventory screen can show it
     */
    public boolean show(OculusMenu next) {
        OculusMenu.Look look = next.look();
        if (look == null) {
            return false;
        }
        List<Piece> before = List.copyOf(frame);
        frame.clear();
        contents.clear();
        menu = next;
        Themes.Casing casing = Themes.casing(look.theme(), look.screen());
        glyph(casing.glyph(), casing.left(), casing.width(), CASING);
        Component growth = Themes.growth(look.screen(), look.growth());
        if (growth != null) {
            glyph(growth, casing.bank() ? casing.left() : Themes.TERMINAL_LEFT, casing.bank() ? casing.width() : Themes.TERMINAL_WIDTH, GROWTH);
        }
        int layer = TITLE;
        for (Component part : casing.bank() ? look.title().children() : List.of(look.title())) {
            frame.add(block(List.of(part.colorIfAbsent(INK)), TITLE_X, TITLE_TOP, 1, layer));
            layer = Math.min(layer + 1, MARK - 1);
        }
        if (next.hasTray()) {
            frame.add(block(List.of(Component.translatable("container.inventory", INK)), TITLE_X, CAPTION_TOP, 1, TITLE));
        }
        remove(before);
        if (!open) {
            frame.forEach(piece -> move(piece, folded(piece), 0));
        }
        pointed = -1;
        refresh();
        point(x, y);
        return true;
    }

    /** A picture with its left edge at a pixel; its base is that of the title, as the font has it. */
    private void glyph(Component glyph, float left, float width, int layer) {
        frame.add(text(glyph, left + width / 2f - 0.5f, TITLE_BASE + 2, 1, layer));
    }

    /** Where it unfolds from, before it is shown for the first time, and where it goes in the end. */
    public void origin(float fromX, float fromY) {
        foldX = fromX;
        foldY = fromY;
    }

    private Transformation folded(Piece piece) {
        Vector3f at = new Vector3f((foldX - middleX) * pixel, (middleY - foldY) * pixel, piece.layer * LAYER * pixel)
                .add(new Vector3f((piece.x - foldX) * pixel, (foldY - piece.y) * pixel, 0).mul(THIN));
        Transformation all = transformation(piece, THIN, THIN);
        return new Transformation(at, all.getLeftRotation(), all.getScale(), all.getRightRotation());
    }

    /** Unfolds it out of its point, or folds it back; what lies on it is only there when it is open. */
    public void fold(boolean away, int ticks) {
        open = !away;
        frame.forEach(piece -> move(piece, away ? folded(piece) : transformation(piece, 1, 1), ticks));
        if (away) {
            clearThings();
        } else {
            refresh();
        }
    }

    /** Every tick. */
    public void tick() {
        if (++age % 2 == 0) {
            refresh();
        }
    }

    // ── what lies on it ──────────────────────────────────────────

    private void refresh() {
        if (menu == null || !open) {
            return;
        }
        Inventory inventory = menu.getInventory();
        for (int slot = 0; slot < TRAY; slot++) {
            put(slot, slot < inventory.getSize() ? inventory.getItem(slot) : null);
        }
        for (int slot = 0; slot < TRAY_SLOTS; slot++) {
            put(TRAY + slot, menu.hasTray() ? viewer.getInventory().getItem((slot + 9) % TRAY_SLOTS) : null);
        }
        List<OculusMenu.Label> now = menu.labels();
        if (!now.equals(written)) {
            remove(labels);
            labels.clear();
            now.forEach(label -> labels.add(block(List.of(label.text()), label.x(), label.y(), label.size(), LABELS)));
            written = List.copyOf(now);
        }
    }

    private void put(int slot, @Nullable ItemStack item) {
        ItemStack before = contents.get(slot);
        boolean empty = item == null || item.isEmpty();
        Piece icon = icons.get(slot);
        if (empty ? before == null && icon == null : item.equals(before)) {
            return;
        }
        Piece count = counts.remove(slot);
        if (count != null) {
            count.display.remove();
        }
        if (icon != null && (empty || before == null)) { // of another window it may be somewhere else
            icon.display.remove();
            icons.remove(slot);
            icon = null;
        }
        if (empty) {
            contents.remove(slot);
        } else {
            contents.put(slot, item.clone());
            float[] area = area(slot);
            float centerX = area[0] + area[2] / 2;
            float centerY = area[1] + area[3] / 2;
            if (icon == null) {
                icons.put(slot, icon(item, centerX, centerY));
            } else {
                ((ItemDisplay) icon.display).setItemStack(item);
            }
            if (item.getAmount() > 1) {
                String amount = Integer.toString(item.getAmount());
                Piece number = text(Component.text(amount), centerX + 9 - Text.width(amount) / 2f, centerY + 10, 1, COUNTS);
                ((TextDisplay) number.display).setShadowed(true);
                counts.put(slot, number);
            }
        }
        if (slot == pointed) {
            pointed = -1; // its tooltip is another one
            point(x, y);
        }
    }

    private float[] area(int slot) {
        if (slot >= TRAY) {
            int row = (slot - TRAY) / 9;
            return new float[] {7 + (slot - TRAY) % 9 * 18, row == 3 ? 197 : 139 + row * 18, 18, 18};
        }
        float[] own = menu == null ? null : menu.area(slot);
        return own != null ? own : new float[] {7 + slot % 9 * 18, 17 + slot / 9 * 18, 18, 18};
    }

    // ── the arrow ────────────────────────────────────────────────

    /** The arrow is here now. */
    public void point(float toX, float toY) {
        x = toX;
        y = toY;
        if (!open || menu == null) {
            return;
        }
        if (arrow == null) {
            arrow = text(Themes.ARROW, arrowX(), arrowY(), 1, ARROW);
        } else {
            arrow.x = arrowX();
            arrow.y = arrowY();
            place(arrow, 1, 1, GLIDE);
        }
        int now = -1;
        for (int slot = 0; slot < TRAY + (menu.hasTray() ? TRAY_SLOTS : 0) && now < 0; slot++) {
            float[] area = area(slot);
            if (x >= area[0] && x < area[0] + area[2] && y >= area[1] && y < area[1] + area[3]
                    && (contents.containsKey(slot) || slot < TRAY && menu.answers(slot))) {
                now = slot;
            }
        }
        if (now != pointed) {
            pointed = now;
            if (mark != null) {
                mark.display.remove();
                mark = null;
            }
            if (now >= 0) {
                float[] area = area(now);
                mark = rectangle(area[0] + 1, area[1] + 1, area[2] - 2, area[3] - 2, LIGHT, MARK);
            }
            remove(tip);
            tip.clear();
            ItemStack item = contents.get(now);
            if (item != null) {
                explain(item);
            }
        } else {
            tip.forEach(piece -> place(piece, 1, 1, GLIDE));
        }
    }

    /** The tip of the arrow is the upper left corner of its picture. */
    private float arrowX() {
        return x + Themes.ARROW_WIDTH / 2f - 0.5f;
    }

    private float arrowY() {
        return y + Themes.ARROW_ASCENT + 2;
    }

    /** @param sneaking counts as the key that is held in an inventory for that */
    public void click(boolean right, boolean sneaking) {
        if (open && menu != null && pointed >= 0 && pointed < TRAY) {
            menu.handleClick(viewer, pointed, right ? sneaking ? ClickType.SHIFT_RIGHT : ClickType.RIGHT
                    : sneaking ? ClickType.SHIFT_LEFT : ClickType.LEFT);
            refresh();
        }
    }

    // ── the tooltip ──────────────────────────────────────────────

    private void explain(ItemStack item) {
        var hidden = item.getData(DataComponentTypes.TOOLTIP_DISPLAY);
        if (hidden != null && hidden.hideTooltip()) {
            return;
        }
        List<Component> lines = new ArrayList<>(List.of(item.effectiveName().colorIfAbsent(TextColor.color(0xFFFFFF))));
        var lore = item.getData(DataComponentTypes.LORE);
        if (lore != null) {
            lore.lines().forEach(line -> lines.add(line.colorIfAbsent(TextColor.color(0xAA00AA))));
        }
        int width = 0;
        for (Component line : lines) {
            width = Math.max(width, Text.width(PlainTextComponentSerializer.plainText().serialize(line)));
        }
        if (width == 0) {
            return;
        }
        ThemeSpec theme = menu.look().theme();
        tipWidth = width + 7;
        tipHeight = lines.size() * 10 + 6;
        // On the usual side of the arrow, unless it would leave the picture there.
        float left = x + 10 + tipWidth > room.right() ? Math.max(room.left(), x - 6 - tipWidth) : x + 10;
        float top = Math.clamp(y - 10, room.top(), Math.max(room.top(), room.bottom() - tipHeight));
        TextColor edge = theme.secondary();
        tip.add(rectangle(left - 1, top - 1, tipWidth + 2, tipHeight + 2, Color.fromARGB(255, edge.red(), edge.green(), edge.blue()), TIP));
        tip.add(rectangle(left, top, tipWidth, tipHeight, TIP_FILL, TIP + 1));
        tip.add(block(lines, left + 4, top + 4, 1, TIP + 2));
    }

    // ── pieces ───────────────────────────────────────────────────

    /** @param x where the middle of the line is, half a pixel to the left; {@code y}: two pixels below the letters */
    private Piece text(Component text, float x, float y, float size, int layer) {
        return piece(TextDisplay.class, layer, x, y, size, size, created -> {
            created.setAlignment(TextDisplay.TextAlignment.LEFT);
            created.setLineWidth(2000);
            created.setDefaultBackground(false);
            created.setBackgroundColor(Color.fromARGB(0));
            created.text(text);
        });
    }

    /** Lines whose first letter is at the point. */
    private Piece block(List<Component> lines, float x, float y, float size, int layer) {
        Component text = HoloPanel.block();
        for (Component line : lines) {
            text = Component.empty().append(text).appendNewline().append(line);
        }
        return text(text, x + size * (HoloPanel.BLOCK / 2f - 1), y + size * (lines.size() * 10 - 1), size, layer);
    }

    /** The background of a text that is only a space, 5 by 10 pixels. */
    private Piece rectangle(float left, float top, float width, float height, Color color, int layer) {
        return piece(TextDisplay.class, layer, left + width / 2 - width / 10, top + height, width / 5, height / 10, created -> {
            created.setDefaultBackground(false);
            created.setBackgroundColor(color);
            created.text(Component.space());
        });
    }

    private Piece icon(ItemStack item, float centerX, float centerY) {
        return piece(ItemDisplay.class, ITEMS, centerX, centerY, 16, 16, created -> {
            created.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI);
            created.setItemStack(item);
        });
    }

    private <T extends Display> Piece piece(Class<T> type, int layer, float x, float y, float wide, float high, java.util.function.Consumer<T> with) {
        T display = spot.getWorld().spawn(spot, type, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setBillboard(Display.Billboard.FIXED);
            created.setBrightness(new Display.Brightness(15, 15));
            with.accept(created);
        });
        Piece piece = new Piece(display, layer, x, y, wide, high);
        display.setTransformation(transformation(piece, 1, 1));
        viewer.showEntity(plugin, display);
        return piece;
    }

    private Transformation transformation(Piece piece, float width, float height) {
        Vector3f at = new Vector3f((piece.x - middleX) * pixel, (middleY - piece.y) * pixel, piece.layer * LAYER * pixel);
        if (piece.display instanceof ItemDisplay) { // seen from behind, hence the half turn; almost flat, so that blocks stay in their slot
            return new Transformation(at, new Quaternionf(), new Vector3f(piece.wide * pixel * width, piece.high * pixel * height, LAYER * pixel),
                    new Quaternionf().rotateY((float) Math.PI));
        }
        float scale = pixel / HoloPanel.PIXEL;
        return new Transformation(at, new Quaternionf(), new Vector3f(piece.wide * scale * width, piece.high * scale * height, scale), new Quaternionf());
    }

    private void place(Piece piece, float width, float height, int ticks) {
        move(piece, transformation(piece, width, height), ticks);
    }

    private static void move(Piece piece, Transformation to, int ticks) {
        piece.display.setInterpolationDelay(0);
        piece.display.setInterpolationDuration(ticks);
        piece.display.setTransformation(to);
    }

    private static void remove(List<Piece> pieces) {
        pieces.forEach(piece -> piece.display.remove());
    }

    private void clearThings() {
        for (Map<Integer, Piece> things : List.of(icons, counts)) {
            remove(List.copyOf(things.values()));
            things.clear();
        }
        contents.clear();
        remove(labels);
        labels.clear();
        written = List.of();
        remove(tip);
        tip.clear();
        pointed = -1;
        for (Piece single : java.util.Arrays.asList(mark, arrow)) {
            if (single != null) {
                single.display.remove();
            }
        }
        mark = null;
        arrow = null;
    }

    public void remove() {
        clearThings();
        remove(frame);
        frame.clear();
        menu = null;
        open = false;
    }
}
