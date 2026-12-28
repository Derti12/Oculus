package derti.oculus.config;

import java.util.List;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.jspecify.annotations.Nullable;

/**
 * Description of a GUI item as written in config.yml.
 *
 * @param material        base item, used when no resource pack is active
 * @param name            MiniMessage name, may be empty
 * @param lore            MiniMessage lore lines
 * @param itemModel       resource-pack model; applied only when the pack is enabled
 * @param customModelData string entries of the custom_model_data component (for pack model selectors)
 * @param glint           force the enchantment glint
 * @param hideTooltip     hide the tooltip entirely (decorative items)
 */
public record IconSpec(
        Material material,
        String name,
        List<String> lore,
        @Nullable Key itemModel,
        List<String> customModelData,
        boolean glint,
        boolean hideTooltip
) {

    public IconSpec {
        lore = List.copyOf(lore);
        customModelData = List.copyOf(customModelData);
    }

    /** Same look (material, model, glint), different text; e.g. a category icon as a list entry. */
    public IconSpec withText(String newName, List<String> newLore) {
        return new IconSpec(material, newName, newLore, itemModel, customModelData, glint, false);
    }

    public IconSpec withMaterial(Material newMaterial) {
        return new IconSpec(newMaterial, name, lore, itemModel, customModelData, glint, hideTooltip);
    }

    public IconSpec withGlint(boolean newGlint) {
        return new IconSpec(material, name, lore, itemModel, customModelData, newGlint, hideTooltip);
    }
}
