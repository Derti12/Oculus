package derti.oculus.applications.contracts;

import derti.oculus.applications.core.FirmwareManager.PlainItems;
import derti.oculus.applications.lumy.LumyApp;
import derti.oculus.applications.map.Route;
import derti.oculus.applications.map.RoutePoint;
import derti.oculus.applications.map.RouteTracker;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.ContractsSettings;
import derti.oculus.config.Messages;
import derti.oculus.implant.AccessGuard;
import derti.oculus.storage.ContractStorage;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Player contracts. The reward leaves the owner's hand when the contract is created and is held
 * here until someone delivers, or it goes back. Items for players who are offline or have no
 * room wait in a mailbox. Main thread only.
 */
public final class ContractManager implements Listener {

    private static final String ROUTE_PREFIX = "contract:";
    private static final long CHECK_TICKS = 1200L;
    private static final long JOIN_DELAY_TICKS = 90L;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final ContractStorage storage;
    private final RouteTracker routes;
    private final AccessGuard access;
    private final LumyApp lumy;
    private final Map<Integer, Contract> contracts = new TreeMap<>();
    private final Map<UUID, List<String>> mail = new HashMap<>();
    private int nextId = 1;

    public ContractManager(JavaPlugin plugin, ConfigManager config, Messages messages, ContractStorage storage,
                           RouteTracker routes, AccessGuard access, LumyApp lumy) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.storage = storage;
        this.routes = routes;
        this.access = access;
        this.lumy = lumy;
    }

    /** Loads contracts and offers their places to the navigator. Call before routes are restored. */
    public void load() {
        ContractStorage.Loaded loaded = storage.load();
        loaded.contracts().forEach(contract -> contracts.put(contract.id(), contract));
        mail.putAll(loaded.mail());
        nextId = loaded.nextId();
        routes.external(this::route, (player, routeId) -> messages.send(player, "contract-arrived"));
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::expire, 100L, CHECK_TICKS);
    }

    // ── queries ──────────────────────────────────────────────────

    /** Contracts the player can take, and the ones they are working on first. */
    public List<Contract> available(UUID player) {
        return contracts.values().stream()
                .filter(contract -> contract.open() ? !contract.owner().equals(player) : player.equals(contract.taker()))
                .sorted(Comparator.comparing(Contract::open).thenComparing(Comparator.comparingInt(Contract::id).reversed()))
                .toList();
    }

    /** All contracts nobody has taken, the newest first. */
    public List<Contract> open() {
        return contracts.values().stream().filter(Contract::open)
                .sorted(Comparator.comparingInt(Contract::id).reversed()).toList();
    }

    public List<Contract> owned(UUID player) {
        return contracts.values().stream().filter(contract -> contract.owner().equals(player)).toList();
    }

    public List<Contract> taken(UUID player) {
        return contracts.values().stream().filter(contract -> player.equals(contract.taker())).toList();
    }

    public int mailCount(UUID player) {
        return mail.getOrDefault(player, List.of()).size();
    }

    public static Material material(Contract contract) {
        Material material = Material.matchMaterial(contract.item());
        return material == null ? Material.BARRIER : material;
    }

    /** The reward stack, or {@code null} if this server version cannot read it. */
    public @Nullable ItemStack reward(Contract contract) {
        return deserialize(contract.reward());
    }

    /** {@code <id> <item> <amount> <reward> <reward_amount> <owner> <taker>}; the reward shows its tooltip on hover. */
    public TagResolver tags(Contract contract) {
        ItemStack reward = reward(contract);
        return TagResolver.resolver(
                Placeholder.unparsed("id", Integer.toString(contract.id())),
                Placeholder.component("item", Component.translatable(material(contract))),
                Placeholder.unparsed("amount", Integer.toString(contract.amount())),
                Placeholder.component("reward", reward == null ? Component.text("?")
                        : reward.effectiveName().hoverEvent(reward.asHoverEvent())),
                Placeholder.unparsed("reward_amount", reward == null ? "?" : Integer.toString(reward.getAmount())),
                Placeholder.unparsed("owner", contract.ownerName()),
                Placeholder.unparsed("taker", contract.takerName() == null ? "—" : contract.takerName()));
    }

    // ── actions ──────────────────────────────────────────────────

    /** Creates a contract; the stack in the player's main hand becomes the reward. */
    public void create(Player player, Material item, int amount) {
        ContractsSettings settings = settings();
        ItemStack reward = player.getInventory().getItemInMainHand().clone();
        if (reward.isEmpty()) {
            messages.send(player, "contract-no-reward");
            return;
        }
        if (amount > settings.maxAmount()) {
            messages.send(player, "contract-amount", Placeholder.unparsed("max", Integer.toString(settings.maxAmount())));
            return;
        }
        if (owned(player.getUniqueId()).size() >= settings.maxOwn()) {
            messages.send(player, "contract-own-limit", Placeholder.unparsed("max", Integer.toString(settings.maxOwn())));
            return;
        }
        Location place = player.getLocation();
        Contract contract = new Contract(nextId, player.getUniqueId(), player.getName(), item.getKey().toString(), amount,
                serialize(reward), place.getWorld().getName(), place.getX(), place.getY(), place.getZ(),
                System.currentTimeMillis(), null, null, 0L);
        nextId++;
        player.getInventory().setItemInMainHand(ItemStack.empty());
        contracts.put(contract.id(), contract);
        persist(player);
        messages.send(player, "contract-created", tags(contract));
        for (Player other : plugin.getServer().getOnlinePlayers()) {
            if (!other.equals(player) && access.check(other) == null) {
                messages.send(other, "contract-new", tags(contract));
            }
        }
    }

    public void accept(Player player, int id) {
        Contract contract = contracts.get(id);
        UUID playerId = player.getUniqueId();
        if (contract == null || !contract.open() || contract.owner().equals(playerId)) {
            messages.send(player, "contract-unavailable");
            return;
        }
        if (taken(playerId).size() >= settings().maxTaken()) {
            messages.send(player, "contract-taken-limit",
                    Placeholder.unparsed("max", Integer.toString(settings().maxTaken())));
            return;
        }
        Contract taken = contract.takenBy(playerId, player.getName(), System.currentTimeMillis());
        contracts.put(id, taken);
        persist(null);
        messages.send(player, "contract-accepted", tags(taken),
                Placeholder.unparsed("hours", Long.toString(settings().deadlineMillis() / 3_600_000L)));
        notifyOwner(taken, "contract-taken");
        navigate(player, taken);
    }

    /** Leads the player to the place of a contract they took. */
    public void navigate(Player player, Contract contract) {
        route(ROUTE_PREFIX + contract.id()).ifPresent(route -> routes.start(player, route));
    }

    public void abandon(Player player, int id) {
        Contract contract = contracts.get(id);
        if (contract == null || !player.getUniqueId().equals(contract.taker())) {
            messages.send(player, "contract-unavailable");
            return;
        }
        contracts.put(id, contract.reopened());
        persist(null);
        routes.end(player, ROUTE_PREFIX + id);
        messages.send(player, "contract-abandoned", tags(contract));
        notifyOwner(contract, "contract-reopened");
    }

    /** Takes back an own contract nobody is working on. */
    public void cancel(Player player, int id) {
        Contract contract = contracts.get(id);
        if (contract == null || !contract.owner().equals(player.getUniqueId())) {
            messages.send(player, "contract-unavailable");
            return;
        }
        if (!contract.open()) {
            messages.send(player, "contract-busy", tags(contract));
            return;
        }
        contracts.remove(id);
        give(player, List.of(contract.reward()));
        persist(player);
        messages.send(player, "contract-cancelled", tags(contract));
    }

    /** Delivers the first taken contract whose place the player stands at. */
    public void deliverHere(Player player) {
        List<Contract> taken = taken(player.getUniqueId());
        if (taken.isEmpty()) {
            messages.send(player, "contract-none-taken");
            return;
        }
        deliver(player, taken.stream().filter(contract -> isAt(player, contract)).findFirst().orElse(taken.getFirst()).id());
    }

    public void deliver(Player player, int id) {
        Contract contract = contracts.get(id);
        if (contract == null || !player.getUniqueId().equals(contract.taker())) {
            messages.send(player, "contract-unavailable");
            return;
        }
        if (!isAt(player, contract)) {
            messages.send(player, "contract-too-far", tags(contract));
            return;
        }
        Material material = material(contract);
        int have = PlainItems.count(player, material);
        if (have < contract.amount()) {
            messages.send(player, "contract-not-enough", tags(contract), Placeholder.unparsed("have", Integer.toString(have)));
            return;
        }
        PlainItems.take(player, material, contract.amount());
        contracts.remove(id);
        List<String> goods = new ArrayList<>();
        int stackSize = Math.max(1, material.getMaxStackSize());
        for (int left = contract.amount(); left > 0; left -= stackSize) {
            goods.add(serialize(ItemStack.of(material, Math.min(left, stackSize))));
        }
        mail.computeIfAbsent(contract.owner(), owner -> new ArrayList<>()).addAll(goods);
        give(player, List.of(contract.reward()));
        persist(player);
        routes.end(player, ROUTE_PREFIX + id);
        messages.send(player, "contract-done", tags(contract));
        notifyOwner(contract, "contract-delivered");
        lumy.react(player, "contract");
    }

    /** Hands over waiting items, as many as fit. */
    public void collect(Player player) {
        List<String> waiting = mail.remove(player.getUniqueId());
        if (waiting == null || waiting.isEmpty()) {
            messages.send(player, "contract-mail-empty");
            return;
        }
        give(player, waiting);
        persist(player);
        int left = mailCount(player.getUniqueId());
        messages.send(player, left == 0 ? "contract-mail-collected" : "contract-mail-full",
                Placeholder.unparsed("count", Integer.toString(left)));
    }

    // ── internals ────────────────────────────────────────────────

    private boolean isAt(Player player, Contract contract) {
        double radius = settings().deliverRadius();
        Location at = player.getLocation();
        return at.getWorld().getName().equals(contract.world())
                && new RoutePoint(contract.x(), contract.y(), contract.z())
                .distanceSquared(at.getX(), at.getY(), at.getZ()) <= radius * radius;
    }

    private Optional<Route> route(String routeId) {
        if (!routeId.startsWith(ROUTE_PREFIX)) {
            return Optional.empty();
        }
        Contract contract;
        try {
            contract = contracts.get(Integer.parseInt(routeId.substring(ROUTE_PREFIX.length())));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        if (contract == null || contract.open()) {
            return Optional.empty();
        }
        return Optional.of(new Route(routeId, "NEXUS #" + contract.id(), contract.world(),
                List.of(new RoutePoint(contract.x(), contract.y(), contract.z())), true,
                contract.createdAt(), contract.ownerName(), contract.owner()));
    }

    /** Puts items into the inventory; what does not fit (or cannot be read) goes to the mailbox. */
    private void give(Player player, List<String> items) {
        for (String data : items) {
            ItemStack item = deserialize(data);
            List<String> rest = item == null ? List.of(data)
                    : player.getInventory().addItem(item).values().stream().map(ContractManager::serialize).toList();
            if (!rest.isEmpty()) {
                mail.computeIfAbsent(player.getUniqueId(), id -> new ArrayList<>()).addAll(rest);
            }
        }
    }

    /** Returns rewards of contracts nobody took and reopens those not delivered in time. */
    private void expire() {
        long now = System.currentTimeMillis();
        boolean changed = false;
        for (Contract contract : List.copyOf(contracts.values())) {
            if (contract.open() && now - contract.createdAt() > settings().expireMillis()) {
                contracts.remove(contract.id());
                mail.computeIfAbsent(contract.owner(), id -> new ArrayList<>()).add(contract.reward());
                notifyOwner(contract, "contract-expired");
                changed = true;
            } else if (!contract.open() && now - contract.takenAt() > settings().deadlineMillis()) {
                contracts.put(contract.id(), contract.reopened());
                Player taker = plugin.getServer().getPlayer(contract.taker());
                if (taker != null) {
                    routes.end(taker, ROUTE_PREFIX + contract.id());
                    messages.send(taker, "contract-late", tags(contract));
                }
                notifyOwner(contract, "contract-reopened");
                changed = true;
            }
        }
        if (changed) {
            persist(null);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            int waiting = mailCount(player.getUniqueId());
            if (player.isOnline() && waiting > 0) {
                messages.send(player, "contract-mail-waiting", Placeholder.unparsed("count", Integer.toString(waiting)));
            }
        }, JOIN_DELAY_TICKS);
    }

    private void notifyOwner(Contract contract, String message) {
        Player owner = plugin.getServer().getPlayer(contract.owner());
        if (owner != null) {
            messages.send(owner, message, tags(contract));
        }
    }

    /**
     * @param player whose inventory changed: saved together with the contracts, so that a crash
     *               neither loses nor duplicates the items
     */
    private void persist(@Nullable Player player) {
        mail.values().removeIf(List::isEmpty);
        storage.save(nextId, contracts.values(), mail);
        if (player != null) {
            player.saveData();
        }
    }

    private static String serialize(ItemStack item) {
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    private @Nullable ItemStack deserialize(String data) {
        try {
            return ItemStack.deserializeBytes(Base64.getDecoder().decode(data));
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Could not read a contract item; it stays in contracts.yml", e);
            return null;
        }
    }

    private ContractsSettings settings() {
        return config.settings().contracts();
    }
}
