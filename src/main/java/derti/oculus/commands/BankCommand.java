package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import derti.oculus.Permissions;
import derti.oculus.applications.bank.BankApp;
import derti.oculus.applications.bank.BankManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * {@code /bank}, {@code /bank fine <player> <amount> [reason]}, {@code /bank pardon <player>} and
 * {@code /kazna}. {@code /bank pay|decline <id>} are for the buttons under an invoice in chat.
 */
public final class BankCommand {

    private final BankApp app;
    private final Messages messages;
    private final PlayerTargets targets;
    private final ConfigManager config;

    public BankCommand(BankApp app, Messages messages, PlayerTargets targets, ConfigManager config) {
        this.app = app;
        this.messages = messages;
        this.targets = targets;
        this.config = config;
    }

    public void register(JavaPlugin plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(bank().build(), "Your bank account", List.of());
            event.registrar().register(Commands.literal("kazna").requires(allowed(Permissions.TREASURY))
                    .executes(context -> withPlayer(context, app::openTreasury)).build(), "The treasury", List.of());
        });
    }

    private LiteralArgumentBuilder<CommandSourceStack> bank() {
        return Commands.literal("bank")
                .requires(source -> source.getSender().hasPermission(Permissions.BANK)
                        || source.getSender().hasPermission(Permissions.BANK_FINE))
                .executes(context -> withPlayer(context, app::open))
                .then(Commands.literal("fine").requires(allowed(Permissions.BANK_FINE))
                        .then(target().then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                .executes(context -> fine(context, ""))
                                .then(Commands.argument("reason", StringArgumentType.greedyString())
                                        .executes(context -> fine(context, StringArgumentType.getString(context, "reason")))))))
                .then(Commands.literal("pardon").requires(allowed(Permissions.BANK_FINE))
                        .then(target().executes(this::pardon)))
                .then(Commands.literal("pay").then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .executes(context -> withPlayer(context, player -> app.run(player,
                                () -> app.bank().payInvoice(player, IntegerArgumentType.getInteger(context, "id")))))))
                .then(Commands.literal("decline").then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .executes(context -> withPlayer(context, player -> app.run(player,
                                () -> app.bank().closeInvoice(player, IntegerArgumentType.getInteger(context, "id")))))));
    }

    private com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> target() {
        return Commands.argument("player", StringArgumentType.word()).suggests(targets.suggestions());
    }

    private static Predicate<CommandSourceStack> allowed(String permission) {
        return source -> source.getSender().hasPermission(permission);
    }

    private int fine(CommandContext<CommandSourceStack> context, String reason) {
        int amount = IntegerArgumentType.getInteger(context, "amount");
        int max = config.settings().bank().maxFine();
        CommandSender sender = context.getSource().getSender();
        if (amount > max) {
            messages.send(sender, "bank-ask-number", Placeholder.unparsed("max", Integer.toString(max)));
            return 0;
        }
        BankManager bank = app.bank();
        return bank.lookup(sender, StringArgumentType.getString(context, "player"))
                .filter(target -> bank.attempt(sender, () -> bank.fine(sender, target, amount, reason)))
                .isPresent() ? Command.SINGLE_SUCCESS : 0;
    }

    private int pardon(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        BankManager bank = app.bank();
        return bank.lookup(sender, StringArgumentType.getString(context, "player"))
                .filter(target -> bank.attempt(sender, () -> bank.pardon(sender, target)))
                .isPresent() ? Command.SINGLE_SUCCESS : 0;
    }

    private int withPlayer(CommandContext<CommandSourceStack> context, Consumer<Player> action) {
        if (!(context.getSource().getExecutor() instanceof Player player)) {
            messages.send(context.getSource().getSender(), "players-only");
            return 0;
        }
        action.accept(player);
        return Command.SINGLE_SUCCESS;
    }
}
