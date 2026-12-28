package derti.oculus.applications.contracts;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * An order from one player to the others: bring {@code amount} of {@code item} to the given
 * place and receive the reward, which Oculus holds from the moment the contract is created.
 *
 * @param item     item key, e.g. {@code minecraft:iron_ingot}
 * @param reward   the serialized reward stack (Base64)
 * @param taker    who is working on it, or {@code null} while it is open
 * @param takenAt  epoch milliseconds when it was taken, 0 while open
 */
public record Contract(
        int id,
        UUID owner,
        String ownerName,
        String item,
        int amount,
        String reward,
        String world,
        double x,
        double y,
        double z,
        long createdAt,
        @Nullable UUID taker,
        @Nullable String takerName,
        long takenAt
) {

    public boolean open() {
        return taker == null;
    }

    public Contract takenBy(UUID player, String name, long now) {
        return new Contract(id, owner, ownerName, item, amount, reward, world, x, y, z, createdAt, player, name, now);
    }

    public Contract reopened() {
        return new Contract(id, owner, ownerName, item, amount, reward, world, x, y, z, createdAt, null, null, 0L);
    }
}
