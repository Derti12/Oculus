package derti.oculus.applications.contracts;

import derti.oculus.config.ContractsSettings;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.Themes;
import derti.oculus.hud.HoloPanel;
import derti.oculus.hud.ResourcePackTracker;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The hologram above one board: a drawn card for players with the pack and plain text for the
 * others. It faces every player, has no hitbox and is never saved.
 */
final class BoardCard {

    /** Of the card at size 1, in blocks. */
    static final double WIDTH = 2.2;
    static final double HEIGHT = WIDTH * HoloPanel.BOARD_HEIGHT / HoloPanel.BOARD_WIDTH;
    private static final float ITEM = 28;
    private static final float REWARD = 18;
    private static final float FOOTER_SIZE = 0.85f;

    private final JavaPlugin plugin;
    /** What players with the pack see, from back to front, and what the others see. */
    private final List<Display> drawn = new ArrayList<>();
    private @Nullable TextDisplay plain;
    private @Nullable TextDisplay itemText;
    private @Nullable TextDisplay rewardText;
    private @Nullable TextDisplay footer;
    private @Nullable ItemDisplay item;
    private @Nullable ItemDisplay reward;
    /** Who sees the card; true when it is the drawn one. */
    private final Map<UUID, Boolean> viewers = new HashMap<>();
    /** What is written now, to send only changes. */
    private @Nullable Object written;

    BoardCard(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    void remove() {
        drawn.forEach(Display::remove);
        drawn.clear();
        if (plain != null) {
            plain.remove();
            plain = null;
        }
        viewers.clear();
        written = null;
    }

    void forget(Player player) {
        viewers.remove(player.getUniqueId());
    }

    /** @param contract null when there are no open contracts */
    void show(Location at, ContractsSettings.Board settings, ThemeSpec theme, @Nullable Contract contract, int index,
              int count, ContractManager contracts) {
        if (plain == null || !plain.isValid() || drawn.stream().anyMatch(part -> !part.isValid())) {
            remove();
            spawn(at, theme, (float) (WIDTH * settings.size() / HoloPanel.BOARD_WIDTH / HoloPanel.PIXEL));
        }
        Object now = contract == null ? "" : List.of(contract.id(), index, count);
        if (now.equals(written)) {
            return;
        }
        written = now;
        ItemStack goods = contract == null ? ItemStack.empty() : ItemStack.of(ContractManager.material(contract));
        ItemStack pay = contract == null ? ItemStack.empty() : contracts.reward(contract);
        TagResolver tags = contract == null ? TagResolver.empty() : TagResolver.resolver(contracts.tags(contract),
                Placeholder.unparsed("index", Integer.toString(index + 1)), Placeholder.unparsed("count", Integer.toString(count)));
        Component need = contract == null ? text(settings.empty(), theme) : text(settings.need(), theme, tags);
        Component gives = contract == null ? Component.empty() : text(settings.reward(), theme, tags);
        Component below = contract == null ? Component.empty() : text(settings.footer(), theme, tags);

        Objects.requireNonNull(item).setItemStack(goods);
        Objects.requireNonNull(reward).setItemStack(pay == null ? ItemStack.empty() : pay);
        Objects.requireNonNull(itemText).text(column(need));
        Objects.requireNonNull(rewardText).text(column(gives));
        Objects.requireNonNull(footer).text(below);
        List<Component> lines = new ArrayList<>(List.of(text(settings.title(), theme), need));
        if (contract != null) {
            lines.add(text(settings.plainReward(), theme, tags));
            lines.add(below);
        }
        plain.text(Component.join(JoinConfiguration.newlines(), lines));
    }

    private static Component text(String template, ThemeSpec theme, TagResolver... tags) {
        return Themes.recolor(Text.parse(template, tags), theme);
    }

    /** The invisible first line makes the block as wide as its room, whatever the text is. */
    private static Component column(Component text) {
        return Component.empty().append(HoloPanel.block(HoloPanel.BOARD_TEXT_ROOM)).appendNewline().append(text);
    }

    void showTo(Collection<Player> near, ResourcePackTracker packs) {
        Map<UUID, Boolean> now = new HashMap<>();
        for (Player player : near) {
            boolean pack = packs.hasOculusPack(player);
            now.put(player.getUniqueId(), pack);
            Boolean before = viewers.get(player.getUniqueId());
            if (before == null || before != pack) {
                parts(!pack).forEach(part -> player.hideEntity(plugin, part));
                parts(pack).forEach(part -> player.showEntity(plugin, part));
            }
        }
        for (UUID id : viewers.keySet()) {
            Player player = now.containsKey(id) ? null : plugin.getServer().getPlayer(id);
            if (player != null) {
                parts(true).forEach(part -> player.hideEntity(plugin, part));
                parts(false).forEach(part -> player.hideEntity(plugin, part));
            }
        }
        viewers.clear();
        viewers.putAll(now);
    }

    private List<? extends Display> parts(boolean pack) {
        return pack ? drawn : plain == null ? List.of() : List.of(plain);
    }

    // ── parts ────────────────────────────────────────────────────

    private void spawn(Location at, ThemeSpec theme, float scale) {
        TextDisplay panel = text(at, -0.5f, 0, 0, 1, scale, 2000);
        panel.text(HoloPanel.board(theme.primary()));
        float middle = HoloPanel.BOARD_TEXT_X + HoloPanel.BOARD_TEXT_ROOM / 2f - HoloPanel.BOARD_WIDTH / 2f;
        itemText = text(at, middle, up(HoloPanel.BOARD_ITEM_BOTTOM), 0.01f, 1, scale, HoloPanel.BOARD_TEXT_ROOM);
        rewardText = text(at, middle, up(HoloPanel.BOARD_REWARD_BOTTOM), 0.01f, 1, scale, HoloPanel.BOARD_TEXT_ROOM);
        footer = text(at, -0.5f * FOOTER_SIZE, up(HoloPanel.BOARD_FOOTER_Y) - 5.5f * FOOTER_SIZE, 0.01f, FOOTER_SIZE, scale, 2000);
        item = item(at, HoloPanel.BOARD_ITEM_X, HoloPanel.BOARD_ITEM_Y, ITEM, scale);
        reward = item(at, HoloPanel.BOARD_ITEM_X, HoloPanel.BOARD_REWARD_Y, REWARD, scale);
        drawn.addAll(List.of(panel, itemText, rewardText, footer, item, reward));

        plain = at.getWorld().spawn(at, TextDisplay.class, created -> {
            prepare(created);
            created.setLineWidth(200);
            created.setAlignment(TextDisplay.TextAlignment.CENTER);
        });
    }

    /** From pixels down from the upper edge to pixels up from the middle. */
    private static float up(float y) {
        return HoloPanel.BOARD_HEIGHT / 2f - y;
    }

    private TextDisplay text(Location at, float x, float y, float z, float size, float scale, int lineWidth) {
        return at.getWorld().spawn(at, TextDisplay.class, created -> {
            prepare(created);
            created.setAlignment(TextDisplay.TextAlignment.LEFT);
            created.setLineWidth(lineWidth);
            created.setDefaultBackground(false);
            created.setBackgroundColor(Color.fromARGB(0));
            created.setTransformation(HoloPanel.place(x, y, z, size, scale, 1, 1));
        });
    }

    private ItemDisplay item(Location at, float x, float y, float pixels, float scale) {
        float pixel = HoloPanel.PIXEL * scale;
        return at.getWorld().spawn(at, ItemDisplay.class, created -> {
            prepare(created);
            created.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI);
            // Items are drawn from behind, hence the half turn; almost flat, so that blocks stay in their frame.
            created.setTransformation(new Transformation(
                    new Vector3f((x - HoloPanel.BOARD_WIDTH / 2f) * pixel, up(y) * pixel, 0.02f), new Quaternionf(),
                    new Vector3f(pixels * pixel, pixels * pixel, 0.01f), new Quaternionf().rotateY((float) Math.PI)));
        });
    }

    private static void prepare(Display display) {
        display.setVisibleByDefault(false);
        display.setPersistent(false);
        display.setBillboard(Display.Billboard.VERTICAL);
        display.setBrightness(new Display.Brightness(15, 15));
    }
}
