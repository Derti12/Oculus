package derti.oculus.gui.applications;

import derti.oculus.applications.map.MapManager;
import derti.oculus.applications.map.Route;
import derti.oculus.applications.map.RouteProgress;
import derti.oculus.applications.map.RouteTracker;
import derti.oculus.config.RoutesSettings;
import derti.oculus.config.Text;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;

/**
 * Route list. Shows only published routes (unfinished ones cannot be chosen), marks the
 * active and completed ones, and offers cancelling the current run from the header.
 */
public final class MapMenu extends FramedMenu {

    private final MapManager maps;
    private final RouteTracker tracker;
    private int page;

    public MapMenu(GuiManager gui, Player viewer, MapManager maps, RouteTracker tracker) {
        super(gui, viewer);
        this.maps = maps;
        this.tracker = tracker;
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(settings().gui().title());
    }

    @Override
    protected void draw(Player viewer) {
        RoutesSettings.Gui layout = settings().gui();
        drawFrame();

        Optional<RouteProgress> active = tracker.progress(viewer.getUniqueId());
        active.ifPresent(progress -> drawActive(progress, layout));

        List<Route> routes = maps.published();
        Set<String> completed = tracker.completed(viewer.getUniqueId());
        int perPage = layout.entrySlots().size();
        int pages = Math.max(1, (routes.size() + perPage - 1) / perPage);
        page = Math.clamp(page, 0, pages - 1);
        if (routes.isEmpty()) {
            set(layout.emptySlot(), gui.items().build(layout.empty()));
        }
        String activeId = active.map(RouteProgress::routeId).orElse(null);
        int from = page * perPage;
        for (int i = 0; i < perPage && from + i < routes.size(); i++) {
            Route route = routes.get(from + i);
            boolean isActive = route.id().equals(activeId);
            String status = isActive ? layout.statusActive()
                    : completed.contains(route.id()) ? layout.statusCompleted()
                    : layout.statusAvailable();
            String action = isActive ? layout.actionActive() : layout.actionStart();
            set(layout.entrySlots().get(i),
                    gui.items().build(layout.entry().withGlint(isActive), List.of(status, action), routeTags(route)),
                    click -> {
                        Player player = click.player();
                        gui.play(player, gui.settings().gui().clickSound());
                        gui.close(player);
                        if (!isActive) {
                            // Re-read: the route may have been withdrawn while the menu was open.
                            maps.find(route.id()).filter(Route::published).ifPresentOrElse(
                                    latest -> tracker.start(player, latest),
                                    () -> gui.messages().send(player, "route-unavailable",
                                            Placeholder.unparsed("name", route.name())));
                        }
                    });
        }

        drawPaging(page, pages, target -> {
            page = target;
            render(viewer);
        });
        drawBack(() -> gui.openMainMenu(viewer));
    }

    private void drawActive(RouteProgress progress, RoutesSettings.Gui layout) {
        Optional<Route> route = tracker.find(progress.routeId());
        String name = route.map(Route::name).orElse(progress.routeId());
        int total = route.map(r -> r.points().size()).orElse(0);
        set(layout.activeSlot(), gui.items().build(layout.active(),
                Placeholder.unparsed("name", name),
                Placeholder.unparsed("passed", Integer.toString(progress.nextPoint())),
                Placeholder.unparsed("total", Integer.toString(total))), click -> {
            tracker.cancel(click.player(), "route-cancelled");
            render(click.player());
        });
    }

    private static TagResolver routeTags(Route route) {
        return TagResolver.resolver(
                Placeholder.unparsed("name", route.name()),
                Placeholder.unparsed("points", Integer.toString(route.points().size())),
                Placeholder.unparsed("length", Long.toString(Math.round(route.length()))),
                Placeholder.unparsed("world", route.world()),
                Placeholder.unparsed("author", route.author()));
    }

    private RoutesSettings settings() {
        return gui.settings().routes();
    }
}
