package derti.oculus.gui.applications;

import derti.oculus.applications.core.CoreApp;
import derti.oculus.applications.core.FirmwareManager;
import derti.oculus.config.ButtonSpec;
import derti.oculus.config.CoreSettings;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.Themes;
import derti.oculus.storage.PlayerProfile;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * CORE diagnostics: one gauge per row. The "i" cell explains the reading, the "+" cell acts on it;
 * the buttons below the screen are the player's interface settings.
 */
public final class CoreMenu extends FramedMenu {

    private static final int BAR_SLOT = 2;
    private static final int BAR_CELLS = 5;
    /** Divisions drawn in one cell. */
    private static final int DIVISIONS = 3;
    private static final int PLUS_SLOT = 7;
    private static final Color ALARM = Color.fromRGB(0xFF5468);

    /** @param alarm paints the gauge red */
    private record Reading(double part, String value, boolean alarm) {
    }

    private final CoreApp app;

    public CoreMenu(GuiManager gui, Player viewer, CoreApp app) {
        super(gui, viewer);
        this.app = app;
    }

    @Override
    protected Themes.Screen screen() {
        return Themes.Screen.CORE;
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(layout().title());
    }

    @Override
    protected void draw(Player viewer) {
        CoreSettings.Gui layout = layout();
        PlayerProfile profile = app.storage().profile(viewer.getUniqueId());
        drawFrame();
        for (int row = 0; row < CoreSettings.ROWS.size(); row++) {
            drawRow(viewer, row, CoreSettings.ROWS.get(row));
        }
        drawKey(layout.themes(), app::openThemes, Placeholder.parsed("theme", gui.theme(viewer).name()));
        drawToggle(layout.boot(), !profile.bootOff(), changed -> changed.bootOff(!changed.bootOff()));
        drawToggle(layout.lumy(), !profile.lumyOff(), changed -> changed.lumyOff(!changed.lumyOff()));
        drawToggle(layout.glitches(), !profile.glitchesOff(), changed -> changed.glitchesOff(!changed.glitchesOff()));
        if (gui.settings().dossier().enabled()) {
            drawKey(layout.dossier(), app::openDossier);
            if (gui.settings().dossier().journalSize() > 0) {
                drawKey(layout.journal(), app::openJournal);
            }
        }
        drawBack(() -> gui.openMainMenu(viewer));
    }

    /** A key that opens another screen. */
    private void drawKey(ButtonSpec button, Consumer<Player> open, TagResolver... tags) {
        set(button.slot(), gui.items().build(button.icon(), tags), click -> {
            click(click.player());
            open.accept(click.player());
        });
    }

    private void drawToggle(ButtonSpec button, boolean on, Consumer<PlayerProfile> change) {
        set(button.slot(), gui.items().build(button.icon().withGlint(on), List.of(on ? layout().on() : layout().off())),
                click -> {
                    click(click.player());
                    app.storage().updateProfile(click.player().getUniqueId(), change);
                    render(click.player());
                });
    }

    // ── gauges ───────────────────────────────────────────────────

    private Reading read(Player viewer, String id) {
        return switch (id) {
            case "health" -> {
                double max = Math.max(1, viewer.getAttribute(Attribute.MAX_HEALTH).getValue());
                double part = viewer.getHealth() / max;
                yield new Reading(part, percent(part), part <= 0.3);
            }
            case "food" -> {
                double part = viewer.getFoodLevel() / 20.0;
                yield new Reading(part, percent(part), part <= 0.3);
            }
            case "heat" -> {
                double part = app.virus().heat(viewer.getUniqueId());
                yield new Reading(part, Math.round(36.6 + part * 63.4) + "°", part >= 0.6);
            }
            case "integrity" -> {
                double part = app.virus().integrity(viewer.getUniqueId()) / 100.0;
                yield new Reading(part, percent(part), part < 1);
            }
            default -> {
                int level = app.firmware().level(viewer.getUniqueId());
                yield new Reading((double) level / app.firmware().max(), level + "/" + app.firmware().max(), false);
            }
        };
    }

    private static String percent(double part) {
        return Math.round(part * 100) + "%";
    }

    private void drawRow(Player viewer, int row, String id) {
        CoreSettings.Row spec = layout().rows().get(id);
        CoreSettings.Firmware current = settings().level(app.firmware().level(viewer.getUniqueId()));
        Reading reading = read(viewer, id);
        TagResolver tags = TagResolver.resolver(
                Placeholder.unparsed("value", reading.value()),
                Placeholder.component("row", Text.item(spec.icon().name())),
                Placeholder.parsed("firmware", current.name()));
        int first = row * 9;

        List<String> info = new ArrayList<>(spec.info());
        if (id.equals("firmware")) {
            info.addAll(current.features());
        }
        if (id.equals("integrity") && reading.alarm()) {
            info.add(gui.messages().raw("virus-diagnosis"));
        }
        set(first, gui.items().build(layout().info(), info, tags));
        set(first + 1, gui.items().build(spec.icon(), List.of(layout().barName()), tags));

        int lit = (int) Math.round(Math.clamp(reading.part(), 0.0, 1.0) * BAR_CELLS * DIVISIONS);
        ThemeSpec theme = gui.theme(viewer);
        for (int i = 0; i < BAR_CELLS; i++) {
            int divisions = Math.clamp(lit - i * DIVISIONS, 0, DIVISIONS);
            ItemStack cell = ItemStack.of(divisions == 0 ? theme.frame()
                    : reading.alarm() ? Material.RED_STAINED_GLASS_PANE : theme.scanline());
            cell.setData(DataComponentTypes.ITEM_NAME, Text.item(layout().barName(), tags));
            cell.setData(DataComponentTypes.ITEM_MODEL, Key.key("oculus", "gui/bar_" + divisions));
            if (reading.alarm()) {
                cell.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addColor(ALARM).build());
            }
            set(first + BAR_SLOT + i, cell);
        }
        drawPlus(viewer, first + PLUS_SLOT, id, spec, tags);
    }

    private void drawPlus(Player viewer, int slot, String id, CoreSettings.Row spec, TagResolver tags) {
        if (id.equals("firmware")) {
            drawUpgrade(viewer, slot, spec);
            return;
        }
        set(slot, gui.items().build(layout().plus().withText(spec.plusName(), spec.plusLore()), tags), click -> {
            Player player = click.player();
            click(player);
            if (id.equals("integrity")) {
                if (app.virus().infected(player.getUniqueId())) {
                    app.mechanics().call(player);
                } else {
                    gui.messages().send(player, "virus-none");
                }
            } else {
                app.share(player, Text.item(spec.icon().name()), read(player, id).value());
            }
        });
    }

    // ── firmware ─────────────────────────────────────────────────

    private void drawUpgrade(Player viewer, int slot, CoreSettings.Row spec) {
        int level = app.firmware().level(viewer.getUniqueId());
        if (level >= app.firmware().max()) {
            set(slot, gui.items().build(layout().plus().withText(layout().upgradeMax(), List.of())));
            return;
        }
        CoreSettings.Firmware next = settings().level(level + 1);
        List<Component> lines = new ArrayList<>();
        next.features().forEach(line -> lines.add(Text.item(line)));
        lines.add(Component.empty());
        if (settings().selfUpgrade()) {
            if (next.xpLevels() > 0) {
                lines.add(cost(layout().upgradeCostXp(), Component.empty(), viewer.getLevel(), next.xpLevels()));
            }
            for (Map.Entry<Material, Integer> item : next.items().entrySet()) {
                lines.add(cost(layout().upgradeCostItem(), Component.translatable(item.getKey()),
                        FirmwareManager.PlainItems.count(viewer, item.getKey()), item.getValue()));
            }
            lines.add(Text.item(layout().upgradeAction()));
        } else {
            lines.add(Text.item(layout().upgradeDisabled()));
        }
        set(slot, Lore.append(gui.items().build(layout().plus().withText(spec.plusName(), spec.plusLore()),
                Placeholder.unparsed("level", Integer.toString(level + 1)),
                Placeholder.parsed("name", next.name())), lines), click -> {
            if (click.type().isShiftClick()) { // the price is high: a stray click must not pay it
                upgrade(click.player());
            }
        });
    }

    private static Component cost(String template, Component item, int have, int need) {
        return Text.item(template,
                Placeholder.component("item", item),
                Placeholder.unparsed("have", Integer.toString(Math.min(have, need))),
                Placeholder.unparsed("need", Integer.toString(need)),
                Placeholder.parsed("mark", have >= need ? "<#4BE38A>✔</#4BE38A>" : "<#FF5468>✖</#FF5468>"));
    }

    private void upgrade(Player player) {
        FirmwareManager.Result result = app.firmware().upgrade(player);
        if (result != FirmwareManager.Result.OK) {
            gui.play(player, gui.settings().gui().denySound());
            gui.messages().send(player, switch (result) {
                case MAX -> "firmware-max";
                case DISABLED -> "firmware-disabled";
                case NOT_ENOUGH_XP -> "firmware-no-xp";
                default -> "firmware-no-items";
            });
            render(player);
            return;
        }
        int level = app.firmware().level(player.getUniqueId());
        gui.play(player, settings().upgradeSound());
        gui.messages().send(player, "firmware-upgraded",
                Placeholder.unparsed("level", Integer.toString(level)),
                Placeholder.parsed("name", settings().level(level).name()));
        app.lumy().react(player, "upgrade");
        render(player);
    }

    private void click(Player player) {
        gui.play(player, gui.settings().gui().clickSound());
    }

    private CoreSettings settings() {
        return gui.settings().core();
    }

    private CoreSettings.Gui layout() {
        return settings().gui();
    }
}
