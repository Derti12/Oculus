package derti.oculus.applications.npc;

import derti.oculus.api.ActionResult;
import derti.oculus.applications.bank.BankManager;
import derti.oculus.applications.core.FirmwareManager;
import derti.oculus.applications.mycelium.MyceliumManager;
import derti.oculus.applications.virus.VirusManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.CoreSettings;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.applications.CatalogMenu;
import derti.oculus.implant.ImplantManager;
import derti.oculus.storage.PlayerProfile;
import derti.oculus.storage.PlayerStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/** What a mechanic can do with an implant and what he remembers of a player. All mechanics share one memory. */
public final class Workshop {

    /** Coming back sooner than this is still the same visit. */
    private static final long SAME_VISIT = 10 * 60_000L;
    private static final long DAY = 24 * 60 * 60_000L;
    private static final int LONG_AGO_DAYS = 7;

    private static final String VISITS = "visits";
    private static final String CURES = "cures";
    private static final String DOUBTS = "doubts";

    private final ConfigManager config;
    private final PlayerStorage storage;
    private final ImplantManager implants;
    private final VirusManager virus;
    private final FirmwareManager firmware;
    private final BankManager bank;
    private final MyceliumManager mycelium;
    private final GuiManager gui;
    private final Memory memory;
    private final Radio radio = new Radio();
    private Consumer<Player> onUpgrade = player -> { };
    private Consumer<Player> onRemoval = player -> { };

    public Workshop(ConfigManager config, PlayerStorage storage, ImplantManager implants, VirusManager virus,
                    FirmwareManager firmware, BankManager bank, MyceliumManager mycelium, GuiManager gui) {
        this.config = config;
        this.storage = storage;
        this.implants = implants;
        this.virus = virus;
        this.firmware = firmware;
        this.bank = bank;
        this.mycelium = mycelium;
        this.gui = gui;
        memory = new Memory(storage, implants, bank, this::scorns);
    }

    /** Lets somebody else comment on new firmware. */
    public void onUpgrade(Consumer<Player> listener) {
        onUpgrade = listener;
    }

    /** That of the NPCs with a dialogue of an admin. */
    Memory memory() {
        return memory;
    }

    // ── Amélie ───────────────────────────────────────────────────

    /** What he says when somebody asks about her: he has been there since she waited for him. */
    String aboutAmelie(Player player) {
        return memory.marked(player, Amelie.GLAD) && !scorns(player) ? "about-amelie-after" : "about-amelie";
    }

    /** He has heard that she would like him to come. */
    void promise(Player player) {
        memory.mark(player, Amelie.COMES);
    }

    /** What her box picks up after an answer. */
    List<Radio.Word> overhear(Player player) {
        return radio.after(player.getUniqueId(), settings().radio(), System.currentTimeMillis(), ThreadLocalRandom.current());
    }

    // ── an implant is taken out ──────────────────────────────────

    /** Whoever must know that somebody has no implant any more. */
    public void onRemoval(Consumer<Player> listener) {
        onRemoval = listener;
    }

    /** Things in the bag of the player that are taken instead of money, as many as are wanted. */
    List<NpcSettings.Find> finds(Player player) {
        return settings().removal().finds().stream()
                .filter(each -> Memory.count(player.getInventory().getStorageContents(), new ItemStack(each.item())) >= each.amount()).toList();
    }

    /** The same as {@link #hinders}, whatever they pay with. */
    @Nullable String idle(Player player) {
        return !settings().removal().enabled() ? "removal-closed" : !implants.hasImplant(player.getUniqueId()) ? "removal-none" : null;
    }

    /** Why it cannot be done now, as an id of what he says; {@code null}: it can. @param find instead of money */
    @Nullable String hinders(Player player, NpcSettings.@Nullable Find find) {
        String idle = idle(player);
        if (idle != null) {
            return idle;
        }
        if (find != null) {
            return finds(player).contains(find) ? null : "removal-poor";
        }
        return unpaid(afford(player, settings().removal().price()));
    }

    private static @Nullable String unpaid(BankManager.Payment payment) {
        return payment == BankManager.Payment.OK ? null : payment == BankManager.Payment.POOR ? "removal-poor" : "removal-closed";
    }

    /** It is paid for and out, or nothing of both. @param name of the one who does it @return as {@link #hinders} */
    @Nullable String remove(Player player, NpcSettings.@Nullable Find find, String name) {
        String problem = hinders(player, find);
        if (problem == null && find == null) {
            problem = unpaid(bank.pay(player, settings().removal().price(), "npc", name));
        }
        if (problem != null) {
            return problem;
        }
        if (find != null) {
            Memory.take(player.getInventory(), new ItemStack(find.item()), find.amount());
        }
        implants.remove(player.getUniqueId());
        virus.clear(player.getUniqueId());
        memory.mark(player, Broker.FREED);
        memory.mark(player, Broker.SCAR);
        player.saveData(); // together with the money
        onRemoval.accept(player);
        return null;
    }

    // ── what he offers ───────────────────────────────────────────

    /** Questions that are not among the first answers, by the one that leads to them; the last one leads back. */
    static final Map<String, List<String>> ASIDE = Map.of("talk", List.of("who", "harm", "people", "back"),
            "people", List.of("gerbi", "merchant", "amelie", "back"));

    /** Whether it is only a question, and nothing is done. */
    static boolean asks(String option) {
        return option.equals("amelie-news") || ASIDE.values().stream().anyMatch(options -> options.contains(option));
    }

    /** Answers that make sense for this player now; at most five, the last one ends the conversation. */
    List<String> options(Player player) {
        UUID id = player.getUniqueId();
        List<String> options = new ArrayList<>(List.of("talk", "diagnose"));
        if (memory.marked(player, Amelie.ASKS) && !memory.marked(player, Amelie.COMES)) {
            options.addFirst("amelie-news");
        }
        if (!implants.hasImplant(id)) {
            options.add("install");
        } else if (!implants.isActivationPending(id)) {
            if (sick(id)) {
                // Whether it is only a virus he knows when he has looked.
                if (settings().cure() && !mycelium.fights(id)) {
                    options.add("cure");
                }
            } else if (settings().upgrade() && firmware.sold()) {
                options.add("upgrade");
            }
        }
        options.add("bye");
        return options;
    }

    private boolean sick(UUID id) {
        return config.settings().virus().enabled() && virus.infected(id);
    }

    /** The colors the player has chosen for everything of Oculus. */
    ThemeSpec theme(Player player) {
        return config.settings().core().theme(storage.profile(player.getUniqueId()).theme());
    }

    boolean hasImplant(Player player) {
        return implants.hasImplant(player.getUniqueId());
    }

    /** Whether something in this body would kill an implant. */
    boolean overgrown(Player player) {
        return mycelium.settled(player.getUniqueId());
    }

    // ── the mycelium ─────────────────────────────────────────────

    /** Whether he despises the player: they are more mushroom than human to him. */
    boolean scorns(Player player) {
        return overgrown(player) && mycelium.percent(player.getUniqueId()) >= settings().purge().disdain();
    }

    /** Whether there is more of it than he can cut out. */
    boolean late(Player player) {
        return mycelium.percent(player.getUniqueId()) > settings().purge().until();
    }

    /** @return id of what he says about it; {@code purged} when it is gone and paid for */
    String purge(Player player) {
        if (late(player)) {
            return "purge-late";
        }
        if (!mycelium.carries(player.getUniqueId())) {
            return "healthy";
        }
        BankManager.Payment payment = bank.pay(player, settings().purge().price(), "mechanic", settings().name());
        if (payment != BankManager.Payment.OK) {
            return refusal(payment);
        }
        if (mycelium.fights(player.getUniqueId())) { // that is what the implant is sick of
            virus.cure(player.getUniqueId());
        }
        mycelium.clear(player.getUniqueId());
        return "purged";
    }

    /** What he sees when he looks at the temple of the player. */
    CheckupScene.Finding examine(Player player) {
        UUID id = player.getUniqueId();
        boolean works = implants.hasImplant(id) && !implants.isActivationPending(id);
        if (mycelium.quiet(id)) {
            return CheckupScene.Finding.CALM;
        }
        if (works && mycelium.fights(id)) {
            return CheckupScene.Finding.FIGHT;
        }
        if (works && sick(id)) {
            return CheckupScene.Finding.VIRUS;
        }
        if (!mycelium.carries(id)) {
            return implants.hasImplant(id) ? CheckupScene.Finding.IMPLANT : CheckupScene.Finding.CLEAN;
        }
        return settings().purge().enabled() && !late(player) ? CheckupScene.Finding.EARLY : CheckupScene.Finding.LATE;
    }

    /** What can be done about the mycelium of the player, the last one is nothing; empty when there is none. */
    List<String> treatments(Player player) {
        UUID id = player.getUniqueId();
        List<String> ways = new ArrayList<>();
        if (!mycelium.carries(id)) {
            return ways;
        }
        if (settings().purge().enabled() && !late(player)) {
            ways.add("cut");
        }
        if (settings().tincture().enabled() && !mycelium.quiet(id)) {
            ways.add("dose");
        }
        ways.add("leave-it");
        return ways;
    }

    /** Whether a tincture keeps the mycelium of the player quiet, so nobody feels it. */
    boolean silenced(Player player) {
        return mycelium.silenced(player.getUniqueId());
    }

    org.bukkit.inventory.ItemStack mushroom() {
        return mycelium.items().mushroom();
    }

    /** Paid and in the bag of the player, or nothing of both. @return id of what he says about it */
    String sellTincture(Player player) {
        org.bukkit.inventory.ItemStack tincture = mycelium.items().tincture();
        org.bukkit.inventory.PlayerInventory bag = player.getInventory();
        boolean room = java.util.Arrays.stream(bag.getStorageContents())
                .anyMatch(each -> each == null || each.isEmpty() || each.isSimilar(tincture) && each.getAmount() < each.getMaxStackSize());
        if (!room) {
            return "deal-full";
        }
        BankManager.Payment payment = bank.pay(player, settings().tincture().price(), "mechanic", settings().name());
        if (payment != BankManager.Payment.OK) {
            return refusal(payment);
        }
        bag.addItem(tincture);
        player.saveData(); // together with the money
        return "tincture-sold";
    }

    /** One of the ways to say it: the id itself, or with -2, -3 and so on. */
    String variant(String id) {
        int count = 1;
        while (settings().speech().containsKey(id + "-" + (count + 1))) {
            count++;
        }
        int picked = ThreadLocalRandom.current().nextInt(count) + 1;
        return picked == 1 ? id : id + "-" + picked;
    }

    boolean install(Player player) {
        boolean done = implants.install(player.getUniqueId());
        if (done) {
            memory.unmark(player, Broker.SCAR); // where the cut was there is his plate now
        }
        return done;
    }

    /** Whether one can still see that an implant was cut out of the player. */
    boolean scarred(Player player) {
        return memory.marked(player, Broker.SCAR) && !implants.hasImplant(player.getUniqueId());
    }

    /** Whether the mechanic sees it just now. */
    boolean notices() {
        return ThreadLocalRandom.current().nextInt(100) < settings().removal().notice();
    }

    /** Whether something that another plugin asks for can be done now; {@code SUCCESS} if so. */
    ActionResult check(Player player, String action) {
        UUID id = player.getUniqueId();
        boolean works = implants.hasImplant(id) && !implants.isActivationPending(id);
        return switch (action) {
            case Catalog.IMPLANT -> implants.hasImplant(id) ? ActionResult.CANCELLED : ActionResult.SUCCESS;
            case Catalog.CURE -> !settings().cure() ? ActionResult.FAILED
                    : !works || !sick(id) ? ActionResult.CANCELLED
                    : afford(player) == BankManager.Payment.OK ? ActionResult.SUCCESS : ActionResult.FAILED;
            case Catalog.UPGRADE -> !settings().upgrade() || !firmware.sold() || !works ? ActionResult.FAILED
                    : firmware.level(id) >= firmware.max() ? ActionResult.CANCELLED
                    : canUpgrade(player) ? ActionResult.SUCCESS : ActionResult.FAILED;
            case Catalog.REMOVE -> !settings().removal().enabled() ? ActionResult.FAILED : !implants.hasImplant(id) ? ActionResult.CANCELLED
                    : hinders(player, null) == null ? ActionResult.SUCCESS : ActionResult.FAILED;
            default -> ActionResult.FAILED;
        };
    }

    /** Whether the player could pay for the cure now. */
    BankManager.Payment afford(Player player) {
        return afford(player, settings().curePrice());
    }

    BankManager.Payment afford(Player player, int price) {
        return bank.afford(player, price);
    }

    /** @return id of what he says about it; {@code cured} when the virus is gone and paid for */
    String cure(Player player) {
        if (!virus.infected(player.getUniqueId())) {
            return "healthy";
        }
        BankManager.Payment payment = bank.pay(player, settings().curePrice(), "mechanic", settings().name());
        if (payment != BankManager.Payment.OK) {
            return refusal(payment);
        }
        virus.cure(player.getUniqueId());
        count(player, CURES);
        return "cured";
    }

    static String refusal(BankManager.Payment payment) {
        return switch (payment) {
            case POOR -> "poor";
            case FINED -> "fined";
            default -> "no-bank";
        };
    }

    // ── the catalogue ────────────────────────────────────────────

    /** Firmware above the first one, and themes that cost something. */
    List<Offer> goods(Player player) {
        CoreSettings core = config.settings().core();
        PlayerProfile profile = storage.profile(player.getUniqueId());
        int level = firmware.level(player.getUniqueId());
        List<Offer> goods = new ArrayList<>();
        for (int i = 2; i <= firmware.max(); i++) {
            CoreSettings.Firmware each = core.level(i);
            TextColor color = Text.parse(each.name()).color();
            goods.add(new Offer(Offer.Kind.FIRMWARE, "", i, plain(each.name()), each.features().stream().map(Workshop::plain).toList(),
                    each.price(), i <= level ? Offer.State.IN_USE : i == level + 1 ? Offer.State.FOR_SALE : Offer.State.LATER,
                    Material.NETHERITE_SCRAP, "oculus:shop/firmware", 0, color == null ? 0xFFFFFF : color.value()));
        }
        for (ThemeSpec theme : core.themes().values()) {
            if (theme.price() > 0) {
                Offer.State state = level < theme.firmware() ? Offer.State.LATER : !profile.owns(theme) ? Offer.State.FOR_SALE
                        : theme.equals(theme(player)) ? Offer.State.IN_USE : Offer.State.OWNED;
                goods.add(new Offer(Offer.Kind.DESIGN, theme.id(), theme.firmware(), theme.name(), theme.about(), theme.price(), state,
                        theme.icon(), theme.model() != null ? theme.model().asString() : theme.icon().key().asString(), theme.background(),
                        theme.primary().value()));
            }
        }
        return goods;
    }

    CatalogMenu catalogue(Player player, Consumer<Offer> taken, Runnable closed) {
        CatalogMenu menu = new CatalogMenu(gui, player, () -> goods(player), () -> bank.balance(player), taken, closed);
        menu.render(player);
        return menu;
    }

    /** It is paid for, and installed at once. */
    BankManager.Payment buy(Player player, Offer goods) {
        UUID id = player.getUniqueId();
        BankManager.Payment payment = bank.pay(player, goods.price(), goods.kind() == Offer.Kind.FIRMWARE ? "firmware" : "design", settings().name());
        if (payment == BankManager.Payment.OK) {
            if (goods.kind() == Offer.Kind.FIRMWARE) {
                firmware.setLevel(id, goods.level());
                onUpgrade.accept(player);
            } else {
                storage.updateProfile(id, profile -> profile.designs().add(goods.id()));
                wear(player, goods);
            }
        }
        return payment;
    }

    void wear(Player player, Offer design) {
        storage.updateProfile(player.getUniqueId(), profile -> profile.theme(design.id()));
    }

    boolean canUpgrade(Player player) {
        return afford(player, next(player).price()) == BankManager.Payment.OK;
    }

    /** The next firmware, without the catalogue. */
    boolean upgrade(Player player) {
        return goods(player).stream().filter(each -> each.kind() == Offer.Kind.FIRMWARE && each.state() == Offer.State.FOR_SALE)
                .findFirst().map(each -> buy(player, each) == BankManager.Payment.OK).orElse(false);
    }

    private CoreSettings.Firmware next(Player player) {
        return config.settings().core().level(firmware.level(player.getUniqueId()) + 1);
    }

    String firmware(Player player) {
        return plain(config.settings().core().level(firmware.level(player.getUniqueId())).name());
    }

    private static String plain(String miniMessage) {
        return PlainTextComponentSerializer.plainText().serialize(Text.parse(miniMessage));
    }

    // ── memory ───────────────────────────────────────────────────

    /** @param id   of his first words
     * @param days since the last visit
     */
    record Greeting(String id, long days) {
    }

    /** Remembers the visit. */
    Greeting greet(Player player) {
        PlayerProfile profile = storage.profile(player.getUniqueId());
        long now = System.currentTimeMillis();
        long away = now - profile.npcSeenAt();
        int visits = profile.npcCount(VISITS);
        boolean same = visits > 0 && away < SAME_VISIT;
        storage.updateProfile(player.getUniqueId(), changed -> {
            changed.npcSeenAt(now);
            if (!same) {
                changed.npcCount(VISITS, visits + 1);
            }
        });
        UUID id = player.getUniqueId();
        if (!implants.isActivationPending(id) && sick(id) && mycelium.fights(id)) {
            return new Greeting("greeting-glitch", 0);
        }
        if (!same && visits > 0 && !implants.hasImplant(id) && memory.marked(player, Broker.FREED) && !scorns(player)) {
            return new Greeting("greeting-removed", 0);
        }
        long days = visits == 0 ? 0 : away / DAY;
        return new Greeting(greeting(implants.hasImplant(id), !implants.isActivationPending(id) && sick(id), same, visits, days,
                profile.npcCount(CURES) > 0 && ThreadLocalRandom.current().nextInt(3) == 0), days);
    }

    /** @param visits before this one */
    static String greeting(boolean implant, boolean sick, boolean same, int visits, long days, boolean patient) {
        if (implant && sick) {
            return "greeting-infected";
        }
        if (same) {
            return "greeting-back";
        }
        if (!implant) {
            return visits == 0 ? "greeting" : "greeting-undecided";
        }
        if (visits == 0) {
            return "greeting-known";
        }
        return days >= LONG_AGO_DAYS ? "greeting-long" : patient ? "greeting-patient" : "greeting-again";
    }

    /** How often the player has asked whether implants are harmful. */
    int doubts(Player player) {
        return storage.profile(player.getUniqueId()).npcCount(DOUBTS);
    }

    /** One more time. @return id of the answer: the longer they ask, the more he says */
    String doubt(Player player) {
        return harm(count(player, DOUBTS), settings());
    }

    static String harm(int asked, NpcSettings settings) {
        int stage = 1;
        while (stage < asked && settings.speech().containsKey("harm-" + (stage + 1))) {
            stage++;
        }
        return stage == 1 ? "harm" : "harm-" + stage;
    }

    private int count(Player player, String what) {
        int count = storage.profile(player.getUniqueId()).npcCount(what) + 1;
        storage.updateProfile(player.getUniqueId(), profile -> profile.npcCount(what, count));
        return count;
    }

    /** Puts what he knows into his words. @param firmware the one he talks about @param price of that */
    String fill(String text, Player player, long days, String firmware, int price) {
        PlayerProfile profile = storage.profile(player.getUniqueId());
        return text.replace("<player>", player.getName())
                .replace("<visits>", Integer.toString(profile.npcCount(VISITS)))
                .replace("<cures>", Integer.toString(profile.npcCount(CURES)))
                .replace("<days>", Long.toString(Math.max(1, days)))
                .replace("<integrity>", Integer.toString(virus.integrity(player.getUniqueId())))
                .replace("<price>", BankManager.format(price))
                .replace("<percent>", Long.toString(Math.max(1, Math.round(mycelium.percent(player.getUniqueId())))))
                .replace("<cut>", BankManager.format(settings().purge().price()))
                .replace("<dose>", BankManager.format(settings().tincture().price()))
                .replace("<left>", mycelium.silence(player.getUniqueId()))
                .replace("<firmware>", firmware);
    }

    private NpcSettings settings() {
        return config.settings().npc();
    }
}
