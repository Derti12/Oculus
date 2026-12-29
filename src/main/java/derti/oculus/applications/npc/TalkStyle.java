package derti.oculus.applications.npc;

import derti.oculus.api.NpcOption;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What the interface of a conversation looks like. Ids are stored: never change them. */
public enum TalkStyle {

    /** See-through panels in the colors of the player's theme. */
    OCULUS("oculus", "Окулус", 192, 2, 54, 356, -160, -178, 171, 4),
    /** Old sheets of paper, as if there was no implant. */
    PAPER("paper", "Бумага", 136, 3, 38, 256, -130, -127, 82, 10);

    public static final List<NpcOption> OPTIONS = List.of(new NpcOption(OCULUS.id, OCULUS.label), new NpcOption(PAPER.id, PAPER.label));

    private final String id;
    private final String label;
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

    TalkStyle(String id, String label, int half, int rows, int letters, int room, int nameX, int textX, int nextX, int answersY) {
        this.id = id;
        this.label = label;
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

    public TalkStyle other() {
        return this == OCULUS ? PAPER : OCULUS;
    }

    /** The usual one for an unknown id. */
    public static TalkStyle of(@Nullable String id) {
        return PAPER.id.equals(id) ? PAPER : OCULUS;
    }
}
