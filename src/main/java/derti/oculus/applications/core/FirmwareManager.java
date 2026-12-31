package derti.oculus.applications.core;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.CoreSettings;
import derti.oculus.storage.PlayerStorage;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Firmware level of each implant. It is sold by the mechanic, see Workshop. */
public final class FirmwareManager {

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

    /** Whether it can be bought at all; otherwise an admin installs it. */
    public boolean sold() {
        return settings().selfUpgrade();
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
