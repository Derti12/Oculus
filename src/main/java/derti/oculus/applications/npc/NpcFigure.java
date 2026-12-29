package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Build;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.config.NpcSettings;
import derti.oculus.hud.ResourcePackTracker;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import derti.oculus.config.SoundSpec;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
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
    /** The same player gets a nod not more often than this. */
    private static final int NOD_PAUSE = 60 * SECOND;
    private static final long NIGHT_BEGINS = 13_000;
    private static final long NIGHT_ENDS = 23_000;
    private static final int PREVIEW = 3 * SECOND;
    private static final float TOOL = 0.62f;
    private static final float TURN = 0.2f;
    private static final float SLOW_TURN = 0.09f;
    /** The same as {@link #GLIDE} for steps: they are quick, and body and feet must come at the same time. */
    private static final int STEP_GLIDE = 2;
    /** Blocks in a tick that are more than running. */
    private static final double JUMP = 1.5;
    private static final double STANDS = 0.004;
    /** The merchant waits only this part of the usual time between two things he does out of boredom. */
    private static final double RESTLESS = 0.4;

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
    /** What the clients have; tiny changes are not worth a packet. */
    private final Map<ItemDisplay, Sent> sent = new HashMap<>();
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
        patience = settings.idleAfter() * 20;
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
        build = models.equals(SkinLibrary.MERCHANT) ? Build.MERCHANT : Build.HUMAN;
        pose = new NpcPose();
        owl = build == Build.MERCHANT ? new MerchantPose(ThreadLocalRandom.current().nextLong()) : null;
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
        speed = goes ? speed + (way - speed) * (walking < 0.05 ? 1 : 0.3) : speed;
        walking += ((goes ? 1 : 0) - walking) * 0.3;
        if (goes) {
            stride = (stride + way / build.legs() / NpcPose.cycle(pace())) % 1;
        }
        if (goes || y != from.getY()) {
            shown = feet(from.getWorld());
            entities.forEach(entity -> entity.teleport(shown));
        }
    }

    private boolean walks() {
        return walking > 0.02;
    }

    boolean owns(Entity entity) {
        return entities.contains(entity);
    }

    // ── entities ─────────────────────────────────────────────────

    /** Creates what is missing: an unloaded chunk takes the entities with it. */
    void appear(Location feet, SkinLibrary skins) {
        if (!entities.isEmpty() && entities.stream().allMatch(Entity::isValid)) {
            return;
        }
        remove();
        shown = feet;
        dressed = skins.ready(models);
        for (Part part : build.parts) {
            parts.put(part, model(feet, skins.item(models, part), part == Part.BODY));
        }
        tool = model(feet, null, false); // in the pocket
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
        focus = null;
        tool = null;
        plain = null;
        box = null;
    }

    /** Shows every player near the body their client can draw. */
    void showTo(Collection<Player> near, SkinLibrary skins, ResourcePackTracker packs) {
        if (!dressed && skins.ready(models)) {
            dressed = true;
            parts.forEach((part, display) -> display.setItemStack(skins.item(models, part)));
        }
        Set<UUID> present = new HashSet<>();
        for (Player player : near) {
            present.add(player.getUniqueId());
            boolean pack = skins.seenBy(player, models, packs);
            for (ItemDisplay display : parts.values()) {
                see(player, display, pack);
            }
            see(player, tool, pack);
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
        if (!settings.reactions() || entities.isEmpty() || !partners.isEmpty() || gesture == Gesture.START) {
            return;
        }
        awake = settings.idleAfter() * 20;
        patience = awake;
        focus = who;
        perform(Gesture.START);
    }

    /** What he does while he speaks; only the first of several players directs him. */
    void perform(Player player, Gesture next) {
        if (!partners.isEmpty() && partners.getFirst() == player) {
            perform(next);
        }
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
        if (watchers.isEmpty() || entities.isEmpty()) {
            return;
        }
        partners.removeIf(player -> !player.isOnline());
        time++;
        age++;
        if (gesture.ticks > 0 && age >= gesture.ticks) {
            gesture = gesture == Gesture.STOW ? next : Gesture.STAND;
            age = 0;
        }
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
                perform(Gesture.STRETCH);
            }
        } else if (partner == null && gesture == Gesture.STAND && awake <= 0 && night(settings)) {
            perform(Gesture.SLEEP);
        } else if (partner == null && gesture == Gesture.STAND && preview == 0 && settings.idle()) {
            patience--;
            if (patience <= 0) {
                Gesture[] bored = owl != null
                        ? new Gesture[] {Gesture.LOOK_AROUND, Gesture.SWIVEL, Gesture.SWIVEL, Gesture.RUFFLE, Gesture.BOB, Gesture.GROAN, Gesture.GROAN,
                                Gesture.VIAL, Gesture.TILT, Gesture.WRAP, Gesture.KNOCK, Gesture.HANDS, Gesture.STRETCH}
                        : new Gesture[] {Gesture.STRETCH, Gesture.SCRATCH, Gesture.LOOK_AROUND, Gesture.PONDER, Gesture.HANDS};
                ThreadLocalRandom random = ThreadLocalRandom.current();
                perform(bored[random.nextInt(bored.length)]);
                patience = gesture.ticks + (int) (settings.idlePause() * 20 * random.nextDouble(0.7, 1.4) * (owl != null ? RESTLESS : 1));
            }
        }
        Player seen = partner;
        if (seen == null && (gesture == Gesture.STAND || gesture.looks || preview > 0)) {
            seen = (gesture.looks || preview > 0) && focus != null && focus.isOnline() ? focus : nearest(settings.lookRange());
        }
        boolean kneels = build == Build.MERCHANT && partner != null && !walks();
        kneeling += ((kneels ? 1 : 0) - kneeling) * 0.14;
        sees = seen != null;
        look(seen, partner != null && host == null);
        draw(GLIDE);
        if (owl != null) {
            owl.heard().forEach(cue -> sound(settings, cue));
        }
    }

    /** At the beginning of what he says. */
    void mutter(NpcSettings settings) {
        if (owl != null) {
            sound(settings, MerchantPose.Cue.MUTTER);
        }
    }

    /** For everybody who sees him; never twice at the same pitch. */
    private void sound(NpcSettings settings, MerchantPose.Cue cue) {
        SoundSpec sound = settings.merchant().get(cue.name().toLowerCase(java.util.Locale.ROOT));
        if (sound == null || !present()) {
            return;
        }
        Location mouth = parts.get(Part.BODY).getLocation().add(0, cue == MerchantPose.Cue.STEP || cue == MerchantPose.Cue.KNOCK ? 0 : build.talking, 0);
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
            boolean free = settings.reactions() && partners.isEmpty() && gesture == Gesture.STAND && !player.isInvisible();
            if (distance > range + 1) { // a step to and fro at the edge is neither coming nor going
                around.remove(id);
                if (guests.remove(id) && free && range > 0) {
                    focus = player;
                    perform(build == Build.MERCHANT ? Gesture.BOW : Gesture.GOODBYE); // it is below him to wave, but not to mock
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
        float wantedBody = ahead;
        float wantedYaw = 0;
        float wantedPitch = 0;
        Location feet = parts.get(Part.BODY).getLocation();
        if (at != null && at.getWorld().equals(feet.getWorld())) {
            Location eyes = feet.clone().add(0, build.eyes + (build.talking - build.eyes) * kneeling, 0);
            Location way = eyes.clone().setDirection(at.getEyeLocation().toVector().subtract(eyes.toVector()));
            if (talking) {
                wantedBody = way.getYaw();
            }
            if (owl != null) { // nobody is behind an owl
                headYaw = Location.normalizeYaw(way.getYaw() - yaw);
                headPitch = Math.clamp(way.getPitch(), -30f, 45f);
                yaw = Location.normalizeYaw(yaw + Location.normalizeYaw(wantedBody - yaw) * SLOW_TURN);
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

    private void draw(int ticks) {
        if (owl != null) {
            owl.walk(stride, walking, pace());
            owl.tick(gesture, age, sees, headYaw, headPitch, walks() ? 0 : kneeling);
            Map<Part, NpcPose.Placed> places = owl.place(yaw);
            parts.forEach((part, display) -> put(display, places.get(part), build.scale(part), ticks));
            turnPlain();
            return;
        }
        pose.approach(NpcPose.of(gesture, age, time, headYaw, headPitch));
        boolean free = gesture == Gesture.STAND || gesture == Gesture.NOD;
        NpcPose now = walks() ? pose.walking(stride, walking, pace(), free) : pose;
        int glide = walks() && ticks > 0 ? STEP_GLIDE : ticks;
        parts.forEach((part, display) -> put(display, now.place(part, yaw), build.scale(part), glide));
        float out = (float) NpcPose.toolOut(gesture, age) * TOOL;
        if (tool != null && out > 0) {
            boolean hidden = tool.getItemStack().isEmpty();
            put(tool, now.tool(yaw, out), out, hidden ? 0 : ticks);
            if (hidden) {
                tool.setItemStack(SkinLibrary.item("tool/repair"));
            }
        } else if (tool != null && !tool.getItemStack().isEmpty()) {
            tool.setItemStack(null);
        }
        turnPlain();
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

    private void put(ItemDisplay display, NpcPose.Placed placed, float scale, int ticks) {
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
