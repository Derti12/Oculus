package derti.oculus.applications.bank;

import derti.oculus.Permissions;
import derti.oculus.applications.bank.BankStorage.Change;
import derti.oculus.applications.bank.BankStorage.Fine;
import derti.oculus.applications.bank.BankStorage.Invoice;
import derti.oculus.commands.PlayerTargets;
import derti.oculus.config.BankSettings;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.SoundSpec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Bank operations: every check (fine, permission, balance, room in the inventory) is made here, at
 * the moment of the operation, no matter which menu or command asked for it. Each operation tells
 * the player how it went and returns whether it succeeded.
 * <p>
 * Items and money are kept in step with {@code player.saveData()}: if the server process is killed,
 * the ore must not exist both in the inventory and on the account.
 */
public final class BankManager implements Listener {

    /** The other side of an operation; may be offline. */
    public record Party(String owner, String name, @Nullable Player online) {

        public static Party of(Player player) {
            return new Party(player.getUniqueId().toString(), player.getName(), player);
        }
    }

    private static final Set<Material> ACCEPTED = Set.of(Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE);
    private static final Material PAID_OUT = Material.DEEPSLATE_DIAMOND_ORE;
    private static final long NOTICE_DELAY_TICKS = 60L;
    private static final int UUID_LENGTH = 36;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final PlayerTargets targets;
    private final Logger logger;
    private @Nullable BankStorage storage;
    /** False until the old accounts are in: opening earlier would show everyone an empty balance. */
    private boolean open;

    public BankManager(JavaPlugin plugin, ConfigManager config, Messages messages, PlayerTargets targets) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.targets = targets;
        this.logger = plugin.getLogger();
    }

    // ── opening ──────────────────────────────────────────────────

    /** Opens the database and imports the old bank if needed. After a failure a reload tries again. */
    public void start() {
        if (open) {
            return;
        }
        try {
            if (storage == null) {
                Files.createDirectories(plugin.getDataPath());
                storage = BankStorage.open(plugin.getDataPath().resolve("bank.db"));
            }
            open = importOldBank(storage);
        } catch (IOException | SQLException | RuntimeException e) {
            logger.log(Level.SEVERE, "The bank stays closed: its database could not be prepared", e);
        }
        if (open) {
            plugin.getServer().getOnlinePlayers().forEach(this::joined);
        }
    }

    public void shutdown() {
        open = false;
        if (storage != null) {
            storage.close();
            storage = null;
        }
    }

    /** @return false when the bank must stay closed */
    private boolean importOldBank(BankStorage storage) throws IOException, SQLException {
        String configured = settings().importFile();
        if (storage.imported() != null || configured.isEmpty()) {
            return true;
        }
        Path file = plugin.getDataPath().toAbsolutePath().getParent().resolve(configured).normalize();
        if (!Files.isRegularFile(file)) {
            logger.info("Bank: no old database at " + file + ", nothing to import");
            return true;
        }
        for (Plugin other : plugin.getServer().getPluginManager().getPlugins()) {
            if (other != plugin && file.startsWith(other.getDataFolder().toPath().toAbsolutePath().normalize())) {
                logger.severe("The bank stays closed: the old bank plugin " + other.getName() + " is still installed. "
                        + "Remove its jar (keep its folder with the database) and restart the server.");
                return false;
            }
        }
        Path copy = plugin.getDataPath().resolve("old-bank").resolve("bank.db");
        Files.createDirectories(copy.getParent());
        for (String part : List.of("", "-wal", "-journal")) { // unfinished writes live next to the database
            Path from = file.resolveSibling(file.getFileName() + part);
            Path to = copy.resolveSibling(copy.getFileName() + part);
            Files.deleteIfExists(to);
            if (Files.exists(from)) {
                Files.copy(from, to, StandardCopyOption.COPY_ATTRIBUTES);
            }
        }
        Files.deleteIfExists(copy.resolveSibling(copy.getFileName() + "-shm"));
        OldBankReader.Data data;
        try {
            data = OldBankReader.read(copy, settings().importQueries());
        } catch (OldBankReader.UnclearException e) {
            logger.severe("The bank stays closed so that no account is lost: the old database " + file
                    + " was not understood.\n" + e.getMessage()
                    + "\nDescribe it with queries in config.yml, section bank.import, and run /oculus reload.");
            return false;
        }
        storage.importOld(withKnownPlayers(data), file.toString());
        long total = data.accounts().stream().mapToLong(OldBankReader.Account::balance).sum();
        logger.info("Bank: imported " + data.accounts().size() + " accounts with " + total + " AR, "
                + data.fines().size() + " unpaid fines, treasury " + data.treasury() + " AR from " + file
                + " (" + String.join("; ", data.notes()) + "). The old file was not changed.");
        return true;
    }

    /** Accounts kept by nick get the player's UUID, accounts kept by UUID get a nick. */
    private OldBankReader.Data withKnownPlayers(OldBankReader.Data data) {
        return new OldBankReader.Data(
                data.accounts().stream().map(account -> {
                    Party party = known(account.owner(), account.name());
                    return new OldBankReader.Account(party.owner(), party.name(), account.balance());
                }).toList(),
                data.fines().stream().map(fine -> {
                    Party party = known(fine.owner(), fine.name());
                    return new OldBankReader.Fine(party.owner(), party.name(), fine.amount(), fine.reason(), fine.issuer(),
                            fine.created());
                }).toList(),
                data.treasury(), data.notes());
    }

    private Party known(String owner, String name) {
        if (owner.equals(BankStorage.nameOwner(name))) {
            OfflinePlayer player = plugin.getServer().getOfflinePlayerIfCached(name);
            return player == null ? new Party(owner, name, null) : new Party(player.getUniqueId().toString(), name, null);
        }
        if (owner.equals(name)) {
            String known = plugin.getServer().getOfflinePlayer(UUID.fromString(owner)).getName();
            return new Party(owner, known == null ? name : known, null);
        }
        return new Party(owner, name, null);
    }

    public boolean isOpen() {
        return open && storage != null;
    }

    /** Tells the player when the bank is closed. */
    public boolean ready(CommandSender sender) {
        if (isOpen()) {
            return true;
        }
        messages.send(sender, sender.hasPermission(Permissions.BANK_ADMIN) ? "bank-closed-admin" : "bank-closed");
        return false;
    }

    /** Runs a bank action; a failed database is reported instead of breaking the menu. */
    public boolean attempt(CommandSender sender, BooleanSupplier action) {
        if (!ready(sender)) {
            return false;
        }
        try {
            return action.getAsBoolean();
        } catch (BankStorage.BankException e) {
            report(sender, e);
            return false;
        }
    }

    private void report(CommandSender sender, BankStorage.BankException e) {
        logger.log(Level.SEVERE, "Bank operation of " + sender.getName() + " failed and was rolled back", e);
        messages.send(sender, "bank-error");
    }

    // ── reading ──────────────────────────────────────────────────

    /** For menus, which open only through {@link #attempt}. */
    public BankStorage storage() {
        if (storage == null) {
            throw new IllegalStateException("the bank is closed");
        }
        return storage;
    }

    public long balance(Player player) {
        return storage().balance(owner(player));
    }

    public long treasury() {
        return storage().balance(BankStorage.TREASURY);
    }

    /** Sum of the player's unpaid fines. */
    public long owed(Player player) {
        return storage().fines(owner(player)).stream().mapToLong(Fine::amount).sum();
    }

    /** Fines and invoices waiting for the player, for the tile of the application. */
    public int waiting(Player player) {
        if (!open) {
            return 0;
        }
        String owner = owner(player);
        return storage().fines(owner).size()
                + (int) storage().invoices(owner).stream().filter(invoice -> invoice.payer().equals(owner)).count();
    }

    public static String owner(Player player) {
        return player.getUniqueId().toString();
    }

    /** Finds the player whose nick the sender typed, and tells them if there is none. */
    public Optional<Party> lookup(CommandSender sender, String name) {
        if (!ready(sender)) {
            return Optional.empty();
        }
        try {
            Optional<Party> found = find(name);
            if (found.isEmpty()) {
                messages.send(sender, "bank-unknown-player", Placeholder.unparsed("target", name));
            }
            return found;
        } catch (BankStorage.BankException e) {
            report(sender, e);
            return Optional.empty();
        }
    }

    /** Someone who has played here or has an account. */
    private Optional<Party> find(String name) {
        if (name.length() >= UUID_LENGTH) {
            return Optional.empty(); // PlayerTargets takes any UUID, even of nobody
        }
        Optional<Party> player = targets.resolve(name)
                .map(target -> new Party(target.uuid().toString(), target.name(), target.online()));
        return player.isPresent() ? player : storage().findByName(name)
                .map(account -> new Party(account.owner(), account.name(), null));
    }

    /** @return empty when it is not a whole number from 1 to {@code max} */
    public static OptionalLong parseAmount(String text, int max) {
        String digits = text.replaceAll("(?iu)\\s|ар$", "");
        if (!digits.matches("\\d{1,9}")) {
            return OptionalLong.empty();
        }
        long amount = Long.parseLong(digits);
        return amount >= 1 && amount <= max ? OptionalLong.of(amount) : OptionalLong.empty();
    }

    // ── ore ──────────────────────────────────────────────────────

    /** @param everything all plain diamond ore in the inventory instead of the main hand only */
    public boolean deposit(Player player, boolean everything) {
        PlayerInventory inventory = player.getInventory();
        Map<Integer, ItemStack> taken = new LinkedHashMap<>();
        for (int slot = 0; slot < inventory.getStorageContents().length; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if ((everything || slot == inventory.getHeldItemSlot()) && isMoney(stack)) {
                taken.put(slot, stack.clone());
            }
        }
        if (taken.isEmpty()) {
            messages.send(player, everything ? "bank-no-ore" : "bank-no-ore-hand");
            return false;
        }
        long amount = taken.values().stream().mapToLong(ItemStack::getAmount).sum();
        return deposit(player, amount, () -> taken.keySet().forEach(slot -> inventory.setItem(slot, null)), () -> taken.forEach(inventory::setItem));
    }

    /** One stack of the inventory. */
    public boolean depositSlot(Player player, int slot) {
        PlayerInventory inventory = player.getInventory();
        ItemStack stack = inventory.getItem(slot);
        if (!isMoney(stack)) {
            messages.send(player, "bank-no-ore");
            return false;
        }
        ItemStack copy = stack.clone();
        return deposit(player, copy.getAmount(), () -> inventory.setItem(slot, null), () -> inventory.setItem(slot, copy));
    }

    /** Whether ore hangs on the mouse of the player. */
    public boolean carries(Player player) {
        return isMoney(player.getItemOnCursor());
    }

    /** What hangs on the mouse. @param one only one of it, the rest goes back into the inventory */
    public boolean depositCarried(Player player, boolean one) {
        ItemStack copy = player.getItemOnCursor().clone();
        int amount = one ? 1 : copy.getAmount();
        return deposit(player, amount, () -> player.setItemOnCursor(copy.getAmount() == amount ? null : copy.asQuantity(copy.getAmount() - amount)),
                () -> player.setItemOnCursor(copy));
    }

    /** The ore is gone and saved before the money is there. */
    private boolean deposit(Player player, long amount, Runnable take, Runnable giveBack) {
        take.run();
        player.saveData();
        try {
            storage().apply(new Change(owner(player), player.getName(), amount, "deposit", ""));
        } catch (BankStorage.BankException e) {
            giveBack.run();
            player.saveData();
            throw e;
        }
        messages.send(player, "bank-deposited", amount("amount", amount), amount("balance", balance(player)));
        return true;
    }

    /** Renamed or otherwise changed ore is somebody's souvenir, not money. */
    public static boolean isMoney(@Nullable ItemStack stack) {
        return stack != null && ACCEPTED.contains(stack.getType()) && stack.isSimilar(ItemStack.of(stack.getType()));
    }

    public boolean withdraw(Player player, long amount) {
        if (fined(player) || !hasRoom(player, amount)) {
            return false;
        }
        if (!storage().apply(new Change(owner(player), player.getName(), -amount, "withdraw", ""))) {
            return tooPoor(player);
        }
        giveOre(player, amount);
        messages.send(player, "bank-withdrawn", amount("amount", amount), amount("balance", balance(player)));
        return true;
    }

    private boolean hasRoom(Player player, long amount) {
        ItemStack ore = ItemStack.of(PAID_OUT);
        long room = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            room += stack == null || stack.isEmpty() ? ore.getMaxStackSize()
                    : stack.isSimilar(ore) ? Math.max(0, ore.getMaxStackSize() - stack.getAmount()) : 0;
        }
        if (room < amount) {
            messages.send(player, "bank-no-room", amount("amount", amount), amount("room", room));
        }
        return room >= amount;
    }

    /** {@link #hasRoom} was checked in the same tick. */
    private void giveOre(Player player, long amount) {
        int stackSize = PAID_OUT.getMaxStackSize();
        for (long left = amount; left > 0; left -= stackSize) {
            player.getInventory().addItem(ItemStack.of(PAID_OUT, (int) Math.min(left, stackSize))).values()
                    .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
        }
        player.saveData();
    }

    // ── money ────────────────────────────────────────────────────

    public boolean transfer(Player player, Party to, long amount) {
        if (fined(player) || isSelf(player, to)) {
            return false;
        }
        if (!storage().apply(
                new Change(owner(player), player.getName(), -amount, "transfer-out", to.name()),
                new Change(to.owner(), to.name(), amount, "transfer-in", player.getName()))) {
            return tooPoor(player);
        }
        messages.send(player, "bank-sent", amount("amount", amount), name(to.name()), amount("balance", balance(player)));
        tell(to, settings().doneSound(), "bank-received", amount("amount", amount), name(player.getName()));
        return true;
    }

    public boolean donate(Player player, long amount) {
        if (fined(player)) {
            return false;
        }
        if (!storage().apply(
                new Change(owner(player), player.getName(), -amount, "donate", ""),
                new Change(BankStorage.TREASURY, BankStorage.TREASURY_NAME, amount, "donation", player.getName()))) {
            return tooPoor(player);
        }
        messages.send(player, "bank-donated", amount("amount", amount), amount("balance", balance(player)));
        return true;
    }

    /** How a payment for a service went; the one who asks for it says so in his own words. */
    public enum Payment { OK, POOR, FINED, CLOSED }

    public Payment afford(Player player, long amount) {
        if (amount <= 0) {
            return Payment.OK;
        }
        if (!isOpen()) {
            return Payment.CLOSED;
        }
        try {
            return owed(player) > 0 ? Payment.FINED : balance(player) < amount ? Payment.POOR : Payment.OK;
        } catch (BankStorage.BankException e) {
            logger.log(Level.SEVERE, "The account of " + player.getName() + " could not be read", e);
            return Payment.CLOSED;
        }
    }

    /** Pays from the account to the treasury. @param kind of the entry in the history; the treasury gets {@code kind-income} */
    public Payment pay(Player player, long amount, String kind, String to) {
        Payment payment = afford(player, amount);
        if (payment != Payment.OK || amount <= 0) {
            return payment;
        }
        try {
            return storage().apply(
                    new Change(owner(player), player.getName(), -amount, kind, to),
                    new Change(BankStorage.TREASURY, BankStorage.TREASURY_NAME, amount, kind + "-income", player.getName()))
                    ? Payment.OK : Payment.POOR;
        } catch (BankStorage.BankException e) {
            logger.log(Level.SEVERE, "A payment of " + player.getName() + " failed and was rolled back", e);
            return Payment.CLOSED;
        }
    }

    /** Of the account; nothing while the bank is closed. */
    public long funds(Player player) {
        if (!isOpen()) {
            return 0;
        }
        try {
            return balance(player);
        } catch (BankStorage.BankException e) {
            logger.log(Level.SEVERE, "The account of " + player.getName() + " could not be read", e);
            return 0;
        }
    }

    /** Pays from the treasury to the account. @return {@code POOR} when the treasury does not have so much */
    public Payment reward(Player player, long amount, String kind, String from) {
        if (amount <= 0) {
            return Payment.OK;
        }
        if (!isOpen()) {
            return Payment.CLOSED;
        }
        try {
            return storage().apply(
                    new Change(BankStorage.TREASURY, BankStorage.TREASURY_NAME, -amount, kind + "-out", player.getName()),
                    new Change(owner(player), player.getName(), amount, kind, from)) ? Payment.OK : Payment.POOR;
        } catch (BankStorage.BankException e) {
            logger.log(Level.SEVERE, "A payment to " + player.getName() + " failed and was rolled back", e);
            return Payment.CLOSED;
        }
    }

    // ── treasury ─────────────────────────────────────────────────

    /** Hands ore from the treasury to the admin. */
    public boolean issue(Player admin, long amount) {
        if (denied(admin, Permissions.BANK_ADMIN) || fined(admin) || !hasRoom(admin, amount)) {
            return false;
        }
        if (!storage().apply(new Change(BankStorage.TREASURY, BankStorage.TREASURY_NAME, -amount, "issue", admin.getName()))) {
            messages.send(admin, "bank-treasury-poor", amount("balance", treasury()));
            return false;
        }
        giveOre(admin, amount);
        logger.info("Treasury: " + admin.getName() + " took " + amount + " AR");
        messages.send(admin, "bank-issued", amount("amount", amount), amount("balance", treasury()));
        return true;
    }

    /** Pays from the treasury to somebody's account. */
    public boolean grant(Player admin, Party to, long amount) {
        if (denied(admin, Permissions.BANK_ADMIN) || fined(admin)) {
            return false;
        }
        if (!storage().apply(
                new Change(BankStorage.TREASURY, BankStorage.TREASURY_NAME, -amount, "grant-out", to.name() + " (" + admin.getName() + ")"),
                new Change(to.owner(), to.name(), amount, "grant-in", ""))) {
            messages.send(admin, "bank-treasury-poor", amount("balance", treasury()));
            return false;
        }
        logger.info("Treasury: " + admin.getName() + " paid " + amount + " AR to " + to.name());
        messages.send(admin, "bank-granted", amount("amount", amount), name(to.name()), amount("balance", treasury()));
        tell(to, settings().doneSound(), "bank-grant-received", amount("amount", amount));
        return true;
    }

    // ── fines ────────────────────────────────────────────────────

    public boolean fine(CommandSender issuer, Party target, long amount, String reason) {
        if (denied(issuer, Permissions.BANK_FINE)) {
            return false;
        }
        String shown = reason.isBlank() ? messages.raw("bank-fine-no-reason") : reason.strip();
        String author = issuer instanceof Player ? issuer.getName() : messages.raw("bank-fine-console");
        storage().addFine(target.owner(), target.name(), amount, shown, author);
        logger.info("Fine: " + issuer.getName() + " fined " + target.name() + " " + amount + " AR (" + shown + ")");
        messages.send(issuer, "bank-fine-issued", amount("amount", amount), name(target.name()), Placeholder.unparsed("reason", shown));
        tell(target, settings().fineSound(), "bank-fine-received", amount("amount", amount), Placeholder.unparsed("reason", shown),
                Placeholder.unparsed("issuer", author));
        return true;
    }

    /** Pays fines from the oldest on, as many as the balance allows. */
    public boolean payFines(Player player) {
        List<Fine> fines = storage().fines(owner(player));
        if (fines.isEmpty()) {
            messages.send(player, "bank-fine-none");
            return false;
        }
        long left = fines.stream().mapToLong(Fine::amount).sum();
        long paid = 0;
        for (Fine fine : fines) {
            if (storage().payFine(fine)) {
                paid += fine.amount();
            }
        }
        left -= paid;
        messages.send(player, paid == 0 ? "bank-fine-short" : left > 0 ? "bank-fine-part" : "bank-fine-paid",
                amount("paid", paid), amount("left", left), amount("balance", balance(player)));
        return paid > 0;
    }

    public boolean pardon(CommandSender admin, Party target) {
        return pardon(admin, target, storage().fines(target.owner()));
    }

    public boolean pardon(CommandSender admin, Party target, List<Fine> fines) {
        if (denied(admin, Permissions.BANK_FINE)) {
            return false;
        }
        fines.forEach(fine -> storage().pardon(fine.id()));
        messages.send(admin, fines.isEmpty() ? "bank-pardon-none" : "bank-pardoned", name(target.name()));
        if (!fines.isEmpty()) {
            logger.info("Fine: " + admin.getName() + " pardoned " + target.name());
            tell(target, settings().doneSound(), "bank-fine-pardoned");
        }
        return !fines.isEmpty();
    }

    /** Everything except deposits and paying the fine is off while a fine is unpaid. */
    private boolean fined(Player player) {
        long owed = owed(player);
        if (owed > 0) {
            messages.send(player, "bank-fined", amount("amount", owed));
        }
        return owed > 0;
    }

    // ── invoices ─────────────────────────────────────────────────

    public boolean sendInvoice(Player player, Party payer, long amount) {
        if (fined(player) || isSelf(player, payer)) {
            return false;
        }
        String owner = owner(player);
        if (storage().invoices(owner).stream().filter(invoice -> invoice.issuer().equals(owner)).count()
                >= settings().maxInvoices()) {
            messages.send(player, "bank-invoice-limit",
                    Placeholder.unparsed("max", Integer.toString(settings().maxInvoices())));
            return false;
        }
        int id = storage().addInvoice(owner, player.getName(), payer.owner(), payer.name(), amount);
        messages.send(player, "bank-invoice-sent", amount("amount", amount), name(payer.name()));
        tell(payer, settings().doneSound(), "bank-invoice-received", amount("amount", amount), name(player.getName()),
                button("pay", "bank-button-pay", "/bank pay " + id),
                button("decline", "bank-button-decline", "/bank decline " + id));
        return true;
    }

    public boolean payInvoice(Player player, int id) {
        Optional<Invoice> invoice = storage().invoice(id).filter(found -> found.payer().equals(owner(player)));
        if (invoice.isEmpty()) {
            messages.send(player, "bank-invoice-gone");
            return false;
        }
        if (fined(player)) {
            return false;
        }
        if (!storage().payInvoice(invoice.get())) {
            return tooPoor(player);
        }
        messages.send(player, "bank-invoice-paid", amount("amount", invoice.get().amount()),
                name(invoice.get().issuerName()), amount("balance", balance(player)));
        tell(online(invoice.get().issuer(), invoice.get().issuerName()), settings().doneSound(), "bank-invoice-income",
                amount("amount", invoice.get().amount()), name(player.getName()));
        return true;
    }

    /** The payer declines, the sender takes back. */
    public boolean closeInvoice(Player player, int id) {
        String owner = owner(player);
        Optional<Invoice> invoice = storage().invoice(id)
                .filter(found -> found.payer().equals(owner) || found.issuer().equals(owner));
        if (invoice.isEmpty() || !storage().closeInvoice(id)) {
            messages.send(player, "bank-invoice-gone");
            return false;
        }
        boolean own = invoice.get().issuer().equals(owner);
        messages.send(player, own ? "bank-invoice-recalled" : "bank-invoice-declined",
                amount("amount", invoice.get().amount()));
        if (!own) {
            tell(online(invoice.get().issuer(), invoice.get().issuerName()), null, "bank-invoice-refused",
                    amount("amount", invoice.get().amount()), name(player.getName()));
        }
        return true;
    }

    // ── joining ──────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (open) {
            joined(event.getPlayer());
        }
    }

    private void joined(Player player) {
        try {
            storage().joined(owner(player), player.getName());
        } catch (BankStorage.BankException e) {
            logger.log(Level.SEVERE, "The account of " + player.getName() + " could not be updated", e);
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && open) {
                attempt(player, () -> remind(player));
            }
        }, NOTICE_DELAY_TICKS);
    }

    private boolean remind(Player player) {
        long owed = owed(player);
        if (owed > 0) {
            messages.send(player, "bank-fine-reminder", amount("amount", owed));
            play(player, settings().fineSound());
        }
        String owner = owner(player);
        List<Invoice> invoices = storage().invoices(owner).stream().filter(invoice -> invoice.payer().equals(owner)).toList();
        if (!invoices.isEmpty()) {
            messages.send(player, "bank-invoice-reminder", Placeholder.unparsed("count", Integer.toString(invoices.size())));
        }
        return true;
    }

    // ── helpers ──────────────────────────────────────────────────

    private boolean tooPoor(Player player) {
        messages.send(player, "bank-poor", amount("balance", balance(player)));
        return false;
    }

    private boolean isSelf(Player player, Party other) {
        if (other.owner().equals(owner(player))) {
            messages.send(player, "bank-self");
            return true;
        }
        return false;
    }

    private boolean denied(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) {
            return false;
        }
        messages.send(sender, "no-permission");
        return true;
    }

    private Party online(String owner, String name) {
        return new Party(owner, name, owner.length() == UUID_LENGTH ? plugin.getServer().getPlayer(UUID.fromString(owner)) : null);
    }

    private void tell(Party party, @Nullable SoundSpec sound, String key, TagResolver... tags) {
        if (party.online() != null) {
            messages.send(party.online(), key, tags);
            play(party.online(), sound);
        }
    }

    private static void play(Player player, @Nullable SoundSpec sound) {
        if (sound != null) {
            sound.play(player);
        }
    }

    private TagResolver button(String tag, String labelKey, String command) {
        Component label = messages.component(labelKey).clickEvent(ClickEvent.runCommand(command));
        return Placeholder.component(tag, label);
    }

    private static TagResolver name(String name) {
        return Placeholder.unparsed("player", name);
    }

    public static TagResolver amount(String tag, long amount) {
        return Placeholder.unparsed(tag, format(amount));
    }

    /** {@code 12 480 АР} */
    public static String format(long amount) {
        return String.format(Locale.ROOT, "%,d", amount).replace(',', ' ') + " АР";
    }

    private BankSettings settings() {
        return config.settings().bank();
    }
}
