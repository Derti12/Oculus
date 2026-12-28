package derti.oculus.gui.applications;

import derti.oculus.applications.notes.Note;
import derti.oculus.applications.notes.NoteCategory;
import derti.oculus.applications.notes.NotesApp;
import derti.oculus.applications.notes.NotesFormat;
import derti.oculus.config.IconSpec;
import derti.oculus.config.NotesSettings;
import derti.oculus.config.Text;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The notes feed: category tabs, a page of notes, paging and back. Switching tabs or pages
 * re-renders this same inventory in place instead of opening a new one.
 */
public final class NotesMenu extends FramedMenu {

    /** A lore line consisting of exactly this tag expands into the note's preview lines. */
    private static final String PREVIEW_TAG = "<preview>";

    private final NotesApp app;
    private @Nullable NoteCategory category;
    private int page;

    public NotesMenu(GuiManager gui, Player viewer, NotesApp app, @Nullable NoteCategory category, int page) {
        super(gui, viewer);
        this.app = app;
        this.category = category;
        this.page = page;
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(settings().gui().listTitle());
    }

    @Override
    protected void draw(Player viewer) {
        NotesSettings settings = settings();
        NotesSettings.Gui layout = settings.gui();
        drawFrame();
        drawTabs(layout);

        long now = System.currentTimeMillis();
        List<Note> notes = app.manager().visible(category, layout.allTabExcludes(), app.includeScheduled(viewer), now);
        int perPage = layout.entrySlots().size();
        int pages = Math.max(1, (notes.size() + perPage - 1) / perPage);
        page = Math.clamp(page, 0, pages - 1);

        if (notes.isEmpty()) {
            set(layout.emptySlot(), gui.items().build(layout.empty()));
        }
        int from = page * perPage;
        for (int i = 0; i < perPage && from + i < notes.size(); i++) {
            Note note = notes.get(from + i);
            set(layout.entrySlots().get(i), entryIcon(viewer, note, layout, now), click -> {
                Player player = click.player();
                gui.play(player, gui.settings().gui().clickSound());
                NoteCategory returnCategory = category;
                int returnPage = page;
                app.openNote(player, note.id(), () -> app.openList(player, returnCategory, returnPage));
            });
        }

        if (!app.unread(viewer).isEmpty()) {
            set(gui.settings().unread().readAll().slot(), gui.items().build(gui.settings().unread().readAll().icon()),
                    click -> {
                        gui.play(click.player(), gui.settings().gui().clickSound());
                        app.markAllRead(click.player());
                        render(click.player());
                    });
        }
        drawPaging(page, pages, target -> {
            page = target;
            render(viewer);
        });
        drawBack(() -> gui.openMainMenu(viewer));
    }

    private void drawTabs(NotesSettings.Gui layout) {
        drawTab(layout.allTabSlot(), layout.allTab(), null, layout);
        for (NoteCategory tab : NoteCategory.values()) {
            NotesSettings.Category spec = settings().categories().get(tab.name());
            if (spec == null) {
                continue;
            }
            IconSpec icon = spec.icon().withText(spec.name(), spec.icon().lore());
            drawTab(spec.tabSlot(), icon, tab, layout);
        }
    }

    private void drawTab(int slot, IconSpec icon, @Nullable NoteCategory tab, NotesSettings.Gui layout) {
        boolean selected = tab == category;
        String state = selected ? layout.tabSelected() : layout.tabUnselected();
        set(slot, gui.items().build(icon.withGlint(selected), List.of(state)), click -> {
            if (selected) {
                return;
            }
            gui.play(click.player(), gui.settings().gui().clickSound());
            category = tab;
            page = 0;
            render(click.player());
        });
    }

    private ItemStack entryIcon(Player viewer, Note note, NotesSettings.Gui layout, long now) {
        NotesFormat format = app.format();
        List<String> lore = new ArrayList<>();
        for (String line : layout.entryLore()) {
            if (line.equals(PREVIEW_TAG)) {
                lore.addAll(format.preview(note));
            } else {
                lore.add(line);
            }
        }
        boolean unread = !note.isScheduled(now) && app.isUnread(viewer, note);
        if (note.isScheduled(now)) {
            lore.add(layout.scheduledMarker());
        } else if (unread) {
            lore.add(gui.settings().unread().marker());
        }
        IconSpec icon = format.categoryIcon(note.category()).withGlint(unread).withText(layout.entryName(), lore);
        // Note text is admin-authored MiniMessage; the title is inserted verbatim (unparsed).
        TagResolver tags = TagResolver.resolver(
                Placeholder.unparsed("title", note.title()),
                Placeholder.parsed("category_name", format.categoryName(note.category())),
                Placeholder.unparsed("date", format.date(note.publishedAt())),
                Placeholder.unparsed("author", note.author()),
                Placeholder.unparsed("id", Integer.toString(note.id())));
        return gui.items().build(icon, tags);
    }

    private NotesSettings settings() {
        return app.format().settings();
    }
}
