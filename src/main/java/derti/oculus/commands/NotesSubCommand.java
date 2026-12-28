package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import derti.oculus.Permissions;
import derti.oculus.applications.notes.Note;
import derti.oculus.applications.notes.NoteCategory;
import derti.oculus.applications.notes.NotesApp;
import derti.oculus.applications.notes.NotesEditor;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.OculusSettings;
import derti.oculus.implant.AccessGuard;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * {@code /oculus notes}: opens the feed for anyone with Oculus access; everything below it is
 * the admin editor and requires {@code oculus.notes.admin}.
 */
public final class NotesSubCommand implements SubCommand {

    private final NotesApp app;
    private final NotesEditor editor;
    private final AccessGuard access;
    private final Messages messages;
    private final ConfigManager config;

    public NotesSubCommand(NotesApp app, NotesEditor editor, AccessGuard access, Messages messages, ConfigManager config) {
        this.app = app;
        this.editor = editor;
        this.access = access;
        this.messages = messages;
        this.config = config;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("notes")
                .executes(this::openFeed)
                .then(admin("list")
                        .executes(context -> list(context, null))
                        .then(Commands.argument("category", StringArgumentType.word())
                                .suggests(categorySuggestions())
                                .executes(context -> list(context, StringArgumentType.getString(context, "category")))))
                .then(admin("show").then(note().executes(context -> withNote(context, note -> app.chat().sendNote(
                        context.getSource().getSender(), note)))))
                .then(admin("create")
                        .executes(context -> asPlayer(context, player -> editor.create(player, "")))
                        .then(text("title").executes(context -> asPlayer(context,
                                player -> editor.create(player, StringArgumentType.getString(context, "title"))))))
                .then(admin("edit").then(note().executes(context -> asPlayer(context,
                        player -> withNote(context, note -> editor.edit(player, note))))))
                .then(admin("delete")
                        .then(note().executes(context -> withNote(context, note -> app.chat().confirmDelete(
                                context.getSource().getSender(), note))))
                        .then(Commands.literal("confirm").then(note().executes(context -> withNote(context,
                                note -> delete(context.getSource().getSender(), note))))))
                .then(admin("draft").executes(context -> asPlayer(context, editor::show)))
                .then(admin("title").then(text("text").executes(context -> asPlayer(context,
                        player -> editor.title(player, StringArgumentType.getString(context, "text"))))))
                .then(admin("category").then(Commands.argument("category", StringArgumentType.word())
                        .suggests(categorySuggestions())
                        .executes(this::category)))
                .then(admin("date").then(text("date").executes(context -> asPlayer(context,
                        player -> editor.date(player, StringArgumentType.getString(context, "date"))))))
                .then(admin("line")
                        .then(Commands.literal("add")
                                .executes(context -> asPlayer(context, player -> editor.addLine(player, "")))
                                .then(text("text").executes(context -> asPlayer(context,
                                        player -> editor.addLine(player, StringArgumentType.getString(context, "text"))))))
                        .then(Commands.literal("insert").then(lineNumber()
                                .executes(context -> withLine(context, (player, n) -> editor.insertLine(player, n, "")))
                                .then(text("text").executes(context -> withLine(context,
                                        (player, n) -> editor.insertLine(player, n, StringArgumentType.getString(context, "text")))))))
                        .then(Commands.literal("set").then(lineNumber()
                                .then(text("text").executes(context -> withLine(context,
                                        (player, n) -> editor.setLine(player, n, StringArgumentType.getString(context, "text")))))))
                        .then(Commands.literal("remove").then(lineNumber()
                                .executes(context -> withLine(context, editor::removeLine)))))
                .then(admin("preview").executes(context -> asPlayer(context,
                        player -> editor.preview(player).ifPresent(note -> app.openPreview(player, note)))))
                .then(admin("save").executes(context -> asPlayer(context, editor::save)))
                .then(admin("cancel").executes(context -> asPlayer(context, editor::cancel)));
    }

    private int openFeed(CommandContext<CommandSourceStack> context) {
        return asPlayer(context, player -> {
            OculusSettings.App layout = config.settings().apps().get(NotesApp.ID);
            if (layout != null && !layout.enabled()) {
                messages.send(player, "app-disabled", Placeholder.parsed("app", layout.icon().name()));
                return;
            }
            if (access.ensure(player)) {
                app.openList(player, null, 0);
            }
        });
    }

    private int list(CommandContext<CommandSourceStack> context, @Nullable String categoryName) {
        CommandSender sender = context.getSource().getSender();
        NoteCategory category = null;
        if (categoryName != null) {
            Optional<NoteCategory> parsed = NoteCategory.parse(categoryName);
            if (parsed.isEmpty()) {
                invalidCategory(sender, categoryName);
                return 0;
            }
            category = parsed.get();
        }
        NoteCategory filter = category;
        var notes = app.manager().all().stream()
                .filter(note -> filter == null || note.category() == filter)
                .toList();
        app.chat().showList(sender, notes, System.currentTimeMillis());
        return Command.SINGLE_SUCCESS;
    }

    /** Runs the action with the note from the command, or tells that there is none. */
    private int withNote(CommandContext<CommandSourceStack> context, Consumer<Note> action) {
        String reference = StringArgumentType.getString(context, "note");
        Optional<Note> note = app.manager().find(reference);
        if (note.isEmpty()) {
            String same = app.manager().titled(reference).stream().map(app.manager()::reference).collect(Collectors.joining(", "));
            messages.send(context.getSource().getSender(), same.isEmpty() ? "notes-not-found" : "notes-several",
                    Placeholder.unparsed("title", reference), Placeholder.unparsed("id", reference),
                    Placeholder.unparsed("notes", same));
            return 0;
        }
        action.accept(note.get());
        return Command.SINGLE_SUCCESS;
    }

    private void delete(CommandSender sender, Note note) {
        app.manager().delete(note.id());
        messages.send(sender, "notes-deleted",
                Placeholder.unparsed("id", Integer.toString(note.id())),
                Placeholder.unparsed("title", note.title()));
    }

    private int category(CommandContext<CommandSourceStack> context) {
        String input = StringArgumentType.getString(context, "category");
        return asPlayer(context, player -> NoteCategory.parse(input).ifPresentOrElse(
                category -> editor.category(player, category),
                () -> invalidCategory(player, input)));
    }

    private void invalidCategory(CommandSender sender, String input) {
        String names = Arrays.stream(NoteCategory.values()).map(Enum::name).collect(Collectors.joining(", "));
        messages.send(sender, "notes-invalid-category",
                Placeholder.unparsed("input", input),
                Placeholder.unparsed("categories", names));
    }

    private int asPlayer(CommandContext<CommandSourceStack> context, Consumer<Player> action) {
        if (!(context.getSource().getSender() instanceof Player player)) {
            messages.send(context.getSource().getSender(), "players-only");
            return 0;
        }
        action.accept(player);
        return Command.SINGLE_SUCCESS;
    }

    private int withLine(CommandContext<CommandSourceStack> context, BiConsumer<Player, Integer> action) {
        int number = IntegerArgumentType.getInteger(context, "line");
        return asPlayer(context, player -> action.accept(player, number));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
        return Commands.literal(name).requires(source -> source.getSender().hasPermission(Permissions.NOTES_ADMIN));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> text(String name) {
        return Commands.argument(name, StringArgumentType.greedyString());
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> lineNumber() {
        return Commands.argument("line", IntegerArgumentType.integer(1));
    }

    /** A note by its title, see {@link derti.oculus.applications.notes.NotesManager#find(String)}. */
    private RequiredArgumentBuilder<CommandSourceStack, String> note() {
        return text("note").suggests((context, builder) -> {
            String typed = builder.getRemainingLowerCase();
            for (String reference : app.manager().references()) {
                if (reference.toLowerCase(Locale.ROOT).startsWith(typed)) {
                    builder.suggest(reference);
                }
            }
            return builder.buildFuture();
        });
    }

    private static SuggestionProvider<CommandSourceStack> categorySuggestions() {
        return (context, builder) -> {
            String prefix = builder.getRemaining().toUpperCase(Locale.ROOT);
            for (NoteCategory category : NoteCategory.values()) {
                if (category.name().startsWith(prefix)) {
                    builder.suggest(category.name());
                }
            }
            return builder.buildFuture();
        };
    }
}
