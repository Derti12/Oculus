package derti.oculus.storage;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.jspecify.annotations.Nullable;

/**
 * One player's radar choices. Immutable: changes produce a copy that is handed back to
 * {@link PlayerStorage#setRadar}.
 *
 * @param hidden           the player switched their own locator bar off
 * @param friendsOnly      the bar shows only the player's contacts and team
 * @param friends          contacts: UUID to last known name, in the order they were added
 * @param color            RGB color of the player's marker, or {@code null} for the vanilla color
 * @param invisibleUntil   epoch milliseconds until which the player is off everyone's bar, 0 when
 *                         visible, {@link Long#MAX_VALUE} for no time limit
 * @param invisibleReadyAt epoch milliseconds from which invisibility may be switched on again
 */
public record RadarPrefs(
        boolean hidden,
        boolean friendsOnly,
        Map<UUID, String> friends,
        @Nullable Integer color,
        long invisibleUntil,
        long invisibleReadyAt
) {

    public static final RadarPrefs DEFAULT = new RadarPrefs(false, false, Map.of(), null, 0L, 0L);

    public RadarPrefs {
        friends = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(friends));
    }

    public RadarPrefs withHidden(boolean value) {
        return new RadarPrefs(value, friendsOnly, friends, color, invisibleUntil, invisibleReadyAt);
    }

    public RadarPrefs withFriendsOnly(boolean value) {
        return new RadarPrefs(hidden, value, friends, color, invisibleUntil, invisibleReadyAt);
    }

    public RadarPrefs withFriend(UUID id, String name) {
        Map<UUID, String> copy = new LinkedHashMap<>(friends);
        copy.put(id, name);
        return new RadarPrefs(hidden, friendsOnly, copy, color, invisibleUntil, invisibleReadyAt);
    }

    public RadarPrefs withoutFriend(UUID id) {
        Map<UUID, String> copy = new LinkedHashMap<>(friends);
        copy.remove(id);
        return new RadarPrefs(hidden, friendsOnly, copy, color, invisibleUntil, invisibleReadyAt);
    }

    public RadarPrefs withColor(@Nullable Integer value) {
        return new RadarPrefs(hidden, friendsOnly, friends, value, invisibleUntil, invisibleReadyAt);
    }

    public RadarPrefs withInvisible(long until, long readyAt) {
        return new RadarPrefs(hidden, friendsOnly, friends, color, until, readyAt);
    }

    static RadarPrefs read(@Nullable ConfigurationSection section) {
        if (section == null) {
            return DEFAULT;
        }
        Map<UUID, String> friends = new LinkedHashMap<>();
        ConfigurationSection friendSection = section.getConfigurationSection("friends");
        if (friendSection != null) {
            for (String key : friendSection.getKeys(false)) {
                try {
                    friends.put(UUID.fromString(key), friendSection.getString(key, key));
                } catch (IllegalArgumentException ignored) {
                    // hand-edited entry that is not a UUID: drop it
                }
            }
        }
        return new RadarPrefs(
                section.getBoolean("hidden", false),
                section.getBoolean("friends-only", false),
                friends,
                section.isInt("color") ? section.getInt("color") & 0xFFFFFF : null,
                section.getLong("invisible-until", 0L),
                section.getLong("invisible-ready-at", 0L));
    }

    /** Writes only what differs from the defaults. */
    void write(ConfigurationSection root, String path) {
        if (hidden) {
            root.set(path + ".hidden", true);
        }
        if (friendsOnly) {
            root.set(path + ".friends-only", true);
        }
        friends.forEach((id, name) -> root.set(path + ".friends." + id, name));
        if (color != null) {
            root.set(path + ".color", color);
        }
        if (invisibleUntil != 0L) {
            root.set(path + ".invisible-until", invisibleUntil);
        }
        if (invisibleReadyAt != 0L) {
            root.set(path + ".invisible-ready-at", invisibleReadyAt);
        }
    }
}
