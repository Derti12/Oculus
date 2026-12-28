package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import derti.oculus.Permissions;
import derti.oculus.applications.virus.MechanicManager;
import derti.oculus.config.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /oculus mechanic add|remove <player>} for admins and {@code /oculus mechanic tool} for mechanics. */
public final class MechanicSubCommand implements SubCommand {

    private final MechanicManager mechanics;
    private final Messages messages;
    private final PlayerTargets targets;

    public MechanicSubCommand(MechanicManager mechanics, Messages messages, PlayerTargets targets) {
        this.mechanics = mechanics;
        this.messages = messages;
        this.targets = targets;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("mechanic")
                .requires(source -> isAdmin(source.getSender()) || isMechanic(source.getSender()))
                .then(VirusSubCommand.action(messages, targets, "add", this::add)
                        .requires(source -> isAdmin(source.getSender())))
                .then(VirusSubCommand.action(messages, targets, "remove", this::remove)
                        .requires(source -> isAdmin(source.getSender())))
                .then(Commands.literal("tool")
                        .requires(source -> isMechanic(source.getSender()))
                        .executes(context -> {
                            mechanics.giveTool((Player) context.getSource().getSender());
                            return Command.SINGLE_SUCCESS;
                        }));
    }

    private static boolean isAdmin(CommandSender sender) {
        return sender.hasPermission(Permissions.VIRUS_ADMIN);
    }

    private boolean isMechanic(CommandSender sender) {
        return sender instanceof Player player && mechanics.isMechanic(player);
    }

    private int add(CommandSender sender, PlayerTargets.Target target) {
        boolean changed = mechanics.setMechanic(target.uuid(), true);
        messages.send(sender, changed ? "mechanic-added" : "mechanic-already", Placeholder.unparsed("player", target.name()));
        return Command.SINGLE_SUCCESS;
    }

    private int remove(CommandSender sender, PlayerTargets.Target target) {
        boolean changed = mechanics.setMechanic(target.uuid(), false);
        messages.send(sender, changed ? "mechanic-removed" : "mechanic-missing", Placeholder.unparsed("player", target.name()));
        return Command.SINGLE_SUCCESS;
    }
}
