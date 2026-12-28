package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import derti.oculus.Permissions;
import derti.oculus.config.Messages;
import derti.oculus.storage.BackupManager;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;

/** {@code /oculus backup}: makes a copy of the data right now. */
public final class BackupSubCommand implements SubCommand {

    private final BackupManager backups;
    private final Messages messages;

    public BackupSubCommand(BackupManager backups, Messages messages) {
        this.backups = backups;
        this.messages = messages;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("backup")
                .requires(source -> source.getSender().hasPermission(Permissions.ADMIN))
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    boolean started = backups.run(made -> {
                        if (made == null) {
                            messages.send(sender, "backup-failed");
                        } else {
                            messages.send(sender, "backup-done",
                                    Placeholder.unparsed("file", made.file().getFileName().toString()),
                                    Placeholder.unparsed("size", Long.toString(Math.max(1, made.bytes() / 1024))));
                        }
                    });
                    messages.send(sender, started ? "backup-started" : "backup-busy");
                    return Command.SINGLE_SUCCESS;
                });
    }
}
