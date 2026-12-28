package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import derti.oculus.Permissions;
import derti.oculus.applications.map.MapApp;
import derti.oculus.applications.map.MapChat;
import derti.oculus.applications.map.MapManager;
import derti.oculus.applications.map.Route;
import derti.oculus.applications.map.RouteTracker;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.OculusSettings;
import derti.oculus.config.RoutesSettings;
import derti.oculus.implant.AccessGuard;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /oculus route}: opens the map for players, {@code cancel} stops the current run;
 * everything else is admin route building and requires {@code oculus.routes.admin}.
 */
public final class RouteSubCommand implements SubCommand {

    private final MapManager maps;
    private final RouteTracker tracker;
    private final MapApp app;
    private final MapChat chat;
    private final AccessGuard access;
    private final Messages messages;
    private final ConfigManager config;

    public RouteSubCommand(MapManager maps, RouteTracker tracker, MapApp app, MapChat chat,
                           AccessGuard access, Messages messages, ConfigManager config) {
        this.maps = maps;
        this.tracker = tracker;
        this.app = app;
        this.chat = chat;
        this.access = access;
        this.messages = messages;
        this.config = config;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("route")
                .executes(this::openMap)
                .then(Commands.literal("cancel").executes(context ->
                        asPlayer(context, player -> tracker.cancel(player, "route-cancelled"))))
                .then(admin("list").executes(context -> {
                    chat.showList(context.getSource().getSender(), maps.all());
                    return Command.SINGLE_SUCCESS;
                }))
                .then(admin("create").then(Commands.argument("id", StringArgumentType.word())
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(this::create))))
                .then(admin("addpoint").then(routeId().executes(this::addPoint)))
                .then(admin("removepoint").then(routeId()
                        .then(Commands.argument("number", IntegerArgumentType.integer(1)).executes(this::removePoint))))
                .then(admin("finish").then(routeId().executes(this::finish)))
                .then(admin("unpublish").then(routeId().executes(this::unpublish)))
                .then(admin("delete").then(routeId()
                        .executes(context -> delete(context, false))
                        .then(Commands.literal("confirm").executes(context -> delete(context, true)))))
                .then(admin("info").then(routeId().executes(context ->
                        withRoute(context, route -> chat.showInfo(context.getSource().getSender(), route)))))
                .then(admin("preview").then(routeId().executes(this::preview)));
    }

    private int openMap(CommandContext<CommandSourceStack> context) {
        return asPlayer(context, player -> {
            OculusSettings.App layout = config.settings().apps().get(MapApp.ID);
            if (layout != null && !layout.enabled()) {
                messages.send(player, "app-disabled", Placeholder.parsed("app", layout.icon().name()));
                return;
            }
            if (access.ensure(player)) {
                app.open(player);
            }
        });
    }

    private int create(CommandContext<CommandSourceStack> context) {
        String id = StringArgumentType.getString(context, "id").toLowerCase(Locale.ROOT);
        String name = StringArgumentType.getString(context, "name");
        return asPlayer(context, admin -> {
            MapManager.Result result = maps.create(id, name, admin);
            if (result != MapManager.Result.OK) {
                report(admin, result, id);
                return;
            }
            tracker.preview(admin, id);
            messages.send(admin, "route-created", Placeholder.unparsed("id", id), Placeholder.unparsed("name", name.strip()),
                    Placeholder.unparsed("world", admin.getWorld().getName()), chat.nextSteps(id));
        });
    }

    private int addPoint(CommandContext<CommandSourceStack> context) {
        String id = routeIdArg(context);
        return asPlayer(context, admin -> {
            MapManager.Result result = maps.addPoint(id, admin.getLocation(), settings().maxPoints());
            if (result != MapManager.Result.OK) {
                report(admin, result, id);
                return;
            }
            Route route = maps.find(id).orElseThrow();
            tracker.preview(admin, id);
            var point = route.points().getLast();
            messages.send(admin, "route-point-added",
                    Placeholder.unparsed("id", id),
                    Placeholder.unparsed("number", Integer.toString(route.points().size())),
                    Placeholder.unparsed("x", String.format(Locale.ROOT, "%.1f", point.x())),
                    Placeholder.unparsed("y", String.format(Locale.ROOT, "%.1f", point.y())),
                    Placeholder.unparsed("z", String.format(Locale.ROOT, "%.1f", point.z())),
                    chat.nextSteps(id));
        });
    }

    private int removePoint(CommandContext<CommandSourceStack> context) {
        String id = routeIdArg(context);
        int number = IntegerArgumentType.getInteger(context, "number");
        CommandSender sender = context.getSource().getSender();
        MapManager.Result result = maps.removePoint(id, number);
        if (result != MapManager.Result.OK) {
            report(sender, result, id, Placeholder.unparsed("number", Integer.toString(number)));
            return 0;
        }
        messages.send(sender, "route-point-removed", Placeholder.unparsed("id", id),
                Placeholder.unparsed("number", Integer.toString(number)));
        maps.find(id).ifPresent(route -> chat.showInfo(sender, route));
        return Command.SINGLE_SUCCESS;
    }

    private int finish(CommandContext<CommandSourceStack> context) {
        String id = routeIdArg(context);
        CommandSender sender = context.getSource().getSender();
        MapManager.Result result = maps.finish(id, settings().minPoints());
        if (result != MapManager.Result.OK) {
            report(sender, result, id);
            return 0;
        }
        if (sender instanceof Player admin && tracker.isPreviewing(admin, id)) {
            tracker.stopPreview(admin);
        }
        messages.send(sender, "route-published", Placeholder.unparsed("id", id));
        return Command.SINGLE_SUCCESS;
    }

    private int unpublish(CommandContext<CommandSourceStack> context) {
        String id = routeIdArg(context);
        CommandSender sender = context.getSource().getSender();
        MapManager.Result result = maps.unpublish(id);
        if (result != MapManager.Result.OK) {
            report(sender, result, id);
            return 0;
        }
        tracker.stopAll(id);
        messages.send(sender, "route-unpublished", Placeholder.unparsed("id", id));
        return Command.SINGLE_SUCCESS;
    }

    private int delete(CommandContext<CommandSourceStack> context, boolean confirmed) {
        String id = routeIdArg(context);
        CommandSender sender = context.getSource().getSender();
        Optional<Route> route = maps.find(id);
        if (route.isEmpty()) {
            report(sender, MapManager.Result.NOT_FOUND, id);
            return 0;
        }
        if (!confirmed) {
            chat.confirmDelete(sender, route.get());
            return Command.SINGLE_SUCCESS;
        }
        tracker.stopAll(id);
        maps.delete(id);
        messages.send(sender, "route-deleted", Placeholder.unparsed("id", id));
        return Command.SINGLE_SUCCESS;
    }

    private int preview(CommandContext<CommandSourceStack> context) {
        String id = routeIdArg(context);
        return asPlayer(context, admin -> {
            if (maps.find(id).isEmpty()) {
                report(admin, MapManager.Result.NOT_FOUND, id);
                return;
            }
            if (tracker.isPreviewing(admin, id)) {
                tracker.stopPreview(admin);
                messages.send(admin, "route-preview-off", Placeholder.unparsed("id", id));
            } else {
                tracker.preview(admin, id);
                messages.send(admin, "route-preview-on", Placeholder.unparsed("id", id));
            }
        });
    }

    private void report(CommandSender sender, MapManager.Result result, String id, TagResolver... extra) {
        messages.send(sender, "route-error-" + result.name().toLowerCase(Locale.ROOT).replace('_', '-'),
                TagResolver.resolver(
                        Placeholder.unparsed("id", id),
                        Placeholder.unparsed("min", Integer.toString(settings().minPoints())),
                        Placeholder.unparsed("max", Integer.toString(settings().maxPoints())),
                        Placeholder.unparsed("world", maps.find(id).map(Route::world).orElse("—")),
                        chat.nextSteps(id),
                        TagResolver.resolver(extra)));
    }

    private int withRoute(CommandContext<CommandSourceStack> context, Consumer<Route> action) {
        String id = routeIdArg(context);
        Optional<Route> route = maps.find(id);
        if (route.isEmpty()) {
            report(context.getSource().getSender(), MapManager.Result.NOT_FOUND, id);
            return 0;
        }
        action.accept(route.get());
        return Command.SINGLE_SUCCESS;
    }

    private int asPlayer(CommandContext<CommandSourceStack> context, Consumer<Player> action) {
        if (!(context.getSource().getSender() instanceof Player player)) {
            messages.send(context.getSource().getSender(), "players-only");
            return 0;
        }
        action.accept(player);
        return Command.SINGLE_SUCCESS;
    }

    private static String routeIdArg(CommandContext<CommandSourceStack> context) {
        return StringArgumentType.getString(context, "id").toLowerCase(Locale.ROOT);
    }

    private RequiredArgumentBuilder<CommandSourceStack, String> routeId() {
        return Commands.argument("id", StringArgumentType.word()).suggests((context, builder) -> {
            String prefix = builder.getRemainingLowerCase();
            for (String id : maps.ids()) {
                if (id.startsWith(prefix)) {
                    builder.suggest(id);
                }
            }
            return builder.buildFuture();
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
        return Commands.literal(name).requires(source -> source.getSender().hasPermission(Permissions.ROUTES_ADMIN));
    }

    private RoutesSettings settings() {
        return config.settings().routes();
    }
}
