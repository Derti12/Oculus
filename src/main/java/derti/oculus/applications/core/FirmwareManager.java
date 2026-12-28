package derti.oculus.applications.core;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.CoreSettings;
import derti.oculus.storage.PlayerStorage;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Firmware level of each implant and paying for the next one. */
public final class FirmwareManager {

    public enum Result { OK, MAX, DISABLED, NOT_ENOUGH_XP, NOT_ENOUGH_ITEMS }

    private final ConfigManager config;
    private final PlayerStorage storage;

    public FirmwareManager(ConfigManager config, PlayerStorage storage) {
        this.config = config;
        this.storage = storage;
    }

    public int level(UUID playerId) {
        return Math.min(storage.profile(playerId).firmware(), max());
    }

    public int max() {
        return settings().firmware().size();
    }

    public void setLevel(UUID playerId, int level) {
        storage.updateProfile(playerId, profile -> profile.firmware(Math.clamp(level, 1, max())));
    }

    /** Whether the player could pay for the next level now. Only plain items count, never renamed or enchanted ones. */
    public Result check(Player player) {
        int level = level(player.getUniqueId());
        if (level >= max()) {
            return Result.MAX;
        }
        if (!settings().selfUpgrade()) {
            return Result.DISABLED;
        }
        CoreSettings.Firmware next = settings().level(level + 1);
        if (player.getLevel() < next.xpLevels()) {
            return Result.NOT_ENOUGH_XP;
        }
        for (Map.Entry<Material, Integer> cost : next.items().entrySet()) {
            if (PlainItems.count(player, cost.getKey()) < cost.getValue()) {
                return Result.NOT_ENOUGH_ITEMS;
            }
        }
        return Result.OK;
    }

    /** Takes the price and installs the next level. */
    public Result upgrade(Player player) {
        Result result = check(player);
        if (result != Result.OK) {
            return result;
        }
        int level = level(player.getUniqueId());
        CoreSettings.Firmware next = settings().level(level + 1);
        next.items().forEach((material, amount) -> PlainItems.take(player, material, amount));
        player.giveExpLevels(-next.xpLevels());
        setLevel(player.getUniqueId(), level + 1);
        player.saveData(); // keep the payment and the level together if the server dies
        return Result.OK;
    }

    private CoreSettings settings() {
        return config.settings().core();
    }

    /** Counting and taking unmodified items from the main inventory. */
    public static final class PlainItems {

        private PlainItems() {
        }

        public static int count(Player player, Material material) {
            ItemStack plain = ItemStack.of(material);
            int total = 0;
            for (ItemStack stack : player.getInventory().getStorageContents()) {
                if (stack != null && stack.isSimilar(plain)) {
                    total += stack.getAmount();
                }
            }
            return total;
        }

        /** The caller has checked {@link #count}. */
        public static void take(Player player, Material material, int amount) {
            ItemStack plain = ItemStack.of(material);
            ItemStack[] contents = player.getInventory().getStorageContents();
            int left = amount;
            for (int i = 0; i < contents.length && left > 0; i++) {
                ItemStack stack = contents[i];
                if (stack == null || !stack.isSimilar(plain)) {
                    continue;
                }
                int taken = Math.min(left, stack.getAmount());
                left -= taken;
                if (taken == stack.getAmount()) {
                    contents[i] = null;
                } else {
                    stack.setAmount(stack.getAmount() - taken);
                }
            }
            player.getInventory().setStorageContents(contents);
        }
    }
}
