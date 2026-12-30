package derti.oculus.gui.applications;

import derti.oculus.applications.mycelium.Infection;
import derti.oculus.applications.mycelium.Memory;
import derti.oculus.applications.mycelium.MyceliumManager;
import derti.oculus.config.Text;
import derti.oculus.gui.GuiManager;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** The memory of the network, its marks or everybody who belongs to it. */
public final class MyceliumListMenu extends MyceliumScreen {

    enum Kind { MEMORY, MARKS, NETWORK }

    /** Rows 2 to 4 without the edges, as drawn on the background. */
    private static final List<Integer> SLOTS = IntStream.range(0, 21).mapToObj(i -> 19 + i / 7 * 9 + i % 7).toList();
    private static final int TAB_MEMORY = 3;
    private static final int TAB_MARKS = 4;
    private static final int TAB_NETWORK = 5;

    private Kind kind;
    private int page;

    MyceliumListMenu(GuiManager gui, Player viewer, MyceliumManager mycelium, Kind kind) {
        super(gui, viewer, mycelium);
        this.kind = kind;
    }

    @Override
    protected int background() {
        return LIST;
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(layout().title(switch (kind) {
            case MEMORY -> "memory";
            case MARKS -> "marks";
            case NETWORK -> "network";
        }));
    }

    @Override
    protected void draw(Player viewer) {
        drawFrame();
        tab(TAB_MEMORY, "memory", Kind.MEMORY);
        tab(TAB_MARKS, "mark", Kind.MARKS);
        tab(TAB_NETWORK, "network", Kind.NETWORK);
        List<Memory.Entry> memory = kind == Kind.MEMORY ? mycelium.memory() : List.of();
        List<Memory.Mark> marks = kind == Kind.MARKS ? mycelium.marks() : List.of();
        List<Infection.Member> members = kind == Kind.NETWORK ? mycelium.members() : List.of();
        int count = memory.size() + marks.size() + members.size();
        if (count == 0) {
            set(SLOTS.get(10), gui.items().build(layout().icon("empty")));
        }
        int pages = Math.max(1, Math.ceilDiv(count, SLOTS.size()));
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < SLOTS.size() && page * SLOTS.size() + i < count; i++) {
            int index = page * SLOTS.size() + i;
            int slot = SLOTS.get(i);
            switch (kind) {
                case MEMORY -> set(slot, entry(memory.get(index)));
                case MARKS -> mark(viewer, slot, marks.get(index));
                case NETWORK -> set(slot, member(viewer, members.get(index)));
            }
        }
        drawPaging(page, pages, target -> {
            page = target;
            render(viewer);
        });
        drawBack(() -> mycelium.open(viewer));
    }

    /** The title of an open window cannot change, so every list is a window of its own. */
    private void tab(int slot, String icon, Kind other) {
        ItemStack item = gui.items().build(layout().icon(icon).withText(layout().title(switch (other) {
            case MEMORY -> "memory";
            case MARKS -> "marks";
            case NETWORK -> "network";
        }), List.of()).withGlint(other == kind));
        if (other == kind) {
            set(slot, item);
            return;
        }
        button(slot, item, player -> {
            MyceliumListMenu menu = new MyceliumListMenu(gui, player, mycelium, other);
            menu.render(player);
            gui.open(player, menu);
        });
    }

    private ItemStack entry(Memory.Entry entry) {
        return gui.items().build(layout().icon("entry-" + entry.kind().id()), Placeholder.unparsed("player", entry.name()),
                Placeholder.unparsed("text", entry.text()), ago(entry.at()));
    }

    private void mark(Player viewer, int slot, Memory.Mark mark) {
        boolean own = mark.author().equals(viewer.getUniqueId());
        ItemStack item = gui.items().build(layout().icon(own ? "entry-mark-own" : "entry-mark"), Placeholder.unparsed("player", mark.name()),
                Placeholder.unparsed("text", mark.text()), ago(mark.at()),
                Placeholder.unparsed("place", mark.world() + " " + (int) Math.floor(mark.x()) + " " + (int) Math.floor(mark.y()) + " " + (int) Math.floor(mark.z())));
        if (own) {
            button(slot, item, player -> {
                mycelium.removeMark(mark.id(), player.getUniqueId());
                render(player);
            });
        } else {
            set(slot, item);
        }
    }

    private ItemStack member(Player viewer, Infection.Member member) {
        UUID id = member.id();
        Player online = viewer.getServer().getPlayer(id);
        String name = online != null ? online.getName() : viewer.getServer().getOfflinePlayer(id).getName();
        ItemStack item = gui.items().build(layout().icon(online != null ? "member" : "member-away"),
                Placeholder.unparsed("player", name == null ? "?" : name),
                Placeholder.unparsed("spread", Integer.toString(member.infection().spread())),
                ago(member.infection().since()));
        if (online != null) {
            item.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(online.getPlayerProfile()));
        }
        return item;
    }

    private TagResolver ago(long at) {
        return Placeholder.unparsed("ago", gui.settings().dossier().age().format(at, System.currentTimeMillis()));
    }
}
