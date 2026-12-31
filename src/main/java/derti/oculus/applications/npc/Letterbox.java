package derti.oculus.applications.npc;

import derti.oculus.hud.ActionBar;
import java.util.stream.StreamSupport;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.entity.Player;

/**
 * The black bars of a film: the title of a boss bar covers the upper edge of the screen, the line above the hotbar the
 * lower one. Both are glyphs of the pack that are only drawn higher or lower, so they lie on the screen whatever the
 * camera does.
 */
final class Letterbox {

    private static final Key FONT = Key.key("oculus", "film");
    /** Glyphs of a bar: from out of sight to the whole of it, see tools/Film.java. */
    static final int STEPS = 13;
    private static final int UPPER = 0xE000;
    private static final int LOWER = 0xE040;
    /** Other boss bars push it down; for so many of them there are glyphs that are higher. */
    private static final int MOST = 3;
    private static final int REFRESH = 20;

    private final Player viewer;
    private final ActionBar actionBar;
    private final BossBar bar = BossBar.bossBar(Component.empty(), 0, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
    private final int pushed;
    private int shown = -1;
    private int age;

    /** Whoever makes it holds the line above the hotbar. */
    Letterbox(Player viewer, ActionBar actionBar) {
        this.viewer = viewer;
        this.actionBar = actionBar;
        pushed = (int) Math.min(MOST, StreamSupport.stream(viewer.activeBossBars().spliterator(), false).count());
        viewer.showBossBar(bar);
    }

    /** @param part from 0, nothing, to 1 */
    void tick(double part) {
        int now = (int) Math.round(part * (STEPS - 1));
        if (now == shown && age++ % REFRESH != 0) {
            return;
        }
        if (now != shown) {
            bar.name(now == 0 ? Component.empty() : glyph(UPPER + pushed * STEPS + now));
        }
        shown = now;
        actionBar.held(viewer, now == 0 ? Component.empty() : glyph(LOWER + now));
    }

    private static Component glyph(int code) {
        String wide = Character.toString(code) + '\uF001';
        return Component.text(wide.repeat(3), NamedTextColor.WHITE).font(FONT).shadowColor(ShadowColor.none());
    }

    void remove() {
        viewer.hideBossBar(bar);
    }
}
