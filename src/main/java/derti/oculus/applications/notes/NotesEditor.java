package derti.oculus.applications.notes;

import derti.oculus.config.Messages;
import derti.oculus.config.NotesSettings;
import derti.oculus.storage.NoteDraftStorage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

/**
 * Admin note editing. Each admin has at most one draft; every edit command validates its input,
 * applies it, stores the draft on disk and re-prints the clickable draft panel, so a multi-line
 * note is written line by line with buttons to edit, insert and remove any line.
 */
public final class NotesEditor {

    private final NotesManager manager;
    private final NotesFormat format;
    private final NotesChat chat;
    private final Messages messages;
    private final NoteDraftStorage storage;
    private final Map<UUID, NoteDraft> drafts = new HashMap<>();

    public NotesEditor(NotesManager manager, NotesFormat format, NotesChat chat, Messages messages,
                       NoteDraftStorage storage) {
        this.manager = manager;
        this.format = format;
        this.chat = chat;
        this.messages = messages;
        this.storage = storage;
    }

    /** Restores drafts left unfinished before the restart. */
    public void load() {
        drafts.clear();
        drafts.putAll(storage.load());
    }

    public void create(Player admin, String title) {
        if (drafts.containsKey(admin.getUniqueId())) {
            messages.send(admin, "notes-draft-exists");
            return;
        }
        if (!titleFits(admin, title)) {
            return;
        }
        NoteDraft draft = NoteDraft.blank(title.strip(), System.currentTimeMillis());
        drafts.put(admin.getUniqueId(), draft);
        changed(admin, draft);
    }

    public void edit(Player admin, Note note) {
        if (drafts.containsKey(admin.getUniqueId())) {
            messages.send(admin, "notes-draft-exists");
            return;
        }
        NoteDraft draft = NoteDraft.of(note);
        drafts.put(admin.getUniqueId(), draft);
        changed(admin, draft);
    }

    public void show(Player admin) {
        withDraft(admin, draft -> chat.showDraft(admin, draft));
    }

    public void title(Player admin, String title) {
        withDraft(admin, draft -> {
            if (titleFits(admin, title)) {
                draft.title(title.strip());
                changed(admin, draft);
            }
        });
    }

    public void category(Player admin, NoteCategory category) {
        withDraft(admin, draft -> {
            draft.category(category);
            changed(admin, draft);
        });
    }

    public void date(Player admin, String input) {
        withDraft(admin, draft -> {
            Optional<Long> parsed = format.parseDate(input, System.currentTimeMillis());
            if (parsed.isEmpty()) {
                messages.send(admin, "notes-invalid-date",
                        Placeholder.unparsed("input", input),
                        Placeholder.unparsed("formats", format.inputFormatHint()));
                return;
            }
            draft.publishedAt(parsed.get());
            changed(admin, draft);
        });
    }

    /** Appends a line; {@code text} may be empty for a blank line. */
    public void addLine(Player admin, String text) {
        withDraft(admin, draft -> {
            if (lineFits(admin, draft, text, true)) {
                draft.content().add(text);
                changed(admin, draft);
            }
        });
    }

    /** Inserts a line before 1-based {@code number}; number = count + 1 appends. */
    public void insertLine(Player admin, int number, String text) {
        withDraft(admin, draft -> {
            List<String> content = draft.content();
            if (number < 1 || number > content.size() + 1) {
                outOfRange(admin, number, content.size());
                return;
            }
            if (lineFits(admin, draft, text, true)) {
                content.add(number - 1, text);
                changed(admin, draft);
            }
        });
    }

    public void setLine(Player admin, int number, String text) {
        withDraft(admin, draft -> {
            List<String> content = draft.content();
            if (number < 1 || number > content.size()) {
                outOfRange(admin, number, content.size());
                return;
            }
            if (lineFits(admin, draft, text, false)) {
                content.set(number - 1, text);
                changed(admin, draft);
            }
        });
    }

    public void removeLine(Player admin, int number) {
        withDraft(admin, draft -> {
            List<String> content = draft.content();
            if (number < 1 || number > content.size()) {
                outOfRange(admin, number, content.size());
                return;
            }
            content.remove(number - 1);
            changed(admin, draft);
        });
    }

    /** The draft as a note, for the GUI preview. */
    public Optional<Note> preview(Player admin) {
        NoteDraft draft = drafts.get(admin.getUniqueId());
        if (draft == null) {
            messages.send(admin, "notes-no-draft");
            return Optional.empty();
        }
        return Optional.of(draft.toPreview(admin.getName(), admin.getUniqueId(), System.currentTimeMillis()));
    }

    public void save(Player admin) {
        withDraft(admin, draft -> {
            if (draft.title().isBlank()) {
                messages.send(admin, "notes-title-required");
                return;
            }
            if (draft.content().stream().allMatch(String::isBlank)) {
                messages.send(admin, "notes-content-required");
                return;
            }
            Note note = manager.save(draft, admin.getName(), admin.getUniqueId(), System.currentTimeMillis());
            drafts.remove(admin.getUniqueId());
            storage.save(drafts);
            messages.send(admin, "notes-saved",
                    Placeholder.unparsed("id", Integer.toString(note.id())),
                    Placeholder.unparsed("title", note.title()));
            if (note.isScheduled(System.currentTimeMillis())) {
                messages.send(admin, "notes-saved-scheduled",
                        Placeholder.unparsed("date", format.date(note.publishedAt())));
            }
        });
    }

    public void cancel(Player admin) {
        if (drafts.remove(admin.getUniqueId()) == null) {
            messages.send(admin, "notes-no-draft");
            return;
        }
        storage.save(drafts);
        messages.send(admin, "notes-cancelled");
    }

    /** Every draft change ends here: store it, then re-print the panel. */
    private void changed(Player admin, NoteDraft draft) {
        storage.save(drafts);
        chat.showDraft(admin, draft);
    }

    private void withDraft(Player admin, Consumer<NoteDraft> action) {
        NoteDraft draft = drafts.get(admin.getUniqueId());
        if (draft == null) {
            messages.send(admin, "notes-no-draft");
            return;
        }
        action.accept(draft);
    }

    private boolean titleFits(Player admin, String title) {
        int max = settings().maxTitleLength();
        if (title.strip().length() > max) {
            messages.send(admin, "notes-title-too-long", Placeholder.unparsed("max", Integer.toString(max)));
            return false;
        }
        return true;
    }

    private boolean lineFits(Player admin, NoteDraft draft, String text, boolean adding) {
        NotesSettings settings = settings();
        if (adding && draft.content().size() >= settings.maxLines()) {
            messages.send(admin, "notes-too-many-lines", Placeholder.unparsed("max", Integer.toString(settings.maxLines())));
            return false;
        }
        if (text.length() > settings.maxLineLength()) {
            messages.send(admin, "notes-line-too-long", Placeholder.unparsed("max", Integer.toString(settings.maxLineLength())));
            return false;
        }
        return true;
    }

    private void outOfRange(Player admin, int number, int count) {
        messages.send(admin, "notes-line-out-of-range",
                Placeholder.unparsed("number", Integer.toString(number)),
                Placeholder.unparsed("count", Integer.toString(count)));
    }

    private NotesSettings settings() {
        return format.settings();
    }
}
