package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Step;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** An NPC goes somewhere in the middle of a conversation, which goes on there. */
final class Errand {

    /**
     * Where the conversation stopped.
     *
     * @param card      of the conversation: what was edited meanwhile does not matter
     * @param lines     what is left to say
     * @param answer    that the player has chosen in the topic; {@code null}: the lines are those of the topic itself
     * @param trail     topics that led to this one
     * @param rehearsal only the lines, without what follows
     * @param met       whether they knew each other before all of it
     * @param heard     what the player has asked already, see {@link Choices#key}
     */
    record Rest(NpcCard card, List<Line> lines, String topic, @Nullable Answer answer, List<String> trail, boolean rehearsal, boolean met, Set<String> heard) {

        Rest(NpcCard card, List<Line> lines, String topic, @Nullable Answer answer, List<String> trail, boolean rehearsal) {
            this(card, lines, topic, answer, trail, rehearsal, false, Set.of());
        }

        Rest {
            lines = List.copyOf(lines);
            trail = List.copyOf(trail);
            heard = Set.copyOf(heard);
        }

        /** Whether anything would be said or asked. */
        boolean pointless() {
            if (!lines.isEmpty()) {
                return false;
            }
            if (rehearsal) {
                return true;
            }
            if (answer == null) {
                return card.topic(topic).answers().isEmpty();
            }
            return answer.action().isEmpty() && switch (answer.then()) {
                case NpcCard.END -> true;
                case NpcCard.AGAIN, NpcCard.BACK -> false;
                default -> card.topic(answer.then()).empty();
            };
        }
    }

    private final UUID player;
    private final List<Step> way;
    private final Rest rest;
    /** An implant that was put in starts to work only after the whole conversation. */
    private final boolean installed;
    /** What the one who tries out a dialogue sees after it. */
    private final @Nullable Runnable curtain;
    private int at;
    /** Ticks on the way or, when he is there, of waiting for the player. */
    private int age;

    Errand(UUID player, List<Step> way, Rest rest, boolean installed, @Nullable Runnable curtain) {
        this.player = player;
        this.way = List.copyOf(way);
        this.rest = rest;
        this.installed = installed;
        this.curtain = curtain;
    }

    UUID player() {
        return player;
    }

    Rest rest() {
        return rest;
    }

    boolean installed() {
        return installed;
    }

    @Nullable Runnable curtain() {
        return curtain;
    }

    boolean there() {
        return at >= way.size();
    }

    Step step() {
        return way.get(at);
    }

    void reached() {
        at++;
        age = 0;
    }

    int grow() {
        return ++age;
    }
}
