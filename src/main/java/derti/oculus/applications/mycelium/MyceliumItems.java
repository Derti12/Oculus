package derti.oculus.applications.mycelium;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.IconSpec;
import derti.oculus.config.MyceliumSettings;
import derti.oculus.config.Text;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * The blue mushroom, the tincture and food with spores. The first two are cookies that look like something else: a
 * real mushroom would be planted instead of eaten. Their look is that of a vanilla item, which the pack replaces by
 * their custom_model_data, so without the pack they still look like something.
 */
public final class MyceliumItems {

    private static final int STACK = 16;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final NamespacedKey kindKey;
    private final NamespacedKey sporesKey;
    private final NamespacedKey recipeKey;

    public MyceliumItems(JavaPlugin plugin, ConfigManager config) {
        this.plugin = plugin;
        this.config = config;
        kindKey = new NamespacedKey(plugin, "mycelium_item");
        sporesKey = new NamespacedKey(plugin, "spores");
        recipeKey = new NamespacedKey(plugin, "mycelium_tincture");
    }

    public ItemStack mushroom() {
        ItemStack item = item(settings().mushroom(), "mushroom", ItemUseAnimation.EAT, "minecraft:entity.generic.eat", 1.6f);
        item.setData(DataComponentTypes.FOOD, FoodProperties.food().nutrition(2).saturation(1f).canAlwaysEat(true).build());
        return item;
    }

    public ItemStack tincture() {
        ItemStack item = item(settings().tincture(), "tincture", ItemUseAnimation.DRINK, "minecraft:entity.generic.drink", 1.6f);
        item.unsetData(DataComponentTypes.FOOD); // it can be drunk by those who are not hungry, and does not feed
        return item;
    }

    private ItemStack item(IconSpec spec, String kind, ItemUseAnimation animation, String sound, float seconds) {
        ItemStack item = ItemStack.of(spec.material());
        item.setData(DataComponentTypes.ITEM_NAME, Text.item(spec.name()));
        item.setData(DataComponentTypes.LORE, ItemLore.lore(spec.lore().stream().map(line -> Text.item(line)).toList()));
        item.setData(DataComponentTypes.MAX_STACK_SIZE, STACK);
        item.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable().consumeSeconds(seconds).animation(animation)
                .sound(Key.key(sound)).hasConsumeParticles(animation == ItemUseAnimation.EAT).build());
        if (spec.itemModel() != null) {
            item.setData(DataComponentTypes.ITEM_MODEL, spec.itemModel());
        }
        item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addStrings(spec.customModelData()).build());
        item.editPersistentDataContainer(data -> data.set(kindKey, PersistentDataType.STRING, kind));
        return item;
    }

    public boolean isMushroom(ItemStack item) {
        return "mushroom".equals(kind(item));
    }

    public boolean isTincture(ItemStack item) {
        return "tincture".equals(kind(item));
    }

    private @Nullable String kind(ItemStack item) {
        return item.isEmpty() ? null : item.getPersistentDataContainer().get(kindKey, PersistentDataType.STRING);
    }

    // ── spores ───────────────────────────────────────────────────

    /** Whether somebody could cough on it: food that is nothing special. */
    public boolean isFood(ItemStack item) {
        return !item.isEmpty() && item.hasData(DataComponentTypes.FOOD) && kind(item) == null;
    }

    public boolean hasSpores(ItemStack item) {
        return !item.isEmpty() && item.getPersistentDataContainer().has(sporesKey);
    }

    /** Nothing about it can be seen; only it does not stack with clean food any more. */
    public void infect(ItemStack item, UUID by) {
        item.editPersistentDataContainer(data -> data.set(sporesKey, PersistentDataType.STRING, by.toString()));
    }

    /** @return who coughed on it; {@code null} when that cannot be read */
    public @Nullable UUID source(ItemStack item) {
        String by = item.getPersistentDataContainer().get(sporesKey, PersistentDataType.STRING);
        try {
            return by == null ? null : UUID.fromString(by);
        } catch (IllegalArgumentException broken) {
            return null;
        }
    }

    // ── recipe ───────────────────────────────────────────────────

    /** Again after every reload: the ingredients may be others. */
    public void registerRecipe() {
        plugin.getServer().removeRecipe(recipeKey);
        if (!settings().enabled() || settings().recipe().isEmpty()) {
            return;
        }
        ShapelessRecipe recipe = new ShapelessRecipe(recipeKey, tincture());
        settings().recipe().forEach(recipe::addIngredient);
        plugin.getServer().addRecipe(recipe);
    }

    /** From now on it is in the player's recipe book. */
    public void teach(Player player) {
        if (!settings().recipe().isEmpty()) {
            player.discoverRecipe(recipeKey);
        }
    }

    private MyceliumSettings settings() {
        return config.settings().mycelium();
    }
}
