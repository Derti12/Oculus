package derti.oculus.applications.mycelium;

import org.bukkit.configuration.ConfigurationSection;
import org.jspecify.annotations.Nullable;

/**
 * What the blue mushroom does to one player. No game classes and no clock of its own: every question gets the time.
 * All times are epoch milliseconds, 0 is never. It grows in real time, also while the player is away.
 *
 * @param since      when the mycelium took hold; 0: it has not
 * @param paused     how long it did not grow in all
 * @param calmUntil  a tincture holds it until then
 * @param fightFrom  when the implant will notice it; 0: there is no fight
 * @param fightUntil when the implant loses; 0: it has not noticed yet
 * @param told       ordinal of the last {@link Stage} the player has been told about
 * @param spread     how many caught it from this player
 */
public record Infection(long since, long paused, long calmUntil, long fightFrom, long fightUntil, int told, int spread) {

    /** Ordinals are stored: never reorder. */
    public enum Stage {
        NONE,
        /** Nothing can be noticed. */
        HIDDEN,
        /** Whispers, but nothing answers yet. */
        SIGNS,
        /** The interface opens. */
        BLOOM,
        /** Everything reaches further. */
        DEEP;

        public boolean atLeast(Stage other) {
            return ordinal() >= other.ordinal();
        }
    }

    /** From when on, in milliseconds of growth. */
    public record Growth(long signs, long bloom, long deep) {

        long of(Stage stage) {
            return switch (stage) {
                case NONE, HIDDEN -> 0L;
                case SIGNS -> signs;
                case BLOOM -> bloom;
                case DEEP -> deep;
            };
        }
    }

    public static final Infection NONE = new Infection(0, 0, 0, 0, 0, 0, 0);

    public boolean infected() {
        return since > 0;
    }

    /** The mycelium is in the body, but the implant still holds it off. */
    public boolean fighting() {
        return !infected() && fightFrom > 0;
    }

    /** Whether the implant has noticed it and the time is running. */
    public boolean noticed() {
        return fighting() && fightUntil > 0;
    }

    public boolean calm(long now) {
        return infected() && now < calmUntil;
    }

    /** How long it has been growing. It stands still while it is calm. */
    public long growth(long now) {
        return infected() ? Math.max(0, Math.max(now, calmUntil) - since - paused) : 0;
    }

    public Stage stage(long now, Growth growth) {
        if (!infected()) {
            return Stage.NONE;
        }
        long grown = growth(now);
        return grown >= growth.deep() ? Stage.DEEP : grown >= growth.bloom() ? Stage.BLOOM
                : grown >= growth.signs() ? Stage.SIGNS : Stage.HIDDEN;
    }

    // ── what happens to it ───────────────────────────────────────

    /** Takes hold in a body without an implant, or in one whose implant has lost. */
    public Infection caught(long now, long grown) {
        return new Infection(now - grown, 0, 0, 0, 0, Stage.HIDDEN.ordinal(), spread);
    }

    /** It is in the body, but there is an implant. @param from when that one will notice */
    public Infection resisted(long from) {
        return new Infection(0, 0, 0, from, 0, 0, spread);
    }

    public Infection noticed(long until) {
        return new Infection(since, paused, calmUntil, fightFrom, until, told, spread);
    }

    /** Doses do not add up: it is calm for {@code millis} from now. */
    public Infection calmed(long now, long millis) {
        long until = Math.max(calmUntil, now + millis);
        long more = until - Math.max(calmUntil, now);
        return new Infection(since, paused + more, until, fightFrom, fightUntil, told, spread);
    }

    /** The same while an implant still fights: afterwards that one has to notice it anew. */
    public Infection held(long now, long millis) {
        long until = Math.max(calmUntil, now + millis);
        long from = fightUntil > 0 ? until : fightFrom + until - Math.max(calmUntil, now);
        return new Infection(0, 0, until, from, 0, told, spread);
    }

    public Infection withTold(Stage stage) {
        return new Infection(since, paused, calmUntil, fightFrom, fightUntil, stage.ordinal(), spread);
    }

    public Infection withSpread(int count) {
        return new Infection(since, paused, calmUntil, fightFrom, fightUntil, told, count);
    }

    /** Nothing of it is left; how many caught it from this player stays known. */
    public Infection cleaned() {
        return new Infection(0, 0, 0, 0, 0, 0, spread);
    }

    // ── file ─────────────────────────────────────────────────────

    public static Infection read(@Nullable ConfigurationSection from) {
        return from == null ? NONE : new Infection(from.getLong("since"), from.getLong("paused"), from.getLong("calm-until"),
                from.getLong("fight-from"), from.getLong("fight-until"), from.getInt("told"), from.getInt("spread"));
    }

    public void write(ConfigurationSection root, String path) {
        put(root, path + ".since", since);
        put(root, path + ".paused", paused);
        put(root, path + ".calm-until", calmUntil);
        put(root, path + ".fight-from", fightFrom);
        put(root, path + ".fight-until", fightUntil);
        put(root, path + ".told", told);
        put(root, path + ".spread", spread);
    }

    private static void put(ConfigurationSection root, String path, long value) {
        root.set(path, value == 0 ? null : value);
    }
}
