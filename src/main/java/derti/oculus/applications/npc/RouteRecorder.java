package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcCard.Point;
import derti.oculus.applications.npc.NpcCard.Route;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** An admin walks a route once and the NPC walks it after them; also draws routes in the air for admins. */
final class RouteRecorder {

    private static final int EVERY = 4;
    private static final double APART = 0.6;
    /** Blocks the way may differ from the one that was walked. */
    private static final double TOLERANCE = 0.3;
    private static final int LONGEST = 6000;
    /** Whoever stands this long wants the NPC to stand there too. */
    private static final int STANDS = 40;
    /** The end is so near to the beginning that it is a circle. */
    private static final double CLOSED = 3;
    private static final int DRAW = 8;
    private static final double SEEN = 40;
    private static final Particle.DustOptions WAY = new Particle.DustOptions(Color.fromRGB(0x6FD6FF), 0.7f);
    private static final Particle.DustOptions STOP = new Particle.DustOptions(Color.fromRGB(0xFFC857), 1.4f);

    private static final class Recording {
        private final String npc;
        private final String world;
        private final List<Point> points = new ArrayList<>();
        private int still;

        private Recording(String npc, String world) {
            this.npc = npc;
            this.world = world;
        }
    }

    private record Shown(String world, Route route, int until) {
    }

    private final Map<UUID, Recording> recordings = new HashMap<>();
    private final Map<UUID, Shown> shown = new HashMap<>();
    private int ticks;

    void start(Player player, String npc) {
        Recording recording = new Recording(npc, player.getWorld().getName());
        recording.points.add(point(player));
        recordings.put(player.getUniqueId(), recording);
        shown.remove(player.getUniqueId());
    }

    /** The NPC whose route is recorded now. */
    @Nullable String recorded(Player player) {
        Recording recording = recordings.get(player.getUniqueId());
        return recording == null ? null : recording.npc;
    }

    /** @return what was walked, {@code null} when it is not even a way */
    @Nullable Route stop(Player player, Route before) {
        Recording recording = recordings.remove(player.getUniqueId());
        if (recording == null) {
            return null;
        }
        List<Point> points = simplify(recording.points);
        if (points.size() < 2) {
            return null;
        }
        boolean circle = points.size() > 2 && distance(points.getFirst(), points.getLast()) < CLOSED;
        return new Route(points, true, circle, before.speed());
    }

    void forget(Player player) {
        recordings.remove(player.getUniqueId());
        shown.remove(player.getUniqueId());
    }

    void show(Player player, String world, Route route, int seconds) {
        shown.put(player.getUniqueId(), new Shown(world, route, ticks + seconds * 20));
    }

    static Point point(Player player) {
        Location place = player.getLocation();
        return new Point(round(place.getX()), round(place.getY()), round(place.getZ()), Math.round(Location.normalizeYaw(place.getYaw())), 0);
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    void tick(java.util.function.Function<UUID, @Nullable Player> players) {
        ticks++;
        recordings.entrySet().removeIf(entry -> {
            Player player = players.apply(entry.getKey());
            if (player == null || !player.getWorld().getName().equals(entry.getValue().world)) {
                return true;
            }
            follow(player, entry.getValue());
            return false;
        });
        shown.entrySet().removeIf(entry -> {
            Player player = players.apply(entry.getKey());
            Shown way = entry.getValue();
            if (player == null || ticks >= way.until) {
                return true;
            }
            if (ticks % DRAW == 0 && player.getWorld().getName().equals(way.world)) {
                draw(player, way.route.points(), way.route.circle());
            }
            return false;
        });
    }

    @SuppressWarnings("deprecation") // what the client says is good enough here
    private void follow(Player player, Recording recording) {
        Point last = recording.points.getLast();
        Point now = point(player);
        if (distance(last, now) < APART) {
            recording.still++;
            if (recording.still >= STANDS && recording.points.size() > 1) { // the last point is where they stand, also how they look
                recording.points.set(recording.points.size() - 1, new Point(last.x(), last.y(), last.z(), now.yaw(), recording.still / 20));
            }
        } else if (ticks % EVERY == 0 && player.isOnGround() && recording.points.size() < LONGEST) {
            recording.still = 0;
            recording.points.add(now);
        }
        if (ticks % DRAW == 0) {
            draw(player, recording.points, false);
        }
    }

    private static void draw(Player player, List<Point> points, boolean circle) {
        for (int i = 0; i < points.size(); i++) {
            Point from = points.get(i);
            Location place = new Location(player.getWorld(), from.x(), from.y() + 0.25, from.z());
            if (place.distance(player.getLocation()) > SEEN) {
                continue;
            }
            if (from.stay() > 0 || i == 0 || i == points.size() - 1) {
                player.spawnParticle(Particle.DUST, place, 3, 0.05, 0.05, 0.05, 0, STOP);
            }
            if (i == points.size() - 1 && !circle) {
                break;
            }
            Point to = points.get((i + 1) % points.size());
            double length = Math.max(0.01, distance(from, to));
            for (double way = 0; way < length && way < SEEN * 2; way += 0.5) {
                double part = way / length;
                player.spawnParticle(Particle.DUST, place.clone().add((to.x() - from.x()) * part, (to.y() - from.y()) * part,
                        (to.z() - from.z()) * part), 1, 0, 0, 0, 0, WAY);
            }
        }
    }

    // ── points that matter ───────────────────────────────────────

    static double distance(Point a, Point b) {
        return Math.sqrt(square(a.x() - b.x()) + square(a.y() - b.y()) + square(a.z() - b.z()));
    }

    /** Leaves out everything on a straight way; where somebody stood stays. */
    static List<Point> simplify(List<Point> walked) {
        if (walked.size() < 3) {
            return List.copyOf(walked);
        }
        List<Point> result = new ArrayList<>(List.of(walked.getFirst()));
        int begin = 0;
        for (int i = 1; i < walked.size(); i++) {
            if (walked.get(i).stay() > 0 || i == walked.size() - 1) {
                reduce(walked, begin, i, result);
                result.add(walked.get(i));
                begin = i;
            }
        }
        // They stood at the end to type the command.
        result.set(result.size() - 1, result.getLast().withStay(0));
        return List.copyOf(result);
    }

    /** Adds the points between two others that are too far from the straight way. */
    private static void reduce(List<Point> walked, int from, int to, List<Point> result) {
        double most = TOLERANCE;
        int far = -1;
        for (int i = from + 1; i < to; i++) {
            double distance = distance(walked.get(i), walked.get(from), walked.get(to));
            if (distance > most) {
                most = distance;
                far = i;
            }
        }
        if (far >= 0) {
            reduce(walked, from, far, result);
            result.add(walked.get(far));
            reduce(walked, far, to, result);
        }
    }

    private static double distance(Point point, Point from, Point to) {
        double length = square(to.x() - from.x()) + square(to.y() - from.y()) + square(to.z() - from.z());
        double part = length == 0 ? 0 : Math.clamp(((point.x() - from.x()) * (to.x() - from.x()) + (point.y() - from.y()) * (to.y() - from.y())
                + (point.z() - from.z()) * (to.z() - from.z())) / length, 0, 1);
        return Math.sqrt(square(point.x() - from.x() - (to.x() - from.x()) * part) + square(point.y() - from.y() - (to.y() - from.y()) * part)
                + square(point.z() - from.z() - (to.z() - from.z()) * part));
    }

    private static double square(double value) {
        return value * value;
    }
}
