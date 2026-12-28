package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import derti.oculus.applications.contracts.ContractManager;
import derti.oculus.applications.contracts.ContractsApp;
import derti.oculus.config.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** {@code /oculus contract [create <item> <amount> | deliver | mail]}. */
public final class ContractSubCommand implements SubCommand {

    private final ContractsApp app;
    private final ContractManager contracts;
    private final Messages messages;

    public ContractSubCommand(ContractsApp app, ContractManager contracts, Messages messages) {
        this.app = app;
        this.contracts = contracts;
        this.messages = messages;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("contract")
                .executes(context -> run(context, app::open))
                .then(Commands.literal("create")
                        .then(Commands.argument("item", ArgumentTypes.itemStack())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                        .executes(context -> run(context, player -> contracts.create(player,
                                                context.getArgument("item", ItemStack.class).getType(),
                                                IntegerArgumentType.getInteger(context, "amount")))))))
                .then(Commands.literal("deliver").executes(context -> run(context, contracts::deliverHere)))
                .then(Commands.literal("mail").executes(context -> run(context, contracts::collect)));
    }

    private int run(CommandContext<CommandSourceStack> context, Consumer<Player> action) {
        if (!(context.getSource().getSender() instanceof Player player)) {
            messages.send(context.getSource().getSender(), "players-only");
            return 0;
        }
        if (!app.allowed(player)) {
            return 0;
        }
        action.accept(player);
        return Command.SINGLE_SUCCESS;
    }
}
