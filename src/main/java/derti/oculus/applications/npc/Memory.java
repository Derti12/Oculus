package derti.oculus.applications.npc;

import derti.oculus.applications.bank.BankManager;
import derti.oculus.applications.npc.Terms.Condition;
import derti.oculus.applications.npc.Terms.Goods;
import derti.oculus.implant.ImplantManager;
import derti.oculus.storage.PlayerStorage;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/** What the NPCs of admins know about players, and what they exchange with them; see {@link Terms}. */
final class Memory {

    private static final String MET = "met:";
    private static final String MARK = "mark:";
    private static final String CHOSEN = "chosen:";
    private static final int SLOTS = 36;

    private final PlayerStorage storage;
    private final ImplantManager implants;
    private final BankManager bank;
    private final Predicate<Player> overgrown;

    Memory(PlayerStorage storage, ImplantManager implants, BankManager bank, Predicate<Player> overgrown) {
        this.overgrown = overgrown;
        this.storage = storage;
        this.implants = implants;
        this.bank = bank;
    }

    private Map<String, Long> of(Player player) {
        return storage.profile(player.getUniqueId()).npcMemory();
    }

    boolean met(Player player, String npc) {
        return of(player).containsKey(MET + npc);
    }

    boolean marked(Player player, String mark) {
        return of(player).containsKey(MARK + mark);
    }

    void mark(Player player, String mark) {
        storage.updateProfile(player.getUniqueId(), profile -> profile.npcMemory().put(MARK + mark, System.currentTimeMillis()));
    }

    void unmark(Player player, String mark) {
        if (marked(player, mark)) {
            storage.updateProfile(player.getUniqueId(), profile -> profile.npcMemory().remove(MARK + mark));
        }
    }

    /** From now on they know each other. */
    void meet(Player player, String npc) {
        if (!met(player, npc)) {
            storage.updateProfile(player.getUniqueId(), profile -> profile.npcMemory().put(MET + npc, System.currentTimeMillis()));
        }
    }

    /** @param met whether he had talked to this NPC before this conversation */
    boolean holds(List<Condition> when, Player player, boolean met) {
        return when.isEmpty() || Terms.hold(when, facts(player, met));
    }

    /** Whether the player can choose it now. */
    boolean open(Terms terms, Player player, boolean met) {
        return terms.again(of(player).get(CHOSEN + terms.key()), System.currentTimeMillis()) && holds(terms.when(), player, met);
    }

    private Terms.Facts facts(Player player, boolean met) {
        return new Terms.Facts() {
            @Override
            public boolean met() {
                return met;
            }

            @Override
            public boolean talked(String npc) {
                return Memory.this.met(player, npc);
            }

            @Override
            public boolean marked(String mark) {
                return Memory.this.marked(player, mark);
            }

            @Override
            public int items(String item) {
                ItemStack wanted = item(item);
                return wanted == null ? 0 : count(player.getInventory().getStorageContents(), wanted);
            }

            @Override
            public long money() {
                return bank.funds(player);
            }

            @Override
            public boolean implant() {
                return implants.hasImplant(player.getUniqueId());
            }

            @Override
            public boolean overgrown() {
                return overgrown.test(player);
            }
        };
    }

    /** The answer was chosen and everything was exchanged. */
    void remember(Player player, Terms terms) {
        if (terms.every() == 0 && terms.mark().isEmpty() && terms.forget().isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        storage.updateProfile(player.getUniqueId(), profile -> {
            if (terms.every() != 0) {
                profile.npcMemory().put(CHOSEN + terms.key(), now);
            }
            if (!terms.forget().isEmpty()) {
                profile.npcMemory().remove(MARK + terms.forget());
            }
            if (!terms.mark().isEmpty()) {
                profile.npcMemory().put(MARK + terms.mark(), now);
            }
        });
    }

    /** As if the player had never talked to this NPC, with everything that others know from there. */
    void forget(UUID player, String npc, NpcCard card) {
        storage.updateProfile(player, profile -> {
            Map<String, Long> memory = profile.npcMemory();
            memory.remove(MET + npc);
            card.topics().values().stream().flatMap(topic -> topic.answers().stream()).map(NpcCard.Answer::terms).forEach(terms -> {
                memory.remove(CHOSEN + terms.key());
                memory.remove(MARK + terms.mark());
            });
        });
    }

    // ── exchange ─────────────────────────────────────────────────

    /**
     * Everything at once or nothing.
     *
     * @param name of the NPC, for the history of the bank
     * @return id of the words he refuses with; {@code null}: done
     */
    @Nullable String trade(Player player, Terms terms, String name) {
        return trade(player, terms, name, true);
    }

    /** @return what {@link #trade} would say now; nothing is exchanged */
    @Nullable String problem(Player player, Terms terms) {
        return trade(player, terms, "", false);
    }

    private @Nullable String trade(Player player, Terms terms, String name, boolean really) {
        if (!terms.trades()) {
            return null;
        }
        // On a copy first: what does not fit must not be taken or lost.
        Inventory after = Bukkit.createInventory(null, SLOTS);
        ItemStack[] now = player.getInventory().getStorageContents();
        for (int i = 0; i < now.length && i < SLOTS; i++) {
            after.setItem(i, now[i] == null ? null : now[i].clone());
        }
        Goods takes = terms.takes();
        Goods gives = terms.gives();
        if (!takes.item().isEmpty()) {
            ItemStack wanted = item(takes.item());
            if (wanted == null || count(after.getContents(), wanted) < takes.amount()) {
                return "deal-item";
            }
            take(after, wanted, takes.amount());
        }
        if (!gives.item().isEmpty()) {
            ItemStack given = item(gives.item());
            if (given == null) {
                return "deal-empty";
            }
            for (int left = gives.amount(); left > 0; left -= given.getMaxStackSize()) {
                if (!after.addItem(given.asQuantity(Math.min(left, given.getMaxStackSize()))).isEmpty()) {
                    return "deal-full";
                }
            }
        }
        int price = takes.money() - gives.money();
        if (takes.money() > 0 && bank.afford(player, takes.money()) == BankManager.Payment.POOR) {
            return "deal-money"; // he must have all of it, also when he gets a part back
        }
        BankManager.Payment payment = !really ? bank.afford(player, price) : price >= 0 ? bank.pay(player, price, "npc", name) : bank.reward(player, -price, "reward", name);
        if (payment != BankManager.Payment.OK) {
            return payment == BankManager.Payment.FINED ? "fined" : payment == BankManager.Payment.CLOSED ? "no-bank" : price > 0 ? "deal-money" : "deal-empty";
        }
        if (!really) {
            return null;
        }
        if (!takes.item().isEmpty() || !gives.item().isEmpty()) {
            player.getInventory().setStorageContents(after.getContents());
        }
        player.saveData(); // together with the money
        return null;
    }

    static int count(@Nullable ItemStack[] contents, ItemStack wanted) {
        int count = 0;
        for (ItemStack each : contents) {
            count += each != null && each.isSimilar(wanted) ? each.getAmount() : 0;
        }
        return count;
    }

    static void take(Inventory from, ItemStack wanted, int amount) {
        int left = amount;
        for (int i = 0; i < SLOTS && left > 0; i++) {
            ItemStack each = from.getItem(i);
            if (each != null && each.isSimilar(wanted)) {
                int taken = Math.min(left, each.getAmount());
                left -= taken;
                from.setItem(i, taken == each.getAmount() ? null : each.asQuantity(each.getAmount() - taken));
            }
        }
    }

    // ── items as text ────────────────────────────────────────────

    /** @return empty when there is too much in it */
    static @Nullable String copy(ItemStack item) {
        String copy = Base64.getEncoder().encodeToString(item.asOne().serializeAsBytes());
        return copy.length() > Held.ITEM_LENGTH ? null : copy;
    }

    /** @return {@code null} when it is from a newer version of the game or was written by hand */
    static @Nullable ItemStack item(String copy) {
        try {
            ItemStack item = copy.isEmpty() ? null : ItemStack.deserializeBytes(Base64.getDecoder().decode(copy));
            return item == null || item.isEmpty() ? null : item;
        } catch (RuntimeException broken) {
            return null;
        }
    }

    /** Each client reads the name of the item in its own language. */
    static Component name(String copy, int amount) {
        ItemStack item = item(copy);
        Component name = item == null ? Component.text("неизвестный предмет", NamedTextColor.RED) : item.effectiveName();
        return amount == 1 ? name : name.append(Component.text(" ×" + amount));
    }

    static Component name(Goods goods) {
        Component money = Component.text(BankManager.format(goods.money()));
        return goods.item().isEmpty() ? money : goods.money() == 0 ? name(goods.item(), goods.amount())
                : name(goods.item(), goods.amount()).append(Component.text(" + ")).append(money);
    }
}
