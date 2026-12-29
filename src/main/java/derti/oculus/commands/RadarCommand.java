package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import derti.oculus.Permissions;
import derti.oculus.applications.radar.LocatorBarManager;
import derti.oculus.applications.radar.RadarApp;
import derti.oculus.config.Messages;
import derti.oculus.implant.AccessGuard;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.ToIntBiFunction;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /radar [on|off|add <player>|remove <player>]}: radar settings of a player with an implant. */
public final class RadarCommand {

    private static final String TARGET = "player";

    private final LocatorBarManager locatorBar;
    private final RadarApp app;
    private final Messages messages;
    private final PlayerTargets targets;
    private final AccessGuard access;

    public RadarCommand(LocatorBarManager locatorBar, RadarApp app, Messages messages, PlayerTargets targets,
                        AccessGuard access) {
        this.locatorBar = locatorBar;
        this.app = app;
        this.messages = messages;
        this.targets = targets;
        this.access = access;
    }

    public void register(JavaPlugin plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(build().build(), "Your player radar settings", List.of()));
    }

    private LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("radar")
                .requires(source -> source.getSender().hasPermission(Permissions.RADAR))
                .executes(context -> withPlayer(context, player -> app.open(player)))
                .then(Commands.literal("on").executes(context -> withPlayer(context, player -> setHidden(player, false))))
                .then(Commands.literal("off").executes(context -> withPlayer(context, player -> setHidden(player, true))))
                .then(Commands.literal("add").then(Commands.argument(TARGET, StringArgumentType.word())
                        .suggests(targets.suggestions())
                        .executes(context -> withInput(context, this::add))))
                .then(Commands.literal("remove").then(Commands.argument(TARGET, StringArgumentType.word())
                        .executes(context -> withInput(context, this::remove))));
    }

    private void setHidden(Player player, boolean hidden) {
        locatorBar.setHidden(player, hidden);
        messages.send(player, hidden ? "locator-bar-hidden" : "locator-bar-shown");
    }

    private int add(Player player, String input) {
        Optional<PlayerTargets.Target> target = targets.resolve(input);
        if (target.isEmpty()) {
            messages.send(player, "player-not-found", Placeholder.unparsed("target", input));
            return 0;
        }
        LocatorBarManager.FriendResult result = locatorBar.addFriend(player, target.get().uuid(), target.get().name());
        String key = switch (result) {
            case ADDED -> "radar-friend-added";
            case ALREADY -> "radar-friend-already";
            case SELF -> "radar-friend-self";
            case FULL -> "radar-friends-full";
        };
        messages.send(player, key, Placeholder.unparsed("player", target.get().name()),
                Placeholder.unparsed("max", Integer.toString(locatorBar.maxFriends())));
        return result == LocatorBarManager.FriendResult.ADDED ? Command.SINGLE_SUCCESS : 0;
    }

    /** Looks only in the player's own list, so it also works after a contact changed their name. */
    private int remove(Player player, String input) {
        Optional<Map.Entry<UUID, String>> friend = locatorBar.prefs(player.getUniqueId()).friends().entrySet().stream()
                .filter(entry -> entry.getValue().equalsIgnoreCase(input))
                .findFirst();
        if (friend.isEmpty()) {
            messages.send(player, "radar-friend-missing", Placeholder.unparsed("player", input));
            return 0;
        }
        locatorBar.removeFriend(player, friend.get().getKey());
        messages.send(player, "radar-friend-removed", Placeholder.unparsed("player", friend.get().getValue()));
        return Command.SINGLE_SUCCESS;
    }

    private int withInput(CommandContext<CommandSourceStack> context, ToIntBiFunction<Player, String> action) {
        String input = StringArgumentType.getString(context, TARGET);
        int[] result = {0};
        withPlayer(context, player -> result[0] = action.applyAsInt(player, input));
        return result[0];
    }

    private int withPlayer(CommandContext<CommandSourceStack> context, java.util.function.Consumer<Player> action) {
        if (!(context.getSource().getExecutor() instanceof Player player)) {
            messages.send(context.getSource().getSender(), "players-only");
            return 0;
        }
        if (!access.ensure(player)) {
            return 0;
        }
        action.accept(player);
        return Command.SINGLE_SUCCESS;
    }
}