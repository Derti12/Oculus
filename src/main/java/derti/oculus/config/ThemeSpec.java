package derti.oculus.config;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;

/**
 * A color theme a player can pick.
 *
 * @param icon        item representing the theme in the picker
 * @param primary     replaces white
 * @param secondary   replaces gray
 * @param muted       replaces dark gray
 * @param frame       glass pane replacing the {@code B} decor
 * @param scanline    glass pane replacing the {@code -} decor
 * @param background  number of the window background in the resource pack
 * @param firmware    firmware level needed to use it
 */
public record ThemeSpec(
        String id,
        String name,
        Material icon,
        TextColor primary,
        TextColor secondary,
        TextColor muted,
        Material frame,
        Material scanline,
        int background,
        int firmware
) {
}
