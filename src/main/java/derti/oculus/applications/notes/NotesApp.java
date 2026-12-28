package derti.oculus.applications.notes;

import derti.oculus.Permissions;
import derti.oculus.app.AppContext;
import derti.oculus.app.OculusApp;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.applications.NoteViewMenu;
import derti.oculus.gui.applications.NotesMenu;
import derti.oculus.storage.PlayerStorage;
import java.util.List;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * ECHO: the notes feed. Players browse and read; admins (oculus.notes.admin) additionally see
 * scheduled notes in the feed and edit notes through {@code /oculus notes ...}.
 */
public final class NotesApp implements OculusApp {

    public static final String ID = "notes";

    private final NotesManager manager;
    private final NotesFormat format;
    private final NotesChat chat;
    private final GuiManager gui;
    private final PlayerStorage storage;

    public NotesApp(NotesManager manager, NotesFormat format, NotesChat chat, GuiManager gui,
                    PlayerStorage storage) {
        this.storage = storage;
        this.manager = manager;
        this.format = format;
        this.chat = chat;
        this.gui = gui;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void launch(AppContext context) {
        openList(context.player(), null, 0);
    }

    /** Opens the feed (access must already be verified by the caller). */
    public void openList(Player player, @Nullable NoteCategory category, int page) {
        NotesMenu menu = new NotesMenu(gui, player, this, category, page);
        menu.render(player);
        gui.open(player, menu);
    }

    /** Opens one note; {@code onBack} is where the back button leads. */
    public void openNote(Player player, int id, Runnable onBack) {
        manager.find(id).filter(note -> canSee(player, note)).ifPresent(note -> {
            if (isUnread(player, note)) {
                storage.updateProfile(player.getUniqueId(), profile -> profile.readNotes().add(id));
            }
        });
        NoteViewMenu menu = new NoteViewMenu(gui, player, this,
                () -> manager.find(id).filter(note -> canSee(player, note)), onBack, true);
        menu.render(player);
        gui.open(player, menu);
    }

    /** Admin preview of a draft; works without an implant and closes on back. */
    public void openPreview(Player admin, Note preview) {
        NoteViewMenu menu = new NoteViewMenu(gui, admin, this, () -> Optional.of(preview), () -> gui.close(admin), false);
        menu.render(admin);
        gui.open(admin, menu);
    }

    /** Published notes of the "all" tab the player has not opened yet. */
    public List<Note> unread(Player player) {
        return manager.visible(null, format.settings().gui().allTabExcludes(), false, System.currentTimeMillis())
                .stream().filter(note -> isUnread(player, note)).toList();
    }

    public boolean isUnread(Player player, Note note) {
        return !storage.profile(player.getUniqueId()).readNotes().contains(note.id());
    }

    public void markAllRead(Player player) {
        List<Integer> ids = unread(player).stream().map(Note::id).toList();
        storage.updateProfile(player.getUniqueId(), profile -> {
            profile.readNotes().retainAll(manager.ids()); // forget deleted notes
            profile.readNotes().addAll(ids);
        });
    }

    @Override
    public int badge(Player player) {
        return unread(player).size();
    }

    public boolean canSee(Player player, Note note) {
        return includeScheduled(player) || !note.isScheduled(System.currentTimeMillis());
    }

    public boolean includeScheduled(Player player) {
        return !format.settings().hideScheduled() || player.hasPermission(Permissions.NOTES_ADMIN);
    }

    public NotesManager manager() {
        return manager;
    }

    public NotesFormat format() {
        return format;
    }

    public NotesChat chat() {
        return chat;
    }
}
