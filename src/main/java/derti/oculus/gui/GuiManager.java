package derti.oculus.gui;

import derti.oculus.app.AppRegistry;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.OculusSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.config.ThemeSpec;
import derti.oculus.implant.AccessGuard;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.implant.ImplantManager;
import derti.oculus.storage.PlayerStorage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Opens, closes and tracks Oculus menus.
 * <p>
 * Opening and closing are deferred to the next tick: switching inventories from inside an
 * {@code InventoryClickEvent} is unsafe, and doing it uniformly also makes repeated
 * {@code /oculus} calls harmless (the newest menu simply replaces the previous one; no
 * listeners or tasks are created per menu).
 */
public final class GuiManager {

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final ItemFactory items;
    private final AppRegistry apps;
    private final AccessGuard access;
    private final ImplantManager implants;
    private final ResourcePackTracker packs;
    private final PlayerStorage storage;
    private final Map<UUID, OculusMenu> openMenus = new HashMap<>();
    private final Map<String, Consumer<Player>> sideActions = new HashMap<>();
    private BiPredicate<String, Player> launchGuard = (id, player) -> false;
    private @Nullable Overgrowth overgrowth;
    private @Nullable Projector projector;

    public GuiManager(JavaPlugin plugin, ConfigManager config, Messages messages, ItemFactory items,
                      AppRegistry apps, AccessGuard access, ImplantManager implants, ResourcePackTracker packs,
                      PlayerStorage storage) {
        this.storage = storage;
        this.packs = packs;
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.items = items;
        this.apps = apps;
        this.access = access;
        this.implants = implants;
    }

    /** What a button on the edge of the terminal ({@code gui.side-buttons.<id>}) does. */
    public void onSideButton(String id, Consumer<Player> action) {
        sideActions.put(id, action);
    }

    void sideAction(String id, Player player) {
        sideActions.getOrDefault(id, ignored -> { }).accept(player);
    }

    /** @param guard gets the application id and the player; true keeps the application closed */
    public void launchGuard(BiPredicate<String, Player> guard) {
        launchGuard = guard;
    }

    boolean launchBlocked(String appId, Player player) {
        return launchGuard.test(appId, player);
    }

    /** Where {@code /oculus} shows its windows, when the player can see it. */
    public void projector(Projector scenes) {
        projector = scenes;
    }

    public void overgrowth(Overgrowth mycelium) {
        overgrowth = mycelium;
    }

    @Nullable Overgrowth overgrowth() {
        return overgrowth;
    }

    int growth(Player player) {
        return overgrowth == null ? 0 : overgrowth.level(player);
    }

    /** Checks access and opens the Oculus main menu. */
    public void openMainMenu(Player player) {
        openMainMenu(player, false, false);
    }

    /**
     * Opens the main menu the way {@code /oculus} does: if the animation is on, the player touches their temple and the
     * window unfolds beside them; where that is not possible, it only loads.
     */
    public void startSession(Player player) {
        boolean animate = !storage.profile(player.getUniqueId()).bootOff();
        openMainMenu(player, animate && settings().boot().enabled(), true); // the switch in CORE is only about the tiles
    }

    private void openMainMenu(Player player, boolean animate, boolean scene) {
        if (!access.ensure(player)) {
            return;
        }
        MainMenu menu = new MainMenu(this, player, animate);
        menu.render(player);
        if (scene && projector != null && current(player) == null && projector.possible(player)) {
            projector.begin(player, menu); // it loads the window when it is there
            return;
        }
        open(player, menu);
        play(player, settings().gui().openSound());
        load(player, menu);
    }

    /** The loading animation, for a menu that was made with one. Starts next tick; ends itself when it is done or closed. */
    public void load(Player player, OculusMenu menu) {
        if (menu instanceof MainMenu main && main.loads()) {
            plugin.getServer().getScheduler().runTaskTimer(plugin, task -> {
                if (!isOpen(player, menu) || !main.bootStep(player)) {
                    task.cancel();
                }
            }, 2L, settings().boot().intervalTicks());
        }
    }

    /** Whether the player sees exactly this window now. */
    public boolean isOpen(Player player, OculusMenu menu) {
        return player.isOnline() && current(player) == menu;
    }

    /** The window of Oculus the player sees now, wherever it is shown. */
    public @Nullable OculusMenu current(Player player) {
        OculusMenu projected = projector == null ? null : projector.shown(player);
        return projected != null ? projected : menuOf(player.getOpenInventory());
    }

    /** Garbles the open Oculus menu, if any, and restores it after {@code ticks}. */
    public void glitch(Player player, int ticks) {
        OculusMenu menu = current(player);
        if (menu == null) {
            return;
        }
        menu.corrupt();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (isOpen(player, menu)) {
                menu.render(player);
            }
        }, ticks);
    }

    /** The color theme the player chose. */
    public ThemeSpec theme(Player player) {
        return settings().core().theme(storage.profile(player.getUniqueId()).theme());
    }

    /** Opens an already rendered menu on the next tick. */
    public void open(Player player, OculusMenu menu) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || projector != null && projector.show(player, menu)) {
                return;
            }
            if (projector != null && projector.shown(player) != null) { // a window that only the client can show
                projector.hide(player, () -> player.openInventory(menu.getInventory()));
            } else {
                player.openInventory(menu.getInventory());
            }
        });
    }

    /** Closes the player's Oculus menu on the next tick, if one is still open. */
    public void close(Player player) {
        closeThen(player, () -> { });
    }

    /**
     * Closes the player's Oculus menu and then runs {@code after} in the same deferred task,
     * e.g. to hand control to another plugin's command once Oculus is out of the way.
     */
    public void closeThen(Player player, Runnable after) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (projector != null && projector.shown(player) != null) {
                projector.hide(player, after);
                return;
            }
            if (menuOf(player.getOpenInventory()) != null) {
                player.closeInventory();
            }
            after.run();
        });
    }

    /** Immediately closes every open Oculus menu (reload, plugin disable). */
    public void closeAll() {
        if (projector != null) {
            projector.clear();
        }
        for (UUID id : List.copyOf(openMenus.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null && menuOf(player.getOpenInventory()) != null) {
                player.closeInventory();
            }
        }
        openMenus.clear();
    }

    void track(Player player, OculusMenu menu) {
        openMenus.put(player.getUniqueId(), menu);
    }

    void untrack(Player player, OculusMenu menu) {
        openMenus.remove(player.getUniqueId(), menu);
    }

    /** The Oculus menu shown in the top inventory of this view, or {@code null}. */
    public static @Nullable OculusMenu menuOf(InventoryView view) {
        return view.getTopInventory().getHolder(false) instanceof OculusMenu menu ? menu : null;
    }

    public void play(Player player, @Nullable SoundSpec sound) {
        if (sound != null) {
            sound.play(player);
        }
    }

    public OculusSettings settings() {
        return config.settings();
    }

    public Messages messages() {
        return messages;
    }

    public ItemFactory items() {
        return items;
    }

    public AppRegistry apps() {
        return apps;
    }

    public AccessGuard access() {
        return access;
    }

    public ImplantManager implants() {
        return implants;
    }

    public ResourcePackTracker packs() {
        return packs;
    }
}
