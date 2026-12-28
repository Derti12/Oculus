package derti.oculus.storage;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Persistent per-player state, keyed by UUID. Mutated on the main thread only, through
 * {@link PlayerStorage}, which serializes it on the main thread before any file write.
 */
public final class PlayerData {

    private final UUID uuid;
    private boolean implantInstalled;
    private long implantInstalledAt;
    private boolean activationPending;
    private @Nullable String activeRoute;
    private int activeRouteNextPoint;
    private long activeRouteStartedAt;
    private final Set<String> completedRoutes = new LinkedHashSet<>();
    private RadarPrefs radar = RadarPrefs.DEFAULT;
    private PlayerProfile profile = new PlayerProfile();

    PlayerData(UUID uuid) {
        this.uuid = uuid;
    }

    public UUID uuid() {
        return uuid;
    }

    public boolean implantInstalled() {
        return implantInstalled;
    }

    /** Epoch milliseconds of installation, or 0 when unknown. */
    public long implantInstalledAt() {
        return implantInstalledAt;
    }

    /**
     * True between installation and the end of the activation sequence. Persisted, so a
     * sequence interrupted by a quit or restart is replayed on the next join.
     */
    public boolean activationPending() {
        return activationPending;
    }

    /** Route being followed, or {@code null}. */
    public @Nullable String activeRoute() {
        return activeRoute;
    }

    /** Index of the next point to reach on {@link #activeRoute()}. */
    public int activeRouteNextPoint() {
        return activeRouteNextPoint;
    }

    public long activeRouteStartedAt() {
        return activeRouteStartedAt;
    }

    public Set<String> completedRoutes() {
        return Collections.unmodifiableSet(completedRoutes);
    }

    void setActiveRoute(@Nullable String routeId, int nextPoint, long startedAt) {
        this.activeRoute = routeId;
        this.activeRouteNextPoint = routeId == null ? 0 : nextPoint;
        this.activeRouteStartedAt = routeId == null ? 0L : startedAt;
    }

    void addCompletedRoute(String routeId) {
        completedRoutes.add(routeId);
    }

    public RadarPrefs radar() {
        return radar;
    }

    public PlayerProfile profile() {
        return profile;
    }

    void setProfile(PlayerProfile profile) {
        this.profile = profile;
    }

    void setRadar(RadarPrefs radar) {
        this.radar = radar;
    }

    void setImplant(boolean installed, long installedAt, boolean pending) {
        this.implantInstalled = installed;
        this.implantInstalledAt = installed ? installedAt : 0L;
        this.activationPending = installed && pending;
    }
}
