package derti.oculus.gui.applications;

import derti.oculus.applications.radar.LocatorBarManager;
import derti.oculus.config.IconSpec;
import derti.oculus.config.LocatorBarSettings;
import derti.oculus.config.LocatorBarSettings.MarkerColor;
import derti.oculus.config.Text;
import derti.oculus.gui.GuiManager;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/** Choice of the player's marker color on other players' bars. */
final class RadarColorMenu extends RadarScreen {

    RadarColorMenu(GuiManager gui, Player viewer, LocatorBarManager locatorBar) {
        super(gui, viewer, locatorBar);
    }

    /** Configured name of a color (MiniMessage); the hex code if it was removed from the config. */
    static String nameOf(@Nullable Integer rgb, LocatorBarSettings settings) {
        if (rgb == null) {
            return settings.gui().autoName();
        }
        String hex = "#%06X".formatted(rgb);
        return settings.colors().stream()
                .filter(color -> color.rgb() == rgb)
                .map(color -> "<" + hex + ">" + color.name() + "</" + hex + ">")
                .findFirst()
                .orElse("<" + hex + ">" + hex + "</" + hex + ">");
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(layout().colorsTitle());
    }

    @Override
    protected void draw(Player viewer) {
        LocatorBarSettings.Gui layout = layout();
        Integer current = locatorBar.prefs(viewer.getUniqueId()).color();
        drawFrame();
        List<MarkerColor> colors = settings().colors();
        for (int i = 0; i < Math.min(colors.size(), layout.colorSlots().size()); i++) {
            MarkerColor color = colors.get(i);
            IconSpec entry = layout.colorEntry();
            IconSpec icon = new IconSpec(color.material(), entry.name(), entry.lore(), entry.itemModel(),
                    entry.customModelData(), false, false);
            drawChoice(layout.colorSlots().get(i), icon, color.rgb(), current);
        }
        drawChoice(layout.colorAutoSlot(), layout.colorAuto(), null, current);
        drawBack(() -> show(viewer, new RadarMenu(gui, viewer, locatorBar)));
    }

    private void drawChoice(int slot, IconSpec icon, @Nullable Integer rgb, @Nullable Integer current) {
        boolean selected = Objects.equals(rgb, current);
        String name = nameOf(rgb, settings());
        set(slot, gui.items().build(icon.withGlint(selected), selected ? List.of(layout().selected()) : List.of(),
                Placeholder.parsed("color", name)), click -> {
            locatorBar.setColor(click.player(), rgb);
            click(click.player());
            gui.messages().send(click.player(), "radar-color-set", Placeholder.parsed("color", name));
            render(click.player());
        });
    }
}