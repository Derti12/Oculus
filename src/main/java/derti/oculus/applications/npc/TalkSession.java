package derti.oculus.applications.npc;

import derti.oculus.api.ActionResult;
import derti.oculus.api.CloseReason;
import derti.oculus.api.NpcLine;
import derti.oculus.api.NpcSession;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/** A {@link Conversation} in the hands of another plugin. Its mistakes end the session, not Oculus. */
final class TalkSession implements NpcSession {

    private final Plugin owner;
    private final Conversation talk;
    private final String npcId;
    private boolean busy;
    private @Nullable CloseReason over;
    private @Nullable Consumer<CloseReason> listener;

    TalkSession(Plugin owner, Conversation talk, String npcId) {
        this.owner = owner;
        this.talk = talk;
        this.npcId = npcId;
        talk.guide(this);
    }

    Plugin owner() {
        return owner;
    }

    @Override
    public Player player() {
        return talk.player();
    }

    @Override
    public String npcId() {
        return npcId;
    }

    @Override
    public boolean isOpen() {
        return over == null && !talk.leaving();
    }

    @Override
    public void say(NpcLine line, Runnable onEnd) {
        Objects.requireNonNull(onEnd, "onEnd");
        if (begin()) {
            talk.tell(Markup.parse(line.text()), line.speaker(), line.shot() == null ? null : known(Catalog.SHOTS, line.shot(), "shot"),
                    line.gesture() == null ? null : known(Catalog.GESTURES, line.gesture(), "gesture"), () -> finish(onEnd));
        }
    }

    /** A dialogue that was made for another version still can be played. */
    private <T> @Nullable T known(Map<String, T> values, String id, String what) {
        T value = values.get(id);
        if (value == null) {
            owner.getLogger().warning("Oculus knows no " + what + " '" + id + "'");
        }
        return value;
    }

    @Override
    public void ask(@Nullable String prompt, List<String> options, IntConsumer onPick) {
        Objects.requireNonNull(onPick, "onPick");
        List<String> answers = List.copyOf(options);
        if (answers.isEmpty() || answers.size() > MAX_OPTIONS) {
            throw new IllegalArgumentException("1 to " + MAX_OPTIONS + " answers, not " + answers.size());
        }
        if (begin()) {
            talk.question(prompt == null ? "" : Markup.parse(prompt).text(), answers, index -> finish(() -> onPick.accept(index)));
        }
    }

    @Override
    public void run(String actionId, Consumer<ActionResult> onResult) {
        Objects.requireNonNull(onResult, "onResult");
        if (begin()) {
            talk.act(actionId, result -> finish(() -> onResult.accept(result)));
        }
    }

    @Override
    public ActionResult check(String actionId) {
        thread();
        return talk.check(actionId);
    }

    @Override
    public void close() {
        thread();
        if (isOpen()) {
            talk.leave(CloseReason.FINISHED);
        }
    }

    @Override
    public void onClose(Consumer<CloseReason> listener) {
        thread();
        this.listener = Objects.requireNonNull(listener, "listener");
        if (over != null) {
            tell(over);
        }
    }

    private static void thread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("only from the main thread");
        }
    }

    private boolean begin() {
        thread();
        if (!isOpen()) {
            return false;
        }
        if (busy) {
            throw new IllegalStateException("the callback of the last say, ask or run has not been called yet");
        }
        busy = true;
        return true;
    }

    private void finish(Runnable callback) {
        busy = false;
        if (!isOpen()) {
            return;
        }
        try {
            callback.run();
        } catch (RuntimeException | LinkageError e) {
            owner.getLogger().log(Level.SEVERE, "A callback of a conversation with an NPC of Oculus failed", e);
            if (isOpen()) {
                talk.leave(CloseReason.INTERRUPTED);
            }
        }
    }

    /** Everything was given back to the player. */
    void closed(CloseReason reason) {
        if (over == null) {
            over = reason;
            if (listener != null) {
                tell(reason);
            }
        }
    }

    private void tell(CloseReason reason) {
        Consumer<CloseReason> told = listener;
        listener = null;
        try {
            Objects.requireNonNull(told).accept(reason);
        } catch (RuntimeException | LinkageError e) {
            owner.getLogger().log(Level.SEVERE, "onClose of a conversation with an NPC of Oculus failed", e);
        }
    }
}
