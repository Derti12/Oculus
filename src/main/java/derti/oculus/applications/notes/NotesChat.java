package derti.oculus.applications.notes;

import derti.oculus.config.Messages;
import derti.oculus.config.Text;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * Chat side of the notes application: the clickable draft editor, the admin list, delete
 * confirmation and "print to chat". Buttons are built with the Component API (not by pasting
 * user text into MiniMessage), so note text can never break or inject into a button.
 */
public final class NotesChat {

    public static final String COMMAND = "/oculus notes";

    private final Messages messages;
    private final NotesFormat format;

    public NotesChat(Messages messages, NotesFormat format) {
        this.messages = messages;
        this.format = format;
    }

    void showDraft(Audience audience, NoteDraft draft) {
        Component target = messages.component(draft.editingId() > 0 ? "notes-draft-existing" : "notes-draft-new",
                Placeholder.unparsed("id", Integer.toString(draft.editingId())), Placeholder.unparsed("title", draft.title()));
        messages.send(audience, "notes-draft-header", Placeholder.component("target", target));

        messages.send(audience, "notes-draft-title",
                Placeholder.unparsed("title", draft.title().isEmpty() ? "—" : draft.title()),
                Placeholder.component("edit", suggest("notes-button-edit", COMMAND + " title " + draft.title())));

        List<Component> choices = new ArrayList<>();
        for (NoteCategory category : NoteCategory.values()) {
            String key = category == draft.category() ? "notes-button-category-selected" : "notes-button-category";
            choices.add(run(key, COMMAND + " category " + category.name(),
                    Placeholder.parsed("name", format.categoryName(category))));
        }
        messages.send(audience, "notes-draft-category",
                Placeholder.component("choices", Component.join(JoinConfiguration.spaces(), choices)));

        messages.send(audience, "notes-draft-date",
                Placeholder.unparsed("date", format.date(draft.publishedAt())),
                Placeholder.component("edit", suggest("notes-button-edit", COMMAND + " date " + format.date(draft.publishedAt()))),
                Placeholder.component("now", run("notes-button-now", COMMAND + " date now")));

        List<String> content = draft.content();
        messages.send(audience, "notes-draft-content", Placeholder.unparsed("count", Integer.toString(content.size())));
        if (content.isEmpty()) {
            messages.send(audience, "notes-draft-empty-content");
        }
        for (int i = 0; i < content.size(); i++) {
            int number = i + 1;
            String line = content.get(i);
            Component rendered = line.isBlank() ? messages.component("notes-draft-blank-line") : Text.parse(line);
            messages.send(audience, "notes-draft-line",
                    Placeholder.unparsed("number", Integer.toString(number)),
                    Placeholder.component("line", rendered.hoverEvent(Component.text(line))),
                    Placeholder.component("edit", suggest("notes-button-edit", COMMAND + " line set " + number + " " + line)),
                    Placeholder.component("insert", suggest("notes-button-insert", COMMAND + " line insert " + number + " ")),
                    Placeholder.component("remove", run("notes-button-remove", COMMAND + " line remove " + number)));
        }
        messages.send(audience, "notes-draft-footer",
                Placeholder.component("add", suggest("notes-button-add", COMMAND + " line add ")),
                Placeholder.component("preview", run("notes-button-preview", COMMAND + " preview")),
                Placeholder.component("save", run("notes-button-save", COMMAND + " save")),
                Placeholder.component("cancel", run("notes-button-cancel", COMMAND + " cancel")));
    }

    public void showList(Audience audience, List<Note> notes, long now) {
        messages.send(audience, "notes-list-header", Placeholder.unparsed("count", Integer.toString(notes.size())));
        if (notes.isEmpty()) {
            messages.send(audience, "notes-list-empty");
            return;
        }
        for (Note note : notes) {
            String id = Integer.toString(note.id());
            messages.send(audience, "notes-list-entry",
                    Placeholder.unparsed("id", id),
                    Placeholder.parsed("category", format.categoryName(note.category())),
                    Placeholder.unparsed("title", note.title()),
                    Placeholder.unparsed("date", format.date(note.publishedAt())),
                    Placeholder.parsed("scheduled", note.isScheduled(now) ? messages.raw("notes-scheduled-tag") : ""),
                    Placeholder.component("show", button("show", " show #", note)),
                    Placeholder.component("edit", button("edit", " edit #", note)),
                    Placeholder.component("delete", button("delete", " delete #", note)));
        }
    }

    public void confirmDelete(Audience audience, Note note) {
        messages.send(audience, "notes-delete-confirm",
                Placeholder.unparsed("id", Integer.toString(note.id())),
                Placeholder.unparsed("title", note.title()),
                Placeholder.component("confirm", button("confirm", " delete confirm #", note)));
    }

    /** A button for one note. The number goes to the command, the admin sees the title. */
    private Component button(String id, String command, Note note) {
        return messages.component("notes-button-" + id)
                .clickEvent(ClickEvent.runCommand(COMMAND + command + note.id()))
                .hoverEvent(messages.component("notes-hint-" + id, Placeholder.unparsed("title", note.title())));
    }

    /** Prints the whole note to chat, readable without hovering over GUI items. */
    public void sendNote(Audience audience, Note note) {
        TagResolver tags = TagResolver.resolver(
                Placeholder.unparsed("title", note.title()),
                Placeholder.parsed("category_name", format.categoryName(note.category())),
                Placeholder.unparsed("date", format.date(note.publishedAt())),
                Placeholder.unparsed("author", note.author()));
        messages.send(audience, "notes-chat-header", tags);
        for (String line : note.content()) {
            audience.sendMessage(line.isBlank() ? Component.empty() : Text.parse(line));
        }
        messages.send(audience, "notes-chat-footer", tags);
    }

    private Component run(String labelKey, String command, TagResolver... resolvers) {
        return messages.component(labelKey, resolvers)
                .clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(Component.text(command));
    }

    private Component suggest(String labelKey, String command) {
        return messages.component(labelKey)
                .clickEvent(ClickEvent.suggestCommand(command))
                .hoverEvent(Component.text(command));
    }
}
