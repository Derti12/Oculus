package derti.oculus.applications.npc;

import derti.oculus.api.NpcOption;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** How an NPC spends his time where he lives; see {@link StancePose}. Ids are stored: never change them. */
public enum Stance {

    STAND("stand", "Обычная", 0, true),
    WALL("wall", "У стены", 14, false),
    EDGE("edge", "Сидит на краю", 32, false),
    GROUND("ground", "Сидит на земле", 40, false),
    SQUAT("squat", "На корточках", 22, false),
    GUARD("guard", "Караул", 8, true),
    CROSSED("crossed", "Руки скрещены", 8, true),
    MEDITATE("meditate", "Медитирует", 42, false);

    public static final List<NpcOption> OPTIONS = Arrays.stream(values()).map(stance -> new NpcOption(stance.id, stance.label)).toList();
    /** Different things he does out of boredom in every stance. */
    static final int ACTS = 3;

    private final String id;
    private final String label;
    /** Ticks until he is on his feet. */
    final int rise;
    /** He is on his feet anyway, so he can talk and turn at once. */
    final boolean upright;

    Stance(String id, String label, int rise, boolean upright) {
        this.id = id;
        this.label = label;
        this.rise = rise;
        this.upright = upright;
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    /** Whether he is so low that a plain mannequin had better crouch. */
    boolean low() {
        return this == EDGE || this == GROUND || this == SQUAT || this == MEDITATE;
    }

    /** The usual one for an unknown id. */
    public static Stance of(@Nullable String id) {
        return Arrays.stream(values()).filter(stance -> stance.id.equals(id)).findFirst().orElse(STAND);
    }

    /** Whether he is calm or fidgety. Ids are stored: never change them. */
    public enum Temper {

        CALM("calm", "Спокойный", 0.7, 1.7),
        USUAL("usual", "Обычный", 1, 1),
        NERVOUS("nervous", "Нервный", 1.45, 0.45);

        public static final List<NpcOption> OPTIONS = Arrays.stream(values()).map(temper -> new NpcOption(temper.id, temper.label)).toList();

        private final String id;
        private final String label;
        /** Of all he does by himself, and how long he does nothing between that. */
        final double speed;
        final double pause;

        Temper(String id, String label, double speed, double pause) {
            this.id = id;
            this.label = label;
            this.speed = speed;
            this.pause = pause;
        }

        public String id() {
            return id;
        }

        public String label() {
            return label;
        }

        public static Temper of(@Nullable String id) {
            return Arrays.stream(values()).filter(temper -> temper.id.equals(id)).findFirst().orElse(USUAL);
        }
    }

    /**
     * What an admin chooses.
     *
     * @param forward hundredths of a block, on top of the place that was found by itself; the same for {@code up}
     */
    public record Manner(Stance stance, Temper temper, int forward, int up, Held held) {

        public static final int SHIFT_MAX = 100;
        public static final Manner USUAL = new Manner(STAND, Temper.USUAL, 0, 0);

        public Manner {
            forward = Math.clamp(forward, -SHIFT_MAX, SHIFT_MAX);
            up = Math.clamp(up, -SHIFT_MAX, SHIFT_MAX);
        }

        public Manner(Stance stance, Temper temper, int forward, int up) {
            this(stance, temper, forward, up, Held.NOTHING);
        }

        public Manner withHeld(Held other) {
            return new Manner(stance, temper, forward, up, other);
        }

        public Manner withStance(Stance other) {
            return new Manner(other, temper, forward, up, held);
        }

        public Manner withTemper(Temper other) {
            return new Manner(stance, other, forward, up, held);
        }

        public Manner withShift(int ahead, int above) {
            return new Manner(stance, temper, ahead, above, held);
        }
    }
}
