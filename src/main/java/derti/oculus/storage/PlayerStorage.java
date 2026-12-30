package derti.oculus.storage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import derti.oculus.applications.mycelium.Infection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jspecify.annotations.Nullable;

/**
 * players.yml: implant state and (in later stages) individual settings, keyed by UUID.
 * <p>
 * The whole file is kept in memory. Changes mark the storage dirty; a single repeating task
 * flushes dirty data, and important changes can request an immediate flush. Serialization runs
 * on the main thread, the disk write on {@link AsyncFileWriter}'s thread.
 */
public final class PlayerStorage {

    private static final String FILE_NAME = "players.yml";
    private static final int FORMAT_VERSION = 1;

    private final JavaPlugin plugin;
    private final AsyncFileWriter writer;
    private final File file;
    private final Map<UUID, PlayerData> players = new HashMap<>();
    private boolean dirty;
    /** Last-seen times and cooldowns: saved like everything else, but not worth refusing a reload. */
    private boolean minorChanges;
    private @Nullable BukkitTask autosaveTask;

    public PlayerStorage(JavaPlugin plugin, AsyncFileWriter writer) {
        this.plugin = plugin;
        this.writer = writer;
        this.file = new File(plugin.getDataFolder(), FILE_NAME);
    }

    public void load() {
        players.clear();
        dirty = false;
        minorChanges = false;
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException e) {
            backupBrokenFile(e);
            return;
        }
        ConfigurationSection section = yaml.getConfigurationSection("players");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            UUID uuid;
            try {
                uuid = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning(FILE_NAME + ": skipping entry with invalid UUID '" + key + "'");
                continue;
            }
            ConfigurationSection entry = section.getConfigurationSection(key);
            if (entry == null) {
                continue;
            }
            PlayerData data = new PlayerData(uuid);
            data.setImplant(
                    entry.getBoolean("implant.installed", false),
                    entry.getLong("implant.installed-at", 0L),
                    entry.getBoolean("implant.activation-pending", false));
            String route = entry.getString("routes.active.id");
            if (route != null && !route.isBlank()) {
                data.setActiveRoute(route, entry.getInt("routes.active.next-point", 0),
                        entry.getLong("routes.active.started-at", 0L));
            }
            entry.getStringList("routes.completed").forEach(data::addCompletedRoute);
            data.setRadar(RadarPrefs.read(entry.getConfigurationSection("locator-bar")));
            data.setProfile(PlayerProfile.read(entry.getConfigurationSection("profile")));
            players.put(uuid, data);
        }
    }

    /**
     * Re-reads players.yml unless there are unsaved changes, which would otherwise be lost. A change
     * that is still on its way to the disk counts: reading the older file would undo it.
     *
     * @return true if the file was re-read
     */
    public boolean reloadIfClean() {
        if (dirty || !writer.flush(file.toPath())) {
            return false;
        }
        load();
        return true;
    }

    public Optional<PlayerData> find(UUID uuid) {
        return Optional.ofNullable(players.get(uuid));
    }

    /**
     * Updates a player's implant state and queues an immediate background save: implant
     * changes are rare and must not wait for the next autosave.
     */
    public void setImplant(UUID uuid, boolean installed, long installedAt, boolean activationPending) {
        players.computeIfAbsent(uuid, PlayerData::new).setImplant(installed, installedAt, activationPending);
        dirty = true;
        saveIfDirty();
    }

    /**
     * Records route progress. Progress changes often (every reached point), so it is only
     * marked dirty and flushed by autosave or shutdown, not written per point.
     *
     * @param routeId route being followed, or {@code null} to clear
     */
    public void setActiveRoute(UUID uuid, @Nullable String routeId, int nextPoint, long startedAt) {
        PlayerData data = players.get(uuid);
        if (data == null && routeId == null) {
            return;
        }
        if (data == null) {
            data = new PlayerData(uuid);
            players.put(uuid, data);
        }
        data.setActiveRoute(routeId, nextPoint, startedAt);
        dirty = true;
    }

    /** Clears the active route and records it as completed; saved right away. */
    public void completeRoute(UUID uuid, String routeId) {
        PlayerData data = players.computeIfAbsent(uuid, PlayerData::new);
        data.setActiveRoute(null, 0, 0L);
        data.addCompletedRoute(routeId);
        dirty = true;
        saveIfDirty();
    }

    /** Saves radar choices (changed by hand, so rare); written right away. */
    public void setRadar(UUID uuid, RadarPrefs radar) {
        players.computeIfAbsent(uuid, PlayerData::new).setRadar(radar);
        dirty = true;
        saveIfDirty();
    }

    /**
     * Place of an implant in the registry of all implants, by the time of installation.
     *
     * @param place 1 for the oldest
     */
    public record Registered(int place, int total) {
    }

    public Registered registered(UUID uuid) {
        long installedAt = find(uuid).map(PlayerData::implantInstalledAt).orElse(0L);
        int place = 1;
        int total = 0;
        for (PlayerData data : players.values()) {
            if (data.implantInstalled()) {
                total++;
                int order = Long.compare(data.implantInstalledAt(), installedAt);
                if (order < 0 || order == 0 && data.uuid().compareTo(uuid) < 0) {
                    place++;
                }
            }
        }
        return new Registered(place, total);
    }

    /** Everybody who carries the mycelium, online or not. */
    public Map<UUID, Infection> mycelium() {
        Map<UUID, Infection> infected = new HashMap<>();
        players.forEach((id, data) -> {
            if (data.profile().mycelium().infected()) {
                infected.put(id, data.profile().mycelium());
            }
        });
        return infected;
    }

    /** For reading only; an unknown player has the default profile. */
    public PlayerProfile profile(UUID uuid) {
        PlayerData data = players.get(uuid);
        return data == null ? new PlayerProfile() : data.profile();
    }

    /** Changes a profile and saves it right away. */
    public void updateProfile(UUID uuid, Consumer<PlayerProfile> change) {
        touchProfile(uuid, change);
        dirty = true;
        saveIfDirty();
    }

    /** Like {@link #updateProfile}, but left for the next autosave: for frequent, minor changes. */
    public void touchProfile(UUID uuid, Consumer<PlayerProfile> change) {
        change.accept(players.computeIfAbsent(uuid, PlayerData::new).profile());
        minorChanges = true;
    }

    /** Starts the single repeating flush task, replacing a previous one if present. */
    public void startAutosave(int intervalSeconds) {
        if (autosaveTask != null) {
            autosaveTask.cancel();
        }
        long periodTicks = Math.max(10, intervalSeconds) * 20L;
        autosaveTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            saveIfDirty();
            writer.retryPending();
        }, periodTicks, periodTicks);
    }

    /** Serializes on the current (main) thread and writes in the background if anything changed. */
    public void saveIfDirty() {
        if (!dirty && !minorChanges) {
            return;
        }
        String content = serialize();
        dirty = false;
        minorChanges = false;
        writer.write(file.toPath(), content);
    }

    /** Stops autosave and writes pending changes synchronously. Called from onDisable. */
    public void shutdown() {
        if (autosaveTask != null) {
            autosaveTask.cancel();
            autosaveTask = null;
        }
        if (dirty || minorChanges) {
            String content = serialize();
            dirty = false;
            minorChanges = false;
            writer.writeNow(file.toPath(), content);
        }
    }

    private String serialize() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("format-version", FORMAT_VERSION);
        for (PlayerData data : players.values()) {
            String path = "players." + data.uuid();
            yaml.set(path + ".implant.installed", data.implantInstalled());
            yaml.set(path + ".implant.installed-at", data.implantInstalledAt());
            yaml.set(path + ".implant.activation-pending", data.activationPending());
            if (data.activeRoute() != null) {
                yaml.set(path + ".routes.active.id", data.activeRoute());
                yaml.set(path + ".routes.active.next-point", data.activeRouteNextPoint());
                yaml.set(path + ".routes.active.started-at", data.activeRouteStartedAt());
            }
            if (!data.completedRoutes().isEmpty()) {
                yaml.set(path + ".routes.completed", List.copyOf(data.completedRoutes()));
            }
            data.radar().write(yaml, path + ".locator-bar");
            data.profile().write(yaml, path + ".profile");
        }
        return yaml.saveToString();
    }

    private void backupBrokenFile(Exception cause) {
        File backup = new File(file.getParentFile(), FILE_NAME + ".broken-" + System.currentTimeMillis());
        try {
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            plugin.getLogger().log(Level.SEVERE, FILE_NAME + " is unreadable; a copy was saved as "
                    + backup.getName() + ". Starting with empty player data.", cause);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, FILE_NAME + " is unreadable and could not be backed up", e);
        }
    }
}
