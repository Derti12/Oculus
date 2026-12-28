package derti.oculus.gui.applications;

import derti.oculus.applications.radar.LocatorBarManager;
import derti.oculus.config.IconSpec;
import derti.oculus.config.LocatorBarSettings;
import derti.oculus.config.Text;
import derti.oculus.gui.GuiManager;
import derti.oculus.storage.RadarPrefs;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

/** Radar controls: on/off, everyone or friends only, contacts, marker color, invisibility. */
public final class RadarMenu extends RadarScreen {

    public RadarMenu(GuiManager gui, Player viewer, LocatorBarManager locatorBar) {
        super(gui, viewer, locatorBar);
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(layout().title());
    }

    @Override
    protected void draw(Player viewer) {
        LocatorBarSettings.Gui layout = layout();
        RadarPrefs prefs = locatorBar.prefs(viewer.getUniqueId());
        drawFrame();
        set(layout.statusSlot(), gui.items().build(layout.status()));

        List<String> note = locatorBar.isEnabledInWorld(viewer) ? List.of() : List.of(layout.worldDisabled());
        set(layout.toggleSlot(), gui.items().build(prefs.hidden() ? layout.toggleHidden() : layout.toggleShown(), note),
                click -> {
                    locatorBar.setHidden(click.player(), !prefs.hidden());
                    click(click.player());
                    gui.messages().send(click.player(), prefs.hidden() ? "locator-bar-shown" : "locator-bar-hidden");
                    render(click.player());
                });

        boolean friendsOnly = prefs.friendsOnly() && locatorBar.supportsMarkers();
        set(layout.modeSlot(), gui.items().build(friendsOnly ? layout.modeFriends() : layout.modeAll()), click -> {
            if (locatorBar.setFriendsOnly(click.player(), !friendsOnly)) {
                click(click.player());
            } else {
                deny(click.player());
                gui.messages().send(click.player(), "radar-mode-unsupported");
            }
            render(click.player());
        });

        set(layout.friendsSlot(), gui.items().build(layout.friends(),
                Placeholder.unparsed("count", Integer.toString(prefs.friends().size()))), click -> {
            click(click.player());
            show(click.player(), new RadarFriendsMenu(gui, click.player(), locatorBar));
        });

        set(layout.colorSlot(), gui.items().build(layout.color(),
                Placeholder.parsed("color", RadarColorMenu.nameOf(prefs.color(), settings()))), click -> {
            click(click.player());
            show(click.player(), new RadarColorMenu(gui, click.player(), locatorBar));
        });

        drawInvisible(viewer.getUniqueId(), prefs, layout);

        if (gui.access().check(viewer) == null) {
            drawBack(() -> gui.openMainMenu(viewer));
        }
    }

    private void drawInvisible(UUID viewerId, RadarPrefs prefs, LocatorBarSettings.Gui layout) {
        long cooldown = locatorBar.cooldownLeft(viewerId);
        boolean active = locatorBar.isInvisible(viewerId);
        IconSpec icon = active ? layout.invisibleOn() : cooldown > 0 ? layout.invisibleCooldown() : layout.invisibleOff();
        int seconds = settings().invisibleSeconds();
        long left = active ? prefs.invisibleUntil() - System.currentTimeMillis() : cooldown;
        boolean unlimited = active && prefs.invisibleUntil() == Long.MAX_VALUE;
        set(layout.invisibleSlot(), gui.items().build(icon,
                Placeholder.unparsed("left", unlimited ? layout.unlimited() : time(left)),
                Placeholder.unparsed("duration", seconds == 0 ? layout.unlimited() : time(seconds * 1000L)),
                Placeholder.unparsed("cooldown", time(settings().invisibleCooldownSeconds() * 1000L))), click -> {
            Player player = click.player();
            switch (locatorBar.toggleInvisible(player)) {
                case ON -> {
                    click(player);
                    gui.messages().send(player, "radar-invisible-on");
                }
                case OFF -> {
                    click(player);
                    gui.messages().send(player, "radar-invisible-off");
                }
                case COOLDOWN -> {
                    deny(player);
                    gui.messages().send(player, "radar-invisible-cooldown",
                            Placeholder.unparsed("left", time(locatorBar.cooldownLeft(player.getUniqueId()))));
                }
                case NO_PERMISSION -> {
                    deny(player);
                    gui.messages().send(player, "no-permission");
                }
            }
            render(player);
        });
    }

    /** {@code m:ss}, or {@code h:mm:ss} from an hour up; rounded up so it never shows 0:00 early. */
    static String time(long millis) {
        long seconds = Math.max(0L, (millis + 999L) / 1000L);
        return seconds >= 3600
                ? "%d:%02d:%02d".formatted(seconds / 3600, seconds / 60 % 60, seconds % 60)
                : "%d:%02d".formatted(seconds / 60, seconds % 60);
    }
}