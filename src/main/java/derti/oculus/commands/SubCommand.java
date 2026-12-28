package derti.oculus.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;

/**
 * A {@code /oculus <name> ...} branch. Each feature contributes its own branch
 * (reload now; notes, route and implant in later stages) without touching the root command.
 */
public interface SubCommand {

    LiteralArgumentBuilder<CommandSourceStack> build();
}
