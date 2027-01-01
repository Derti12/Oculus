package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Build;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.Stance.Manner;
import derti.oculus.config.NpcSettings;
import derti.oculus.hud.ResourcePackTracker;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import derti.oculus.config.SoundSpec;
import org.bukkit.World;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * One mechanic in the world, or the body of an NPC of another plugin. Players with the resource pack see ten
 * models (the merchant has some more) that can move like limbs; the others see an ordinary mannequin in the same place. The entities are
 * never saved: they appear when somebody comes near.
 */
final class NpcFigure {

    /** Ticks in which the client reaches a pose. The next one comes sooner, so a late packet is no jerk. */
    private static final int GLIDE = 3;
    private static final int SECOND = 20;
    /** What the left hand does high up; with a box on that shoulder it is for the right one. */
    /** What is too exact to be thrown about: they have a smooth way of their own. */
    private static final Set<Gesture> EXACT = Set.of(Gesture.WORK, Gesture.STOW, Gesture.TUNE, Gesture.MUTE);
    private static final Set<Gesture> OTHER_HAND = java.util.EnumSet.of(Gesture.WAVE, Gesture.GOODBYE, Gesture.NERVOUS, Gesture.SCRATCH);
    /** Blocks from the feet to the words over the head. */
    private static final float OVERHEAD = 2.15f;
    /** The same player gets a nod not more often than this. */
    private static final int NOD_PAUSE = 60 * SECOND;
    private static final long NIGHT_BEGINS = 13_000;
    private static final long NIGHT_ENDS = 23_000;
    private static final int PREVIEW = 3 * SECOND;
    private static final float TOOL = 0.62f;
    private static final float TURN = 0.2f;
    private static final float SLOW_TURN = 0.09f;
    private static final float QUICK_TURN = 0.35f;
    /** The same as {@link #GLIDE} for steps: they are quick, and body and feet must come at the same time. */
    private static final int STEP_GLIDE = 2;
    /** Blocks in a tick that are more than running. */
    private static final double JUMP = 1.5;
    private static final double STANDS = 0.004;
    /** The merchant waits only this part of the usual time between two things he does out of boredom. */
    private static final double RESTLESS = 0.4;
    /** The mechanic waits so many times longer: he has his pockets. */
    private static final double CALM = 1.8;
    /** Ticks after a blow in which nobody feels another one. */
    private static final int UNHURT = 6;
    /** Blocks from his feet that he can hit with the crook: farther than a player reaches. */
    private static final double REACH = 6;
    /** Ticks he stays on his feet after a conversation. */
    private static final int LINGERS = 75;
    /** Between two things he does in his stance. */
    private static final int BORED = 7 * SECOND;
    /** Between two times he drinks, turns a page or whatever is done with what he holds. */
    private static final int THIRST = 9 * SECOND;
    /** Ticks for one of them. */
    private static final double ACT = 90;
    /** Blocks in which somebody must be for the box of Amélie to play. */
    private static final int JINGLE = 9;
    /** How far behind him something lands that he throws over his shoulder, in blocks. */
    private static final double BEHIND = 1.9;
    /** Where things come out of it, in pixels from her left shoulder, and half tones that fit together. */
    private static final Vector3f SPEAKER = new Vector3f(5.6f, -0.6f, 0.4f);
    private static final Vector3f ANTENNA = new Vector3f(4.2f, 9.4f, -1.5f);
    private static final int[] TUNE = {-5, -3, 0, 2, 4, 7, 9, 12};
    /** Height of the box that catches clicks when he sits. */
    private static final float LOW = 1.35f;

    private final JavaPlugin plugin;
    /** {@code null} for the body of an NPC of another plugin. */
    private @Nullable Npc npc;
    /** The mannequin of another plugin that is hidden from those who see the body. */
    private final @Nullable Mannequin host;
    private final Set<UUID> hidden = new HashSet<>();
    /** Folder of the item models. */
    private String models;
    /** Whether the entities have the skin on; it may still be on its way. */
    private boolean dressed;
    private Build build;
    /** How much the merchant kneels before somebody, from 0 to 1. */
    private double kneeling;
    /** Skin of the plain mannequin; {@code null}: the usual one. */
    private @Nullable ResolvableProfile face;
    /** Where he is now, and the way he looks when he talks to nobody. */
    private double x;
    private double y;
    private double z;
    private float ahead;
    /** Where the entities are. */
    private @Nullable Location shown;
    private boolean jumped;
    /** Part of the cycle of steps, how much he walks (1) or stands (0), and blocks per tick. */
    private double stride;
    private double walking;
    private double speed;
    private final Map<Part, ItemDisplay> parts = new EnumMap<>(Part.class);
    private final List<Entity> entities = new ArrayList<>();
    private final Set<UUID> watchers = new HashSet<>();
    private NpcPose pose = new NpcPose();
    /** Instead of {@link #pose} for the one who moves in his own way. */
    private @Nullable MerchantPose owl;
    /** The same for Gerbi. */
    private @Nullable StumpPose stump;
    /** Who sees him somewhere else now, in a scene of their own. */
    private final Set<UUID> elsewhere = new HashSet<>();
    private int glide = GLIDE;
    /** What the clients have; tiny changes are not worth a packet. */
    private final Map<Display, Sent> sent = new HashMap<>();
    private @Nullable ItemDisplay tool;
    private @Nullable Mannequin plain;
    private @Nullable Interaction box;

    private Gesture gesture = Gesture.STAND;
    /** After the tool is back in the pocket. */
    private Gesture next = Gesture.STAND;
    private int age;
    private long time;
    /** Ticks until he gets bored. */
    private int patience;
    /** Ticks until he falls asleep, at night. */
    private int awake;
    /** Players within his sight, and when he nodded to them. */
    private final Set<UUID> around = new HashSet<>();
    private final Map<UUID, Long> nodded = new HashMap<>();
    /** Players who talked to him and are still here. */
    private final Set<UUID> guests = new HashSet<>();
    /** Ticks a gesture is still shown that somebody wanted to see. */
    private int preview;
    /** Whom a nod, a wave or a fright is about. */
    private @Nullable Player focus;
    private float yaw;
    private float headYaw;
    private float headPitch;
    /** Whether they are towards somebody. */
    private boolean sees;
    /** How he spends his time, and what he sits in now: that changes only while he is on his feet. */
    private Manner manner = Manner.USUAL;
    private Stance stance = Stance.STAND;
    private Seat seat = Seat.NONE;
    /** 0 in his stance, 1 on his feet, and whether he gets up now. */
    private double risen = 1;
    private boolean rising;
    /** Ticks he stays on his feet though nobody talks to him. */
    private int upright;
    /** What he does out of boredom in his stance, below zero: nothing; and ticks of it. */
    private int act = -1;
    private double acted;
    private boolean swapped;
    /** Everybody breathes at his own time. */
    private double clock = ThreadLocalRandom.current().nextDouble(10_000);
    /** Degrees between the way he was put and the way he sits. */
    private float turn;
    /** How far he is from his place: forward and up, in pixels. */
    private double shiftZ;
    private double shiftY;
    /** What he has in his hand or pocket now; another thing is taken only when this one is away. */
    private Held held = Held.NOTHING;
    private @Nullable Display thing;
    /** 0 in the pocket, 1 in the hand; ticks it stays in the pocket though nobody talks to him. */
    private double grip;
    private int pocketed;
    /** Ticks he has been using it, below zero: he does not; ticks until then; how much he looks at it by himself. */
    private double used = -1;
    private int thirst;
    private double eyes;
    /** Blows he remembers, who has to get one back, and who got it since somebody asked. Only for the merchant. */
    private final Grudge grudge = new Grudge();
    private final Set<UUID> owed = new HashSet<>();
    private final List<Player> struck = new ArrayList<>();
    /** Of the merchant, as they were drawn last. */
    private Map<Part, NpcPose.Placed> drawn = Map.of();

    /** Of Amélie: what she says to herself, the words over her head, and ticks the box on her shoulder still talks. */
    private @Nullable Chatter chatter;
    private @Nullable TextDisplay bubble;
    /** What her box plays when nobody has asked for it, and what flies out of it. */
    private final Jingle jingle = new Jingle(ThreadLocalRandom.current());
    private final Marks marks = new Marks();
    private int airing;
    /** Ticks since it began. */
    private int onAir;
    private boolean lit;
    /** Of those who have one: joints with weight, a face that talks, the model of it that is shown, and the gesture before. */
    private @Nullable Bearing bearing;
    /** What the last blow does to his body, and when it was. */
    private final Jolt jolt = new Jolt();
    private long blown = -100;
    private @Nullable Motion motion;
    private @Nullable Mimic mimic;
    private String mien = Part.HEAD.model();
    private Gesture before = Gesture.STAND;
    /** Of the mechanic. */
    private @Nullable Pockets pockets;
    private float ground;
    /** What Amélie says to herself, and letters of it she has said. */
    private String murmur = "";
    private double murmured;
    /** Players he talks to; he looks at the first one. */
    private final List<Player> partners = new ArrayList<>();

    NpcFigure(JavaPlugin plugin, Npc npc, NpcSettings settings) {
        this(plugin, null, SkinLibrary.MECHANIC, settings);
        this.npc = npc;
        x = npc.x();
        y = npc.y();
        z = npc.z();
        ahead = npc.yaw();
        yaw = ahead;
    }

    /** The body of a mannequin of another plugin. */
    NpcFigure(JavaPlugin plugin, @Nullable Mannequin host, String models, NpcSettings settings) {
        this.plugin = plugin;
        this.host = host;
        this.models = models;
        build(models);
        patience = settings.idleAfter() * 20 + ThreadLocalRandom.current().nextInt(120);
        awake = patience;
        if (host != null) {
            follow(host);
            yaw = ahead;
        }
    }

    /** Only for a mechanic. */
    Npc npc() {
        return java.util.Objects.requireNonNull(npc);
    }

    @Nullable Mannequin host() {
        return host;
    }

    String models() {
        return models;
    }

    /** Other clothes; he appears in them at once. */
    void wear(String folder, @Nullable ResolvableProfile profile) {
        models = folder;
        build(folder);
        face = profile;
        remove();
        jumped = true;
    }

    private void build(String models) {
        build = models.equals(SkinLibrary.MERCHANT) ? Build.MERCHANT : models.equals(SkinLibrary.STUMP) ? Build.STUMP
                : models.equals(SkinLibrary.BROKER) ? Build.BROKER : Build.HUMAN;
        pose = new NpcPose();
        owl = build == Build.MERCHANT ? new MerchantPose(ThreadLocalRandom.current().nextLong()) : null;
        stump = build == Build.STUMP ? new StumpPose(ThreadLocalRandom.current().nextLong()) : null;
        grudge.forget();

        chatter = models.equals(SkinLibrary.AMELIE) ? new Chatter() : null;
        airing = 0;
        bearing = Bearing.of(models);
        motion = bearing == null ? null : new Motion(bearing);
        mimic = bearing != null ? new Mimic(bearing, ThreadLocalRandom.current()) : owl == null && stump == null ? null
                : new Mimic(null, ThreadLocalRandom.current(), stump != null ? StumpPose.PHRASE : Mimic.PHRASE);
        pockets = bearing == Bearing.MECHANIC ? new Pockets(ThreadLocalRandom.current()) : null;
        murmur = "";
    }

    /** Whether there is a box on the shoulder that talks when it wants to. */
    boolean radio() {
        return chatter != null;
    }

    Build build() {
        return build;
    }

    /** Speed in blocks per second as somebody of usual height would have it, for the same steps. */
    private double pace() {
        return speed * SECOND / build.legs();
    }

    // ── place ────────────────────────────────────────────────────

    /** {@code null} while it is not loaded. */
    @Nullable World world() {
        return host != null ? host.getWorld() : plugin.getServer().getWorld(npc().world());
    }

    /** Where his feet are now; the direction is always south, he is turned by the pose. */
    Location feet(World in) {
        return new Location(in, x, y, z);
    }

    /** The way he looks when he talks to nobody. */
    float ahead() {
        return ahead;
    }

    boolean busy() {
        return !partners.isEmpty();
    }

    void move(Location to) {
        x = to.getX();
        y = to.getY();
        z = to.getZ();
        ahead = Location.normalizeYaw(to.getYaw());
    }

    void settle(Npc home) {
        npc = home;
        stay(SECOND); // he looks for a wall or an edge again
        x = home.x();
        y = home.y();
        z = home.z();
        ahead = home.yaw();
    }

    private void follow(Mannequin host) {
        move(host.getLocation());
    }

    /** Whether he is somewhere else at once, so a new body has to appear; tells it only one time. */
    boolean jumped() {
        boolean was = jumped;
        jumped = false;
        return was;
    }

    /** Brings the entities to him and counts his steps. */
    private void travel() {
        Location from = shown;
        if (from == null) {
            return;
        }
        double way = Math.hypot(x - from.getX(), z - from.getZ());
        if (way > JUMP || Math.abs(y - from.getY()) > JUMP) {
            remove();
            speed = 0;
            walking = 0;
            yaw = ahead;
            jumped = true;
            return;
        }
        boolean goes = way > STANDS;
        if (shiftY < 0 && y < from.getY()) { // he was moved down to the ground, and now his feet come there themselves
            shiftY = Math.min(0, shiftY + (from.getY() - y) / Seat.PIXEL);
        }
        speed = goes ? speed + (way - speed) * (walking < 0.05 ? 1 : 0.3) : speed;
        walking += ((goes ? 1 : 0) - walking) * 0.3;
        if (goes) {
            stride = (stride + way / build.legs() / NpcPose.cycle(pace())) % 1;
        }
        if (goes || y != from.getY()) {
            shown = feet(from.getWorld());
            entities.forEach(entity -> entity.teleport(shown));
            follow();
        }
    }

    private boolean walks() {
        return walking > 0.02;
    }

    boolean owns(Entity entity) {
        return entities.contains(entity);
    }

    // ── stance ───────────────────────────────────────────────────

    void manner(Manner wanted) {
        if (wanted.stance() == manner.stance() && !wanted.equals(manner) && down()) {
            World world = world();
            manner = wanted;
            if (world != null && present() && risen <= 0) {
                seat = seat(world); // only moved a little
                turn = seat.turn();
            }
            return;
        }
        manner = wanted;
    }

    /** Whether he has no stance but the usual one: those who are no humans, and bodies of other plugins. */
    private boolean plainly() {
        return !build.human() || host != null;
    }

    /** Whether he sits, leans or is on his way there or back. */
    private boolean down() {
        return !plainly() && stance != Stance.STAND && risen < 1;
    }

    /** Whether he is on his feet, has put away what he held and may begin to talk. */
    boolean risen() {
        return stands() && (grip <= 0 || held.kind().stays() || !present());
    }

    private boolean stands() {
        return !down() || stance.upright || !present();
    }

    /** Ticks until then, about. */
    int rises() {
        return risen() ? 0 : (int) Math.ceil(Math.max(stands() ? 0 : stance.rise * (1 - risen), held.kind().stays() ? 0 : grip * HeldPose.REACH));
    }

    /** For somebody who wants to lead him somewhere: gets him up. @return whether he can go */
    boolean ready() {
        stay(10);
        return !down() || !present();
    }

    /** At least so many ticks on his feet. */
    void stay(int ticks) {
        upright = Math.max(upright, ticks);
    }

    /** Where he stands when he talks: not always where he lives. */
    Location stand(World in) {
        Location feet = feet(in);
        if (!plainly() && stance != Stance.STAND && !walks()) {
            feet.add(Seat.way(facing()).multiply(seat.standZ() * Seat.PIXEL)).add(0, seat.standY() * Seat.PIXEL, 0);
        }
        return feet;
    }

    /** The way he looks when nobody is near. */
    private float facing() {
        return Location.normalizeYaw(ahead + turn);
    }

    /**
     * Where he would sit now. The shift was chosen for his home, which may be above the ground; when he has walked,
     * his feet are on the ground, and the same shift would put him into it.
     */
    private Seat seat(World in) {
        Location now = place(in);
        Npc home = npc();
        if (Math.hypot(home.x() - x, home.z() - z) < 0.1) {
            now.setY(home.y());
            return Seat.find(in, now, manner).above(home.y() - y);
        }
        if (manner.up() >= 0) {
            return Seat.find(in, now, manner);
        }
        double less = Seat.gap(in, home.feet(in)) - Seat.gap(in, now);
        return Seat.find(in, now, manner.withShift(manner.forward(), Math.clamp(Math.round(manner.up() + less * 100), manner.up(), 0)));
    }

    private Location place(World in) {
        Location home = feet(in);
        home.setYaw(ahead);
        return home;
    }

    /** What is wrong with his place; {@code null}: nothing, or he is not there. */
    @Nullable Stance misplaced() {
        World world = world();
        return plainly() || world == null || !present() || seat(world).found() ? null : manner.stance();
    }

    /** When somebody comes near he has been sitting there for a long time. */
    private void settleDown() {
        boolean sits = !plainly() && manner.stance() != Stance.STAND && partners.isEmpty() && upright <= 0 && shown != null;
        stance = plainly() ? Stance.STAND : manner.stance();
        act = -1;
        risen = sits ? 0 : 1;
        rising = false;
        patience = sits ? ThreadLocalRandom.current().nextInt(BORED) : patience;
        seat = sits ? seat(shown.getWorld()) : Seat.NONE;
        turn = seat.turn();
        yaw = sits ? facing() : yaw;
        double[] shift = sits ? StancePose.shift(0, seat) : new double[2];
        shiftZ = shift[0];
        shiftY = shift[1];
        if (sits) {
            pose = StancePose.of(stance, moment());
        }
    }

    /** A tick of getting up, sitting down and what he does there. @return whether he may turn to somebody */
    private boolean live(NpcSettings settings) {
        clock += plainly() ? 1 : manner.temper().speed;
        if (plainly()) {
            return true;
        }
        if (partners.isEmpty() && upright > 0) {
            upright--;
        }
        boolean up = !partners.isEmpty() || upright > 0 || walks() || preview > 0 && !StancePose.seated(gesture) || stance != manner.stance();
        if (walks()) {
            risen = Math.min(1, risen + 0.2); // another plugin has not asked
            if (risen >= 1) {
                seat = Seat.NONE;
                turn = 0;
            }
        } else if (up) {
            rising = true;
            risen = stance.rise == 0 ? 1 : Math.min(1, risen + 1.0 / stance.rise);
            act = -1;
        } else if (risen >= 1) {
            sitDown();
        } else {
            rising = false;
            risen = Math.max(0, risen - 0.9 / stance.rise);
            if (risen <= 0) {
                rest(settings);
            }
        }
        if (risen >= 1 && stance != manner.stance() && up) {
            stance = Stance.STAND;
            if (manner.stance() == Stance.STAND) {
                seat = Seat.NONE;
                turn = 0;
            }
            if (manner.stance() != Stance.STAND && partners.isEmpty() && upright <= 0 && !walks() && preview == 0) {
                sitDown();
            }
        }
        double[] shift = StancePose.shift(risen, seat);
        double part = walks() ? 0.15 : NpcPose.EASE;
        shiftZ += (shift[0] - shiftZ) * part;
        shiftY += (shift[1] - shiftY) * part;
        follow();
        return stands();
    }

    // ── what he holds ────────────────────────────────────────────

    /** His hands stay empty for at least so many ticks. */
    void pocket(int ticks) {
        pocketed = Math.max(pocketed, ticks);
    }

    /** Whether he wants to have it in his hand. */
    private boolean holds() {
        return held.equals(wantedThing()) && (held.kind().stays() || partners.isEmpty() && pocketed <= 0 && (preview == 0 || StancePose.seated(gesture)));
    }

    private Held wantedThing() {
        return plainly() ? Held.NOTHING : manner.held();
    }

    /** A tick of taking it out, using it and putting it away. */
    private void handle(NpcSettings settings) {
        if (partners.isEmpty() && pocketed > 0) {
            pocketed--;
        }
        if (grip <= 0 && !held.equals(wantedThing())) {
            take();
        }
        if (held.kind() == Held.Kind.NONE) {
            return;
        }
        boolean holds = holds();
        grip = Math.clamp(grip + (holds ? 1.0 : -1.0) / HeldPose.REACH, 0, 1);
        eyes += ((sees || walks() || gesture != Gesture.STAND ? 0 : 1) - eyes) * 0.12;
        boolean free = holds && grip >= 1 && partners.isEmpty() && gesture == Gesture.STAND && !walks() && (risen <= 0 || !down());
        if (!free) {
            used = -1;
        } else if (used >= 0) {
            used += manner.temper().speed;
            used = used >= held.kind().use ? -1 : used;
        } else if (settings.idle() && act < 0 && --thirst <= 0) {
            used = 0;
            thirst = held.kind().use + (int) (THIRST * manner.temper().pause * ThreadLocalRandom.current().nextDouble(0.6, 1.5));
        }
        if (plain != null) {
            ItemStack shown = grip > 0.5 ? thing(held) : ItemStack.empty();
            if (!plain.getEquipment().getItemInMainHand().equals(shown)) {
                plain.getEquipment().setItemInMainHand(shown, true);
            }
        }
    }

    /** Puts the thing he shall have into his pocket. */
    private void take() {
        if (thing != null) {
            entities.remove(thing);
            sent.remove(thing);
            thing.remove();
            thing = null;
        }
        if (plain != null) {
            plain.getEquipment().setItemInMainHand(null, true);
        }
        held = wantedThing();
        used = -1;
        thirst = ThreadLocalRandom.current().nextInt(SECOND * 2, THIRST);
        if (held.kind() == Held.Kind.NONE || shown == null) {
            return;
        }
        boolean lamp = held.kind() == Held.Kind.LANTERN;
        Class<? extends Display> body = lamp ? BlockDisplay.class : ItemDisplay.class;
        thing = shown.getWorld().spawn(shown, body, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setTeleportDuration(STEP_GLIDE);
            created.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(), new Quaternionf()));
            if (created instanceof BlockDisplay block) {
                Lantern lantern = (Lantern) Material.LANTERN.createBlockData();
                lantern.setHanging(true);
                block.setBlock(lantern);
                block.setBrightness(new Display.Brightness(15, 15));
            } else if (created instanceof ItemDisplay item) {
                item.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.THIRDPERSON_RIGHTHAND);
                item.setItemStack(thing(held));
            }
        });
        entities.add(thing);
    }

    private static ItemStack thing(Held held) {
        return switch (held.kind()) {
            case NONE -> ItemStack.empty();
            case BOTTLE -> new ItemStack(Material.HONEY_BOTTLE);
            case BOOK -> new ItemStack(Material.BOOK);
            case ROD -> new ItemStack(Material.FISHING_ROD);
            case TOOL -> new ItemStack(Material.IRON_PICKAXE);
            case LANTERN -> new ItemStack(Material.LANTERN);
            case BREAD -> new ItemStack(Material.BREAD);
            case OWN -> {
                try {
                    yield ItemStack.deserializeBytes(Base64.getDecoder().decode(held.item()));
                } catch (RuntimeException broken) { // from a newer version of the game or written by hand
                    yield new ItemStack(Material.BARRIER);
                }
            }
        };
    }

    private double using() {
        return used < 0 ? -1 : used / held.kind().use;
    }

    /** Begins with it, once he looks the right way. */
    private void sitDown() {
        if (manner.stance() == Stance.STAND || !StancePose.seated(gesture) || shown == null) {
            return;
        }
        Seat found = seat(shown.getWorld());
        turn = found.turn();
        if (Math.abs(Location.normalizeYaw(yaw - facing())) > 6) {
            return; // he turns there first
        }
        boolean same = Math.hypot(shiftZ - found.standZ(), shiftY - found.standY()) < 1;
        stance = manner.stance();
        seat = same ? found : found.from(shiftZ, shiftY);
        rising = false;
        risen = 1 - 0.9 / stance.rise;
        patience = SECOND * 3;
    }

    /** He is there: from now on he gets up as that place wants it, and does something from time to time. */
    private void rest(NpcSettings settings) {
        if (seat.passing()) {
            seat = seat(shown.getWorld());
            turn = seat.turn();
        }
        if (act >= 0) {
            acted += manner.temper().speed;
            if (gesture != Gesture.STAND || acted >= ACT) {
                swapped ^= stance == Stance.WALL && act == 0 && acted >= ACT;
                act = -1;
            }
            return;
        }
        if (!settings.idle() || gesture != Gesture.STAND || used >= 0 || --patience > 0) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        patience = (int) (BORED * manner.temper().pause * random.nextDouble(0.5, 1.6));
        int next = random.nextInt(Stance.ACTS + 1);
        if (next < Stance.ACTS) {
            act = next;
            acted = 0;
        } else {
            perform(Gesture.LOOK_AROUND);
        }
    }

    private StancePose.Moment moment() {
        return new StancePose.Moment(risen, rising, clock, act, acted / ACT, swapped, gesture, age, headYaw, headPitch, manner.temper(), seat);
    }

    private NpcPose wanted() {
        if (!down()) {
            NpcPose own = usual();
            return radio() && OTHER_HAND.contains(gesture) ? own.otherHand() : own;
        }
        if (stance.upright && !StancePose.seated(gesture)) { // he talks already while his arms come down
            return usual();
        }
        return StancePose.of(stance, moment());
    }

    private NpcPose usual() {
        boolean idles = gesture == Gesture.STAND || gesture == Gesture.NOD;
        if (bearing == null || mimic == null || idles && bearing != Bearing.MECHANIC && (walks() || grip > 0)) {
            return NpcPose.of(gesture, age, clock, headYaw, headPitch); // his own way to stand would be in the way
        }
        if (pockets != null && pockets.busy()) {
            return MechanicPose.searches(NpcPose.of(gesture, age, clock, headYaw, headPitch), clock, pockets.age(), pockets.find(), pockets.throwsIt());
        }
        return TalkPose.of(bearing, gesture, age, clock, headYaw, headPitch, mimic.beat(), partners.isEmpty());
    }

    /** From where he lives to where he is. */
    private org.bukkit.util.Vector shift() {
        return Seat.way(facing()).multiply(shiftZ * Seat.PIXEL).setY(shiftY * Seat.PIXEL);
    }

    private NpcPose.Placed moved(NpcPose.Placed placed) {
        placed.at().mul(build.tall());
        if (Math.abs(shiftZ) + Math.abs(shiftY) > 0.01) {
            placed.at().add(shift().toVector3f());
        }
        return placed;
    }

    private Location eyes(Location feet) {
        org.joml.Vector3f neck = pose.place(Part.HEAD, yaw).at().mul(build.tall());
        return feet.clone().add(shift()).add(neck.x, neck.y + 4 * Seat.PIXEL * build.tall(), neck.z);
    }

    /** What can be clicked, the plain mannequin and the shadow are where he is, not where he lives. */
    private void follow() {
        if (plainly() || shown == null || box == null) {
            return;
        }
        Location place = shown.clone().add(shift());
        if (box.getLocation().distanceSquared(place) > 0.0025) {
            box.teleport(place);
        }
        boolean low = down() && stance.low() && risen < 0.5;
        box.setInteractionHeight(low ? LOW : build.height);
        if (plain != null) {
            if (plain.getLocation().distanceSquared(place) > 0.0025) {
                place.setRotation(plain.getYaw(), plain.getPitch());
                plain.teleport(place);
            }
            Pose crouches = low ? Pose.SNEAKING : Pose.STANDING;
            if (plain.getPose() != crouches) {
                plain.setPose(crouches);
            }
        }
        ItemDisplay body = parts.get(Part.BODY);
        float shadow = Math.hypot(shiftZ, shiftY) > 4 ? 0 : 0.5f;
        if (body != null && body.getShadowRadius() != shadow) {
            body.setShadowRadius(shadow);
        }
    }

    // ── entities ─────────────────────────────────────────────────

    /** Creates what is missing: an unloaded chunk takes the entities with it. */
    void appear(Location feet, SkinLibrary skins) {
        if (!entities.isEmpty() && entities.stream().allMatch(Entity::isValid)) {
            return;
        }
        remove();
        shown = feet;
        settleDown();
        dressed = skins.ready(models);
        for (Part part : build.parts) {
            parts.put(part, model(feet, skins.item(models, part), part == Part.BODY));
        }
        mien = Part.HEAD.model();
        tool = model(feet, null, false); // in the pocket
        take();
        grip = thing != null && holds() ? 1 : 0;
        if (host == null) {
            plain = feet.getWorld().spawn(feet, Mannequin.class, created -> {
                created.setVisibleByDefault(false);
                created.setPersistent(false);
                created.setProfile(face == null ? Mannequin.defaultProfile() : face);
                created.setDescription(null);
                created.setImmovable(true);
                created.setGravity(false);
                created.setInvulnerable(true);
                created.setCollidable(false);
                created.setSilent(true);
                var scale = build == Build.STUMP || build == Build.BROKER ? created.getAttribute(org.bukkit.attribute.Attribute.SCALE) : null;
                if (scale != null) { // without the pack he is at least as small, or as tall
                    scale.setBaseValue(build.height / Build.HUMAN.height);
                }
            });
            entities.add(plain);
        }
        box = feet.getWorld().spawn(feet, Interaction.class, created -> {
            created.setPersistent(false);
            created.setInteractionWidth(build.width);
            created.setInteractionHeight(build.height);
            created.setResponsive(true);
        });
        entities.add(box);
        draw(0);
        follow();
    }

    private ItemDisplay model(Location feet, @Nullable ItemStack item, boolean shadow) {
        ItemDisplay display = feet.getWorld().spawn(feet, ItemDisplay.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            created.setItemStack(item);
            created.setTeleportDuration(STEP_GLIDE);
            if (shadow) {
                created.setShadowRadius(0.5f);
                created.setShadowStrength(1);
            }
        });
        entities.add(display);
        return display;
    }

    void remove() {
        if (host != null) {
            hidden.stream().map(plugin.getServer()::getPlayer).filter(java.util.Objects::nonNull)
                    .forEach(player -> see(player, host, true));
            hidden.clear();
        }
        shown = null;
        entities.forEach(Entity::remove);
        entities.clear();
        parts.clear();
        watchers.clear();
        sent.clear();
        around.clear();
        guests.clear();
        owed.clear();
        focus = null;
        tool = null;
        thing = null;
        held = Held.NOTHING;
        grip = 0;
        plain = null;
        box = null;
        bubble = null;
        lit = false;
        marks.clear();
        jingle.hush();
    }

    /** Shows every player near the body their client can draw. */
    void showTo(Collection<Player> near, SkinLibrary skins, ResourcePackTracker packs) {
        if (!dressed && skins.ready(models)) {
            dressed = true;
            parts.forEach((part, display) -> display.setItemStack(skins.item(models, part)));
            mien = Part.HEAD.model();
        }
        Set<UUID> present = new HashSet<>();
        for (Player player : near) {
            present.add(player.getUniqueId());
            if (elsewhere.contains(player.getUniqueId())) {
                continue;
            }
            boolean pack = skins.seenBy(player, models, packs);
            for (ItemDisplay display : parts.values()) {
                see(player, display, pack);
            }
            see(player, tool, pack);
            see(player, thing, pack);
            see(player, plain, !pack);
            if (host != null) {
                see(player, host, !pack);
                if (pack) {
                    hidden.add(player.getUniqueId());
                }
            }
        }
        watchers.retainAll(present);
        watchers.addAll(present);
    }

    /**
     * For a scene in which the player sees another body of his.
     *
     * @param gone  false: he is here again
     */
    void vanish(Player player, boolean gone) {
        if (gone ? !elsewhere.add(player.getUniqueId()) : !elsewhere.remove(player.getUniqueId())) {
            return;
        }
        if (!plugin.isEnabled() || !player.isOnline()) {
            return;
        }
        marks.clear();
        parts.values().forEach(part -> see(player, part, !gone));
        see(player, tool, !gone);
        see(player, thing, !gone);
        see(player, plain, false); // scenes are only for those who have the pack
    }

    private void see(Player player, @Nullable Entity entity, boolean visible) {
        if (entity == null || player.canSee(entity) == visible) {
            return;
        }
        if (visible) {
            player.showEntity(plugin, entity);
        } else {
            player.hideEntity(plugin, entity);
        }
    }

    // ── behaviour ────────────────────────────────────────────────

    void attend(Player player) {
        if (partners.contains(player)) {
            return;
        }
        partners.add(player);
        preview = 0;
        if (partners.size() == 1) {
            perform(Gesture.STAND); // whatever he did out of boredom
        }
    }

    /** The conversation is over; may be called again. */
    void dismiss(Player player, NpcSettings settings) {
        if (!partners.remove(player)) {
            return;
        }
        perform(Gesture.STAND);
        patience = settings.idleAfter() * 20;
        awake = patience;
        stay(LINGERS);
        pocket(LINGERS);
        guests.add(player.getUniqueId());
        around.add(player.getUniqueId());
        nodded.put(player.getUniqueId(), time);
    }

    /** He goes away himself and comes back, so there is nobody to wave to. */
    void part(Player player) {
        guests.remove(player.getUniqueId());
    }

    boolean asleep() {
        return gesture == Gesture.SLEEP;
    }

    /** @return false when he is not there or talks to somebody */
    boolean preview(Player who, Gesture wanted) {
        if (!present() || !partners.isEmpty()) {
            return false;
        }
        focus = who;
        gesture = Gesture.STAND; // also the same one again
        perform(wanted);
        int ticks = wanted.by(build).ticks;
        preview = ticks > 0 ? ticks : PREVIEW;
        return true;
    }

    /** Whether somebody looks at an emotion of his. */
    boolean previews() {
        return preview > 0;
    }

    /** Whether he has a body now, which he has while somebody is near. */
    boolean present() {
        return !entities.isEmpty();
    }

    /** Somebody hit him or something exploded. */
    void startle(@Nullable Player who, NpcSettings settings) {
        if (!settings.reactions() || entities.isEmpty() || !partners.isEmpty() || gesture == Gesture.START || grudge.sore()) {
            return;
        }
        awake = settings.idleAfter() * 20;
        patience = awake;
        focus = who;
        perform(Gesture.START);
    }

    /** Somebody hit him. The blow is always seen; what he thinks of it only when he talks to nobody. */
    void hit(Player who, NpcSettings settings) {
        if (owl != null || stump != null) { // they have a way of their own
            startle(who, settings);
            return;
        }
        if (!settings.reactions() || entities.isEmpty() || time - blown < UNHURT) {
            return;
        }
        blown = time;
        Location feet = parts.get(Part.BODY).getLocation();
        double[] way = Jolt.way(yaw, feet.getX() - who.getX(), feet.getZ() - who.getZ());
        jolt.hit(way[0], way[1], bearing == null ? 1 : bearing.light, bearing == null || down() || walks() ? 0 : bearing.hop);
        if (chatter != null) { // her box does not like it either
            airing = Math.max(airing, 8);
            emit(settings);
        }
        if (!partners.isEmpty()) {
            return;
        }
        awake = settings.idleAfter() * SECOND;
        patience = awake;
        focus = who;
        preview = 0;
        Gesture own = Blows.of(bearing, walks());
        if (gesture == own) {
            age = Blows.again(own);
        } else {
            perform(own);
        }
    }

    /** Whether he answers blows in his own way. */
    boolean grudges(NpcSettings settings) {
        return owl != null && host == null && settings.reactions() && settings.anger().enabled();
    }

    /** Somebody hit him, and he {@link #grudges}. @return whether he gives it back, so nobody can talk to him any more */
    boolean provoke(Player who, NpcSettings settings) {
        Grudge.Answer answer = !present() ? null : grudge.blow(who.getUniqueId(), settings.anger().endures(), settings.anger().calmSeconds() * SECOND);
        if (answer == null) {
            return false;
        }
        patience = settings.idleAfter() * SECOND;
        if (answer == Grudge.Answer.STRIKE) {
            focus = who;
            owed.add(who.getUniqueId());
            return true;
        }
        if (partners.isEmpty()) {
            focus = who;
            preview = 0;
            again(answer == Grudge.Answer.THREAT ? Gesture.THREAT : Gesture.SCORN);
        } else { // he does not interrupt himself for that
            sound(settings, answer == Grudge.Answer.THREAT ? MerchantPose.Cue.HISS : MerchantPose.Cue.SNAP);
        }
        return false;
    }

    /** He talks to nobody now. */
    boolean angry() {
        return grudge.angry();
    }

    /** Who was hit with the crook since the last call. */
    List<Player> struck() {
        if (struck.isEmpty()) {
            return List.of();
        }
        List<Player> hit = List.copyOf(struck);
        struck.clear();
        return hit;
    }

    /** One blow is for all who have earned it until it comes down; whoever hits him after that gets the next one. */
    private void strikeBack(NpcSettings settings) {
        if (owed.isEmpty() || !partners.isEmpty()) {
            return;
        }
        if (gesture != Gesture.STRIKE || age > MerchantPose.LANDS) {
            preview = 0;
            gesture = Gesture.STRIKE;
            next = Gesture.STRIKE;
            age = 0;
        } else if (age == MerchantPose.LANDS) {
            Location feet = parts.get(Part.BODY).getLocation();
            for (UUID id : owed) {
                Player player = plugin.getServer().getPlayer(id);
                if (player != null && !player.isDead() && player.getWorld().equals(feet.getWorld()) && player.getLocation().distance(feet) <= REACH) {
                    struck.add(player);
                }
            }
            owed.clear();
            if (!struck.isEmpty()) {
                sound(settings, MerchantPose.Cue.BLOW);
            }
            if (plain != null) {
                plain.swingMainHand();
            }
        }
    }

    /** What he does while he speaks; only the first of several players directs him. */
    /** In how many ticks his parts come to where they are now; what he holds must not be quicker. */
    int glide() {
        return glide;
    }

    void perform(Player player, Gesture next) {
        if (!partners.isEmpty() && partners.getFirst() == player) {
            perform(next);
        }
    }

    /** One tick of his own words, also when none of them comes. @param from,to letters of the text that appeared now */
    void utter(Player player, String text, int from, int to) {
        if (mimic != null && minds(player)) {
            mimic.utter(text, from, to);
        }
    }

    /** Whether this player directs him. */
    boolean minds(Player player) {
        return !partners.isEmpty() && partners.getFirst() == player;
    }

    /** The left fist of the merchant, in the world. {@code null}: he is another one or not there. */
    org.bukkit.util.@Nullable Vector fist() {
        NpcPose.Placed fist = owl == null || shown == null || !present() ? null : drawn.get(Part.LEFT_FIST);
        return fist == null ? null : shown.toVector().add(org.bukkit.util.Vector.fromJOML(fist.at()));
    }

    /** From the beginning, also when it is the same one. */
    void again(Gesture wanted) {
        if (gesture == wanted.by(build) && gesture.ticks > 0) {
            age = 0;
        }
        perform(wanted);
    }

    private void perform(Gesture asked) {
        Gesture wanted = asked.by(build);
        next = wanted;
        if (gesture == wanted || gesture == Gesture.STOW) {
            return;
        }
        gesture = NpcPose.toolOut(gesture, age) > 0 ? Gesture.STOW : wanted;
        age = 0;
    }

    /** Called every tick. */
    void tick(NpcSettings settings) {
        if (host != null && host.isValid()) {
            follow(host);
        }
        travel();
        boolean calm = grudge.tick();
        if (watchers.isEmpty() || entities.isEmpty()) {
            return;
        }
        partners.removeIf(player -> !player.isOnline());
        time++;
        age++;
        if (preview > 0 && !StancePose.seated(gesture) && !risen()) {
            age = 0; // he gets up first
            preview++;
        }
        if (gesture.ticks > 0 && age >= gesture.ticks) {
            gesture = gesture == Gesture.STOW ? next : Gesture.STAND;
            age = 0;
        }
        if (calm && partners.isEmpty()) {
            preview = 0;
            perform(Gesture.SOOTHE);
        }
        strikeBack(settings);
        boolean ready = live(settings);
        handle(settings);
        Player partner = partners.isEmpty() ? null : partners.getFirst();
        if (partner == null && walks()) {
            patience = settings.idleAfter() * SECOND;
            awake = patience;
            if (preview == 0 && (gesture == Gesture.SLEEP || gesture.ticks > 0 && !gesture.looks && gesture != Gesture.STOW)) {
                perform(Gesture.STAND); // no stretching on the way
            }
        }
        if (time % 5 == 0) {
            notice(settings);
        }
        if (preview > 0 && --preview == 0) {
            perform(Gesture.STAND);
        }
        if (partner == null && awake > 0) {
            awake--; // whatever he does meanwhile
        }
        if (partner == null && gesture == Gesture.SLEEP) {
            if (!night(settings)) {
                perform(down() ? Gesture.LOOK_AROUND : Gesture.STRETCH);
            }
        } else if (partner == null && gesture == Gesture.STAND && awake <= 0 && night(settings)) {
            perform(Gesture.SLEEP);
        } else if (partner == null && gesture == Gesture.STAND && preview == 0 && settings.idle() && !down() && used < 0 && !grudge.sore() && !jingle.busy()
                && (pockets == null || !pockets.busy())) {
            patience--;
            if (patience <= 0) {
                Gesture[] bored = stump != null
                        ? new Gesture[] {Gesture.STRETCH, Gesture.STRETCH, Gesture.LOOK_AROUND, Gesture.SCRATCH, Gesture.PONDER, Gesture.HANDS, Gesture.SHRUG}
                        : owl != null
                        ? new Gesture[] {Gesture.LOOK_AROUND, Gesture.SWIVEL, Gesture.SWIVEL, Gesture.RUFFLE, Gesture.BOB, Gesture.GROAN, Gesture.GROAN,
                                Gesture.VIAL, Gesture.TILT, Gesture.WRAP, Gesture.KNOCK, Gesture.HANDS, Gesture.STRETCH}
                        : bearing == Bearing.BROKER
                        ? new Gesture[] {Gesture.LOOK_AROUND, Gesture.PONDER} // he is not one to stretch before others
                        : pockets != null
                        ? new Gesture[] {Gesture.LOOK_AROUND, Gesture.PONDER, Gesture.HANDS} // he stands there calmly
                        : radio()
                        ? new Gesture[] {Gesture.LOOK_AROUND, Gesture.TUNE, Gesture.TUNE, Gesture.HANDS, Gesture.PONDER, Gesture.STRETCH}
                        : new Gesture[] {Gesture.STRETCH, Gesture.SCRATCH, Gesture.LOOK_AROUND, Gesture.PONDER, Gesture.HANDS};
                ThreadLocalRandom random = ThreadLocalRandom.current();
                if (grip > 0) {
                    bored = new Gesture[] {Gesture.LOOK_AROUND}; // his hands are full
                }
                perform(bored[random.nextInt(bored.length)]);
                if (gesture.ticks == 0) {
                    preview = 2 * SECOND; // he alone does it without an end
                }
                patience = gesture.ticks + (int) (settings.idlePause() * 20 * random.nextDouble(0.7, 1.4) * (owl != null ? RESTLESS : pockets != null ? CALM * manner.temper().pause : manner.temper().pause));
            }
        }
        if (pockets != null) {
            boolean idles = gesture == Gesture.STAND || gesture == Gesture.NOD && pockets.busy();
            pockets.tick(partner == null && idles && preview == 0 && settings.idle() && !walks() && !down() && held.kind() == Held.Kind.NONE,
                    manner.temper().pause);
        }
        if (chatter != null) {
            if (!jingle.busy()) {
                chat(chatter, settings);
            }
            play(chatter, settings);
            air(settings);
        }
        Player seen = partner;
        if (seen == null && (gesture == Gesture.STAND || gesture.looks || preview > 0)) {
            seen = (gesture.looks || preview > 0) && focus != null && focus.isOnline() ? focus : nearest(settings.lookRange());
        }
        boolean faces = grudge.angry() || gesture == Gesture.THREAT || gesture == Gesture.STRIKE
                || Blows.is(gesture) && age >= Blows.turns(gesture) && !down() && !walks();
        if (partner == null && grudge.angry() && glares(settings)) {
            seen = focus;
        }
        boolean kneels = build == Build.MERCHANT && partner != null && !walks();
        kneeling += ((kneels ? 1 : 0) - kneeling) * 0.14;
        sees = seen != null;
        if (mimic != null) {
            mimic.tick();
            if (bearing != null) {
                frown(mimic, bearing);
            }
        }
        look(seen, partner != null && host == null && ready || partner == null && faces || stump != null && seen != null && !walks());
        jolt.tick();
        draw(mimic != null ? STEP_GLIDE : GLIDE); // what is smooth already must not be smoothed away
        if (owl != null) {
            glide = owl.sharp() ? 1 : STEP_GLIDE;
            owl.heard().forEach(cue -> sound(settings, cue));
        }
    }

    /** Whether the one who made him angry is still near. */
    // ── the box on the shoulder ──────────────────────────────────

    /** It talks now; has to be called every tick while it does. */
    void transmit() {
        airing = 2;
    }

    /** Music that nobody has asked for, and what she does about it. */
    private void play(Chatter chatter, NpcSettings settings) {
        boolean still = partners.isEmpty() && chatter.word() == null && !down() && !walks() && grip <= 0 && gesture != Gesture.SLEEP && gesture != Gesture.STOW
                && !Blows.is(gesture);
        Player near = nearest(JINGLE);
        // It does not begin in the middle of something else, but what she does then is a part of it.
        boolean free = still && near != null && (jingle.busy() || gesture == Gesture.STAND && preview == 0);
        switch (jingle.tick(settings.radio().musicSeconds(), free)) {
            case NOTICE -> react(Gesture.START);
            case TUNE -> react(Gesture.TUNE);
            case MUTE -> react(Gesture.MUTE);
            case NONE -> { }
        }
        if (jingle.plays()) {
            airing = Math.max(airing, 1); // its lamps blink
        }
        if (jingle.sends()) {
            emit(settings);
        }
        marks.tick();
    }

    /** At once, whatever she is doing. */
    private void react(Gesture wanted) {
        preview = 0;
        focus = null;
        gesture = Gesture.STAND;
        perform(wanted);
    }

    private void emit(NpcSettings settings) {
        ItemDisplay arm = parts.get(Part.LEFT_ARM);
        if (arm == null || shown == null) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        boolean signal = random.nextInt(3) == 0;
        NpcPose.Placed shoulder = moved(pose.place(Part.LEFT_ARM, yaw));
        Vector3f from = shoulder.turn().transform(new Vector3f(signal ? ANTENNA : SPEAKER).mul(Puppet.PIXEL)).add(shoulder.at());
        Vector3f way = new Quaternionf().rotationY((float) Math.toRadians(-yaw))
                .transform(new Vector3f((float) random.nextDouble(0.1, 0.5), (float) random.nextDouble(0.45, 0.85), (float) random.nextDouble(-0.15, 0.4)));
        List<String> pictures = signal ? Marks.SIGNALS : Marks.NOTES;
        List<Player> viewers = watchers.stream().map(plugin.getServer()::getPlayer).filter(player -> player != null && player.canSee(arm)).toList();
        Location feet = shown.clone();
        feet.setRotation(0, 0);
        marks.send(plugin, feet, pictures.get(random.nextInt(pictures.size())), from, way, viewers);
        SoundSpec note = settings.radio().sounds().get("note");
        if (note != null) {
            Location speaker = feet.add(from.x, from.y, from.z);
            float pitch = note.pitch() * (float) Math.pow(2, TUNE[random.nextInt(TUNE.length)] / 12.0);
            viewers.forEach(player -> note.play(player, speaker, pitch));
        }
    }

    /** What she says while nobody talks to her. */
    private void chat(Chatter chatter, NpcSettings settings) {
        if (!partners.isEmpty() || gesture == Gesture.SLEEP) {
            chatter.hush();
            say(null, settings);
            return;
        }
        List<Player> near = watchers.stream().map(plugin.getServer()::getPlayer).filter(java.util.Objects::nonNull).toList();
        if (chatter.tick(settings.radio(), near, parts.get(Part.BODY).getLocation())) {
            say(chatter.word(), settings);
        }
        if (chatter.word() != null && chatter.word().strange()) {
            transmit();
        } else if (chatter.word() != null && mimic != null) {
            int from = (int) murmured;
            murmured = Math.min(murmur.length(), murmured + settings.lettersPerSecond() / 20.0);
            mimic.utter(murmur, from, (int) murmured);
        }
    }

    private void say(Radio.@Nullable Word word, NpcSettings settings) {
        if (bubble != null) {
            entities.remove(bubble);
            bubble.remove();
            bubble = null;
        }
        if (word == null || shown == null) {
            return;
        }
        Markup markup = Markup.parse(word.text());
        murmur = markup.text();
        murmured = 0;
        bubble = shown.getWorld().spawn(shown, TextDisplay.class, created -> {
            created.setPersistent(false);
            created.setBillboard(Display.Billboard.VERTICAL);
            created.setTeleportDuration(STEP_GLIDE);
            created.setLineWidth(170);
            created.setViewRange(0.25f);
            created.setShadowed(true);
            created.setBackgroundColor(Color.fromARGB(120, 24, 16, 20));
            created.setBrightness(new Display.Brightness(15, 15));
            created.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f((float) shift().getX(), OVERHEAD + (float) shift().getY(), (float) shift().getZ()),
                    new org.joml.Quaternionf(), new org.joml.Vector3f(0.7f), new org.joml.Quaternionf()));
            created.text(word.strange()
                    ? Component.text(word.speaker(), TextColor.color(0xE0A868)).appendNewline().append(Component.text(markup.text(), TextColor.color(0xF2D9AE)))
                    : Component.text(markup.text(), TextColor.color(0xEBDFC3)));
        });
        entities.add(bubble);
        Gesture first = markup.cues().stream().map(Markup.Cue::gesture).filter(java.util.Objects::nonNull).findFirst().orElse(null);
        if (first != null && !down() && !walks() && grip <= 0 && gesture != Gesture.STOW) {
            focus = nearest(settings.lookRange());
            perform(first);
            preview = first.ticks > 0 ? first.ticks : 2 * SECOND;
        }
    }

    /** Its lamps blink and it crackles while it talks. */
    private void air(NpcSettings settings) {
        ItemDisplay arm = parts.get(Part.LEFT_ARM);
        boolean talks = airing > 0;
        if (talks) {
            airing--;
            if (onAir == 0) {
                sound(settings.radio().sounds().get("static"), build.talking);
            } else if (onAir % 26 == 0) {
                sound(settings.radio().sounds().get("crackle"), build.talking);
            }
            onAir++;
        } else if (onAir > 0) {
            onAir = 0;
            sound(settings.radio().sounds().get("beep"), build.talking);
        }
        boolean bright = talks && onAir % 11 < 8;
        if (arm != null && bright != lit) {
            lit = bright;
            arm.setItemStack(SkinLibrary.item(models + Part.LEFT_ARM.model() + (bright ? "_live" : "")));
        }
    }

    /** Another head for every shape of his mouth and everything his eyes do. */
    private void frown(Mimic mimic, Bearing bearing) {
        boolean sleeps = gesture == Gesture.SLEEP && age > SECOND || gesture == Gesture.STRETCH && age > 12 && age < 34;
        boolean wonders = pockets != null && pockets.find() != null && pockets.age() >= Pockets.LOOKS && pockets.age() < Pockets.LOOKS + SECOND;
        String model = mimic.model(sleeps ? Mimic.Eyes.BLINK : wonders ? Mimic.Eyes.BROW
                : time - blown < 5 && !Blows.is(gesture) ? Mimic.Eyes.BLINK : TalkPose.eyes(bearing, gesture, age));
        ItemDisplay head = parts.get(Part.HEAD);
        if (head != null && !model.equals(mien)) {
            mien = model;
            head.setItemStack(SkinLibrary.item(models + model));
        }
    }

    private boolean glares(NpcSettings settings) {
        return focus != null && focus.isOnline() && !focus.isDead() && focus.getWorld().equals(world())
                && focus.getLocation().distance(parts.get(Part.BODY).getLocation()) <= settings.range();
    }

    /** At the beginning of what he says. */
    void mutter(NpcSettings settings) {
        if (owl != null) {
            sound(settings, MerchantPose.Cue.MUTTER);
        } else if (stump != null) {
            sound(settings.stump().get("mutter"), build.talking);
        }
    }

    /** For everybody who sees him; never twice at the same pitch. */
    private void sound(NpcSettings settings, MerchantPose.Cue cue) {
        sound(settings.merchant().get(cue.name().toLowerCase(java.util.Locale.ROOT)),
                cue == MerchantPose.Cue.STEP || cue == MerchantPose.Cue.KNOCK ? 0 : build.talking);
    }

    private void sound(@Nullable SoundSpec sound, double high) {
        if (sound == null || !present()) {
            return;
        }
        Location mouth = parts.get(Part.BODY).getLocation().add(0, high, 0);
        float pitch = sound.pitch() * (float) ThreadLocalRandom.current().nextDouble(0.92, 1.08);
        for (UUID id : watchers) {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null) {
                sound.play(player, mouth, pitch);
            }
        }
    }

    private boolean night(NpcSettings settings) {
        if (build == Build.MERCHANT) {
            return false; // he does not doze before his customers
        }
        World world = parts.get(Part.BODY).getWorld();
        long hour = world.getTime();
        return settings.sleep() && world.getEnvironment() == World.Environment.NORMAL && hour >= NIGHT_BEGINS && hour < NIGHT_ENDS;
    }

    /** Who comes gets a nod, who leaves after a conversation is waved to. */
    private void notice(NpcSettings settings) {
        Location feet = parts.get(Part.BODY).getLocation();
        int range = settings.lookRange();
        for (UUID id : watchers) {
            Player player = plugin.getServer().getPlayer(id);
            if (player == null || !player.getWorld().equals(feet.getWorld())) {
                continue;
            }
            double distance = player.getLocation().distance(feet);
            boolean free = settings.reactions() && partners.isEmpty() && gesture == Gesture.STAND && !player.isInvisible() && !grudge.sore();
            if (distance > range + 1) { // a step to and fro at the edge is neither coming nor going
                around.remove(id);
                if (guests.remove(id) && free && range > 0) {
                    focus = player;
                    perform(build == Build.MERCHANT ? Gesture.BOW : bearing == Bearing.BROKER ? Gesture.NOD : Gesture.GOODBYE); // it is below him to wave, but not to mock
                }
            } else if (distance <= range && around.add(id) && free && time - nodded.getOrDefault(id, -(long) NOD_PAUSE) >= NOD_PAUSE) {
                nodded.put(id, time);
                focus = player;
                perform(build == Build.MERCHANT ? Gesture.TILT : Gesture.NOD);
            }
        }
        around.retainAll(watchers);
        guests.retainAll(watchers);
        nodded.values().removeIf(when -> time - when >= NOD_PAUSE);
    }

    /** With his whole body at the one he talks to, only with his head at others. */
    private void look(@Nullable Player at, boolean talking) {
        float wantedBody = facing();
        float wantedYaw = 0;
        float wantedPitch = 0;
        Location feet = parts.get(Part.BODY).getLocation();
        if (at != null && at.getWorld().equals(feet.getWorld())) {
            Location eyes = stump != null ? feet.clone().add(0, build.eyes, 0) : owl != null ? feet.clone().add(0, build.eyes + (build.talking - build.eyes) * kneeling, 0) : eyes(feet);
            Location way = eyes.clone().setDirection(at.getEyeLocation().toVector().subtract(eyes.toVector()));
            if (talking) {
                wantedBody = way.getYaw();
            }
            if (owl != null) { // nobody is behind an owl
                headYaw = Location.normalizeYaw(way.getYaw() - yaw);
                headPitch = Math.clamp(way.getPitch(), -30f, 45f);
                yaw = Location.normalizeYaw(yaw + Location.normalizeYaw(wantedBody - yaw) * (gesture == Gesture.STRIKE ? QUICK_TURN : SLOW_TURN));
                return;
            }
            float side = Location.normalizeYaw(way.getYaw() - (talking ? wantedBody : yaw));
            if (Math.abs(side) <= 100) { // he does not feel who is behind him
                float most = walks() ? 45 : 65;
                wantedYaw = Math.clamp(side, -most, most);
                wantedPitch = Math.clamp(way.getPitch(), -35f, 40f);
            }
        }
        yaw = Location.normalizeYaw(yaw + Location.normalizeYaw(wantedBody - yaw) * TURN);
        headYaw += (wantedYaw - headYaw) * TURN;
        headPitch += (wantedPitch - headPitch) * TURN;
    }

    private @Nullable Player nearest(int range) {
        Location feet = parts.get(Part.BODY).getLocation();
        Player nearest = null;
        double best = range * range;
        for (UUID id : watchers) {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null && player.getWorld().equals(feet.getWorld()) && !player.isInvisible()
                    && player.getLocation().distanceSquared(feet) < best) {
                best = player.getLocation().distanceSquared(feet);
                nearest = player;
            }
        }
        return nearest;
    }

    /** Where he is in his words. */
    Mimic.Beat beat() {
        return mimic == null ? Mimic.Beat.SILENT : mimic.beat();
    }

    private void draw(int ticks) {
        if (owl != null) {
            owl.angry(grudge.angry());
            owl.walk(stride, walking, pace());
            owl.tick(gesture, age, sees, headYaw, headPitch, walks() ? 0 : kneeling, beat());
            drawn = owl.place(yaw);
            int smooth = ticks > 0 && owl.sharp() ? 1 : ticks; // a blow that is smoothed is a stroke
            parts.forEach((part, display) -> put(display, drawn.get(part), build.scale(part), smooth));
            turnPlain();
            return;
        }
        if (stump != null) {
            stump.walk(stride, walking);
            stump.tick(gesture, age, sees, headYaw, headPitch, beat());
            drawn = stump.place(yaw);
            parts.forEach((part, display) -> put(display, drawn.get(part), build.scale(part), ticks));
            turnPlain();
            return;
        }
        NpcPose wanted = wanted();
        HeldPose.apply(wanted, held.kind(), grip, using(), clock, eyes);
        move(wanted);
        boolean free = gesture == Gesture.STAND || gesture == Gesture.NOD;
        NpcPose moves = walks() ? pose.walking(stride, walking, pace(), free) : pose;
        NpcPose now = jolt.still() ? moves : jolt.over(moves, down() ? 0.5 : 1);
        if (walks() && held.kind().steady()) {
            HeldPose.arms(now, held.kind(), grip, -1, clock);
        }
        int glide = walks() && ticks > 0 ? STEP_GLIDE : ticks;
        parts.forEach((part, display) -> put(display, moved(now.place(part, yaw)), build.scale(part), glide));
        if (thing != null) {
            boolean lamp = held.kind() == Held.Kind.LANTERN;
            float size = lamp ? HeldPose.lampSize(grip) : HeldPose.size(grip) * build.scale;
            put(thing, moved(lamp ? HeldPose.lamp(now, yaw, clock, HeldPose.size(grip)) : HeldPose.item(now, yaw)), size, glide);
        }
        float out = (float) NpcPose.toolOut(gesture, age) * TOOL;
        if (tool != null && out > 0) {
            boolean hidden = tool.getItemStack().isEmpty() || tool.getItemDisplayTransform() != ItemDisplay.ItemDisplayTransform.NONE;
            put(tool, moved(now.tool(yaw, out)), out, hidden ? 0 : ticks);
            if (hidden) {
                tool.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                tool.setItemStack(SkinLibrary.item("tool/repair"));
            }
        } else if (tool != null && (pockets == null || !rummage(pockets, now, tool, glide)) && !tool.getItemStack().isEmpty()) {
            tool.setItemStack(null);
        }
        turnPlain();
    }

    private void move(NpcPose wanted) {
        // At somebody's head, and where he sits or leans, he must not go a little too far.
        if (motion == null || down() || EXACT.contains(gesture)) {
            pose.approach(wanted);
            if (motion != null) {
                motion.rest();
            }
        } else {
            if (gesture != before && TalkPose.WINDS.contains(gesture)) {
                motion.wind(pose);
            }
            motion.follow(pose, wanted);
        }
        before = gesture;
    }

    /** Shows what he has found, in his hand or on its way over his shoulder. @return whether there is anything to see */
    private boolean rummage(Pockets pockets, NpcPose now, ItemDisplay junk, int ticks) {
        if (shown != null && pockets.throwsIt() && pockets.age() == Pockets.KNOWS) {
            ground = ground(shown);
            if (Float.isNaN(ground)) {
                pockets.keep();
            }
        }
        NpcPose.Placed hand = moved(HeldPose.item(now, yaw));
        if (pockets.throwsIt() && pockets.age() == Pockets.THROWN) {
            pockets.fly(hand.at(), back(), ground);
        }
        NpcPose.Placed flies = pockets.flying();
        Pockets.Find find = pockets.find();
        float size = (flies != null ? pockets.left() : pockets.out()) * build.scale;
        if (find == null || size <= 0) {
            return false;
        }
        boolean hidden = junk.getItemStack().getType() != find.item;
        put(junk, flies != null ? flies : hand, size, hidden ? 0 : ticks);
        if (hidden) {
            junk.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.THIRDPERSON_RIGHTHAND);
            junk.setItemStack(new ItemStack(find.item));
        }
        return true;
    }

    private Vector3f back() {
        return new Quaternionf().rotationY((float) Math.toRadians(-yaw)).transform(new Vector3f(0, 0, -1));
    }

    /** How high the ground is behind him, in blocks from his feet; no number: a wall is there, or nothing at all. */
    private float ground(Location feet) {
        org.bukkit.util.Vector back = org.bukkit.util.Vector.fromJOML(back());
        Location head = feet.clone().add(0, 1.9, 0);
        if (feet.getWorld().rayTraceBlocks(head, back, BEHIND + 0.3, org.bukkit.FluidCollisionMode.NEVER, true) != null) {
            return Float.NaN;
        }
        var hit = feet.getWorld().rayTraceBlocks(head.add(back.multiply(BEHIND)), new org.bukkit.util.Vector(0, -1, 0), 4, org.bukkit.FluidCollisionMode.NEVER, true);
        return hit == null ? Float.NaN : (float) (hit.getHitPosition().getY() - feet.getY());
    }

    private void turnPlain() {
        if (plain != null) {
            plain.setRotation(yaw + headYaw, asleep() ? 40 : headPitch);
            plain.setBodyYaw(yaw);
        }
    }

    private record Sent(NpcPose.Placed placed, float scale) {

        boolean near(NpcPose.Placed other, float otherScale) {
            return scale == otherScale && placed.at().distanceSquared(other.at()) < 0.0008f * 0.0008f
                    && Math.abs(placed.turn().dot(other.turn())) > 1 - 5e-7f; // a tenth of a degree
        }
    }

    private void put(Display display, NpcPose.Placed placed, float scale, int ticks) {
        Sent last = sent.get(display);
        if (last != null && last.near(placed, scale)) {
            return;
        }
        sent.put(display, new Sent(placed, scale));
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(new Transformation(placed.at(), placed.turn(), new Vector3f(scale), new Quaternionf()));
    }
}
