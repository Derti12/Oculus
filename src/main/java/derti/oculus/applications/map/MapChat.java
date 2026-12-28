package derti.oculus.applications.map;

import derti.oculus.config.Messages;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/** Admin chat output for routes: the list, point details and delete confirmation, with buttons. */
public final class MapChat {

    public static final String COMMAND = "/oculus route";

    private final Messages messages;

    public MapChat(Messages messages) {
        this.messages = messages;
    }

    public void showList(Audience audience, List<Route> routes) {
        messages.send(audience, "route-list-header", Placeholder.unparsed("count", Integer.toString(routes.size())));
        if (routes.isEmpty()) {
            messages.send(audience, "route-list-empty");
        }
        for (Route route : routes) {
            messages.send(audience, "route-list-entry",
                    tags(route),
                    Placeholder.parsed("status", messages.raw(route.published() ? "route-status-published" : "route-status-draft")),
                    Placeholder.component("info", run("route-button-info", COMMAND + " info " + route.id())),
                    Placeholder.component("preview", run("route-button-preview", COMMAND + " preview " + route.id())),
                    Placeholder.component("delete", run("route-button-delete", COMMAND + " delete " + route.id())));
        }
    }

    public void showInfo(Audience audience, Route route) {
        messages.send(audience, "route-info-header", tags(route),
                Placeholder.parsed("status", messages.raw(route.published() ? "route-status-published" : "route-status-draft")),
                Placeholder.unparsed("length", Long.toString(Math.round(route.length()))));
        List<RoutePoint> points = route.points();
        if (points.isEmpty()) {
            messages.send(audience, "route-info-no-points",
                    Placeholder.component("add", suggest("route-button-add", COMMAND + " addpoint " + route.id())));
        }
        for (int i = 0; i < points.size(); i++) {
            RoutePoint point = points.get(i);
            Component remove = route.published() ? Component.empty()
                    : run("route-button-remove", COMMAND + " removepoint " + route.id() + " " + (i + 1));
            messages.send(audience, "route-info-point",
                    Placeholder.unparsed("number", Integer.toString(i + 1)),
                    Placeholder.unparsed("x", format(point.x())),
                    Placeholder.unparsed("y", format(point.y())),
                    Placeholder.unparsed("z", format(point.z())),
                    Placeholder.component("remove", remove));
        }
        Component action = route.published()
                ? run("route-button-unpublish", COMMAND + " unpublish " + route.id())
                : run("route-button-finish", COMMAND + " finish " + route.id());
        messages.send(audience, "route-info-footer", Placeholder.component("action", action),
                Placeholder.component("preview", run("route-button-preview", COMMAND + " preview " + route.id())));
    }

    public void confirmDelete(Audience audience, Route route) {
        messages.send(audience, "route-delete-confirm", tags(route),
                Placeholder.component("confirm", run("route-button-confirm", COMMAND + " delete " + route.id() + " confirm")));
    }

    private static TagResolver tags(Route route) {
        return TagResolver.resolver(
                Placeholder.unparsed("id", route.id()),
                Placeholder.unparsed("name", route.name()),
                Placeholder.unparsed("world", route.world()),
                Placeholder.unparsed("points", Integer.toString(route.points().size())));
    }

    /** Button placeholders for admin messages that offer the next step. */
    public TagResolver nextSteps(String routeId) {
        return TagResolver.resolver(
                Placeholder.component("add", suggest("route-button-add", COMMAND + " addpoint " + routeId)),
                Placeholder.component("info", run("route-button-details", COMMAND + " info " + routeId)),
                Placeholder.component("finish", run("route-button-finish", COMMAND + " finish " + routeId)),
                Placeholder.component("unpublish", run("route-button-unpublish", COMMAND + " unpublish " + routeId)));
    }

    private Component run(String labelKey, String command) {
        return messages.component(labelKey)
                .clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(Component.text(command));
    }

    private Component suggest(String labelKey, String command) {
        return messages.component(labelKey)
                .clickEvent(ClickEvent.suggestCommand(command))
                .hoverEvent(Component.text(command));
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
