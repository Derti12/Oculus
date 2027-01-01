package derti.oculus.applications.npc;

import derti.oculus.applications.npc.Radio.Word;
import derti.oculus.config.NpcSettings;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Amélie does not like silence. While nobody talks to her she talks to herself, the box on her shoulder sometimes joins
 * in, and whoever stands beside her without a word is asked what they want. Everybody near can read it over her head.
 */
final class Chatter {

    private static final int SECOND = 20;
    private static final String PLAYER = "<player>";
    /** Blocks in which somebody must be, otherwise there is nobody to hear it. */
    private static final double HEARS = 10;
    /** Blocks and ticks after which somebody is asked what they want, and ticks until they are asked again. */
    private static final double BESIDE = 4;
    private static final int STANDS = 25 * SECOND;
    private static final int ASKS_AGAIN = 5 * 60 * SECOND;
    /** Of a hundred times it is the box that talks. */
    private static final int BOX = 20;

    private final Deque<Word> words = new ArrayDeque<>();
    private final Map<UUID, Integer> beside = new HashMap<>();
    private @Nullable Word word;
    /** Ticks it stays, and ticks until the next time. */
    private int left;
    private int silence = 25 * SECOND;
    private List<String> last = List.of();

    /** What she says now over her head; {@code null}: nothing. */
    @Nullable Word word() {
        return word;
    }

    /** Somebody talks to her, or she sleeps. */
    void hush() {
        words.clear();
        word = null;
        left = 0;
        beside.replaceAll((id, ticks) -> Math.min(ticks, 0));
    }

    /**
     * @param near players who see her
     * @return whether another word begins, or the last one is over
     */
    boolean tick(NpcSettings.Radio settings, Collection<Player> near, Location feet) {
        if (word != null && --left > 0) {
            return false;
        }
        if (word != null || !words.isEmpty()) {
            word = words.poll();
            left = word == null ? 0 : length(word);
            return true;
        }
        silence--;
        if (silence % SECOND == 0 && settings.murmurSeconds() > 0) {
            List<String> question = linger(settings, near, feet);
            if (!question.isEmpty()) {
                begin(question, settings);
            } else if (silence <= 0) {
                begin(near.stream().anyMatch(player -> within(player, feet, HEARS)) ? something(settings) : List.of(), settings);
            }
        }
        return false;
    }

    private void begin(List<String> said, NpcSettings.Radio settings) {
        words.addAll(Radio.words(said));
        silence = (int) (settings.murmurSeconds() * SECOND * ThreadLocalRandom.current().nextDouble(0.6, 1.6));
    }

    private List<String> something(NpcSettings.Radio settings) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        // A message with the name of a player is for a conversation.
        List<List<String>> all = random.nextInt(100) < BOX
                ? settings.messages().stream().filter(each -> each.stream().noneMatch(text -> text.contains(PLAYER))).toList()
                : settings.murmurs().stream().map(List::of).toList();
        all = all.stream().filter(each -> !each.equals(last)).toList();
        last = all.isEmpty() ? List.of() : all.get(random.nextInt(all.size()));
        return last;
    }

    /** Called every second. @return what she asks somebody who only stands there; empty: nobody does */
    private List<String> linger(NpcSettings.Radio settings, Collection<Player> near, Location feet) {
        beside.keySet().removeIf(id -> beside.get(id) >= 0 && near.stream().noneMatch(player -> player.getUniqueId().equals(id)));
        List<String> asked = List.of();
        for (Player player : near) {
            int before = beside.getOrDefault(player.getUniqueId(), 0);
            int now = before < 0 ? before + SECOND : within(player, feet, BESIDE) ? before + SECOND : 0;
            if (now >= STANDS && asked.isEmpty() && !settings.lingering().isEmpty()) {
                asked = List.of(settings.lingering().get(ThreadLocalRandom.current().nextInt(settings.lingering().size())).replace(PLAYER, player.getName()));
                now = -ASKS_AGAIN;
            }
            beside.put(player.getUniqueId(), now);
        }
        return asked;
    }

    private static boolean within(Player player, Location feet, double blocks) {
        return player.getWorld().equals(feet.getWorld()) && !player.isInvisible() && player.getLocation().distanceSquared(feet) <= blocks * blocks;
    }

    /** Long enough to read it. */
    private static int length(Word word) {
        Markup markup = Markup.parse(word.text());
        return 2 * SECOND + markup.text().length() * 3 / 2 + markup.cues().stream().mapToInt(Markup.Cue::pause).sum();
    }
}
