package derti.oculus.applications.dossier;

import derti.oculus.config.DossierSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.hud.HoloPanel;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.jspecify.annotations.Nullable;

/**
 * One dossier hanging in the air.
 * <p>
 * Life: a thin line flies out of the target, unfolds in front of the reader, the lines are typed.
 * It stays while the two players are near each other, moving along with the reader; at the end
 * everything folds back and returns to the target.
 */
final class Hologram extends Floating {

    // Ticks since the hologram was called. The client needs a moment between the appearance of a
    // display and the first smooth change of it.
    private static final int LAUNCH = 2;
    private static final int ARRIVED = LAUNCH + 6;
    private static final int UNFOLDED = ARRIVED + 4;
    private static final int CONTENT = UNFOLDED + 2;
    private static final int TYPING = CONTENT + 3;
    private static final int TICKS_PER_ROW = 2;
    private static final int SCAN_PERIOD = 70;
    private static final int SCAN_TIME = 40;
    // Ticks since it began to close.
    private static final int FOLDED = 4;
    private static final int GONE = FOLDED + 6;
    // The client uses the glide time it already knows when a position arrives, so it is always set
    // some ticks before the movement.
    private static final int FLIGHT = ARRIVED - LAUNCH;
    private static final int RETURN = GONE - FOLDED - 1;

    /** The player's own dossier closes when they walk away from it: there is nobody else to walk away from. */
    private static final double MAX_DISTANCE = 4.5;
    /** Blocks between the reader and the panel, beyond the usual ones, after which it moves along. */
    private static final double SLACK = 1;
    /** Radians between the dossier and the inventory; the frame has ornaments. */
    private static final double GAP = 0.09;
    private static final TextColor INFECTED = TextColor.color(0xFF5468);
    /** Width of the panel without the pack, in pixels, and how much smaller it looks. */
    private static final float PLAIN_WIDTH = 130;
    private static final double PLAIN_SIZE = 0.7;
    private static final float PLAIN_BUTTON_WIDTH = 90;
    private static final float PLAIN_BUTTON_HEIGHT = 12;
    private static final float PLAIN_BUTTON_STEP = 14;
    private static final float LUMI_SIZE = 0.75f;

    private final Player target;
    private final Content content;
    private final DossierSettings settings;
    private final ThemeSpec theme;
    private final boolean pack;
    private final boolean glitches;
    private final double distance;
    private List<Component> values;

    private final Part panel;
    private @Nullable Part rows;
    private @Nullable Part scan;
    private final List<Button> buttons = new ArrayList<>();
    private @Nullable InventoryPanel inventory;
    private int age;
    private int closingAt = -1;
    private int nextGlitch;
    private int glitchEnds = -1;

    /** What the buttons below the dossier do. */
    enum Action {
        TRANSFER, INVENTORY
    }

    private final class Button {

        private final Action action;
        private final float x;
        private final float y;
        private final float width = pack ? HoloPanel.BUTTON_WIDTH : PLAIN_BUTTON_WIDTH;
        private final float height = pack ? HoloPanel.BUTTON_HEIGHT : PLAIN_BUTTON_HEIGHT;
        private final Part part;
        private final Interaction hitbox;
        private boolean hot;

        /** @param row from the top, for players without the pack */
        private Button(Action action, int row) {
            this.action = action;
            Location at = panel.display.getLocation();
            if (pack) {
                x = HoloPanel.BUTTON_X;
                y = action == Action.TRANSFER ? HoloPanel.BUTTON_Y : HoloPanel.INVENTORY_BUTTON_Y;
                part = glyph(at, text(), x, y, 0.002f);
            } else {
                x = PLAIN_WIDTH / 2;
                y = plainHeight() / 2 + PLAIN_BUTTON_HEIGHT + row * PLAIN_BUTTON_STEP;
                part = line(at, text(), x, y, 0.002f, 1);
                part.display.setBackgroundColor(Color.fromARGB(150, 10, 14, 18));
            }
            float pixel = HoloPanel.PIXEL * scale;
            hitbox = at.getWorld().spawn(hitboxPlace(), Interaction.class, created -> {
                created.setVisibleByDefault(false);
                created.setPersistent(false);
                created.setResponsive(true);
                created.setInteractionWidth(width * pixel);
                created.setInteractionHeight(height * pixel);
            });
            viewer.showEntity(plugin, hitbox);
        }

        private Component text() {
            if (pack) {
                return action == Action.TRANSFER ? HoloPanel.button(frame(), hot) : HoloPanel.inventoryButton(frame(), hot);
            }
            String label = action == Action.TRANSFER ? settings.transferLabel() : settings.inventoryLabel();
            return Component.text(" " + label + " ", hot ? NamedTextColor.WHITE : theme.secondary());
        }

        /** A hitbox stands on the lower edge of the button. */
        private Location hitboxPlace() {
            return world(x, y + height / 2).toLocation(viewer.getWorld());
        }

        /** @param room pixels around the button that still count */
        private boolean pointed(float room) {
            return looksAt(x, y, width + room, height + room);
        }

        /** The button shines while the reader looks at it. */
        private void light() {
            boolean looks = pointed(0);
            if (looks != hot) {
                hot = looks;
                part.display.text(text());
            }
        }
    }

    /**
     * What is written on the hologram.
     *
     * @param motto    the target's own words, or null
     * @param values   already colored, in the order of {@link DossierSettings#rows()}
     * @param level    firmware whose frame is drawn
     * @param comment  what Lumi says, or null
     * @param transfer whether there is a button that sends money
     * @param inspect  whether there is a button that shows the inventory of the target
     */
    record Content(Component name, @Nullable Component motto, List<Component> values, boolean infected, int level,
                   @Nullable String comment, boolean transfer, boolean inspect) {
    }

    /** @param glitches the picture jumps from time to time: one of the two implants is infected */
    Hologram(JavaPlugin plugin, Player viewer, Player target, Content content, DossierSettings settings,
             ThemeSpec theme, boolean pack, boolean glitches) {
        // About the same part of the screen from any distance.
        this(plugin, viewer, target, content, settings, theme, pack, glitches,
                viewer.equals(target) ? 1.4 : Math.clamp(viewer.getEyeLocation().distance(chest(target)) * 0.62, 0.9, 1.5));
    }

    private Hologram(JavaPlugin plugin, Player viewer, Player target, Content content, DossierSettings settings,
                     ThemeSpec theme, boolean pack, boolean glitches, double distance) {
        super(plugin, viewer, distance, (pack ? 1 : PLAIN_SIZE) * distance * settings.size(),
                pack ? HoloPanel.WIDTH : PLAIN_WIDTH, pack ? HoloPanel.HEIGHT : 0);
        this.target = target;
        this.content = content;
        this.settings = settings;
        this.theme = theme;
        this.pack = pack;
        this.glitches = glitches;
        this.distance = distance;
        this.values = content.values();

        Location start = facing(chest(target));
        if (pack) {
            panel = glyph(start, HoloPanel.panel(content.level(), frame(), false), HoloPanel.WIDTH / 2f, HoloPanel.HEIGHT / 2f,
                    0, 0.05f);
        } else {
            List<Component> lines = plainLines();
            panel = add(start, Component.join(JoinConfiguration.newlines(), lines), 0, -plainHeight() / 2, 0, 1, 0.05f);
            panel.display.setBackgroundColor(Color.fromARGB(150, 10, 14, 18));
        }
        panel.display.setTeleportDuration(FLIGHT);
        nextGlitch = TYPING + 20;
        play(settings.open(), 1);
        viewer.spawnParticle(Particle.DUST, start.getX(), start.getY(), start.getZ(), 10, 0.18, 0.22, 0.18, 0, dust(0.7f));
    }

    Player target() {
        return target;
    }

    boolean closing() {
        return closingAt >= 0;
    }

    boolean isButton(Entity entity) {
        return buttons.stream().anyMatch(button -> button.hitbox.equals(entity));
    }

    /** The button the reader points at, or null: hitboxes are cubes and reach further than the pictures. */
    @Nullable Action pressed() {
        for (float room : new float[] {0, 4}) { // the buttons are close to each other: the exact one first
            for (Button button : buttons) {
                if (button.pointed(room)) {
                    return button.action;
                }
            }
        }
        return null;
    }

    /** Shows the inventory of the target next to the dossier, or folds it. */
    void toggleInventory() {
        if (inventory != null && !inventory.closing()) {
            inventory.close();
            return;
        }
        if (inventory != null) {
            inventory.remove();
        }
        inventory = new InventoryPanel(plugin, viewer, target, inventoryPlace(), inventoryWidth(), settings, theme, pack);
        play(settings.open(), 1.2f);
    }

    /** In blocks; its pixels are as big as those of a dossier drawn by the pack. */
    private double inventoryWidth() {
        return distance * settings.size() * HoloPanel.INVENTORY_WIDTH / HoloPanel.WIDTH;
    }

    /** As far from the reader as the dossier, right of it. */
    private Location inventoryPlace() {
        Vector eye = viewer.getEyeLocation().toVector();
        Vector way = spot.toVector().subtract(eye);
        double away = Math.max(0.3, Math.hypot(way.getX(), way.getZ()));
        double half = (pack ? HoloPanel.WIDTH : PLAIN_WIDTH) * HoloPanel.PIXEL * scale / 2;
        double angle = Math.atan(half / away) + Math.atan(inventoryWidth() / 2 / away) + GAP;
        return eye.add(way.rotateAroundY(-angle)).toLocation(viewer.getWorld());
    }

    /**
     * Writes what has changed since the hologram was called.
     *
     * @param now     in the order of the rows
     * @param inspect whether the reader may still look into the inventory
     */
    void refresh(List<Component> now, boolean inspect) {
        if (!inspect && inventory != null) {
            inventory.close();
        }
        if (closing() || age <= TYPING + TICKS_PER_ROW * DossierSettings.MAX_ROWS || now.equals(values)) {
            return;
        }
        values = now;
        if (!pack) {
            panel.display.text(Component.join(JoinConfiguration.newlines(), plainLines()));
        } else if (rows != null) {
            rows.display.text(block(typed(values.size())));
        }
    }

    /** Folds the hologram; it is gone some ticks later. */
    void close() {
        if (closing()) {
            return;
        }
        closingAt = age;
        removeHitboxes();
        if (inventory != null) {
            inventory.close();
        }
        glide(RETURN);
        pose(1, LINE, FOLDED - 1);
        play(settings.close(), 1);
    }

    @Override
    void remove() {
        removeHitboxes();
        if (inventory != null) {
            inventory.remove();
            inventory = null;
        }
        super.remove();
    }

    /** The pictures of the buttons fold together with the panel. */
    private void removeHitboxes() {
        buttons.forEach(button -> button.hitbox.remove());
        buttons.clear();
    }

    @Override
    boolean tick() {
        age++;
        if (!viewer.isOnline() || !viewer.getWorld().equals(spot.getWorld())) {
            remove();
            return false;
        }
        if (inventory != null && !inventory.tick()) {
            inventory = null;
        }
        if (closing()) {
            return tickClosing();
        }
        if (!readable()) {
            close();
            return true;
        }
        if (age >= LAUNCH && age <= ARRIVED) {
            fly();
        }
        if (age == ARRIVED) {
            pose(1, 1, UNFOLDED - ARRIVED);
        } else if (age == UNFOLDED) {
            glide(TURN);
            if (pack) {
                addContent();
            }
            if (content.transfer()) {
                buttons.add(new Button(Action.TRANSFER, 0));
            }
            if (content.inspect()) {
                buttons.add(new Button(Action.INVENTORY, buttons.size()));
            }
        } else if (age == CONTENT) {
            pose(1, 1, 3);
        }
        if (age >= TYPING && pack) {
            typeRows();
            moveScan();
        }
        if (age > UNFOLDED) {
            glitch();
            if (age % 2 == 0) {
                if (follow() || turnToViewer()) {
                    buttons.forEach(button -> button.hitbox.teleport(button.hitboxPlace()));
                }
                buttons.forEach(Button::light);
            }
        }
        return true;
    }

    private boolean readable() {
        return target.isOnline() && viewer.canSee(target) && target.getWorld().equals(spot.getWorld())
                && target.getLocation().distanceSquared(viewer.getLocation()) <= settings.closeDistance() * settings.closeDistance()
                && (!viewer.equals(target) || viewer.getEyeLocation().distanceSquared(spot) <= MAX_DISTANCE * MAX_DISTANCE);
    }

    /**
     * Two players may walk together with the dossier open: it is put between them again.
     *
     * @return whether it had to move
     */
    private boolean follow() {
        Location eye = viewer.getEyeLocation();
        double far = distance + SLACK;
        if (viewer.equals(target) || eye.distanceSquared(spot) <= far * far) {
            return false;
        }
        Vector way = chest(target).toVector().subtract(eye.toVector());
        if (way.lengthSquared() > 0.25) {
            eye.setDirection(way);
        }
        stand(inFront(eye, distance));
        if (inventory != null) {
            inventory.follow(inventoryPlace());
        }
        return true;
    }

    // ── movement ─────────────────────────────────────────────────

    private void fly() {
        if (age == LAUNCH) {
            move(facing(spot));
            pose(1, LINE, FLIGHT);
        }
        double progress = (age - LAUNCH) / (double) FLIGHT;
        Vector at = chest(target).toVector().multiply(1 - progress).add(spot.toVector().multiply(progress));
        viewer.spawnParticle(Particle.DUST, at.getX(), at.getY(), at.getZ(), 2, 0.04, 0.04, 0.04, 0, dust(0.5f));
    }

    private boolean tickClosing() {
        int closing = age - closingAt;
        if (closing == FOLDED) {
            for (Part part : List.copyOf(parts)) {
                if (part != panel) {
                    part.display.remove();
                    parts.remove(part);
                }
            }
            if (target.isOnline() && target.getWorld().equals(spot.getWorld())
                    && target.getLocation().distanceSquared(spot) < settings.closeDistance() * settings.closeDistance()) {
                move(facing(chest(target)));
            }
            pose(0.05f, LINE, RETURN);
        }
        if (closing < GONE) {
            return true;
        }
        remove();
        return false;
    }

    // ── parts ────────────────────────────────────────────────────

    /** The plates, the portrait, the name, the empty rows and the scanning line, folded until the next change. */
    private void addContent() {
        Location at = panel.display.getLocation();
        if (content.motto() != null) {
            glyph(at, HoloPanel.ribbon(frame()), HoloPanel.WIDTH / 2f, HoloPanel.RIBBON_Y, 0.002f);
        }
        if (content.comment() != null) {
            glyph(at, HoloPanel.lumiPlate(frame()), HoloPanel.LUMI_X, HoloPanel.LUMI_Y, 0.002f);
        }
        TextColor face = TextColor.lerp(0.45f, frame(), NamedTextColor.WHITE);
        float faceSize = HoloPanel.FACE_SIZE / 8;
        // One 8x8 character: its middle is 1 pixel right of and 6 pixels above the entity.
        Part portrait = add(at, Component.object(target).color(face),
                HoloPanel.FACE_X - HoloPanel.WIDTH / 2f - faceSize, HoloPanel.HEIGHT / 2f - HoloPanel.FACE_Y - 6 * faceSize,
                0.008f, faceSize, 1);
        portrait.display.setTextOpacity((byte) 225);
        block(at, List.of(content.name()), HoloPanel.TEXT_X, HoloPanel.NAME_Y, 0.012f, 1.3f);
        rows = block(at, typed(0), HoloPanel.TEXT_X, HoloPanel.ROWS_Y, 0.012f, 1);
        if (content.motto() != null) {
            line(at, content.motto(), HoloPanel.WIDTH / 2f, HoloPanel.RIBBON_Y, 0.012f, mottoSize(content.motto()));
        }
        if (content.comment() != null) {
            glyph(at, HoloPanel.lumi(), HoloPanel.LUMI_ICON_X, HoloPanel.LUMI_Y, 0.012f);
            List<Component> lines = lumiLines(content.comment()).stream()
                    .<Component>map(line -> Component.text(line, theme.secondary())).toList();
            float height = lines.size() * 10 * LUMI_SIZE - 2;
            block(at, lines, HoloPanel.LUMI_TEXT_X, HoloPanel.LUMI_Y - height / 2, 0.012f, LUMI_SIZE);
        }
        scan = glyph(at, HoloPanel.scan(frame()), HoloPanel.WIDTH / 2f, 0, 0.016f);
        scan.y = scanY(HoloPanel.SCAN_TOP);
    }

    /** A phrase of Lumi as it is written on her plate: at most two lines. */
    static List<String> lumiLines(String phrase) {
        List<String> lines = Text.wrap(phrase, DossierSettings.LUMI_LINE);
        return lines.size() <= 2 ? lines
                : List.of(lines.getFirst(), Text.shorten(lines.get(1) + " " + lines.get(2), DossierSettings.LUMI_LINE));
    }

    /** Long mottos are written smaller; six pixels is a wide letter. */
    private static float mottoSize(Component motto) {
        int length = PlainTextComponentSerializer.plainText().serialize(motto).length();
        return Math.min(1, HoloPanel.RIBBON_ROOM / (length * 6f));
    }

    private void typeRows() {
        int typed = (age - TYPING) / TICKS_PER_ROW + 1;
        if (rows != null && (age - TYPING) % TICKS_PER_ROW == 0 && typed <= values.size()) {
            rows.display.text(block(typed(typed)));
            play(settings.row(), 1 + 0.06f * typed);
        }
    }

    private List<Component> typed(int count) {
        List<Component> lines = new ArrayList<>();
        for (int i = 0; i < DossierSettings.MAX_ROWS; i++) {
            lines.add(i >= count ? Component.space()
                    : Component.empty().append(HoloPanel.label(settings.rows().get(i).label(), theme.secondary()))
                            .append(values.get(i)));
        }
        return lines;
    }

    // ── life of the picture ──────────────────────────────────────

    private void moveScan() {
        if (scan == null) {
            return;
        }
        int phase = (age - TYPING) % SCAN_PERIOD;
        if (phase == 0) {
            scan.y = scanY(HoloPanel.SCAN_TOP);
            pose(scan, scan.x, 1, 1, 0);
        } else if (phase == 2) {
            scan.y = scanY(HoloPanel.SCAN_BOTTOM);
            pose(scan, scan.x, 1, 1, SCAN_TIME);
        } else if (phase == SCAN_TIME + 4) {
            pose(scan, scan.x, 1, 0.001f, 0); // rests out of sight
        }
    }

    /** The bright row of the line is 1.5 pixels above the entity. */
    private float scanY(int y) {
        return fromTop(y) - 1.5f;
    }

    private void glitch() {
        if (!glitches) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (age >= nextGlitch) {
            nextGlitch = age + random.nextInt(14, 46);
            glitchEnds = age + 2;
            int jump = random.nextBoolean() ? 5 : -5;
            for (Part part : parts) {
                if (part != scan) {
                    pose(part, part.x + (part == panel ? 0 : jump), 1, 1, 0);
                }
            }
            if (pack) {
                panel.display.text(HoloPanel.panel(content.level(), frame(), true));
            }
        } else if (age == glitchEnds) {
            for (Part part : parts) {
                if (part != scan) {
                    pose(part, part.x, 1, 1, 0);
                }
            }
            if (pack) {
                panel.display.text(HoloPanel.panel(content.level(), frame(), false));
            }
        }
    }

    // ── details ──────────────────────────────────────────────────

    private List<Component> plainLines() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.text(settings.title(), frame()));
        lines.add(Component.text().append(Component.object(target)).append(Component.space()).append(content.name()).build());
        if (content.motto() != null) {
            lines.add(content.motto());
        }
        for (int i = 0; i < values.size(); i++) {
            lines.add(Component.text(settings.rows().get(i).label() + ": ", theme.secondary())
                    .append(values.get(i)));
        }
        if (content.comment() != null) {
            lumiLines(content.comment()).forEach(line -> lines.add(Component.text(line, theme.muted())));
        }
        return lines;
    }

    private float plainHeight() {
        return plainLines().size() * 10 - 1;
    }

    private static Location chest(Player player) {
        return player.getLocation().add(0, player.getHeight() * 0.62, 0);
    }

    private TextColor frame() {
        return content.infected() ? INFECTED : theme.primary();
    }

    private Particle.DustOptions dust(float size) {
        return new Particle.DustOptions(Color.fromRGB(frame().value()), size);
    }

    /** Only the reader hears it. */
    private void play(@Nullable SoundSpec sound, float pitch) {
        if (sound != null) {
            new SoundSpec(sound.key(), sound.source(), sound.volume(), Math.min(2f, sound.pitch() * pitch)).play(viewer);
        }
    }
}
