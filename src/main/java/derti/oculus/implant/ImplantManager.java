package derti.oculus.implant;

import derti.oculus.storage.PlayerData;
import derti.oculus.storage.PlayerStorage;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Source of truth for "does this player have an implant". The implant is a status of the
 * player, never an item: it is stored per UUID in players.yml and only unlocks the
 * {@code /oculus} command. There is deliberately no item that opens or grants Oculus.
 * <p>
 * Lifecycle: {@link #install} marks the implant installed with a pending activation;
 * {@link ImplantActivation} plays the sequence and calls {@link #completeActivation};
 * only then does {@link AccessGuard} let the player use Oculus.
 */
public final class ImplantManager {

    private final PlayerStorage storage;

    public ImplantManager(PlayerStorage storage) {
        this.storage = storage;
    }

    public boolean hasImplant(UUID playerId) {
        return storage.find(playerId).map(PlayerData::implantInstalled).orElse(false);
    }

    public boolean isActivationPending(UUID playerId) {
        return storage.find(playerId).map(PlayerData::activationPending).orElse(false);
    }

    public Optional<ImplantInfo> implant(UUID playerId) {
        return storage.find(playerId)
                .filter(PlayerData::implantInstalled)
                .map(data -> new ImplantInfo(serialOf(playerId), data.implantInstalledAt(), data.activationPending()));
    }

    /** Whether the body belongs to the mycelium: no implant can live in it. */
    public boolean rejects(UUID playerId) {
        return storage.profile(playerId).mycelium().infected();
    }

    /** @return false if the player already had an implant or cannot have one (nothing changes then) */
    public boolean install(UUID playerId) {
        if (hasImplant(playerId) || rejects(playerId)) {
            return false;
        }
        storage.setImplant(playerId, true, System.currentTimeMillis(), true);
        return true;
    }

    /** @return false if the player had no implant */
    public boolean remove(UUID playerId) {
        if (!hasImplant(playerId)) {
            return false;
        }
        storage.setImplant(playerId, false, 0L, false);
        return true;
    }

    /** Marks the activation sequence as finished; the player may now use Oculus. */
    public void completeActivation(UUID playerId) {
        storage.find(playerId)
                .filter(data -> data.implantInstalled() && data.activationPending())
                .ifPresent(data -> storage.setImplant(playerId, true, data.implantInstalledAt(), false));
    }

    /** Stable, human-readable serial derived from the UUID, e.g. {@code OC-1A2B-3C4D}. */
    public static String serialOf(UUID playerId) {
        String hex = Long.toHexString(playerId.getMostSignificantBits() ^ playerId.getLeastSignificantBits())
                .toUpperCase(Locale.ROOT);
        String padded = "0".repeat(Math.max(0, 16 - hex.length())) + hex;
        return "OC-" + padded.substring(0, 4) + "-" + padded.substring(4, 8);
    }

    /**
     * @param serial            display serial of the implant
     * @param installedAt       epoch milliseconds, or 0 when unknown
     * @param activationPending the activation sequence has not finished yet
     */
    public record ImplantInfo(String serial, long installedAt, boolean activationPending) {
    }
}
