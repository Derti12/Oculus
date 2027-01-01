package derti.oculus.applications.npc;

import derti.oculus.config.NpcSettings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * What the box on Amélie's shoulder picks up in the middle of a conversation. It is rare, it comes when nobody waits for
 * it, and nobody hears the same twice before they have heard everything. No game classes.
 */
final class Radio {

    private static final char SPEAKER = '|';

    /**
     * One thing that is said.
     *
     * @param speaker empty: Amélie herself
     * @param text    with {@link Markup}
     */
    record Word(String speaker, String text) {

        boolean strange() {
            return !speaker.isEmpty();
        }

        /** @param written {@code Who | what}, or only what she says */
        static Word of(String written) {
            int end = written.indexOf(SPEAKER);
            return end < 0 ? new Word("", written.strip()) : new Word(written.substring(0, end).strip(), written.substring(end + 1).strip());
        }
    }

    /** What a player has heard. */
    private static final class Ears {
        private long last = Long.MIN_VALUE / 2;
        private final List<List<String>> heard = new ArrayList<>();
    }

    private final Map<UUID, Ears> ears = new HashMap<>();

    /** @return what comes after one of her answers; almost always nothing */
    List<Word> after(UUID player, NpcSettings.Radio settings, long now, RandomGenerator random) {
        Ears own = ears.computeIfAbsent(player, id -> new Ears());
        if (settings.messages().isEmpty() || now - own.last < settings.pauseMinutes() * 60_000L || random.nextInt(100) >= settings.chance()) {
            return List.of();
        }
        List<List<String>> left = settings.messages().stream().filter(each -> !own.heard.contains(each)).toList();
        if (left.isEmpty()) {
            own.heard.clear();
            left = settings.messages();
        }
        List<String> picked = left.get(random.nextInt(left.size()));
        own.last = now;
        own.heard.add(picked);
        return words(picked);
    }

    static List<Word> words(List<String> message) {
        return message.stream().map(Word::of).toList();
    }
}
