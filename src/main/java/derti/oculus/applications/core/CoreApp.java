package derti.oculus.applications.core;

import derti.oculus.app.AppContext;
import derti.oculus.app.OculusApp;
import derti.oculus.applications.dossier.DossierManager;
import derti.oculus.applications.lumy.LumyApp;
import derti.oculus.applications.virus.MechanicManager;
import derti.oculus.applications.virus.VirusManager;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.OculusMenu;
import derti.oculus.gui.applications.CoreMenu;
import derti.oculus.gui.applications.DossierMenu;
import derti.oculus.gui.applications.JournalMenu;
import derti.oculus.gui.applications.ThemeMenu;
import derti.oculus.storage.PlayerStorage;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;

/** CORE: diagnostics, firmware, themes and personal interface settings. */
public final class CoreApp implements OculusApp {

    public static final String ID = "core";
    private static final double SHARE_RADIUS = 16.0;
    private static final long SHARE_COOLDOWN_MILLIS = 5_000L;

    private final GuiManager gui;
    private final FirmwareManager firmware;
    private final VirusManager virus;
    private final MechanicManager mechanics;
    private final PlayerStorage storage;
    private final LumyApp lumy;
    private final DossierManager dossier;
    private final Map<UUID, Long> lastShare = new HashMap<>();

    public CoreApp(GuiManager gui, FirmwareManager firmware, VirusManager virus, MechanicManager mechanics,
                   PlayerStorage storage, LumyApp lumy, DossierManager dossier) {
        this.gui = gui;
        this.firmware = firmware;
        this.virus = virus;
        this.mechanics = mechanics;
        this.storage = storage;
        this.lumy = lumy;
        this.dossier = dossier;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void launch(AppContext context) {
        open(context.player());
    }

    public void open(Player player) {
        show(player, new CoreMenu(gui, player, this));
    }

    public void openThemes(Player player) {
        show(player, new ThemeMenu(gui, player, this));
    }

    public void openDossier(Player player) {
        show(player, new DossierMenu(gui, player, this));
    }

    public void openJournal(Player player) {
        show(player, new JournalMenu(gui, player, this));
    }

    private void show(Player player, OculusMenu menu) {
        menu.render(player);
        gui.open(player, menu);
    }

    /** Shows a reading to everyone nearby, the player included. */
    public void share(Player player, Component row, String value) {
        long now = System.currentTimeMillis();
        lastShare.values().removeIf(time -> now - time >= SHARE_COOLDOWN_MILLIS);
        if (lastShare.putIfAbsent(player.getUniqueId(), now) != null) {
            gui.play(player, gui.settings().gui().denySound());
            return;
        }
        TagResolver tags = TagResolver.resolver(Placeholder.unparsed("player", player.getName()),
                Placeholder.component("row", row), Placeholder.unparsed("value", value));
        for (Player other : player.getWorld().getNearbyPlayers(player.getLocation(), SHARE_RADIUS)) {
            gui.messages().send(other, "core-shared", tags);
        }
    }

    public FirmwareManager firmware() {
        return firmware;
    }

    public VirusManager virus() {
        return virus;
    }

    public MechanicManager mechanics() {
        return mechanics;
    }

    public PlayerStorage storage() {
        return storage;
    }

    public LumyApp lumy() {
        return lumy;
    }

    public DossierManager dossier() {
        return dossier;
    }
}
