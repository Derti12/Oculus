package derti.oculus.gui;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.IconSpec;
import derti.oculus.config.Text;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.inventory.ItemStack;

/**
 * Builds GUI items from {@link IconSpec} using Paper's data component API:
 * {@code item_name}, {@code lore}, {@code custom_model_data} (string entries for pack model
 * selectors), {@code item_model} (only with the resource pack enabled), glint and tooltip display.
 */
public final class ItemFactory {

    private final ConfigManager config;

    public ItemFactory(ConfigManager config) {
        this.config = config;
    }

    public ItemStack build(IconSpec spec, TagResolver... resolvers) {
        return build(spec, List.of(), resolvers);
    }

    /** Builds the icon and appends {@code extraLore} (MiniMessage) after the configured lore. */
    public ItemStack build(IconSpec spec, List<String> extraLore, TagResolver... resolvers) {
        ItemStack item = ItemStack.of(spec.material());
        TagResolver resolver = TagResolver.resolver(resolvers);

        if (!spec.name().isEmpty()) {
            item.setData(DataComponentTypes.ITEM_NAME, Text.item(spec.name(), resolver));
        }

        List<Component> lore = new ArrayList<>(spec.lore().size() + extraLore.size());
        for (String line : spec.lore()) {
            lore.add(Text.item(line, resolver));
        }
        for (String line : extraLore) {
            if (!line.isEmpty()) {
                lore.add(Text.item(line, resolver));
            }
        }
        if (!lore.isEmpty()) {
            item.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        }

        if (!spec.customModelData().isEmpty()) {
            item.setData(DataComponentTypes.CUSTOM_MODEL_DATA,
                    CustomModelData.customModelData().addStrings(spec.customModelData()).build());
        }
        if (spec.itemModel() != null && config.settings().resourcePackEnabled()) {
            item.setData(DataComponentTypes.ITEM_MODEL, spec.itemModel());
        }
        if (spec.glint()) {
            item.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        }

        TooltipDisplay.Builder tooltip = TooltipDisplay.tooltipDisplay()
                .hideTooltip(spec.hideTooltip())
                .addHiddenComponents(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        item.setData(DataComponentTypes.TOOLTIP_DISPLAY, tooltip.build());
        return item;
    }
}
