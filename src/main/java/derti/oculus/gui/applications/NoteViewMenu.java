package derti.oculus.gui.applications;

import derti.oculus.applications.notes.Note;
import derti.oculus.applications.notes.NotesApp;
import derti.oculus.applications.notes.NotesFormat;
import derti.oculus.config.IconSpec;
import derti.oculus.config.NotesSettings;
import derti.oculus.config.Text;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;

/**
 * One note: a header with its metadata, the current content page as the lore of a single item,
 * page switching, "print to chat" and back. The note is re-read from its source on every
 * render, so an edit or deletion by an admin is reflected immediately.
 */
public final class NoteViewMenu extends FramedMenu {

    /** Pixels in the title of the window after the name of the application. */
    private static final int TITLE_ROOM = 95;

    private final NotesApp app;
    private final Supplier<Optional<Note>> source;
    private final Runnable onBack;
    private final boolean requiresAccess;
    private int page;

    public NoteViewMenu(GuiManager gui, Player viewer, NotesApp app, Supplier<Optional<Note>> source,
                        Runnable onBack, boolean requiresAccess) {
        super(gui, viewer);
        this.app = app;
        this.source = source;
        this.onBack = onBack;
        this.requiresAccess = requiresAccess;
    }

    @Override
    protected boolean requiresAccess() {
        return requiresAccess;
    }

    @Override
    protected Component title(Player viewer) {
        Optional<Note> note = source.get();
        String title = note.map(Note::title).filter(text -> !text.isBlank()).orElse("—");
        return Text.parse(app.format().settings().gui().viewTitle(),
                Placeholder.unparsed("title", Text.fit(title, TITLE_ROOM)),
                // A draft of a new note has id 0 until it is saved.
                Placeholder.unparsed("id", note.filter(saved -> saved.id() > 0).map(saved -> Integer.toString(saved.id())).orElse("—")));
    }

    @Override
    protected void draw(Player viewer) {
        drawFrame();
        drawBack(onBack);
        Optional<Note> current = source.get();
        if (current.isEmpty()) {
            gui.messages().send(viewer, "notes-unavailable");
            return;
        }
        Note note = current.get();
        NotesFormat format = app.format();
        NotesSettings.Gui layout = format.settings().gui();

        TagResolver tags = TagResolver.resolver(
                Placeholder.unparsed("title", note.title()),
                Placeholder.parsed("category_name", format.categoryName(note.category())),
                Placeholder.unparsed("date", format.date(note.publishedAt())),
                Placeholder.unparsed("updated", format.date(note.updatedAt())),
                Placeholder.unparsed("author", note.author()),
                Placeholder.unparsed("id", Integer.toString(note.id())));

        IconSpec header = format.categoryIcon(note.category()).withText(layout.headerName(), layout.headerLore());
        set(layout.headerSlot(), gui.items().build(header, tags));

        List<List<String>> pages = format.pages(note);
        page = Math.clamp(page, 0, pages.size() - 1);
        List<String> lines = pages.get(page).stream().map(line -> line.isBlank() ? " " : line).toList();
        set(layout.contentSlot(), gui.items().build(layout.content(), lines, tags,
                Placeholder.unparsed("page", Integer.toString(page + 1)),
                Placeholder.unparsed("pages", Integer.toString(pages.size()))));

        set(layout.chatSlot(), gui.items().build(layout.chat(), tags), click -> {
            gui.play(click.player(), gui.settings().gui().clickSound());
            gui.close(click.player());
            source.get().ifPresent(latest -> app.chat().sendNote(click.player(), latest));
        });

        drawPaging(page, pages.size(), target -> {
            page = target;
            render(viewer);
        });
    }
}
