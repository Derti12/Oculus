package derti.oculus.applications.bank;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Asks a player something and takes their next chat line as the answer; nobody else sees it. */
public final class ChatPrompt implements Listener {

    /** Runs on the main thread. */
    @FunctionalInterface
    public interface Answer {

        /** @return false to wait for another answer; the reason has been told to the player */
        boolean accept(String text);
    }

    /** Compared by identity: an old timeout must not end a newer question. */
    private static final class Question {

        private final Answer answer;

        private Question(Answer answer) {
            this.answer = answer;
        }
    }

    private static final Set<String> CANCEL = Set.of("отмена", "cancel", "-");

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final Map<UUID, Question> questions = new ConcurrentHashMap<>();

    public ChatPrompt(JavaPlugin plugin, ConfigManager config, Messages messages) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
    }

    /** Replaces the previous question, if there was one. */
    public void ask(Player player, String messageKey, Answer answer, TagResolver... tags) {
        messages.send(player, messageKey, tags);
        messages.send(player, "bank-ask-hint",
                Placeholder.unparsed("seconds", Integer.toString(config.settings().bank().promptSeconds())));
        waitFor(player, new Question(answer));
    }

    private void waitFor(Player player, Question question) {
        UUID id = player.getUniqueId();
        questions.put(id, question);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (questions.remove(id, question)) {
                messages.send(player, "bank-ask-timeout");
            }
        }, config.settings().bank().promptSeconds() * 20L);
    }

    /** Other chat plugins may have cancelled the event already: the answer still counts. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Question question = questions.remove(player.getUniqueId());
        if (question == null) {
            return;
        }
        event.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(event.originalMessage()).trim();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (CANCEL.contains(text.toLowerCase(Locale.ROOT))) {
                messages.send(player, "bank-ask-cancelled");
            } else if (!question.answer.accept(text)) {
                waitFor(player, new Question(question.answer));
            }
        });
    }

    /** Plugins that still use the old event would show the answer to everyone before the new one is called. */
    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.LOWEST)
    public void onLegacyChat(org.bukkit.event.player.AsyncPlayerChatEvent event) {
        if (questions.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        questions.remove(event.getPlayer().getUniqueId());
    }
}
