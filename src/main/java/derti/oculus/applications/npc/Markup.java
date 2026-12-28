package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Gesture;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * A text without its tags, and what happens at which letter.
 *
 * @param cues in the order of the text
 */
record Markup(String text, List<Cue> cues) {

    private static final int USUAL_PAUSE = 20;
    private static final int LONGEST_PAUSE = 200;

    /**
     * @param at      letters that are said before it
     * @param gesture {@code null}: none
     * @param pause   ticks
     * @param speed   0: as before
     */
    record Cue(int at, @Nullable Gesture gesture, int pause, double speed) {

        Cue moved(int by) {
            return new Cue(at + by, gesture, pause, speed);
        }
    }

    /** Several spaces and line breaks become one space, so the letters are those that are shown. */
    static Markup parse(String source) {
        StringBuilder text = new StringBuilder();
        List<Cue> cues = new ArrayList<>();
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '[') {
                if (source.startsWith("[[", i)) {
                    i++;
                } else {
                    int end = source.indexOf(']', i);
                    Cue cue = end < 0 ? null : cue(source.substring(i + 1, end).strip().toLowerCase(Locale.ROOT), text.length());
                    if (cue != null) {
                        cues.add(cue);
                        i = end;
                        continue;
                    }
                }
            }
            if (!Character.isWhitespace(c)) {
                text.append(c);
            } else if (!text.isEmpty() && text.charAt(text.length() - 1) != ' ') {
                text.append(' ');
            }
        }
        String plain = text.toString().stripTrailing();
        return new Markup(plain, cues.stream().map(cue -> cue.at() > plain.length() ? cue.moved(plain.length() - cue.at()) : cue).toList());
    }

    private static @Nullable Cue cue(String tag, int at) {
        Gesture gesture = Catalog.GESTURES.get(tag);
        if (gesture != null) {
            return new Cue(at, gesture, 0, 0);
        }
        return switch (tag) {
            case "slow" -> new Cue(at, null, 0, 0.5);
            case "fast" -> new Cue(at, null, 0, 1.8);
            case "normal" -> new Cue(at, null, 0, 1);
            case "pause" -> new Cue(at, null, USUAL_PAUSE, 0);
            default -> tag.matches("pause:\\d{1,4}")
                    ? new Cue(at, null, Math.clamp(Integer.parseInt(tag.substring(6)), 1, LONGEST_PAUSE), 0) : null;
        };
    }

    /** The same divided as the text is; {@code pieces} joined with spaces are the text. */
    List<Markup> split(List<String> pieces) {
        if (pieces.isEmpty()) {
            return List.of(this);
        }
        List<Markup> result = new ArrayList<>();
        int begin = 0;
        for (int i = 0; i < pieces.size(); i++) {
            int from = begin;
            int next = begin + pieces.get(i).length() + 1;
            boolean last = i == pieces.size() - 1;
            result.add(new Markup(pieces.get(i), cues.stream().filter(cue -> cue.at() >= from && (last || cue.at() < next))
                    .map(cue -> cue.moved(-from)).toList()));
            begin = next;
        }
        return result;
    }
}
