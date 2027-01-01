package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.random.RandomGenerator;
import org.bukkit.Material;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * From time to time the mechanic goes through his pockets, and sometimes he finds something in them that he has forgotten
 * long ago: he looks at it from all sides and puts it back or throws it over his shoulder. What he looks like then is in
 * {@link MechanicPose#searches}.
 */
final class Pockets {

    /** What lies there. */
    enum Find {
        NUT(Material.IRON_NUGGET), STRING(Material.STRING), KEY(Material.TRIPWIRE_HOOK), BUTTON(Material.STONE_BUTTON), SWITCH(Material.LEVER),
        FLINT(Material.FLINT), BOTTLE(Material.GLASS_BOTTLE),
        PAPER(Material.PAPER, true, false), FEATHER(Material.FEATHER, true, false), BONE(Material.BONE, true, false),
        /** He does not want to know how long they have been in there. */
        POTATO(Material.POISONOUS_POTATO, true, true), SLIME(Material.SLIME_BALL, true, true), FISH(Material.TROPICAL_FISH, true, true);

        final Material item;
        /** Whether he throws it away, and whether he pulls back his head from it. */
        final boolean rubbish;
        final boolean awful;

        Find(Material item) {
            this(item, false, false);
        }

        Find(Material item, boolean rubbish, boolean awful) {
            this.item = item;
            this.rubbish = rubbish;
            this.awful = awful;
        }
    }

    private static final int SECOND = 20;
    /** When each hand is in its pocket; the left one is left out now and then. */
    static final int[] LEFT = {0, 46};
    static final int[] RIGHT = {42, 84};
    /** He found something: it is out of the pocket, he looks at it, he knows what to do with it. */
    static final int SHOWS = 84;
    static final int LOOKS = 94;
    static final int KNOWS = 142;
    /** Back in the pocket, or out of his hand. */
    static final int PUT = 156;
    static final int THROWN = 153;
    /** Or nothing: he pats his chest, shows his empty hands to nobody. */
    static final int[] PATS = {86, 114};
    static final int[] EMPTY = {114, 142};
    private static final int ENDS = 170;
    private static final int ENDS_EMPTY = 150;

    /** Of a hundred times there is something, and after he has found nothing. */
    private static final int LUCK = 50;
    private static final int LUCK_AGAIN = 80;
    /** Ticks it lies on the ground, and then is gone. */
    private static final int LIES = 34;
    private static final int GOES = 8;
    /** Blocks it gets slower upwards in every tick. */
    private static final float FALLS = 0.03f;

    private final RandomGenerator random;
    /** Below zero: he does not search. */
    private int age = -1;
    private int pause;
    private @Nullable Find find;
    private @Nullable Find last;
    private boolean keeps;
    /** How much of it can be seen. */
    private double out;

    private final Vector3f at = new Vector3f();
    private final Vector3f way = new Vector3f();
    private float floor;
    /** Ticks it has been flying and lying, below zero: it does not. */
    private int flies = -1;
    private int lies = -1;

    Pockets(RandomGenerator random) {
        this.random = random;
        pause = random.nextInt(5 * SECOND, 14 * SECOND);
    }

    /**
     * @param free he stands there, nobody talks to him and his hands are empty
     * @param idle how many times longer than usual he waits until the next time
     */
    void tick(boolean free, double idle) {
        fall();
        if (!free) {
            age = -1;
            pause = Math.max(pause, 4 * SECOND);
        } else if (age >= 0) {
            if (++age >= (find == null ? ENDS_EMPTY : ENDS)) {
                age = -1;
                pause = (int) (random.nextInt(14 * SECOND, 32 * SECOND) * idle);
            }
        } else if (--pause <= 0 && flies < 0) {
            begin(random.nextInt(100) < (last == null ? LUCK_AGAIN : LUCK) ? another() : null);
        }
        boolean seen = find != null && age >= SHOWS + 3 && age < (throwsIt() ? THROWN : PUT - 5);
        out = flies >= 0 || throwsIt() && age >= THROWN ? 0 : Math.clamp(out + (seen ? 0.34 : -0.34), 0, 1);
    }

    void begin(@Nullable Find wanted) {
        find = wanted;
        last = wanted;
        keeps = wanted != null && !wanted.rubbish;
        age = random.nextInt(3) == 0 ? LEFT[1] : 0;
    }

    /** Something else than the last time. */
    private Find another() {
        Find[] all = Find.values();
        int next = random.nextInt(all.length - (last == null ? 0 : 1));
        return all[last != null && next >= last.ordinal() ? next + 1 : next];
    }

    boolean busy() {
        return age >= 0;
    }

    /** Ticks since he began. */
    int age() {
        return age;
    }

    /** What is or was in his hand the last time; {@code null}: nothing. */
    @Nullable Find find() {
        return find;
    }

    /** Whether he will throw it away. */
    boolean throwsIt() {
        return find != null && !keeps;
    }

    /** There is no place behind him to throw it to. */
    void keep() {
        keeps = true;
    }

    /** How big it is in his hand, from 0 to 1. */
    float out() {
        return (float) out;
    }

    // ── over the shoulder ────────────────────────────────────────

    /** Out of his hand. @param from in blocks from his feet, @param back of him, one block long, @param ground under it there */
    void fly(Vector3f from, Vector3f back, float ground) {
        at.set(from);
        way.set(back).mul(0.1f).add(0, 0.19f, 0);
        floor = ground;
        flies = 0;
        lies = -1;
    }

    private void fall() {
        if (flies < 0) {
            return;
        }
        if (lies >= 0) {
            if (++lies > LIES + GOES) {
                flies = -1;
            }
            return;
        }
        flies++;
        at.add(way);
        way.y -= FALLS;
        if (at.y <= floor + 0.05f && way.y < 0) {
            at.y = floor + 0.05f;
            lies = 0;
        }
    }

    /** Where it is on its way; {@code null}: it is not on it. */
    @Nullable Placed flying() {
        if (flies < 0) {
            return null;
        }
        Quaternionf turn = new Quaternionf().rotationY((float) Math.atan2(way.x, way.z));
        return new Placed(new Vector3f(at), lies >= 0 ? turn.rotateX((float) Math.PI / 2) : turn.rotateX(-flies * 0.55f));
    }

    /** How big it still is. */
    float left() {
        return 1 - Math.clamp((lies - LIES) / (float) GOES, 0, 1);
    }
}
