package derti.oculus.config;

import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.jspecify.annotations.Nullable;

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
 * @param price       what the mechanic wants for it; 0: everybody has it
 * @param about       lines about it in the catalogue of the mechanic
 * @param model       item model that shows it; {@code null}: that of the icon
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
        int firmware,
        int price,
        List<String> about,
        @Nullable Key model
) {

    public ThemeSpec(String id, String name, Material icon, TextColor primary, TextColor secondary, TextColor muted,
                     Material frame, Material scanline, int background, int firmware) {
        this(id, name, icon, primary, secondary, muted, frame, scanline, background, firmware, 0, List.of(), null);
    }
}
