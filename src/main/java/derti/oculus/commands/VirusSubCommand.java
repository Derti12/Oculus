package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import derti.oculus.Permissions;
import derti.oculus.applications.virus.VirusManager;
import derti.oculus.config.Messages;
import derti.oculus.implant.ImplantManager;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.function.BiFunction;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;

/** {@code /oculus virus infect|cure|check <player>}. Targets may be offline. */
public final class VirusSubCommand implements SubCommand {

    static final String TARGET = "player";

    private final VirusManager virus;
    private final ImplantManager implants;
    private final Messages messages;
    private final PlayerTargets targets;

    public VirusSubCommand(VirusManager virus, ImplantManager implants, Messages messages, PlayerTargets targets) {
        this.virus = virus;
        this.implants = implants;
        this.messages = messages;
        this.targets = targets;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("virus")
                .requires(source -> source.getSender().hasPermission(Permissions.VIRUS_ADMIN))
                .then(action(messages, targets, "infect", this::infect))
                .then(action(messages, targets, "cure", (sender, target) ->
                        report(sender, target, virus.cure(target.uuid()) ? "virus-admin-cured" : "virus-admin-healthy")))
                .then(action(messages, targets, "check", (sender, target) ->
                        report(sender, target, virus.infected(target.uuid()) ? "virus-admin-infected" : "virus-admin-healthy")));
    }

    private int infect(CommandSender sender, PlayerTargets.Target target) {
        if (implants.implant(target.uuid()).isEmpty()) {
            return report(sender, target, "implant-not-installed");
        }
        return report(sender, target, virus.infect(target.uuid()) ? "virus-admin-done" : "virus-admin-infected");
    }

    private int report(CommandSender sender, PlayerTargets.Target target, String message) {
        messages.send(sender, message, Placeholder.unparsed("player", target.name()),
                Placeholder.unparsed("integrity", Integer.toString(virus.integrity(target.uuid()))));
        return Command.SINGLE_SUCCESS;
    }

    /** {@code <name> <player>}. */
    static LiteralArgumentBuilder<CommandSourceStack> action(Messages messages, PlayerTargets targets, String name,
            BiFunction<CommandSender, PlayerTargets.Target, Integer> handler) {
        return Commands.literal(name).then(Commands.argument(TARGET, StringArgumentType.word())
                .suggests(targets.suggestions())
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    String input = StringArgumentType.getString(context, TARGET);
                    return targets.resolve(input).map(target -> handler.apply(sender, target)).orElseGet(() -> {
                        messages.send(sender, "player-not-found", Placeholder.unparsed("target", input));
                        return 0;
                    });
                }));
    }
}
