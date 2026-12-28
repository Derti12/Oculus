package derti.oculus.applications.dossier;

import derti.oculus.config.ThemeSpec;
import derti.oculus.hud.HoloPanel;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Color;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/** Tells a player about their own implant: a panel unfolds in front of them and an eye opens on it. */
final class Notice extends Floating {

    private static final double DISTANCE = 1.6;
    private static final double BLOCKS = 1.15;
    private static final double MAX_DISTANCE = 5;
    private static final float TITLE_SIZE = 1.2f;
    private static final float LINE_SIZE = 0.85f;
    // Ticks since it appeared.
    private static final int WIDEN = 2;
    private static final int UNFOLD = WIDEN + 5;
    private static final int CONTENT = UNFOLD + 4;
    private static final int SHOW = CONTENT + 2;
    private static final int EYE = SHOW + 6;
    private static final int EYE_STEP = 3;
    // Ticks since it began to close.
    private static final int FOLDED = 4;
    private static final int GONE = FOLDED + 5;

    private final Component title;
    private final List<Component> lines;
    private final ThemeSpec theme;
    private final boolean pack;
    private final int closesAt;
    private final Part panel;
    private @Nullable Part eye;
    private int age;
    private int closingAt = -1;

    /**
     * @param title in pixel letters for players with the pack
     * @param lines already colored, at most two
     */
    Notice(JavaPlugin plugin, Player viewer, String title, List<Component> lines, ThemeSpec theme, boolean pack, int seconds) {
        super(plugin, viewer, DISTANCE, BLOCKS, HoloPanel.NOTICE_WIDTH, pack ? HoloPanel.NOTICE_HEIGHT : 0);
        this.title = pack ? HoloPanel.letters(title, theme.primary()) : Component.text(title, theme.primary());
        this.lines = lines;
        this.theme = theme;
        this.pack = pack;
        this.closesAt = EYE + seconds * 20;
        if (pack) {
            panel = glyph(facing(spot), HoloPanel.notice(theme.primary()), HoloPanel.NOTICE_WIDTH / 2f,
                    HoloPanel.NOTICE_HEIGHT / 2f, 0, 0.05f);
        } else {
            List<Component> all = new ArrayList<>(List.of(this.title));
            all.addAll(lines);
            panel = add(facing(spot), Component.join(JoinConfiguration.newlines(), all), 0, -all.size() * 5f, 0, 1, 0.05f);
            panel.display.setBackgroundColor(Color.fromARGB(150, 10, 14, 18));
        }
    }

    @Override
    boolean tick() {
        age++;
        if (!viewer.isOnline() || !viewer.getWorld().equals(spot.getWorld())) {
            remove();
            return false;
        }
        if (closingAt >= 0) {
            return tickClosing();
        }
        if (age > closesAt || viewer.getEyeLocation().distanceSquared(spot) > MAX_DISTANCE * MAX_DISTANCE) {
            closingAt = age;
            pose(1, LINE, FOLDED - 1);
            return true;
        }
        if (age == WIDEN) {
            pose(1, LINE, UNFOLD - WIDEN - 1);
        } else if (age == UNFOLD) {
            pose(1, 1, CONTENT - UNFOLD - 1);
        } else if (age == CONTENT && pack) {
            addContent();
        } else if (age == SHOW) {
            pose(1, 1, 3);
        }
        int step = (age - EYE) / EYE_STEP + 1;
        if (eye != null && age >= EYE && (age - EYE) % EYE_STEP == 0 && step < HoloPanel.EYES) {
            eye.display.text(HoloPanel.eye(theme.primary(), step));
        }
        if (age % 2 == 0) {
            turnToViewer();
        }
        return true;
    }

    private void addContent() {
        var at = panel.display.getLocation();
        float middle = HoloPanel.NOTICE_WIDTH / 2f;
        eye = glyph(at, HoloPanel.eye(theme.primary(), 0), middle, HoloPanel.NOTICE_EYE_Y, 0.008f);
        line(at, title, middle, HoloPanel.NOTICE_TITLE_Y, 0.008f, TITLE_SIZE);
        for (int i = 0; i < lines.size(); i++) {
            line(at, lines.get(i), middle, HoloPanel.NOTICE_LINES_Y + i * 10, 0.008f, LINE_SIZE);
        }
    }

    private boolean tickClosing() {
        int closing = age - closingAt;
        if (closing == FOLDED) {
            pose(0.05f, LINE, GONE - FOLDED - 1);
        }
        if (closing < GONE) {
            return true;
        }
        remove();
        return false;
    }
}
