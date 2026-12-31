package derti.oculus.applications.npc;

import java.util.ArrayList;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jspecify.annotations.Nullable;

/**
 * The camera of a conversation: an empty display that only this player's client knows about. It
 * glides from shot to shot and, while nothing hangs in front of it, never stands quite still.
 */
final class TalkCamera {

    /** WIDE: both from the side; FACE: the player; the others show the mechanic, SHOULDER from behind the player. */
    enum Shot { EYES, WIDE, FACE, NPC, CLOSE, SHOULDER,
        /** One of the places of {@link GiftScene}. */
        SCENE }

    /**
     * How somebody is shown who may be much bigger than the player. Distances in blocks, heights above his feet.
     *
     * @param near     the player must not stand nearer
     * @param head     where his head is while he talks
     * @param lean     how far his head and chest are before his feet
     * @param middle   of a picture with both
     * @param both     the least distance for it
     * @param look     what is in the middle when he is seen alone, and from how far
     * @param face     the same for his face
     * @param rise     how much higher than that the camera stands, per block of distance; below zero one looks up at him
     */
    record Frame(double near, double head, double lean, double middle, double both, double look, double distance, double face, double close, double rise) {

        static final Frame HUMAN = new Frame(1.8, EYES, 0, 1.25, 2.5, 1.4, 1.6, 1.6, 0.98, 0.06);
        /** He sits on the shoulder of the player, so all cameras look at the player. */
        static final Frame PERCHED = new Frame(0.9, EYES, 0, 1.2, 2.5, 1.6, 1.6, 1.6, 1.2, 0);
    }

    /** The client learns about the display first and looks through it then. */
    private static final int WARM_UP = 3;
    private static final int HANDOVER = 3;
    /** Ticks the client is behind the server. */
    private static final int LAG = 3;
    /** Angles travel in 1/256 of a turn; what stands in front of the camera must have exactly the same. */
    private static final float ANGLE = 360f / 256;
    private static final double EYES = 1.62;
    /** The slow movement after a shot was reached: ticks, and blocks towards what it shows. */
    private static final int DRIFT_TICKS = 160;
    private static final double DRIFT = 0.28;
    /** Between places that look in opposite directions a glide would only be a blur, so it is a cut. */
    private static final float CUT = 100;

    private final Player viewer;
    private final CameraPackets packets;
    private final ItemDisplay display;
    /** Where the player looked from when it began. */
    private final Location start;
    /** Where they will look from when it is over. */
    private final Location eyes;
    private final Location wide;
    private final Location face;
    private final Location npc;
    private final Location close;
    private final Location shoulder;
    /** From the player to the mechanic, and the side of the cameras. */
    private final Vector way;
    private final Vector open;
    /** The same shots from farther away, when more of somebody has to be seen. */
    private final Map<Shot, Location> away = new EnumMap<>(Shot.class);
    private boolean far;
    private Location scene;
    private @Nullable FilmCamera film;
    /** Ticks until the usual camera is where the scene has ended. */
    private int handover;
    private boolean still;
    /** The nearest the camera may come to a head, and to the middle between two people compared with the usual. */
    private static final double NEAREST = 0.95;
    private static final double NEAREST_CLOSE = 0.72;
    private static final double NEAREST_WIDE = 0.8;

    private Shot shot = Shot.EYES;
    private int zoom = NpcCard.ZOOM_USUAL;
    private final Location feet;
    /** What the camera goes nearer to: right below his head. */
    private final Location npcFeet;
    private final Frame frame;
    private Location from;
    private Location to;
    private int age;
    private int glideAge;
    private int glideTicks;
    private int driftAge;
    private boolean fromEyes = true;
    private boolean cut;

    /**
     * @param feet where the player stands during the conversation
     * @param base the feet of the mechanic
     */
    TalkCamera(JavaPlugin plugin, Player viewer, Location feet, Location base, Frame frame, CameraPackets packets) {
        this.viewer = viewer;
        this.feet = feet;
        this.frame = frame;
        this.packets = packets;
        boolean perched = frame == Frame.PERCHED;
        start = viewer.getEyeLocation();
        eyes = feet.clone().add(0, viewer.getEyeHeight(), 0);
        Vector way = base.toVector().subtract(feet.toVector()).setY(0);
        way = way.lengthSquared() < 0.01 ? eyes.getDirection().setY(0) : way;
        way = way.lengthSquared() < 0.0001 ? new Vector(0, 0, 1) : way.normalize();
        Location npc = base.clone().subtract(way.clone().multiply(frame.lean));
        npcFeet = npc;
        Vector side = new Vector(0, 1, 0).crossProduct(way).multiply(-1); // from here the mechanic is on the right
        boolean[] mirrored = {false};
        if (perched) {
            Location chest = feet.clone().add(0, 1.4, 0);
            mirrored[0] = room(chest, turned(way, side, -35), 2.4) > room(chest, turned(way, side, 35), 2.4) + 0.3;
        }
        wide = perched ? perched(feet, way, mirrored[0] ? side.clone().multiply(-1) : side, 26, 2.5, 1.12, 0.1, 0)
                : wide(feet, npc, frame, side, mirrored);
        double apart = Math.hypot(npc.getX() - feet.getX(), npc.getZ() - feet.getZ());
        Vector open = mirrored[0] ? side.clone().multiply(-1) : side;
        this.way = way;
        this.open = open;
        if (perched) {
            face = perched(feet, way, open, 14, 1.85, 1.52, 0, 19);
            this.npc = perched(feet, way, open, -12, 1.75, 1.5, 0, 0);
            close = perched(feet, way, open, 9, 1.2, 1.7, -0.05, 0);
            shoulder = perched(feet, way, open, 50, 1.75, 1.58, 0.06, 0);
            away.put(Shot.WIDE, perched(feet, way, open, 26, 3, 1.05, 0.1, 0));
            away.put(Shot.FACE, perched(feet, way, open, 12, 2.35, 1.3, 0, 17));
            away.put(Shot.NPC, perched(feet, way, open, -14, 2.4, 1.2, 0, 0));
            away.put(Shot.CLOSE, perched(feet, way, open, -4, 2, 1.15, 0, 0));
            away.put(Shot.SHOULDER, perched(feet, way, open, 40, 2.5, 1.25, 0.06, 0));
        } else {
            face = face(feet, way, open, apart);
            this.npc = mechanic(npc, way, open, 30, frame.distance, frame.look, frame.rise, wide);
            close = mechanic(npc, way, open, 20, frame.close, frame.face, frame.rise, wide);
            shoulder = shoulder(feet, npc.clone().add(0, frame.look, 0), way, open, this.npc);
        }
        scene = eyes;
        from = start;
        to = start;
        display = start.getWorld().spawn(start, ItemDisplay.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setTeleportDuration(LAG);
        });
        viewer.showEntity(plugin, display);
    }

    // ── places ───────────────────────────────────────────────────

    /** Both from the side; when there is a wall, from another angle, over a shoulder, and at last closer. */
    private static Location wide(Location feet, Location npc, Frame frame, Vector side, boolean[] mirrored) {
        double apart = Math.hypot(npc.getX() - feet.getX(), npc.getZ() - feet.getZ());
        double distance = Math.max(frame.both, apart * 0.7 + 1.7);
        Location middle = feet.clone().add(npc).multiply(0.5).add(0, frame.middle, 0);
        List<Location> aims = List.of(feet.clone().add(0, EYES, 0), npc.clone().add(0, frame.head, 0));
        Location best = null;
        double bestRoom = -1;
        for (int sign : new int[] {1, -1}) {
            for (double angle : new double[] {0, 20, -20, 38, -38, 55, -55, 68, -68}) {
                Vector out = side.clone().multiply(sign).rotateAroundY(Math.toRadians(angle)).add(new Vector(0, 0.08, 0)).normalize();
                double room = room(middle, out, distance);
                Location place = middle.clone().add(out.clone().multiply(room));
                if (aims.stream().anyMatch(aim -> blocked(place, aim))) {
                    room *= 0.3;
                }
                if (aims.stream().anyMatch(aim -> !framed(place, out, aim))) {
                    room *= 0.3;
                }
                if (Math.abs(angle) > 40) {
                    room *= 0.7; // from the side is better, if there is any room
                }
                if (room > bestRoom + 0.05) {
                    bestRoom = room;
                    mirrored[0] = sign < 0;
                    place.setDirection(out.clone().multiply(-1));
                    best = place;
                }
            }
        }
        return exact(best);
    }

    /** The player's face, left of the middle: there must be room for the menu. */
    private static Location face(Location feet, Vector way, Vector side, double apart) {
        Location head = feet.clone().add(0, 1.55, 0);
        // Towards the side of the other shot; more when the mechanic is so near that he would be in the camera.
        double angle = Math.clamp(22 + (2.0 - apart) * 45, 22, 58);
        double turn = side.clone().crossProduct(way).getY() > 0 ? -angle : angle;
        Vector out = way.clone().rotateAroundY(Math.toRadians(turn));
        Location place = head.clone().add(out.clone().multiply(room(head, out, 1.12)));
        place.setDirection(out.multiply(-1));
        place.setYaw(place.getYaw() + 11.5f);
        return exact(place);
    }

    private static Vector turned(Vector way, Vector side, double angle) {
        return way.clone().rotateAroundY(Math.toRadians(side.clone().crossProduct(way).getY() > 0 ? -angle : angle));
    }

    /**
     * The player with somebody on the shoulder, from the front.
     *
     * @param angle   degrees to the open side @param look height of the middle of the picture
     * @param aside   degrees the camera looks past them, so there is room on the right
     */
    private static Location perched(Location feet, Vector way, Vector side, double angle, double distance, double look, double rise, float aside) {
        Location middle = feet.clone().add(0, look, 0);
        Vector out = turned(way, side, angle).add(new Vector(0, rise, 0)).normalize();
        Location place = middle.add(out.clone().multiply(room(middle, out, distance)));
        place.setDirection(out.multiply(-1));
        place.setYaw(place.getYaw() + aside);
        return exact(place);
    }

    /** The mechanic, seen from beside the player. @param look height of the middle of the picture */
    private static Location mechanic(Location npc, Vector way, Vector side, double angle, double distance, double look, double rise,
                                     Location otherwise) {
        Location middle = npc.clone().add(0, look, 0);
        double turn = side.clone().crossProduct(way).getY() > 0 ? angle : -angle;
        Vector out = way.clone().multiply(-1).rotateAroundY(Math.toRadians(turn)).add(new Vector(0, rise, 0)).normalize();
        double room = room(middle, out, distance);
        if (room < 0.8 * distance) {
            return otherwise;
        }
        Location place = middle.add(out.clone().multiply(room));
        place.setDirection(out.multiply(-1));
        return exact(place);
    }

    /** From behind the player, whose shoulder stays in the picture. */
    private static Location shoulder(Location feet, Location aim, Vector way, Vector side, Location otherwise) {
        Location head = feet.clone().add(0, EYES + 0.22, 0);
        Vector out = way.clone().multiply(-1.05).add(side.clone().multiply(0.62));
        double wanted = out.length();
        out.normalize();
        Location place = head.clone().add(out.clone().multiply(wanted));
        if (room(head, out, wanted) < wanted || blocked(place, aim)) {
            return otherwise;
        }
        place.setDirection(aim.toVector().subtract(place.toVector()));
        return exact(place);
    }

    /** How far one can go from here before a wall, at most {@code wanted}. */
    private static double room(Location start, Vector direction, double wanted) {
        RayTraceResult hit = start.getWorld().rayTraceBlocks(start, direction, wanted + 0.35, FluidCollisionMode.NEVER, true);
        return hit == null ? wanted : Math.max(0.5, hit.getHitPosition().distance(start.toVector()) - 0.35);
    }

    private static boolean blocked(Location start, Location end) {
        Vector way = end.toVector().subtract(start.toVector());
        return way.lengthSquared() > 0.01
                && start.getWorld().rayTraceBlocks(start, way, way.length(), FluidCollisionMode.NEVER, true) != null;
    }

    /** Whether a head is well inside of the picture of a camera that looks against {@code out}. */
    private static boolean framed(Location place, Vector out, Location head) {
        Vector way = head.toVector().subtract(place.toVector()).setY(0);
        return way.length() > 0.9 && way.angle(out.clone().multiply(-1).setY(0)) < Math.toRadians(38);
    }

    private static Location exact(Location place) {
        place.setYaw(Math.round(Location.normalizeYaw(place.getYaw()) / ANGLE) * ANGLE);
        place.setPitch(Math.round(place.getPitch() / ANGLE) * ANGLE);
        return place;
    }

    /** From the same side but nearer (more than 100 percent) or farther away, as far as there is room. */
    private Location zoomed(Shot from, int percent) {
        if (far && away.containsKey(from)) {
            return away.get(from);
        }
        Location place = switch (from) {
            case EYES -> eyes;
            case WIDE -> wide;
            case FACE -> face;
            case NPC -> npc;
            case CLOSE -> close;
            case SHOULDER -> shoulder;
            case SCENE -> scene;
        };
        if (percent == NpcCard.ZOOM_USUAL || from == Shot.EYES || from == Shot.FACE || from == Shot.SCENE || frame == Frame.PERCHED) { // the menu fits only one place
            return place;
        }
        boolean both = place == wide;
        Location aim = both ? feet.clone().add(npcFeet).multiply(0.5) : npcFeet;
        double distance = Math.hypot(aim.getX() - place.getX(), aim.getZ() - place.getZ());
        double nearest = both ? distance * NEAREST_WIDE : from == Shot.CLOSE
                ? NEAREST_CLOSE * frame.close / Frame.HUMAN.close : NEAREST * frame.distance / Frame.HUMAN.distance;
        double forward = distance - Math.max(Math.min(distance, nearest), distance * NpcCard.ZOOM_USUAL / percent);
        Vector way = place.getDirection();
        if (forward < 0) {
            RayTraceResult hit = place.getWorld().rayTraceBlocks(place, way.clone().multiply(-1), 0.35 - forward, FluidCollisionMode.NEVER, true);
            forward = hit == null ? forward : -Math.max(0, hit.getHitPosition().distance(place.toVector()) - 0.35);
        }
        return place.clone().add(way.multiply(forward));
    }

    // ── movement ─────────────────────────────────────────────────

    /** @param percent {@link NpcCard#ZOOM_USUAL}: from where it is best */
    void go(Shot next, int ticks, int percent) {
        if (next == shot && percent == zoom) {
            return;
        }
        zoom = percent;
        from = now();
        fromEyes = shot == Shot.EYES;
        shot = next;
        to = zoomed(next, percent);
        still = false;
        cut = next != Shot.EYES && !fromEyes && Math.abs(Location.normalizeYaw(to.getYaw() - from.getYaw())) > CUT;
        glideAge = 0;
        glideTicks = cut ? 2 : ticks;
        driftAge = 0;
        if (cut) {
            display.setTeleportDuration(0); // the client must know it before the jump
        }
    }

    /** Steps back, or comes nearer again. @return whether it moves, so nothing may hang in front of it any more */
    boolean far(boolean on, int ticks) {
        if (far == on || away.isEmpty()) {
            return false;
        }
        far = on;
        if (film != null || shot == Shot.EYES) {
            return false;
        }
        from = now();
        to = zoomed(shot, zoom);
        still = false;
        cut = false;
        glideAge = 0;
        glideTicks = ticks;
        driftAge = 0;
        return true;
    }

    // ── a scene ──────────────────────────────────────────────────

    /** The scene says where it is in every tick. @param cut another picture than before */
    void film(Location place, boolean cut) {
        if (film == null) {
            film = new FilmCamera(viewer, packets);
            cut = true;
        }
        handover = 0;
        film.move(place, cut);
        shot = Shot.SCENE;
        scene = place;
        zoom = NpcCard.ZOOM_USUAL;
    }

    /** From where the scene has ended the usual camera goes on. */
    void endFilm() {
        if (film == null) {
            return;
        }
        from = exact(scene.clone());
        to = from;
        still = true;
        cut = false;
        fromEyes = false;
        glideTicks = 0;
        glideAge = 0;
        driftAge = 0;
        display.setTeleportDuration(0);
        display.teleport(from);
        handover = HANDOVER;
    }

    Vector way() {
        return way.clone();
    }

    /** Blocks between the feet of both. */
    double apart() {
        return Math.hypot(npcFeet.getX() - feet.getX(), npcFeet.getZ() - feet.getZ()) + frame.lean;
    }

    /** To the side where there is room for the camera. */
    Vector open() {
        return open.clone();
    }

    Vector eyesOfOther() {
        return npcFeet.toVector().setY(npcFeet.getY() + frame.head);
    }

    void tick() {
        if (++age == WARM_UP) {
            packets.look(viewer, display);
        }
        if (age <= WARM_UP) {
            return;
        }
        if (handover > 0) {
            if (--handover > 0) {
                return; // it stands still until somebody looks through it
            }
            display.setTeleportDuration(cut ? 0 : LAG);
            packets.look(viewer, display);
            dropFilm();
        } else if (film != null) {
            return;
        }
        if (!arrived()) {
            glideAge++;
        }
        if (glideAge < glideTicks) {
            if (!cut) {
                display.teleport(now());
            }
        } else if (glideAge == glideTicks || drifts()) {
            driftAge = drifts() ? Math.min(DRIFT_TICKS, driftAge + 1) : 0;
            display.teleport(now());
        }
        if (cut && glideAge == glideTicks + 1) {
            display.setTeleportDuration(LAG);
        }
    }

    /** What hangs in front of the camera is only right while it stands still, and that is only in the shot of the player. */
    private boolean drifts() {
        return shot != Shot.EYES && shot != Shot.FACE && !still && driftAge < DRIFT_TICKS;
    }

    private Location now() {
        double part = glideTicks == 0 ? 1 : NpcPose.smooth(Math.min(1, glideAge / (double) glideTicks));
        if (part >= 1) {
            // Only forward, never turning: angles travel in steps that a slow movement would show.
            double gone = driftAge / (double) DRIFT_TICKS;
            return to.clone().add(to.getDirection().multiply(DRIFT * (shot == Shot.CLOSE ? 0.4 : 1) * gone * (2 - gone)));
        }
        Location now = from.clone().add(to.clone().subtract(from).multiply(part));
        now.setYaw(from.getYaw() + Location.normalizeYaw(to.getYaw() - from.getYaw()) * (float) part);
        now.setPitch(from.getPitch() + (to.getPitch() - from.getPitch()) * (float) part);
        return now;
    }

    boolean arrived() {
        return age > WARM_UP && film == null && glideAge >= glideTicks + LAG + 1;
    }

    /** Whether he may speak: on the way between two shots he does, but not while the player still leaves their own eyes. */
    boolean ready() {
        return arrived() || !fromEyes && shot != Shot.EYES && shot != Shot.FACE;
    }

    Shot shot() {
        return shot;
    }

    int zoom() {
        return zoom;
    }

    /** Where the camera stands or will stand when it arrives. */
    Location place() {
        return to.clone();
    }

    /** Whether it is so close to the head of somebody standing here that it would be in the way. */
    boolean insideHead(Location feet) {
        return now().distanceSquared(feet.clone().add(0, EYES, 0)) < 0.6;
    }

    /** Everything the player may see from; clicks are caught around these places. */
    List<Location> places() {
        List<Location> places = new ArrayList<>(List.of(start, eyes, wide, face, npc, close, shoulder));
        for (Shot each : Shot.values()) {
            places.add(zoomed(each, NpcCard.ZOOM_MIN));
        }
        return places;
    }

    void remove() {
        if (age >= WARM_UP) {
            packets.restore(viewer);
        }
        dropFilm();
        discard();
    }

    private void dropFilm() {
        if (film != null) {
            film.remove();
            film = null;
        }
    }

    /** For a player who has left: there is nobody to give the eyes back to. */
    void discard() {
        display.remove();
    }
}
