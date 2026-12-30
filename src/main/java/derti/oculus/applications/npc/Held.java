package derti.oculus.applications.npc;

import derti.oculus.api.NpcOption;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What an NPC has in his hand while nobody talks to him; see {@link HeldPose}.
 *
 * @param item a copy of an item of an admin, for {@link Kind#OWN}; it is kept while something else is chosen
 */
public record Held(Kind kind, String item) {

    public static final Held NOTHING = new Held(Kind.NONE, "");
    /** A longer item, such as a full shulker box, does not belong into the file of the NPCs. */
    public static final int ITEM_LENGTH = 24_000;

    public Held {
        kind = kind == Kind.OWN && item.isEmpty() ? Kind.NONE : kind;
    }

    public Held with(Kind other) {
        return new Held(other, item);
    }

    static Held own(String item) {
        return new Held(Kind.OWN, item);
    }

    /** What can be chosen now. */
    public List<NpcOption> options() {
        return Kind.OPTIONS.stream().filter(option -> !item.isEmpty() || !option.id().equals(Kind.OWN.id)).toList();
    }

    /** Ids are stored: never change them. */
    public enum Kind {

        NONE("none", "Ничего", 0),
        BOTTLE("bottle", "Бутылка", 70),
        BOOK("book", "Книга", 56),
        ROD("rod", "Удочка", 80),
        TOOL("tool", "Инструмент", 90),
        LANTERN("lantern", "Фонарь", 90),
        BREAD("bread", "Хлеб", 76),
        OWN("own", "Свой предмет", 80);

        public static final List<NpcOption> OPTIONS = Arrays.stream(values()).map(kind -> new NpcOption(kind.id, kind.label)).toList();

        private final String id;
        private final String label;
        /** Ticks he drinks, turns a page and so on. */
        final int use;

        Kind(String id, String label, int use) {
            this.id = id;
            this.label = label;
            this.use = use;
        }

        public String id() {
            return id;
        }

        public String label() {
            return label;
        }

        /** Whether he keeps it in his hand while he talks. */
        boolean stays() {
            return this == LANTERN;
        }

        /** Whether it does not swing with his arm when he walks. */
        boolean steady() {
            return this == LANTERN || this == ROD;
        }

        /** Nothing for an unknown id. */
        public static Kind of(@Nullable String id) {
            return Arrays.stream(values()).filter(kind -> kind.id.equals(id)).findFirst().orElse(NONE);
        }
    }
}
