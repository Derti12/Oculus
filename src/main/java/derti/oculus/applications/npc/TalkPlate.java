package derti.oculus.applications.npc;

import derti.oculus.config.ThemeSpec;
import java.util.List;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * The plate on the left that tells what has happened. It is the title of a boss bar, so it stays where it is
 * whatever the camera does. Without the resource pack its text goes to the chat.
 */
final class TalkPlate {

    /** Ticks between two steps of the line that shows how long it stays. */
    private static final int STEP = 4;
    private static final int FOLDED_ROWS = 2;

    private final Player viewer;
    private final ThemeSpec theme;
    private final boolean pack;
    private final BossBar bar = BossBar.bossBar(Component.empty(), 0, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
    private String title = "";
    private List<String> rows = List.of();
    private int sign;
    private int ticks;
    private int age;
    private int visible;
    private boolean shown;

    TalkPlate(Player viewer, ThemeSpec theme, boolean pack) {
        this.viewer = viewer;
        this.theme = theme;
        this.pack = pack;
    }

    /** @param kind id of a sign, see {@link Catalog#SIGNS} */
    void show(String heading, List<String> lines, String kind, int seconds) {
        if (!pack) {
            Component text = Component.text(heading, theme.primary());
            for (String line : lines) {
                text = text.appendNewline().append(Component.text(line, NamedTextColor.WHITE));
            }
            viewer.sendMessage(text);
            return;
        }
        title = TalkText.cut(heading, TalkText.TITLE_ROOM);
        rows = TalkText.rows(lines);
        sign = Catalog.sign(kind);
        ticks = seconds * 20;
        age = 0;
        visible = 0;
        draw();
        if (!shown) {
            shown = true;
            viewer.showBossBar(bar);
        }
    }

    void tick() {
        if (!shown) {
            return;
        }
        age++;
        if (age >= ticks) { // folds twice as fast as it has opened
            if (visible == 0) {
                remove();
                return;
            }
            visible = Math.max(0, visible - FOLDED_ROWS);
            draw();
        } else if (visible < rows.size()) {
            visible++;
            draw();
        } else if (age % STEP == 0) {
            draw();
        }
    }

    /** Folds it, if it is there. */
    void hide() {
        ticks = Math.min(ticks, age);
    }

    private void draw() {
        bar.name(TalkText.plate(theme, sign, title, rows, visible, 1 - age / (double) Math.max(1, ticks)));
    }

    void remove() {
        if (shown) {
            shown = false;
            viewer.hideBossBar(bar);
        }
    }
}
