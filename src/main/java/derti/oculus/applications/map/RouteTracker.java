package derti.oculus.applications.map;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.OculusSettings;
import derti.oculus.config.RoutesSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.Themes;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.HudPlates;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.implant.AccessGuard;
import derti.oculus.storage.PlayerData;
import derti.oculus.storage.PlayerStorage;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jspecify.annotations.Nullable;

/**
 * Follows players along routes.
 * <p>
 * One shared repeating task serves every follower and every admin preview; it runs only while
 * someone needs it and stops itself when nobody does. Each update it checks access, detects
 * reached points (sweeping the path moved since the last update, so fast movement cannot skip a
 * point), updates the boss-bar HUD and draws the route via {@link RouteRenderer}.
 * <p>
 * Quitting: with {@code routes.resume-on-join} the progress stays in players.yml and the run
 * resumes on the next join; otherwise it is cleared. A route that was deleted or withdrawn
 * meanwhile is reported and cleared on join.
 */
public final class RouteTracker implements Listener {

    /** Moves longer than this between two updates are treated as teleports, not swept. */
    private static final double MAX_SWEEP = 48.0;
    /** Longer route names do not fit on the "completed" plate. */
    private static final int MAX_PLATE_NAME = 17;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final MapManager maps;
    private final PlayerStorage storage;
    private final AccessGuard access;
    private final ResourcePackTracker packs;
    private final ActionBar actionBar;
    private Predicate<Player> garbled = player -> false;
    private final RouteRenderer renderer = new RouteRenderer();
    private final Map<UUID, RouteProgress> followers = new HashMap<>();
    private final Map<UUID, String> previews = new HashMap<>();
    private Function<String, Optional<Route>> externalLookup = id -> Optional.empty();
    private BiConsumer<Player, String> onExternalArrival = (player, id) -> { };
    private @Nullable BukkitTask task;
    private int taskInterval;

    public RouteTracker(JavaPlugin plugin, ConfigManager config, Messages messages, MapManager maps,
                        PlayerStorage storage, AccessGuard access, ResourcePackTracker packs,
                        ActionBar actionBar) {
        this.actionBar = actionBar;
        this.packs = packs;
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.maps = maps;
        this.storage = storage;
        this.access = access;
    }

    /**
     * Lets another feature (contracts) lead players to its own places.
     *
     * @param lookup    route by id, for ids that are not in the catalogue
     * @param onArrival called with the player and route id at the last point
     */
    public void external(Function<String, Optional<Route>> lookup, BiConsumer<Player, String> onArrival) {
        this.externalLookup = lookup;
        this.onExternalArrival = onArrival;
    }

    /** @param test whether the player's navigator shows nonsense right now (implant virus) */
    public void garbled(Predicate<Player> test) {
        garbled = test;
    }

    private boolean plates(Player player) {
        return settings().hud().plates() && packs.hasOculusPack(player);
    }

    private ThemeSpec theme(Player player) {
        return config.settings().core().theme(storage.profile(player.getUniqueId()).theme());
    }

    /** A catalogue route or one supplied by another feature. */
    public Optional<Route> find(String id) {
        return maps.find(id).or(() -> externalLookup.apply(id));
    }

    /** Ends navigation along {@code routeId} without a message; does nothing on another route. */
    public void end(Player player, String routeId) {
        RouteProgress progress = followers.get(player.getUniqueId());
        if (progress != null && progress.routeId().equals(routeId)) {
            followers.remove(player.getUniqueId());
            hideBar(player, progress);
            storage.setActiveRoute(player.getUniqueId(), null, 0, 0L);
        }
    }

    // ── following ────────────────────────────────────────────────

    public Optional<RouteProgress> progress(UUID playerId) {
        return Optional.ofNullable(followers.get(playerId));
    }

    /** The point the player should head to, if they follow a route in their current world. */
    public Optional<RoutePoint> target(Player player) {
        RouteProgress progress = followers.get(player.getUniqueId());
        if (progress == null) {
            return Optional.empty();
        }
        return find(progress.routeId())
                .filter(route -> route.world().equals(player.getWorld().getName()))
                .filter(route -> progress.nextPoint() < route.points().size())
                .map(route -> route.points().get(progress.nextPoint()));
    }

    public Set<String> completed(UUID playerId) {
        return storage.find(playerId).map(PlayerData::completedRoutes).orElse(Set.of());
    }

    /** Starts a published route from its first point, replacing any current one. */
    public void start(Player player, Route route) {
        RouteProgress previous = followers.remove(player.getUniqueId());
        if (previous != null) {
            hideBar(player, previous);
        }
        long now = System.currentTimeMillis();
        RouteProgress progress = new RouteProgress(route.id(), 0, now);
        followers.put(player.getUniqueId(), progress);
        storage.setActiveRoute(player.getUniqueId(), route.id(), 0, now);
        showBar(player, progress);
        play(player, settings().startSound());
        messages.send(player, "route-started",
                Placeholder.unparsed("name", route.name()),
                Placeholder.unparsed("total", Integer.toString(route.points().size())));
        ensureTask();
    }

    /** Stops the player's route. */
    public void cancel(Player player, String messageKey) {
        RouteProgress progress = followers.remove(player.getUniqueId());
        if (progress == null) {
            messages.send(player, "route-none-active");
            return;
        }
        hideBar(player, progress);
        storage.setActiveRoute(player.getUniqueId(), null, 0, 0L);
        play(player, settings().cancelSound());
        String name = find(progress.routeId()).map(Route::name).orElse(progress.routeId());
        messages.send(player, messageKey, Placeholder.unparsed("name", name));
    }

    /** Stops everyone following {@code routeId} (route deleted or withdrawn for editing). */
    public void stopAll(String routeId) {
        for (UUID id : List.copyOf(followers.keySet())) {
            RouteProgress progress = followers.get(id);
            Player player = plugin.getServer().getPlayer(id);
            if (progress != null && progress.routeId().equals(routeId) && player != null) {
                cancel(player, "route-withdrawn");
            }
        }
        previews.values().removeIf(routeId::equals);
    }

    // ── admin preview ────────────────────────────────────────────

    /** Shows the route to the admin in preview colors until toggled off, finished or deleted. */
    public void preview(Player admin, String routeId) {
        previews.put(admin.getUniqueId(), routeId);
        ensureTask();
    }

    /** @return true if a preview was running and is now off */
    public boolean stopPreview(Player admin) {
        return previews.remove(admin.getUniqueId()) != null;
    }

    public boolean isPreviewing(Player admin, String routeId) {
        return routeId.equals(previews.get(admin.getUniqueId()));
    }

    // ── lifecycle ────────────────────────────────────────────────

    /** Restores a saved run for a player (join or plugin enable). */
    public void restore(Player player) {
        PlayerData data = storage.find(player.getUniqueId()).orElse(null);
        if (data == null || data.activeRoute() == null || followers.containsKey(player.getUniqueId())) {
            return;
        }
        String routeId = data.activeRoute();
        Optional<Route> route = find(routeId).filter(Route::published);
        if (!settings().resumeOnJoin() || route.isEmpty() || data.activeRouteNextPoint() >= route.get().points().size()) {
            storage.setActiveRoute(player.getUniqueId(), null, 0, 0L);
            if (route.isEmpty()) {
                messages.send(player, "route-unavailable", Placeholder.unparsed("name", routeId));
            }
            return;
        }
        RouteProgress progress = new RouteProgress(routeId, data.activeRouteNextPoint(), data.activeRouteStartedAt());
        followers.put(player.getUniqueId(), progress);
        showBar(player, progress);
        messages.send(player, "route-resumed",
                Placeholder.unparsed("name", route.get().name()),
                Placeholder.unparsed("point", Integer.toString(progress.nextPoint() + 1)),
                Placeholder.unparsed("total", Integer.toString(route.get().points().size())));
        ensureTask();
    }

    /** Hides HUDs and stops the task; progress stays in players.yml (flushed on shutdown). */
    public void shutdown() {
        for (Map.Entry<UUID, RouteProgress> entry : followers.entrySet()) {
            Player player = plugin.getServer().getPlayer(entry.getKey());
            if (player != null) {
                hideBar(player, entry.getValue());
            }
        }
        followers.clear();
        previews.clear();
        stopTask();
    }

    /** Re-creates the task if the update interval changed on reload. */
    public void reloaded() {
        if (task != null && taskInterval != settings().updateIntervalTicks()) {
            stopTask();
            ensureTask();
        }
        for (Map.Entry<UUID, RouteProgress> entry : followers.entrySet()) {
            Player player = plugin.getServer().getPlayer(entry.getKey());
            if (player != null) {
                hideBar(player, entry.getValue());
                showBar(player, entry.getValue());
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        restore(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        previews.remove(id);
        RouteProgress progress = followers.remove(id);
        if (progress == null) {
            return;
        }
        hideBar(event.getPlayer(), progress); // drop the bar's viewer reference
        if (!settings().resumeOnJoin()) {
            storage.setActiveRoute(id, null, 0, 0L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        RouteProgress progress = followers.get(event.getPlayer().getUniqueId());
        if (progress != null) {
            progress.resetPosition();
        }
    }

    // ── update loop ──────────────────────────────────────────────

    private void ensureTask() {
        if (task != null) {
            return;
        }
        taskInterval = settings().updateIntervalTicks();
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, taskInterval);
    }

    private void stopTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        RoutesSettings settings = settings();
        for (UUID id : List.copyOf(followers.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            RouteProgress progress = followers.get(id);
            if (player == null || progress == null) {
                followers.remove(id);
                continue;
            }
            if (access.check(player) != null) {
                cancel(player, "route-access-lost");
                continue;
            }
            Optional<Route> route = find(progress.routeId()).filter(Route::published);
            if (route.isEmpty()) {
                cancel(player, "route-withdrawn");
                continue;
            }
            update(player, route.get(), progress, settings);
        }
        for (UUID id : List.copyOf(previews.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            Optional<Route> route = find(previews.get(id));
            if (player == null || route.isEmpty()) {
                previews.remove(id);
                continue;
            }
            if (player.getWorld().getName().equals(route.get().world())) {
                renderer.render(player, route.get(), RouteRenderer.PREVIEW, settings);
            }
        }
        if (followers.isEmpty() && previews.isEmpty()) {
            stopTask();
        }
    }

    private void update(Player player, Route route, RouteProgress progress, RoutesSettings settings) {
        if (!player.getWorld().getName().equals(route.world())) {
            progress.resetPosition();
            updateBar(player, progress, route, -1, settings);
            return;
        }
        Location location = player.getLocation();
        double x = location.getX();
        double y = location.getY();
        double z = location.getZ();
        double fromX = x;
        double fromY = y;
        double fromZ = z;
        if (progress.hasLastPosition()) {
            double mx = x - progress.lastX();
            double my = y - progress.lastY();
            double mz = z - progress.lastZ();
            if (mx * mx + my * my + mz * mz <= MAX_SWEEP * MAX_SWEEP) {
                fromX = progress.lastX();
                fromY = progress.lastY();
                fromZ = progress.lastZ();
            }
        }
        progress.rememberPosition(x, y, z);

        List<RoutePoint> points = route.points();
        double reachSquared = settings.reachDistance() * settings.reachDistance();
        boolean advanced = false;
        while (progress.nextPoint() < points.size()
                && sweepDistanceSquared(points.get(progress.nextPoint()), fromX, fromY, fromZ, x, y, z) <= reachSquared) {
            progress.advance();
            advanced = true;
        }
        if (advanced) {
            storage.setActiveRoute(player.getUniqueId(), route.id(), progress.nextPoint(), progress.startedAt());
            if (progress.nextPoint() >= points.size()) {
                complete(player, route, progress, settings);
                return;
            }
            play(player, settings.pointSound());
            if (plates(player)) {
                actionBar.send(player, HudPlates.plate(theme(player), HudPlates.Icon.DONE,
                        progress.nextPoint() + "/" + points.size()));
            } else {
                messages.actionBar(player, "route-point-reached",
                        Placeholder.unparsed("passed", Integer.toString(progress.nextPoint())),
                        Placeholder.unparsed("total", Integer.toString(points.size())));
            }
        }

        renderer.render(player, route, progress.nextPoint(), settings);
        RoutePoint next = points.get(progress.nextPoint());
        updateBar(player, progress, route, Math.sqrt(next.distanceSquared(x, y, z)), settings);
    }

    private void complete(Player player, Route route, RouteProgress progress, RoutesSettings settings) {
        followers.remove(player.getUniqueId());
        hideBar(player, progress);
        play(player, settings.completeSound());
        if (maps.find(route.id()).isEmpty()) {
            storage.setActiveRoute(player.getUniqueId(), null, 0, 0L);
            onExternalArrival.accept(player, route.id());
            return;
        }
        storage.completeRoute(player.getUniqueId(), route.id());
        OculusSettings.TitleSpec title = settings.completeTitle();
        TagResolver name = Placeholder.unparsed("name", route.name());
        if (title != null) {
            boolean plate = plates(player);
            String shortName = route.name().length() <= MAX_PLATE_NAME ? route.name()
                    : route.name().substring(0, MAX_PLATE_NAME - 1) + "…";
            player.showTitle(Title.title(plate ? HudPlates.done(theme(player)) : Text.parse(title.title(), name),
                    plate ? Themes.recolor(Text.parse(settings.hud().completeSubtitle(),
                            Placeholder.unparsed("name", shortName)), theme(player)) : Text.parse(title.subtitle(), name),
                    Title.Times.times(ticks(title.fadeIn()), ticks(title.stay()), ticks(title.fadeOut()))));
        }
        long minutes = Math.max(0, (System.currentTimeMillis() - progress.startedAt()) / 60_000L);
        messages.send(player, "route-completed", name,
                Placeholder.unparsed("total", Integer.toString(route.points().size())),
                Placeholder.unparsed("minutes", Long.toString(minutes)));
    }

    /** Squared distance from {@code point} to the segment the player moved along. */
    static double sweepDistanceSquared(RoutePoint point, double ax, double ay, double az,
                                               double bx, double by, double bz) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double lengthSquared = dx * dx + dy * dy + dz * dz;
        double t = lengthSquared < 1.0E-9 ? 0.0
                : Math.clamp(((point.x() - ax) * dx + (point.y() - ay) * dy + (point.z() - az) * dz) / lengthSquared, 0.0, 1.0);
        return point.distanceSquared(ax + dx * t, ay + dy * t, az + dz * t);
    }

    // ── HUD ──────────────────────────────────────────────────────

    private void showBar(Player player, RouteProgress progress) {
        RoutesSettings.Hud hud = settings().hud();
        if (!hud.enabled()) {
            return;
        }
        BossBar bar = BossBar.bossBar(Component.empty(), 0f, hud.color(), hud.overlay());
        progress.bar(bar);
        find(progress.routeId()).ifPresent(route -> updateBar(player, progress, route, -1, settings()));
        player.showBossBar(bar);
    }

    private void hideBar(Player player, RouteProgress progress) {
        BossBar bar = progress.bar();
        if (bar != null) {
            player.hideBossBar(bar);
            progress.bar(null);
        }
    }

    /** @param distance blocks to the next point, or negative when unknown / other world */
    private void updateBar(Player player, RouteProgress progress, Route route, double distance, RoutesSettings settings) {
        BossBar bar = progress.bar();
        if (bar == null) {
            return;
        }
        int total = route.points().size();
        boolean otherWorld = distance < 0;
        boolean garble = garbled.test(player);
        if (plates(player)) {
            // The pack hides the background of blue bars, and an empty bar draws nothing else.
            bar.color(BossBar.Color.BLUE);
            bar.overlay(BossBar.Overlay.PROGRESS);
            bar.progress(0f);
            bar.name(HudPlates.route(theme(player),
                    garble ? "?" + ThreadLocalRandom.current().nextInt(10) + "?м" : otherWorld ? "---" : Math.round(distance) + "м",
                    progress.nextPoint() + "/" + total));
            return;
        }
        bar.color(settings.hud().color());
        bar.overlay(settings.hud().overlay());
        String template = otherWorld ? settings.hud().otherWorldTitle() : settings.hud().title();
        bar.name(Text.parse(template,
                Placeholder.unparsed("name", route.name()),
                Placeholder.unparsed("point", Integer.toString(Math.min(progress.nextPoint() + 1, total))),
                Placeholder.unparsed("passed", Integer.toString(progress.nextPoint())),
                Placeholder.unparsed("total", Integer.toString(total)),
                Placeholder.unparsed("distance", garble ? "???" : otherWorld ? "—" : Long.toString(Math.round(distance))),
                Placeholder.unparsed("world", route.world())));
        bar.progress(total == 0 ? 0f : Math.clamp((float) progress.nextPoint() / total, 0f, 1f));
    }

    private RoutesSettings settings() {
        return config.settings().routes();
    }

    private static void play(Player player, @Nullable SoundSpec sound) {
        if (sound != null) {
            sound.play(player);
        }
    }

    private static Duration ticks(int ticks) {
        return Duration.ofMillis(ticks * 50L);
    }
}
