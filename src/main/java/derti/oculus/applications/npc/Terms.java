package derti.oculus.applications.npc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.jspecify.annotations.Nullable;

/**
 * When a player can choose an answer, what is exchanged and what is remembered. No game classes, see {@link Memory}.
 *
 * @param when   all of it must be true, otherwise the answer is not there
 * @param takes  what the player gives, before the NPC says anything to it
 * @param gives  what the player gets for it
 * @param every  hours until it can be chosen again; 0: always, {@link #ONCE}: never again
 * @param key    under which it is remembered that it was chosen; it stays when the text is edited
 * @param mark   what all NPCs know about the player from now on; empty: nothing
 * @param forget what they do not know any more
 */
public record Terms(List<Condition> when, Goods takes, Goods gives, int every, String key, String mark, String forget) {

    public static final int ONCE = -1;
    public static final int DAY = 24;
    public static final int MARK_LENGTH = 32;
    public static final int MAX_CONDITIONS = 6;
    public static final Terms NONE = new Terms(List.of(), Goods.NOTHING, Goods.NOTHING, 0, "", "", "");

    public Terms {
        when = List.copyOf(when);
        every = Math.clamp(every, ONCE, 24 * 365);
        key = every != 0 && key.isEmpty() ? "%08x".formatted(ThreadLocalRandom.current().nextInt()) : key;
        mark = mark(mark);
        forget = mark(forget);
    }

    /** The same mark however it was typed. */
    static String mark(String typed) {
        String mark = typed.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        return mark.length() > MARK_LENGTH ? mark.substring(0, MARK_LENGTH).strip() : mark;
    }

    public Terms withWhen(List<Condition> other) {
        return new Terms(other, takes, gives, every, key, mark, forget);
    }

    public Terms withTakes(Goods other) {
        return new Terms(when, other, gives, every, key, mark, forget);
    }

    public Terms withGives(Goods other) {
        return new Terms(when, takes, other, every, key, mark, forget);
    }

    public Terms withMemory(int hours, String remembered, String forgotten) {
        return new Terms(when, takes, gives, hours, key, remembered, forgotten);
    }

    boolean trades() {
        return !takes.nothing() || !gives.nothing();
    }

    /** @param last when it was chosen, in milliseconds; {@code null}: never */
    boolean again(@Nullable Long last, long now) {
        return every == 0 || last == null || every > 0 && now - last >= every * 3_600_000L;
    }

    /**
     * @param item   as {@link Held} keeps one, always a single one; empty: none
     * @param money  of the bank
     */
    public record Goods(String item, int amount, int money) {

        public static final int AMOUNT_MAX = 64 * 27;
        public static final int MONEY_MAX = 1_000_000;
        public static final Goods NOTHING = new Goods("", 0, 0);

        public Goods {
            amount = item.isEmpty() ? 0 : Math.clamp(amount, 1, AMOUNT_MAX);
            money = Math.clamp(money, 0, MONEY_MAX);
        }

        boolean nothing() {
            return item.isEmpty() && money == 0;
        }
    }

    /**
     * @param not    it must not be so
     * @param value  id of an NPC, a mark or an item
     * @param amount of items or money
     */
    public record Condition(Kind kind, boolean not, String value, int amount) {

        public Condition {
            value = kind == Kind.MARK ? mark(value) : value;
            amount = kind == Kind.ITEM ? Math.clamp(amount, 1, Goods.AMOUNT_MAX) : kind == Kind.MONEY ? Math.clamp(amount, 1, Goods.MONEY_MAX) : 0;
        }

        /** Whether an admin has filled in everything. */
        boolean whole() {
            return !value.isEmpty() || kind == Kind.MET || kind == Kind.MONEY || kind == Kind.IMPLANT || kind == Kind.MYCELIUM;
        }

        boolean holds(Facts facts) {
            return not != switch (kind) {
                case MET -> facts.met();
                case TALKED -> facts.talked(value);
                case MARK -> facts.marked(value);
                case ITEM -> facts.items(value) >= amount;
                case MONEY -> facts.money() >= amount;
                case IMPLANT -> facts.implant();
                case MYCELIUM -> facts.overgrown();
            };
        }
    }

    /** Ids are stored: never change them. */
    public enum Kind {
        /** With this NPC, before this conversation. */
        MET,
        TALKED, MARK, ITEM, MONEY, IMPLANT,
        /** There is so much of it that everybody sees it. */
        MYCELIUM;

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        static @Nullable Kind of(String id) {
            for (Kind kind : values()) {
                if (kind.id().equals(id)) {
                    return kind;
                }
            }
            return null;
        }
    }

    /** What is true about a player now. */
    interface Facts {

        boolean met();

        boolean talked(String npc);

        boolean marked(String mark);

        int items(String item);

        long money();

        boolean implant();

        boolean overgrown();
    }

    static boolean hold(List<Condition> when, Facts facts) {
        return when.stream().allMatch(each -> each.holds(facts));
    }

    // ── file ─────────────────────────────────────────────────────

    static void write(Map<String, Object> to, List<Condition> when) {
        if (!when.isEmpty()) {
            to.put("when", when.stream().map(each -> {
                Map<String, Object> one = new LinkedHashMap<>();
                one.put("if", each.kind().id());
                if (each.not()) {
                    one.put("not", true);
                }
                if (!each.value().isEmpty()) {
                    one.put("value", each.value());
                }
                if (each.amount() > 0) {
                    one.put("amount", each.amount());
                }
                return one;
            }).toList());
        }
    }

    void write(Map<String, Object> to) {
        write(to, when);
        write(to, "takes", takes);
        write(to, "gives", gives);
        if (every != 0) {
            to.put("every", every);
            to.put("key", key);
        }
        if (!mark.isEmpty()) {
            to.put("remember", mark);
        }
        if (!forget.isEmpty()) {
            to.put("forget", forget);
        }
    }

    private static void write(Map<String, Object> to, String name, Goods goods) {
        if (!goods.nothing()) {
            Map<String, Object> one = new LinkedHashMap<>();
            if (!goods.item().isEmpty()) {
                one.put("item", goods.item());
                one.put("amount", goods.amount());
            }
            if (goods.money() > 0) {
                one.put("money", goods.money());
            }
            to.put(name, one);
        }
    }

    /** An unknown condition is never true: an answer of a newer version must not be there for everybody. */
    static List<Condition> readWhen(Map<?, ?> from) {
        List<Condition> when = new ArrayList<>();
        if (from.get("when") instanceof List<?> list) {
            for (Object each : list) {
                if (each instanceof Map<?, ?> one) {
                    Kind kind = Kind.of(text(one, "if"));
                    when.add(kind == null ? new Condition(Kind.MARK, false, "?", 0)
                            : new Condition(kind, Boolean.TRUE.equals(one.get("not")), text(one, "value"), number(one, "amount")));
                }
            }
        }
        return when;
    }

    static Terms read(Map<?, ?> from) {
        return new Terms(readWhen(from), readGoods(from.get("takes")), readGoods(from.get("gives")), number(from, "every"), text(from, "key"),
                text(from, "remember"), text(from, "forget"));
    }

    private static Goods readGoods(@Nullable Object value) {
        return value instanceof Map<?, ?> one ? new Goods(text(one, "item"), number(one, "amount"), number(one, "money")) : Goods.NOTHING;
    }

    private static String text(Map<?, ?> from, String key) {
        Object value = from.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private static int number(Map<?, ?> from, String key) {
        return from.get(key) instanceof Number number ? number.intValue() : 0;
    }
}
