package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.config.NpcSettings;
import derti.oculus.hud.ResourcePackTracker;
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
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * One mechanic in the world. Players with the resource pack see a body of eight models that can move
 * its head and arms; the others see an ordinary mannequin in the same place. The entities are never
 * saved: they appear when somebody comes near.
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

    private final JavaPlugin plugin;
    private final Npc npc;
    private final Map<Part, ItemDisplay> parts = new EnumMap<>(Part.class);
    private final List<Entity> entities = new ArrayList<>();
    private final Set<UUID> watchers = new HashSet<>();
    private final NpcPose pose = new NpcPose();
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
    /** Players he talks to; he looks at the first one. */
    private final List<Player> partners = new ArrayList<>();

    NpcFigure(JavaPlugin plugin, Npc npc, NpcSettings settings) {
        this.plugin = plugin;
        this.npc = npc;
        yaw = npc.yaw();
        patience = settings.idleAfter() * 20;
        awake = patience;
    }

    Npc npc() {
        return npc;
    }

    boolean owns(Entity entity) {
        return entities.contains(entity);
    }

    // ── entities ─────────────────────────────────────────────────

    /** Creates what is missing: an unloaded chunk takes the entities with it. */
    void appear(Location feet, NpcSettings settings) {
        if (!entities.isEmpty() && entities.stream().allMatch(Entity::isValid)) {
            return;
        }
        remove();
        for (Part part : Part.values()) {
            parts.put(part, model(feet, part.model(), part == Part.BODY));
        }
        tool = model(feet, "tool/repair", false);
        tool.setItemStack(null); // in the pocket
        plain = feet.getWorld().spawn(feet, Mannequin.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setProfile(Mannequin.defaultProfile());
            created.setDescription(null);
            created.setImmovable(true);
            created.setGravity(false);
            created.setInvulnerable(true);
            created.setCollidable(false);
            created.setSilent(true);
        });
        entities.add(plain);
        box = feet.getWorld().spawn(feet, Interaction.class, created -> {
            created.setPersistent(false);
            created.setInteractionWidth(0.9f);
            created.setInteractionHeight(1.95f);
            created.setResponsive(true);
        });
        entities.add(box);
        draw(0);
    }

    private static ItemStack item(String name) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey("oculus", name));
        item.setItemMeta(meta);
        return item;
    }

    private ItemDisplay model(Location feet, String name, boolean shadow) {
        ItemDisplay display = feet.getWorld().spawn(feet, ItemDisplay.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            created.setItemStack(item(name));
            if (shadow) {
                created.setShadowRadius(0.5f);
                created.setShadowStrength(1);
            }
        });
        entities.add(display);
        return display;
    }

    void remove() {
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
    void showTo(Collection<Player> near, ResourcePackTracker packs) {
        Set<UUID> present = new HashSet<>();
        for (Player player : near) {
            present.add(player.getUniqueId());
            boolean pack = packs.hasOculusPack(player);
            for (ItemDisplay display : parts.values()) {
                see(player, display, pack);
            }
            see(player, tool, pack);
            see(player, plain, !pack);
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
        preview = wanted.ticks > 0 ? wanted.ticks : PREVIEW;
        return true;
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

    private void perform(Gesture wanted) {
        next = wanted;
        if (gesture == wanted || gesture == Gesture.STOW) {
            return;
        }
        gesture = NpcPose.toolOut(gesture, age) > 0 ? Gesture.STOW : wanted;
        age = 0;
    }

    /** Called every tick. */
    void tick(NpcSettings settings) {
        if (watchers.isEmpty() || entities.isEmpty()) {
            return;
        }
        time++;
        age++;
        if (gesture.ticks > 0 && age >= gesture.ticks) {
            gesture = gesture == Gesture.STOW ? next : Gesture.STAND;
            age = 0;
        }
        Player partner = partners.isEmpty() ? null : partners.getFirst();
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
                Gesture[] bored = {Gesture.STRETCH, Gesture.SCRATCH, Gesture.LOOK_AROUND, Gesture.PONDER, Gesture.HANDS};
                ThreadLocalRandom random = ThreadLocalRandom.current();
                perform(bored[random.nextInt(bored.length)]);
                patience = gesture.ticks + (int) (settings.idlePause() * 20 * random.nextDouble(0.7, 1.4));
            }
        }
        Player seen = partner;
        if (seen == null && (gesture == Gesture.STAND || gesture.looks || preview > 0)) {
            seen = (gesture.looks || preview > 0) && focus != null && focus.isOnline() ? focus : nearest(settings.lookRange());
        }
        look(seen, partner != null);
        draw(GLIDE);
    }

    private boolean night(NpcSettings settings) {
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
                    perform(Gesture.GOODBYE);
                }
            } else if (distance <= range && around.add(id) && free && time - nodded.getOrDefault(id, -(long) NOD_PAUSE) >= NOD_PAUSE) {
                nodded.put(id, time);
                focus = player;
                perform(Gesture.NOD);
            }
        }
        around.retainAll(watchers);
        guests.retainAll(watchers);
        nodded.values().removeIf(when -> time - when >= NOD_PAUSE);
    }

    /** With his whole body at the one he talks to, only with his head at others. */
    private void look(@Nullable Player at, boolean talking) {
        float wantedBody = npc.yaw();
        float wantedYaw = 0;
        float wantedPitch = 0;
        Location feet = parts.get(Part.BODY).getLocation();
        if (at != null && at.getWorld().equals(feet.getWorld())) {
            Location eyes = feet.clone().add(0, 1.62, 0);
            Location way = eyes.clone().setDirection(at.getEyeLocation().toVector().subtract(eyes.toVector()));
            if (talking) {
                wantedBody = way.getYaw();
            }
            float side = Location.normalizeYaw(way.getYaw() - (talking ? wantedBody : yaw));
            if (Math.abs(side) <= 100) { // he does not feel who is behind him
                wantedYaw = Math.clamp(side, -65f, 65f);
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
        pose.approach(NpcPose.of(gesture, age, time, headYaw, headPitch));
        parts.forEach((part, display) -> put(display, pose.place(part, yaw), NpcPose.SCALE, ticks));
        float out = (float) NpcPose.toolOut(gesture, age) * TOOL;
        if (tool != null && out > 0) {
            boolean hidden = tool.getItemStack().isEmpty();
            put(tool, pose.tool(yaw, out), out, hidden ? 0 : ticks);
            if (hidden) {
                tool.setItemStack(item("tool/repair"));
            }
        } else if (tool != null && !tool.getItemStack().isEmpty()) {
            tool.setItemStack(null);
        }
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
