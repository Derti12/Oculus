package derti.oculus.gui.applications;

import derti.oculus.applications.mycelium.Infection.Stage;
import derti.oculus.applications.mycelium.MyceliumManager;
import derti.oculus.config.MyceliumSettings;
import derti.oculus.config.Text;
import derti.oculus.gui.GuiManager;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;

/** What the infected see, beside Oculus or without it: how far it has grown and what it lets them do. */
public final class MyceliumMenu extends MyceliumScreen {

    /** Where threads of the background lead; repeated in tools/Mycel.java. */
    private static final int STATUS = 4;
    private static final int SENSE = 20;
    private static final int WHISPER = 22;
    private static final int MARK = 24;
    private static final int COUGH = 38;
    private static final int MEMORY = 40;
    private static final int NETWORK = 42;
    private static final int CLOSE = 49;
    private static final int BAR = 12;

    public MyceliumMenu(GuiManager gui, Player viewer, MyceliumManager mycelium) {
        super(gui, viewer, mycelium);
    }

    @Override
    protected int background() {
        return MAIN;
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(layout().title("main"));
    }

    @Override
    protected void draw(Player viewer) {
        drawFrame();
        MyceliumSettings settings = mycelium.settings();
        UUID id = viewer.getUniqueId();
        Stage stage = mycelium.stage(id);
        var members = mycelium.members();
        long here = members.stream().filter(member -> viewer.getServer().getPlayer(member.id()) != null).count();
        int filled = (int) Math.round(mycelium.progress(id) * BAR);
        set(STATUS, gui.items().build(layout().icon("status"),
                Placeholder.parsed("stage", gui.messages().raw(stage == Stage.DEEP ? "mycelium-stage-deep" : "mycelium-stage-bloom")),
                Placeholder.unparsed("percent", Integer.toString((int) (mycelium.progress(id) * 100))),
                Placeholder.unparsed("full", "▮".repeat(filled)), Placeholder.unparsed("rest", "▯".repeat(BAR - filled)),
                Placeholder.unparsed("spread", Integer.toString(mycelium.infection(id).spread())),
                Placeholder.parsed("light", gui.messages().raw(mycelium.burns(viewer) ? "mycelium-light-sun" : "mycelium-light-shade"))));
        deed(viewer, SENSE, "sense", settings.sense().food(), mycelium::sense);
        deed(viewer, WHISPER, "whisper", settings.whisper().food(), mycelium::whisper);
        deed(viewer, MARK, "mark", settings.marks().food(), mycelium::mark);
        deed(viewer, COUGH, "cough", settings.cough().food(), mycelium::cough);
        button(MEMORY, gui.items().build(layout().icon("memory"),
                Placeholder.unparsed("count", Integer.toString(mycelium.memory().size())),
                Placeholder.unparsed("marks", Integer.toString(mycelium.marks().size()))), player -> open(player, MyceliumListMenu.Kind.MEMORY));
        button(NETWORK, gui.items().build(layout().icon("network"), Placeholder.unparsed("count", Integer.toString(members.size())),
                Placeholder.unparsed("online", Long.toString(here))), player -> open(player, MyceliumListMenu.Kind.NETWORK));
        boolean implant = gui.access().check(viewer) == null;
        set(CLOSE, gui.items().build(implant ? frame().back() : layout().icon("close")), click -> {
            mycelium.play(click.player(), "click");
            if (implant) {
                gui.openMainMenu(click.player());
            } else {
                gui.close(click.player());
            }
        });
    }

    /** Something that is done outside of the window. */
    private void deed(Player viewer, int slot, String icon, int food, Consumer<Player> action) {
        button(slot, gui.items().build(layout().icon(icon), Placeholder.unparsed("food", Integer.toString(mycelium.price(viewer, food)))),
                player -> gui.closeThen(player, () -> action.accept(player)));
    }

    private void open(Player player, MyceliumListMenu.Kind kind) {
        MyceliumListMenu menu = new MyceliumListMenu(gui, player, mycelium, kind);
        menu.render(player);
        gui.open(player, menu);
    }
}
