package derti.oculus.gui;

import derti.oculus.app.AppContext;
import derti.oculus.app.OculusApp;
import derti.oculus.config.IconSpec;
import derti.oculus.config.OculusSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.config.Text;
import derti.oculus.implant.ImplantManager;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * The Oculus home screen. Built entirely from configuration: decorative grid, status panel,
 * one tile per {@code apps.<id>} entry, and the power button. Tiles reflect the real state of
 * each application: installed, not installed in this build, or disabled by the admin.
 */
final class MainMenu extends OculusMenu {

    private enum AppState { ONLINE, OFFLINE, DISABLED }

    /** Loading animation progress; {@code DONE} when everything is shown. */
    private static final int DONE = Integer.MAX_VALUE;
    /** The frame unfolds from the middle column to the edges in this many steps. */
    private static final int FRAME_STEPS = 5;

    /** Where the mycelium comes through between the tiles. */
    private static final int MYCELIUM = 31;

    private int step;
    /** Slot of an application a mushroom has grown over; it has to be picked first. -1: none. */
    private int covered = -1;
    /** It is being pulled off right now. */
    private boolean pulled;

    MainMenu(GuiManager gui, Player viewer, boolean animate) {
        super(gui, viewer);
        step = animate ? 0 : DONE;
        Overgrowth mycelium = gui.overgrowth();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (mycelium != null && mycelium.level(viewer) > 1 && random.nextInt(100) < mycelium.settings().symbiosis().coveredChance()) {
            List<Integer> tiles = gui.settings().apps().values().stream().filter(OculusSettings.App::enabled).map(OculusSettings.App::slot).toList();
            covered = tiles.isEmpty() ? -1 : tiles.get(random.nextInt(tiles.size()));
        }
    }

    /** Whether the loading animation is not over. */
    boolean loads() {
        return step != DONE;
    }

    /** Shows the next part of the menu. @return false when the animation is over */
    boolean bootStep(Player viewer) {
        if (step == DONE) {
            return false;
        }
        step++;
        int tiles = gui.settings().apps().size();
        int tile = step - FRAME_STEPS - 1;
        if (tile > tiles) {
            step = DONE;
        } else if (tile >= 0 && tile < tiles) {
            SoundSpec sound = gui.settings().boot().tileSound();
            if (sound != null) {
                float pitch = Math.min(2f, sound.pitch() + 0.08f * tile);
                new SoundSpec(sound.key(), sound.source(), sound.volume(), pitch).play(viewer);
            }
        }
        render(viewer);
        return step != DONE;
    }

    /** Takes away what the loading animation has not reached yet. */
    private void hideUnloaded(List<OculusSettings.App> layout, OculusSettings.MainMenu menu) {
        if (step == DONE) {
            return;
        }
        Map<Integer, Integer> appears = new HashMap<>();
        for (int slot = 0; slot < rows() * 9; slot++) {
            appears.put(slot, Math.abs(slot % 9 - 4) + 1);
        }
        appears.put(menu.statusSlot(), FRAME_STEPS);
        for (int i = 0; i < layout.size(); i++) {
            appears.put(layout.get(i).slot(), FRAME_STEPS + 1 + i);
        }
        appears.put(menu.closeSlot(), FRAME_STEPS + 1 + layout.size());
        appears.forEach((slot, at) -> {
            if (at > step) {
                clear(slot);
            }
        });
    }

    @Override
    protected int rows() {
        return gui.settings().mainMenu().rows();
    }

    @Override
    protected Component title(Player viewer) {
        OculusSettings settings = gui.settings();
        // U+E000 marks titles from before backgrounds were added in code.
        boolean custom = settings.mainMenu().titleResourcePack().indexOf('\uE000') < 0;
        String title = viewerHasPack() && custom
                ? settings.mainMenu().titleResourcePack()
                : settings.mainMenu().title();
        return Text.parse(title, Placeholder.unparsed("player", viewer.getName()));
    }

    @Override
    protected void draw(Player viewer) {
        OculusSettings settings = gui.settings();
        OculusSettings.MainMenu menu = settings.mainMenu();

        drawPattern(menu.pattern());

        List<OculusSettings.App> layout = settings.apps().values().stream()
                .sorted(Comparator.comparingInt(OculusSettings.App::order))
                .toList();
        int online = 0;
        for (OculusSettings.App app : layout) {
            if (drawTile(viewer, app, menu) == AppState.ONLINE) {
                online++;
            }
        }

        Overgrowth mycelium = gui.overgrowth();
        if (mycelium != null && mycelium.level(viewer) > 0 && mycelium.hasInterface(viewer) && !taken(layout, MYCELIUM)) {
            set(MYCELIUM, gui.items().build(mycelium.settings().gui().icon("tile")), click -> {
                mycelium.play(click.player(), "click");
                mycelium.open(click.player());
            });
        }

        set(menu.statusSlot(), statusIcon(viewer, menu, online, layout.size()));
        set(menu.closeSlot(), gui.items().build(menu.closeIcon()), click -> {
            gui.play(click.player(), gui.settings().gui().clickSound());
            gui.close(click.player());
        });
    }

    @Override
    protected Themes.Screen screen() {
        return Themes.Screen.MAIN;
    }

    @Override
    protected void drawn(Player viewer) {
        OculusSettings settings = gui.settings();
        hideUnloaded(settings.apps().values().stream()
                .sorted(Comparator.comparingInt(OculusSettings.App::order))
                .toList(), settings.mainMenu());
    }

    private static boolean taken(List<OculusSettings.App> layout, int slot) {
        return layout.stream().anyMatch(app -> app.slot() == slot);
    }

    private AppState drawTile(Player viewer, OculusSettings.App layout, OculusSettings.MainMenu menu) {
        Optional<OculusApp> installed = gui.apps().find(layout.id());
        AppState state = !layout.enabled() ? AppState.DISABLED
                : installed.isEmpty() ? AppState.OFFLINE
                : AppState.ONLINE;
        String statusLine = switch (state) {
            case ONLINE -> menu.statusOnline();
            case OFFLINE -> menu.statusOffline();
            case DISABLED -> menu.statusDisabled();
        };
        Overgrowth mycelium = gui.overgrowth();
        if (layout.slot() == covered && mycelium != null) {
            IconSpec icon = mycelium.settings().gui().icon("covered");
            set(covered, gui.items().build(pulled ? Uprooting.rooted(icon) : icon, Placeholder.component("app", Text.item(layout.icon().name()))), click -> {
                if (pulled) {
                    return;
                }
                pulled = true;
                render(click.player());
                mycelium.play(click.player(), "pull");
                gui.uproot(click.player(), this, () -> {
                    covered = -1;
                    mycelium.play(click.player(), "pick");
                    render(click.player());
                });
            });
            return state;
        }
        int badge = state == AppState.ONLINE ? installed.get().badge(viewer) : 0;
        List<String> lines = badge > 0
                ? List.of(statusLine, menu.badge().replace("<count>", Integer.toString(badge)))
                : List.of(statusLine);
        ItemStack icon = gui.items().build(badge > 0 ? layout.icon().withGlint(true) : layout.icon(), lines);
        if (badge > 0) {
            icon.setAmount(Math.min(badge, icon.getMaxStackSize()));
        }

        set(layout.slot(), icon, click -> {
            Player player = click.player();
            TagResolver appName = Placeholder.component("app", Text.item(layout.icon().name()));
            switch (state) {
                case DISABLED -> deny(player, "app-disabled", appName);
                case OFFLINE -> deny(player, "app-not-installed", appName);
                case ONLINE -> {
                    if (gui.launchBlocked(layout.id(), player)) {
                        return;
                    }
                    gui.play(player, gui.settings().gui().clickSound());
                    installed.get().launch(new AppContext(player, gui));
                }
            }
        });
        return state;
    }

    private void deny(Player player, String messageKey, TagResolver appName) {
        gui.play(player, gui.settings().gui().denySound());
        gui.messages().send(player, messageKey, appName);
    }

    private ItemStack statusIcon(Player viewer, OculusSettings.MainMenu menu, int online, int total) {
        OculusSettings.Gui guiSettings = gui.settings().gui();
        Optional<ImplantManager.ImplantInfo> implant = gui.implants().implant(viewer.getUniqueId());
        String serial = implant.map(ImplantManager.ImplantInfo::serial).orElse("—");
        String installedAt = implant
                .filter(info -> info.installedAt() > 0)
                .map(info -> guiSettings.dateFormat().format(
                        Instant.ofEpochMilli(info.installedAt()).atZone(guiSettings.zone())))
                .orElse("—");
        return gui.items().build(menu.statusIcon(),
                Placeholder.unparsed("player", viewer.getName()),
                Placeholder.unparsed("serial", serial),
                Placeholder.unparsed("installed_at", installedAt),
                Placeholder.unparsed("online", Integer.toString(online)),
                Placeholder.unparsed("total", Integer.toString(total)));
    }
}
