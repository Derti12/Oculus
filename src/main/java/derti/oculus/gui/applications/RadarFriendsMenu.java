package derti.oculus.gui.applications;

import derti.oculus.applications.radar.LocatorBarManager;
import derti.oculus.config.LocatorBarSettings;
import derti.oculus.config.Text;
import derti.oculus.gui.GuiManager;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** The player's contacts, then everyone else online; a click adds or removes. */
public final class RadarFriendsMenu extends RadarScreen {

    private record Entry(UUID id, String name, boolean friend) {
    }

    private int page;

    public RadarFriendsMenu(GuiManager gui, Player viewer, LocatorBarManager locatorBar) {
        super(gui, viewer, locatorBar);
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(layout().friendsTitle());
    }

    @Override
    protected void draw(Player viewer) {
        LocatorBarSettings.Gui layout = layout();
        drawFrame();
        List<Entry> entries = entries(viewer);
        if (entries.isEmpty()) {
            set(layout.friendsEmptySlot(), gui.items().build(layout.friendsEmpty()));
        }
        int perPage = Math.max(1, layout.friendSlots().size());
        int pages = Math.max(1, (entries.size() + perPage - 1) / perPage);
        page = Math.clamp(page, 0, pages - 1);
        int from = page * perPage;
        for (int i = 0; i < layout.friendSlots().size() && from + i < entries.size(); i++) {
            Entry entry = entries.get(from + i);
            set(layout.friendSlots().get(i), icon(viewer, entry), click -> toggle(click.player(), entry));
        }
        drawPaging(page, pages, target -> {
            page = target;
            render(viewer);
        });
        drawBack(() -> show(viewer, new RadarMenu(gui, viewer, locatorBar)));
    }

    /** Players hidden from the viewer (vanish) are not offered. */
    private List<Entry> entries(Player viewer) {
        Map<UUID, String> friends = locatorBar.prefs(viewer.getUniqueId()).friends();
        List<Entry> entries = new ArrayList<>();
        friends.forEach((id, name) -> entries.add(new Entry(id, name, true)));
        viewer.getServer().getOnlinePlayers().stream()
                .filter(player -> !player.equals(viewer) && viewer.canSee(player))
                .filter(player -> !friends.containsKey(player.getUniqueId()))
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .forEach(player -> entries.add(new Entry(player.getUniqueId(), player.getName(), false)));
        return entries;
    }

    private ItemStack icon(Player viewer, Entry entry) {
        ItemStack item = gui.items().build(entry.friend() ? layout().friendEntry() : layout().candidateEntry(),
                Placeholder.unparsed("name", entry.name()));
        Player online = viewer.getServer().getPlayer(entry.id());
        if (online != null) {
            item.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(online.getPlayerProfile()));
        }
        return item;
    }

    private void toggle(Player player, Entry entry) {
        if (entry.friend()) {
            locatorBar.removeFriend(player, entry.id());
            click(player);
        } else if (locatorBar.addFriend(player, entry.id(), entry.name()) == LocatorBarManager.FriendResult.FULL) {
            deny(player);
            gui.messages().send(player, "radar-friends-full",
                    Placeholder.unparsed("max", Integer.toString(settings().maxFriends())));
        } else {
            click(player);
        }
        render(player);
    }
}