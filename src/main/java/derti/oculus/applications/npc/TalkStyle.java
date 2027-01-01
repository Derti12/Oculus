package derti.oculus.applications.npc;

import derti.oculus.api.NpcOption;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What the interface of a conversation looks like. Ids are stored: never change them. */
public enum TalkStyle {

    /** See-through panels in the colors of the player's theme. */
    OCULUS("oculus", "Окулус", 0, 192, 2, 54, 356, -160, -178, 171, 4),
    /** Old sheets of paper, as if there was no implant. */
    PAPER("paper", "Бумага", 1, 136, 3, 38, 256, -130, -127, 82, 10),
    /** A dark slab with moss, twigs and dull mushrooms, for those who are no humans. */
    GRIM("grim", "Тёмное фэнтези", 2, 136, 3, 38, 256, -130, -127, 82, 10),
    /** The dark blue body of the mycelium with its threads and mushrooms, like the windows of the infected. */
    MYCEL("mycel", "Грибница", 3, 136, 3, 38, 256, -130, -127, 82, 10),
    /** Dark leather under a torn burgundy cloth, held by steel and bandages; a lamp with violet light hangs on it. For the Broker. */
    CLOAK("cloak", "Плащ и сталь", 4, 136, 3, 38, 256, -130, -127, 82, 10);

    public static final List<NpcOption> OPTIONS = Arrays.stream(values()).map(style -> new NpcOption(style.id, style.label)).toList();

    private final String id;
    private final String label;
    /** Which of the sets of pictures in the fonts. */
    final int set;
    /** Half of the width of the panel. */
    final int half;
    /** Rows of a speech, letters that are put in a row, and pixels there are for them. */
    final int rows;
    final int letters;
    final int room;
    /** Places on the panel, from the middle of the screen. */
    final int nameX;
    final int textX;
    final int nextX;
    /** The middle of all answers, above the middle of the screen. */
    final int answersY;

    TalkStyle(String id, String label, int set, int half, int rows, int letters, int room, int nameX, int textX, int nextX, int answersY) {
        this.id = id;
        this.label = label;
        this.set = set;
        this.half = half;
        this.rows = rows;
        this.letters = letters;
        this.room = room;
        this.nameX = nameX;
        this.textX = textX;
        this.nextX = nextX;
        this.answersY = answersY;
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    /** Whether there is room around the window for what hangs or grows on it. */
    boolean grown() {
        return set >= GRIM.set;
    }

    /** The usual one for an unknown id. */
    public static TalkStyle of(@Nullable String id) {
        return Arrays.stream(values()).filter(style -> style.id.equals(id)).findFirst().orElse(OCULUS);
    }
}
