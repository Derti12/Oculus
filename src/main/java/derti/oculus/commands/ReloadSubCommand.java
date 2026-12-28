package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import derti.oculus.Oculus;
import derti.oculus.Permissions;
import derti.oculus.config.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;

/** {@code /oculus reload}: reloads config.yml, closes open menus, re-reads players.yml if safe. */
public final class ReloadSubCommand implements SubCommand {

    private final Oculus plugin;
    private final Messages messages;

    public ReloadSubCommand(Oculus plugin, Messages messages) {
        this.plugin = plugin;
        this.messages = messages;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("reload")
                .requires(source -> source.getSender().hasPermission(Permissions.ADMIN))
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    Oculus.ReloadResult result = plugin.reloadOculus();
                    messages.send(sender, "reload-done",
                            Placeholder.unparsed("time", Long.toString(result.elapsedMs())),
                            Placeholder.unparsed("warnings", Integer.toString(result.warnings())));
                    if (!result.playersReloaded()) {
                        messages.send(sender, "reload-players-skipped");
                    }
                    return Command.SINGLE_SUCCESS;
                });
    }
}
