package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import derti.oculus.Permissions;
import derti.oculus.config.Messages;
import derti.oculus.gui.GuiManager;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import java.util.function.Predicate;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Root {@code /oculus} command, registered through Paper's Brigadier lifecycle API.
 * Brigadier provides tab completion for every literal and argument, and {@code requires}
 * hides branches the sender has no permission for.
 */
public final class OculusCommand {

    private static final String LABEL = "oculus";

    private final GuiManager gui;
    private final Messages messages;
    private final List<SubCommand> subCommands;
    private final Predicate<Player> instead;

    /** @param instead opens something else for a player who has no implant and never can have one */
    public OculusCommand(GuiManager gui, Messages messages, Predicate<Player> instead, List<SubCommand> subCommands) {
        this.instead = instead;
        this.gui = gui;
        this.messages = messages;
        this.subCommands = List.copyOf(subCommands);
    }

    public void register(JavaPlugin plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(build().build(), "Open the Oculus neural interface", List.of()));
    }

    private LiteralArgumentBuilder<CommandSourceStack> build() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(LABEL)
                .requires(source -> Permissions.ROOT_VISIBLE.stream().anyMatch(source.getSender()::hasPermission))
                .executes(this::open);
        for (SubCommand subCommand : subCommands) {
            root.then(subCommand.build());
        }
        return root;
    }

    private int open(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Player player = source.getExecutor() instanceof Player executor ? executor
                : source.getSender() instanceof Player sender ? sender
                : null;
        if (player == null) {
            CommandSender sender = source.getSender();
            messages.send(sender, "players-only");
            return 0;
        }
        if (!instead.test(player)) {
            gui.startSession(player);
        }
        return Command.SINGLE_SUCCESS;
    }
}
