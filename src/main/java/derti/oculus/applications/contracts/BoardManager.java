package derti.oculus.applications.contracts;

import derti.oculus.config.ConfigManager;
import derti.oculus.config.ContractsSettings;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.storage.BoardStorage;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Holograms with open contracts above the blocks an admin chose ({@code /oculus board}). They exist
 * only while somebody is near, and a click on the block opens NEXUS.
 */
public final class BoardManager implements Listener {

    private static final long CHECK_TICKS = 20L;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final BoardStorage storage;
    private final ContractManager contracts;
    private final ContractsApp app;
    private final ResourcePackTracker packs;
    private final Map<Board, BoardCard> boards = new LinkedHashMap<>();
    private long seconds;

    public BoardManager(JavaPlugin plugin, ConfigManager config, BoardStorage storage, ContractManager contracts,
                        ContractsApp app, ResourcePackTracker packs) {
        this.plugin = plugin;
        this.config = config;
        this.storage = storage;
        this.contracts = contracts;
        this.app = app;
        this.packs = packs;
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        storage.load().forEach(board -> boards.put(board, new BoardCard(plugin)));
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, CHECK_TICKS, CHECK_TICKS);
    }

    public void shutdown() {
        clear();
    }

    /** After a reload everything is drawn again with the new settings. */
    public void clear() {
        boards.values().forEach(BoardCard::remove);
    }

    private void tick() {
        if (boards.isEmpty()) {
            return;
        }
        ContractsSettings.Board settings = settings();
        List<Contract> open = contracts.open();
        int index = open.isEmpty() ? 0 : (int) (seconds++ / settings.rotateSeconds() % open.size());
        boards.forEach((board, card) -> {
            World world = plugin.getServer().getWorld(board.world());
            Collection<Player> near = !settings.enabled() || world == null
                    || !world.isChunkLoaded(board.x() >> 4, board.z() >> 4) || world.getBlockAt(board.x(), board.y(), board.z()).isEmpty()
                    ? List.of() : world.getNearbyPlayers(place(world, board), settings.range());
            if (near.isEmpty()) {
                card.remove();
                return;
            }
            card.show(place(world, board), settings, config.settings().core().theme(settings.theme()),
                    open.isEmpty() ? null : open.get(index), index, open.size(), contracts);
            card.showTo(near, packs);
        });
    }

    /** The middle of the card. */
    private Location place(World world, Board board) {
        return new Location(world, board.x() + 0.5,
                board.y() + 1 + settings().gap() + BoardCard.HEIGHT * settings().size() / 2, board.z() + 0.5);
    }

    // ── admin ────────────────────────────────────────────────────

    public Collection<Board> boards() {
        return List.copyOf(boards.keySet());
    }

    /** @return false when there is one already */
    public boolean add(Board board) {
        if (boards.putIfAbsent(board, new BoardCard(plugin)) != null) {
            return false;
        }
        storage.save(boards.keySet());
        return true;
    }

    /** @return false when there is none */
    public boolean remove(Board board) {
        BoardCard card = boards.remove(board);
        if (card == null) {
            return false;
        }
        card.remove();
        storage.save(boards.keySet());
        return true;
    }

    // ── players ──────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null || event.getPlayer().isSneaking()
                || !settings().enabled() || !boards.containsKey(Board.of(event.getClickedBlock()))) {
            return;
        }
        event.setCancelled(true); // for both hands: nothing must be placed on the board
        if (event.getHand() == EquipmentSlot.HAND) {
            app.enter(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        boards.values().forEach(card -> card.forget(event.getPlayer()));
    }

    private ContractsSettings.Board settings() {
        return config.settings().contracts().board();
    }
}
