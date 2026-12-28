package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import derti.oculus.Permissions;
import derti.oculus.applications.contracts.Board;
import derti.oculus.applications.contracts.BoardManager;
import derti.oculus.config.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Comparator;
import java.util.Optional;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jspecify.annotations.Nullable;

/** {@code /oculus board add|remove|list}: the contract board above the block the admin looks at. */
public final class BoardSubCommand implements SubCommand {

    private static final int REACH = 8;

    private final BoardManager boards;
    private final Messages messages;

    public BoardSubCommand(BoardManager boards, Messages messages) {
        this.boards = boards;
        this.messages = messages;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("board")
                .requires(source -> source.getSender().hasPermission(Permissions.BOARD_ADMIN))
                .then(Commands.literal("add").executes(this::add))
                .then(Commands.literal("remove").executes(this::remove))
                .then(Commands.literal("list").executes(this::list));
    }

    private int add(CommandContext<CommandSourceStack> context) {
        Player player = player(context);
        if (player == null) {
            return 0;
        }
        Block block = player.getTargetBlockExact(REACH);
        if (block == null) {
            messages.send(player, "board-look");
            return 0;
        }
        Board board = Board.of(block);
        messages.send(player, boards.add(board) ? "board-added" : "board-already", tags(board));
        return Command.SINGLE_SUCCESS;
    }

    /** The board the admin looks at, or the nearest one: its block may be gone. */
    private int remove(CommandContext<CommandSourceStack> context) {
        Player player = player(context);
        if (player == null) {
            return 0;
        }
        Block block = player.getTargetBlockExact(REACH);
        if (block != null && boards.remove(Board.of(block))) {
            messages.send(player, "board-removed", tags(Board.of(block)));
            return Command.SINGLE_SUCCESS;
        }
        Optional<Board> nearest = boards.boards().stream()
                .filter(board -> board.world().equals(player.getWorld().getName()) && distance(player, board) <= REACH * REACH)
                .min(Comparator.comparingDouble(board -> distance(player, board)));
        nearest.ifPresent(boards::remove);
        messages.send(player, nearest.isPresent() ? "board-removed" : "board-none", nearest.map(BoardSubCommand::tags)
                .orElse(TagResolver.empty()));
        return Command.SINGLE_SUCCESS;
    }

    private static double distance(Player player, Board board) {
        return player.getLocation().toVector().distanceSquared(new Vector(board.x() + 0.5, board.y(), board.z() + 0.5));
    }

    private int list(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        messages.send(sender, boards.boards().isEmpty() ? "board-list-empty" : "board-list");
        boards.boards().forEach(board -> messages.send(sender, "board-list-entry", tags(board)));
        return Command.SINGLE_SUCCESS;
    }

    private @Nullable Player player(CommandContext<CommandSourceStack> context) {
        if (context.getSource().getSender() instanceof Player player) {
            return player;
        }
        messages.send(context.getSource().getSender(), "players-only");
        return null;
    }

    private static TagResolver tags(Board board) {
        return TagResolver.resolver(Placeholder.unparsed("world", board.world()),
                Placeholder.unparsed("x", Integer.toString(board.x())), Placeholder.unparsed("y", Integer.toString(board.y())),
                Placeholder.unparsed("z", Integer.toString(board.z())));
    }
}
