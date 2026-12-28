package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import derti.oculus.Permissions;
import derti.oculus.applications.dossier.DossierManager;
import derti.oculus.config.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

/** {@code /oculus dossier clear <player>}: removes an unsuitable motto. The player may be offline. */
public final class DossierSubCommand implements SubCommand {

    private final DossierManager dossier;
    private final Messages messages;
    private final PlayerTargets targets;

    public DossierSubCommand(DossierManager dossier, Messages messages, PlayerTargets targets) {
        this.dossier = dossier;
        this.messages = messages;
        this.targets = targets;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("dossier")
                .requires(source -> source.getSender().hasPermission(Permissions.ADMIN))
                .then(VirusSubCommand.action(messages, targets, "clear", (sender, target) -> {
                    messages.send(sender, dossier.clearMotto(target.uuid()) ? "dossier-motto-cleared" : "dossier-motto-none",
                            Placeholder.unparsed("player", target.name()));
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
