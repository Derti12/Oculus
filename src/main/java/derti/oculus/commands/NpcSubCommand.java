package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import derti.oculus.Permissions;
import derti.oculus.applications.npc.Npc;
import derti.oculus.applications.npc.NpcManager;
import derti.oculus.config.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jspecify.annotations.Nullable;

/** {@code /oculus npc add|remove|list}: the mechanic stands where the admin stands and looks the same way. */
public final class NpcSubCommand implements SubCommand {

    private static final int REACH = 8;

    private final NpcManager npcs;
    private final Messages messages;

    public NpcSubCommand(NpcManager npcs, Messages messages) {
        this.npcs = npcs;
        this.messages = messages;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("npc")
                .requires(source -> source.getSender().hasPermission(Permissions.NPC_ADMIN))
                .then(Commands.literal("add").executes(this::add))
                .then(Commands.literal("remove").executes(this::remove))
                .then(Commands.literal("list").executes(this::list));
    }

    private int add(CommandContext<CommandSourceStack> context) {
        Player player = player(context);
        if (player == null) {
            return 0;
        }
        Npc npc = Npc.at(player.getLocation());
        messages.send(player, npcs.add(npc) ? "npc-added" : "npc-already", tags(npc));
        return Command.SINGLE_SUCCESS;
    }

    /** The nearest one. */
    private int remove(CommandContext<CommandSourceStack> context) {
        Player player = player(context);
        if (player == null) {
            return 0;
        }
        Optional<Npc> nearest = npcs.npcs().stream()
                .filter(npc -> npc.world().equals(player.getWorld().getName()) && distance(player, npc) <= REACH * REACH)
                .min(Comparator.comparingDouble(npc -> distance(player, npc)));
        nearest.ifPresent(npcs::remove);
        messages.send(player, nearest.isPresent() ? "npc-removed" : "npc-none", nearest.map(NpcSubCommand::tags)
                .orElse(TagResolver.empty()));
        return Command.SINGLE_SUCCESS;
    }

    private static double distance(Player player, Npc npc) {
        return player.getLocation().toVector().distanceSquared(new Vector(npc.x(), npc.y(), npc.z()));
    }

    private int list(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        messages.send(sender, npcs.npcs().isEmpty() ? "npc-list-empty" : "npc-list");
        npcs.npcs().forEach(npc -> messages.send(sender, "npc-list-entry", tags(npc)));
        return Command.SINGLE_SUCCESS;
    }

    private @Nullable Player player(CommandContext<CommandSourceStack> context) {
        if (context.getSource().getSender() instanceof Player player) {
            return player;
        }
        messages.send(context.getSource().getSender(), "players-only");
        return null;
    }

    private static TagResolver tags(Npc npc) {
        return TagResolver.resolver(Placeholder.unparsed("id", npc.id()), Placeholder.unparsed("world", npc.world()), number("x", npc.x()), number("y", npc.y()),
                number("z", npc.z()));
    }

    private static TagResolver number(String name, double value) {
        return Placeholder.unparsed(name, String.format(Locale.ROOT, "%.1f", value));
    }
}
