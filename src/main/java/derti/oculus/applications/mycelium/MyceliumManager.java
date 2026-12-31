package derti.oculus.applications.mycelium;

import derti.oculus.applications.bank.ChatPrompt;
import derti.oculus.applications.mycelium.Infection.Stage;
import derti.oculus.applications.virus.VirusManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.MyceliumSettings;
import derti.oculus.config.Text;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.Overgrowth;
import derti.oculus.gui.applications.MyceliumMenu;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.implant.ImplantManager;
import derti.oculus.storage.MyceliumStorage;
import derti.oculus.storage.PlayerStorage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

/**
 * The mycelium: whoever eats the blue mushroom, or food an infected player has coughed on, carries it for good. It
 * grows in real time and in the end gives them a window of its own. An implant fights it at first, and a mechanic has
 * a day to clean it ({@link VirusManager#cure}); after that both live in one head, and it grows on the windows of Oculus.
 * The mechanic of {@code /oculus npc} can cut it out of anybody while it is young.
 * <p>
 * Nobody is told that food was infected. Later there is no cure, only a tincture that holds it for some hours;
 * an admin can take it away.
 */
public final class MyceliumManager implements Listener, Overgrowth {

    private static final long HOUR = 3_600_000L;
    private static final long MINUTE = 60_000L;
    /** How often the threads of the sense are drawn. */
    private static final long THREAD_TICKS = 4L;
    private static final double THREAD_LENGTH = 9;
    private static final int EFFECT_TICKS = 120;
    private static final Particle.DustOptions BRIGHT = new Particle.DustOptions(Color.fromRGB(0x7FE3FF), 0.8f);
    private static final Particle.DustOptions DEEP = new Particle.DustOptions(Color.fromRGB(0x2F62E8), 0.6f);

    private static final Particle.DustOptions RELIEF = new Particle.DustOptions(Color.fromRGB(0xFFD9A0), 0.9f);

    /** Things that have to wait after they were done. */
    private enum Wait { SENSE, WHISPER, COUGH }

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final PlayerStorage storage;
    private final ImplantManager implants;
    private final VirusManager virus;
    private final GuiManager gui;
    private final ResourcePackTracker packs;
    private final ActionBar actionBar;
    private final ChatPrompt prompt;
    private final MyceliumItems items;
    private final MyceliumStorage shared;
    private final MarkDisplays displays;

    /** The newest first. */
    private final List<Memory.Entry> memory = new ArrayList<>();
    private final List<Memory.Mark> marks = new ArrayList<>();

    private final Map<UUID, Long> nextSymptom = new HashMap<>();
    /** When the sun makes somebody cough again. Only those who stand in it. */
    private final Map<UUID, Long> nextCough = new HashMap<>();
    /** Whom the dark cheers up just now. */
    private final Set<UUID> brisk = new HashSet<>();
    private final NamespacedKey briskKey;
    private final Map<UUID, Long> nextReminder = new HashMap<>();
    /** Who is held by a tincture now, to notice when it ends. */
    private final Set<UUID> calm = new HashSet<>();
    /** Until when somebody feels the others. */
    private final Map<UUID, Long> sensing = new HashMap<>();
    private final Map<Wait, Map<UUID, Long>> waits = new HashMap<>();
    /** When the implant says again that something is wrong. */
    private final Map<UUID, Long> nextWarning = new HashMap<>();
    /** Whom a mechanic could still help when they were seen last. */
    private final Set<UUID> early = new HashSet<>();
    private Consumer<Player> onWarning = player -> { };
    private Function<Player, String> mechanic = player -> "";
    private long phase;
    /** Seconds somebody has been sitting on good soil. */
    private final Map<UUID, Integer> rooted = new HashMap<>();
    private Consumer<Player> onSymptom = player -> { };

    public MyceliumManager(JavaPlugin plugin, ConfigManager config, Messages messages, PlayerStorage storage,
                           ImplantManager implants, VirusManager virus, GuiManager gui,
                           ResourcePackTracker packs, ActionBar actionBar, ChatPrompt prompt, MyceliumItems items,
                           MyceliumStorage shared) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.storage = storage;
        this.implants = implants;
        this.virus = virus;
        this.gui = gui;
        this.packs = packs;
        this.actionBar = actionBar;
        this.prompt = prompt;
        this.items = items;
        this.shared = shared;
        displays = new MarkDisplays(plugin, items);
        briskKey = new NamespacedKey(plugin, "mycelium_dark");
    }

    /** Plugin shutdown cancels the tasks. */
    public void start() {
        MyceliumStorage.Content content = shared.load();
        memory.addAll(content.memory());
        marks.addAll(content.marks());
        items.registerRecipe();
        plugin.getServer().getOnlinePlayers().forEach(this::removeEffect);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::drawThreads, THREAD_TICKS, THREAD_TICKS);
    }

    public void reloaded() {
        items.registerRecipe();
        displays.clear();
        plugin.getServer().getOnlinePlayers().forEach(this::tire); // the numbers may be others now
        plugin.getServer().getOnlinePlayers().forEach(Player::updateCommands);
    }

    public void shutdown() {
        displays.clear();
        plugin.getServer().getOnlinePlayers().forEach(this::removeEffect);
        plugin.getServer().getOnlinePlayers().forEach(this::tire);
    }

    /** Lets somebody else comment on it. */
    public void onSymptom(Consumer<Player> listener) {
        onSymptom = listener;
    }

    /** Lets the implant show that it feels something. */
    public void onWarning(Consumer<Player> listener) {
        onWarning = listener;
    }

    /** @param where tells a player how to get to the nearest mechanic; empty when there is none */
    public void mechanic(Function<Player, String> where) {
        mechanic = where;
    }

    // ── state ────────────────────────────────────────────────────

    public Infection infection(UUID playerId) {
        return storage.profile(playerId).mycelium();
    }

    public Stage stage(UUID playerId) {
        return infection(playerId).stage(now(), settings().growth());
    }

    /** From 0 to 1: how far it is to the next stage; 1 at the last one. */
    public double progress(UUID playerId) {
        Infection infection = infection(playerId);
        Stage stage = stage(playerId);
        if (stage == Stage.NONE || stage == Stage.DEEP) {
            return stage == Stage.DEEP ? 1 : 0;
        }
        long from = settings().growth().of(stage);
        long to = settings().growth().of(Stage.values()[stage.ordinal() + 1]);
        return to <= from ? 1 : Math.clamp((infection.growth(now()) - from) / (double) (to - from), 0.0, 1.0);
    }

    /** Whether anything of it is in the body, also while an implant holds it off. */
    public boolean carries(UUID playerId) {
        return settings().enabled() && (infection(playerId).infected() || infection(playerId).fighting());
    }

    /** Whether it has taken hold. */
    public boolean settled(UUID playerId) {
        return settings().enabled() && infection(playerId).infected();
    }

    /** Whether a tincture holds it, so nobody can feel it, not even others like the player. */
    public boolean silenced(UUID playerId) {
        return settled(playerId) && infection(playerId).calm(now());
    }

    /** The same, also for one that an implant still fights. */
    public boolean quiet(UUID playerId) {
        return carries(playerId) && now() < infection(playerId).calmUntil();
    }

    /** How long that lasts. */
    public String silence(UUID playerId) {
        return duration(Math.max(0, infection(playerId).calmUntil() - now()));
    }

    /** Whether an implant fights it, also when the implant has not noticed that yet. */
    public boolean fights(UUID playerId) {
        return settings().enabled() && infection(playerId).fighting();
    }

    /** How much of the body belongs to it, from 0 to 100. */
    public double percent(UUID playerId) {
        long whole = settings().growth().deep();
        Infection infection = infection(playerId);
        return !infection.infected() ? 0 : whole <= 0 ? 100 : Math.min(100, infection.growth(now()) * 100.0 / whole);
    }

    /** Whether it shares the head with an implant and both feel it. */
    public boolean shares(UUID playerId) {
        return settings().enabled() && implants.hasImplant(playerId) && stage(playerId).atLeast(Stage.SIGNS);
    }

    /** Two levels in each of the first two stages, one in the last. A tincture cleans the windows of all of it. */
    @Override
    public int level(Player player) {
        UUID id = player.getUniqueId();
        if (!shares(id) || silenced(id)) {
            return 0;
        }
        Stage stage = stage(id);
        return (stage.ordinal() - Stage.SIGNS.ordinal()) * 2 + (stage != Stage.DEEP && progress(id) >= 0.5 ? 2 : 1);
    }

    /** How many times more often the implant has glitches. */
    public double disturbs(UUID playerId) {
        return shares(playerId) && !infection(playerId).calm(now()) ? settings().symbiosis().glitchFactor() : 1;
    }

    /** Whether it can speak to the player in their sleep; a tincture keeps it quiet. */
    public boolean dreams(UUID playerId) {
        return settings().enabled() && infection(playerId).infected() && !infection(playerId).calm(now());
    }

    /** Whether the player has the interface of the mycelium, also while it is calm. */
    @Override
    public boolean hasInterface(Player player) {
        return settings().enabled() && stage(player.getUniqueId()).atLeast(Stage.BLOOM);
    }

    /** Whether the interface answers now; if not, the player is told why. */
    public boolean ensure(Player player) {
        if (!hasInterface(player)) {
            messages.send(player, "mycelium-silent");
        } else if (infection(player.getUniqueId()).calm(now())) {
            messages.send(player, "mycelium-calm", left(infection(player.getUniqueId()).calmUntil() - now()));
        } else {
            return true;
        }
        play(player, "deny");
        return false;
    }

    /** Whether the player hears the others now. */
    private boolean listens(Player player, Stage from) {
        UUID id = player.getUniqueId();
        return stage(id).atLeast(from) && !infection(id).calm(now());
    }

    private List<Player> listeners(Stage from) {
        List<Player> result = new ArrayList<>();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (listens(player, from)) {
                result.add(player);
            }
        }
        return result;
    }

    public MyceliumItems items() {
        return items;
    }

    /** Opens the interface if there is one that answers. */
    @Override
    public void open(Player player) {
        if (ensure(player)) {
            MyceliumMenu menu = new MyceliumMenu(gui, player, this);
            menu.render(player);
            gui.openScene(player, menu);
            play(player, "open");
        }
    }

    // ── catching it ──────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent event) {
        ItemStack item = event.getItem();
        Player player = event.getPlayer();
        if (!settings().enabled()) {
            return;
        }
        if (items.isTincture(item)) {
            calm(player);
        } else if (items.isMushroom(item)) {
            expose(player.getUniqueId());
        } else if (items.hasSpores(item) && expose(player.getUniqueId())) {
            UUID source = items.source(item);
            if (source != null && !source.equals(player.getUniqueId())) {
                change(source, infection -> infection.withSpread(infection.spread() + 1));
            }
        }
    }

    /**
     * Something of it got into the body. The player is told nothing, but an implant soon feels it.
     *
     * @return false when it is there already, or the implant was cleaned a moment ago
     */
    public boolean expose(UUID playerId) {
        Infection before = infection(playerId);
        if (before.infected() || before.fighting()) {
            return false;
        }
        if (!implants.hasImplant(playerId)) {
            change(playerId, infection -> infection.caught(now(), 0));
            return true;
        }
        if (storage.profile(playerId).immuneUntil() > now()) {
            return false;
        }
        // Not at once: otherwise the last thing eaten would give it away.
        double part = ThreadLocalRandom.current().nextDouble(0.5, 1.5);
        long from = now() + Math.max(1L, (long) (settings().implantMinutes() * MINUTE * part));
        change(playerId, infection -> infection.resisted(from));
        return true;
    }

    /** A mechanic has cleaned the implant in time. */
    public void implantCleaned(UUID playerId) {
        boolean noticed = infection(playerId).noticed();
        if (!infection(playerId).fighting()) {
            return;
        }
        change(playerId, Infection::cleaned);
        nextReminder.remove(playerId);
        nextWarning.remove(playerId);
        early.remove(playerId);
        Player player = plugin.getServer().getPlayer(playerId);
        if (player != null && noticed) {
            messages.send(player, "implant-glitch-gone");
        }
    }

    private void fight(Player player, Infection infection) {
        UUID id = player.getUniqueId();
        long now = now();
        if (now < infection.calmUntil()) {
            return; // a tincture holds it
        }
        if (!implants.hasImplant(id) || infection.noticed() && now >= infection.fightUntil()) {
            overcome(player);
        } else if (!infection.noticed()) {
            if (now >= infection.fightFrom()) {
                long until = now + settings().fightHours() * HOUR;
                change(id, before -> before.noticed(until));
                virus.infect(id); // whoever repairs it cleans it from both
                messages.send(player, "implant-glitch-fight", left(until - now));
                nextReminder.put(id, now + HOUR);
                nextWarning.remove(id);
            } else {
                warn(player, infection.fightFrom() - now);
            }
        } else if (now >= nextReminder.getOrDefault(id, 0L)) {
            messages.send(player, "implant-glitch-left", left(infection.fightUntil() - now));
            nextReminder.put(id, now + HOUR);
        }
    }

    /** It grows already, and the implant asks for help. @param left until it has to fight */
    private void warn(Player player, long left) {
        MyceliumSettings.Alarm alarm = settings().alarm();
        UUID id = player.getUniqueId();
        if (!alarm.enabled()) {
            return;
        }
        Long next = nextWarning.get(id);
        if (next == null) { // not at once: the last thing eaten would give it away
            nextWarning.put(id, now() + (long) (alarm.afterSeconds() * 1000L * ThreadLocalRandom.current().nextDouble(0.75, 1.5)));
        } else if (now() >= next) {
            messages.send(player, "implant-glitch", left(left), Placeholder.unparsed("where", mechanic.apply(player)));
            onWarning.accept(player);
            long again = now() + alarm.everySeconds() * 1000L;
            long last = now() + left - MINUTE; // and once more when there is only a minute
            nextWarning.put(id, left <= MINUTE + 1000 ? Long.MAX_VALUE : Math.min(again, last));
        }
    }

    /** As long as a mechanic can cut it out, the implant reminds of him; then it says that it is too late. */
    private void remind(Player player) {
        UUID id = player.getUniqueId();
        var purge = config.settings().npc().purge();
        if (!purge.enabled() || !config.settings().npc().enabled() || !implants.hasImplant(id)) {
            return;
        }
        double percent = percent(id);
        if (percent > purge.until()) {
            if (early.remove(id)) {
                messages.send(player, "implant-glitch-late", Placeholder.unparsed("where", mechanic.apply(player)));
            }
            return;
        }
        early.add(id);
        Long next = nextReminder.get(id);
        if (next != null && now() >= next) {
            messages.send(player, "implant-glitch-again", Placeholder.unparsed("where", mechanic.apply(player)));
        }
        if (next == null || now() >= next) {
            nextReminder.put(id, now() + (next == null ? HOUR / 6 : HOUR));
        }
    }

    /** The implant gives up. It works on, but it is not alone any more. */
    private void overcome(Player player) {
        UUID id = player.getUniqueId();
        boolean shared = implants.hasImplant(id);
        virus.clear(id);
        nextReminder.remove(id);
        nextWarning.remove(id);
        early.remove(id);
        change(id, infection -> infection.caught(now(), settings().growth().signs()).withTold(Stage.SIGNS));
        if (shared) {
            messages.send(player, "mycelium-implant-shared");
        }
        arrived(player, Stage.SIGNS);
    }

    // ── growing ──────────────────────────────────────────────────

    private void tick() {
        if (!settings().enabled()) {
            displays.clear();
            sensing.clear();
            plugin.getServer().getOnlinePlayers().forEach(this::tire);
            return;
        }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            Infection infection = infection(player.getUniqueId());
            daylight(player);
            if (player.isDead() || !infection.infected() && !infection.fighting()) {
                continue;
            }
            if (infection.fighting()) {
                fight(player, infection);
            } else {
                grow(player, infection);
            }
        }
        long oldest = now() - settings().marks().days() * 24 * HOUR;
        if (marks.removeIf(mark -> mark.at() < oldest)) {
            save();
        }
        displays.update(marks, listeners(Stage.BLOOM), settings().marks().range());
    }

    private void grow(Player player, Infection infection) {
        UUID id = player.getUniqueId();
        if (infection.calm(now())) {
            calm.add(id);
            return;
        }
        if (calm.remove(id)) {
            messages.send(player, "mycelium-awake");
            player.updateCommands();
        }
        Stage stage = infection.stage(now(), settings().growth());
        feed(player, stage);
        remind(player);
        if (stage.ordinal() > infection.told()) {
            change(id, before -> before.withTold(stage));
            if (stage != Stage.HIDDEN) {
                messages.send(player, switch (stage) {
                    case SIGNS -> "mycelium-signs";
                    case BLOOM -> "mycelium-bloom";
                    default -> "mycelium-deep";
                });
                arrived(player, stage);
                if (infection.told() < Stage.BLOOM.ordinal() && stage.atLeast(Stage.BLOOM)) {
                    remember(new Memory.Entry(Memory.Kind.JOINED, player.getName(), "", now()));
                    for (Player other : listeners(Stage.BLOOM)) {
                        if (!other.equals(player)) {
                            messages.send(other, "mycelium-joined", Placeholder.unparsed("player", player.getName()));
                        }
                    }
                }
            }
        }
        if (!stage.atLeast(Stage.SIGNS)) {
            return;
        }
        Long next = nextSymptom.get(id);
        if (next == null || now() >= next) {
            nextSymptom.put(id, now() + 1000L * ThreadLocalRandom.current().nextInt(settings().symptomMin(), settings().symptomMax() + 1));
            if (next != null) {
                symptom(player);
            }
        }
    }

    /** Who sits still on good soil in the shade is fed by the roots; with an implant they get only half of it. */
    private void feed(Player player, Stage stage) {
        MyceliumSettings.Soil soil = settings().soil();
        UUID id = player.getUniqueId();
        boolean sits = stage.atLeast(Stage.SIGNS) && player.isSneaking() && !sunlit(player) && player.getFoodLevel() < soil.upTo()
                && soil.blocks().contains(player.getLocation().subtract(0, 0.2, 0).getBlock().getType());
        if (!sits) {
            rooted.remove(id);
            return;
        }
        int seconds = rooted.merge(id, 1, Integer::sum);
        player.spawnParticle(Particle.DUST, player.getLocation().add(0, 0.1, 0), 3, 0.35, 0.05, 0.35, 0, DEEP);
        if (seconds % (soil.seconds() * (implants.hasImplant(id) ? 2 : 1)) == 0) {
            player.setFoodLevel(player.getFoodLevel() + 1);
            play(player, "feed");
            messages.actionBar(player, "mycelium-fed");
        }
    }

    /** What the player sees when a stage begins. */
    private void arrived(Player player, Stage stage) {
        player.updateCommands();
        if (stage == Stage.SIGNS) {
            items.teach(player);
            symptom(player);
            return;
        }
        play(player, "bloom");
        cloud(player, 60);
        Key effect = settings().postEffect();
        if (effect != null && packs.hasOculusPack(player)) {
            player.postEffects().add(effect);
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> player.postEffects().remove(effect), EFFECT_TICKS);
        }
    }

    private void removeEffect(Player player) {
        if (settings().postEffect() != null) {
            player.postEffects().remove(settings().postEffect());
        }
    }

    // ── light and dark ───────────────────────────────────────────

    /** The sun makes them cough and sneeze, caves and nights cheer them up. A tincture stops both. */
    private void daylight(Player player) {
        UUID id = player.getUniqueId();
        boolean feels = !player.isDead() && player.getGameMode() != GameMode.SPECTATOR && listens(player, Stage.SIGNS);
        MyceliumSettings.Sun sun = settings().sun();
        if (!feels || !sun.enabled() || !sunlit(player)) {
            nextCough.remove(id);
        } else {
            Long next = nextCough.putIfAbsent(id, now() + sun.afterSeconds() * 1000L);
            if (next != null && now() >= next) {
                nextCough.put(id, now() + 1000L * ThreadLocalRandom.current().nextInt(sun.minSeconds(), sun.maxSeconds() + 1));
                boolean sneezes = ThreadLocalRandom.current().nextInt(100) < sun.sneezes();
                fit(player, sneezes);
                messages.actionBar(player, sneezes ? "mycelium-sun-sneeze" : "mycelium-sun-cough");
            }
        }
        if (feels && settings().dark().enabled() && dark(player)) {
            if (brisk.add(id)) {
                var speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
                if (speed != null && settings().dark().speed() > 0) {
                    speed.removeModifier(briskKey);
                    speed.addTransientModifier(new AttributeModifier(briskKey, settings().dark().speed() / 100.0, AttributeModifier.Operation.ADD_SCALAR));
                }
                messages.actionBar(player, "mycelium-brisk");
            }
        } else {
            tire(player);
        }
    }

    /** Takes away what the dark has given. */
    private void tire(Player player) {
        if (brisk.remove(player.getUniqueId())) {
            var speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
            if (speed != null) {
                speed.removeModifier(briskKey);
            }
        }
    }

    /** A cave, or the night. */
    private static boolean dark(Player player) {
        World world = player.getWorld();
        Location at = player.getLocation();
        return world.getEnvironment() == World.Environment.NORMAL && (world.getTime() >= 13_000 && world.getTime() < 23_000
                || at.getY() < world.getSeaLevel() && at.getBlock().getLightFromSky() == 0);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onExhaustion(EntityExhaustionEvent event) {
        if (brisk.contains(event.getEntity().getUniqueId())) {
            event.setExhaustion(event.getExhaustion() * (1 - settings().dark().hunger() / 100f));
        }
    }

    /** What everybody near sees and hears: some coughs in a row, or one sneeze. It infects nobody. */
    private void fit(Player player, boolean sneezes) {
        int times = sneezes ? 1 : ThreadLocalRandom.current().nextInt(2, 4);
        for (int i = 0; i < times; i++) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline() || player.isDead()) {
                    return;
                }
                heard(player, sneezes ? "sneeze" : "cough");
                Vector ahead = player.getLocation().getDirection();
                Location mouth = player.getEyeLocation().subtract(0, 0.12, 0).add(ahead.clone().multiply(0.35));
                for (Player near : watching(player)) {
                    if (sneezes) {
                        for (int drop = 0; drop < 5; drop++) { // without a number the three after it are the way they fly
                            Vector way = ahead.clone().multiply(0.12).add(Vector.getRandom().subtract(new Vector(0.5, 0.5, 0.5)).multiply(0.06));
                            near.spawnParticle(Particle.SNEEZE, mouth, 0, way.getX(), way.getY(), way.getZ(), 1);
                        }
                    }
                    near.spawnParticle(Particle.DUST, mouth, sneezes ? 7 : 4, 0.09, 0.07, 0.09, 0, BRIGHT);
                }
            }, 1L + i * 9L);
        }
    }

    /** The player and whoever is near enough and can see them. */
    private static List<Player> watching(Player player) {
        return player.getWorld().getPlayers().stream()
                .filter(near -> near.getLocation().distanceSquared(player.getLocation()) <= 24 * 24 && near.canSee(player)).toList();
    }

    /** Only the player sees and hears it. */
    private void symptom(Player player) {
        List<String> whispers = settings().whispers();
        if (!whispers.isEmpty()) {
            actionBar.send(player, Text.parse(whispers.get(ThreadLocalRandom.current().nextInt(whispers.size()))));
        }
        play(player, "symptom");
        cloud(player, 14);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> { // when the whisper was read
            if (player.isOnline()) {
                onSymptom.accept(player);
            }
        }, 70L);
    }

    /** Others hear it. */
    private void heard(Player player, String id) {
        var sound = settings().sound(id);
        if (sound != null) {
            for (Player near : player.getLocation().getNearbyPlayers(16)) {
                sound.play(near, player.getEyeLocation(), sound.pitch() * ThreadLocalRandom.current().nextFloat(0.94f, 1.06f));
            }
        }
    }

    private void cloud(Player player, int count) {
        Location at = player.getLocation().add(0, 1.1, 0);
        player.spawnParticle(Particle.DUST, at, count, 0.6, 0.6, 0.6, 0, BRIGHT);
        player.spawnParticle(Particle.DUST, at, count, 0.7, 0.7, 0.7, 0, DEEP);
    }

    /** A tincture was drunk. */
    private void calm(Player player) {
        UUID id = player.getUniqueId();
        if (!carries(id)) {
            messages.send(player, "mycelium-calm-nothing");
            return;
        }
        boolean fights = infection(id).fighting();
        if (fights) {
            if (infection(id).noticed()) {
                virus.clear(id); // the implant does not feel it any more, so it is well
            }
            change(id, infection -> infection.held(now(), settings().calmHours() * HOUR));
            nextWarning.remove(id);
        } else {
            change(id, infection -> infection.calmed(now(), settings().calmHours() * HOUR));
            calm.add(id);
        }
        sensing.remove(id);
        player.updateCommands();
        play(player, "calm");
        removeEffect(player);
        player.removePotionEffect(org.bukkit.potion.PotionEffectType.NAUSEA);
        Location chest = player.getLocation().add(0, 1.2, 0);
        player.spawnParticle(Particle.DUST, chest, 26, 0.45, 0.5, 0.45, 0, RELIEF);
        messages.send(player, fights ? "implant-glitch-held" : implants.hasImplant(id) ? "mycelium-relief-implant" : "mycelium-relief");
        messages.send(player, "mycelium-calmed", left(settings().calmHours() * HOUR));
    }

    // ── what the infected can do ─────────────────────────────────

    /** Threads to everybody near who carries it. */
    public void sense(Player player) {
        MyceliumSettings.Sense sense = settings().sense();
        if (!ensure(player) || waiting(player, Wait.SENSE)) {
            return;
        }
        if (felt(player).isEmpty()) {
            messages.send(player, "mycelium-alone");
            play(player, "deny");
            return;
        }
        if (pay(player, sense.food())) {
            wait(player, Wait.SENSE, sense.cooldownSeconds());
            sensing.put(player.getUniqueId(), now() + sense.seconds() * 1000L);
            play(player, "sense");
        }
    }

    /** The nearest first. */
    private List<Player> felt(Player player) {
        double range = settings().sense().range() * (stage(player.getUniqueId()) == Stage.DEEP ? 2 : 1)
                * (implants.hasImplant(player.getUniqueId()) ? settings().symbiosis().senseFactor() : 1); // the implant is a good antenna
        Location from = player.getLocation();
        return listeners(Stage.SIGNS).stream()
                .filter(other -> !other.equals(player) && other.getWorld().equals(player.getWorld()) && !other.isDead()
                        && other.getGameMode() != GameMode.SPECTATOR && player.canSee(other)
                        && other.getLocation().distanceSquared(from) <= range * range)
                .sorted(Comparator.comparingDouble(other -> other.getLocation().distanceSquared(from))).toList();
    }

    private void drawThreads() {
        if (sensing.isEmpty()) {
            return;
        }
        phase++;
        sensing.values().removeIf(until -> until < now());
        for (UUID id : List.copyOf(sensing.keySet())) {
            Player player = plugin.getServer().getPlayer(id);
            if (player == null || player.isDead() || !listens(player, Stage.BLOOM)) {
                sensing.remove(id);
                continue;
            }
            List<Player> felt = felt(player);
            for (Player other : felt) {
                thread(player, other);
            }
            if (!felt.isEmpty()) {
                Player nearest = felt.getFirst();
                messages.actionBar(player, "mycelium-felt", Placeholder.unparsed("player", nearest.getName()),
                        Placeholder.unparsed("distance", Integer.toString((int) nearest.getLocation().distance(player.getLocation()))),
                        Placeholder.unparsed("count", Integer.toString(felt.size())));
            }
        }
    }

    /** Dots that run away from the player towards the other one. */
    private void thread(Player player, Player other) {
        Vector from = player.getLocation().toVector().add(new Vector(0, 0.9, 0));
        Vector way = other.getLocation().toVector().add(new Vector(0, 0.9, 0)).subtract(from);
        double length = Math.min(THREAD_LENGTH, way.length() - 0.6);
        if (length <= 1) {
            return;
        }
        way.normalize();
        World world = player.getWorld();
        for (double gone = 1 + phase % 4 * 0.2; gone < length; gone += 0.4) {
            Vector at = from.clone().add(way.clone().multiply(gone)).add(new Vector(0, Math.sin(gone * 1.7 + phase * 0.35) * 0.09, 0));
            player.spawnParticle(Particle.DUST, at.toLocation(world), 1, 0, 0, 0, 0, (int) (gone * 5 + phase) % 7 == 0 ? BRIGHT : DEEP);
        }
    }

    /** Asks for words that every one of them hears. */
    public void whisper(Player player) {
        if (!ensure(player) || waiting(player, Wait.WHISPER)) {
            return;
        }
        int length = settings().whisper().length();
        prompt.ask(player, "mycelium-ask-whisper", text -> {
            if (tooLong(player, text, length)) {
                return false;
            }
            if (ensure(player) && pay(player, settings().whisper().food())) {
                wait(player, Wait.WHISPER, settings().whisper().cooldownSeconds());
                remember(new Memory.Entry(Memory.Kind.WHISPER, player.getName(), text, now()));
                plugin.getLogger().info("[mycelium] " + player.getName() + ": " + text);
                for (Player other : listeners(Stage.SIGNS)) {
                    if (stage(other.getUniqueId()).atLeast(Stage.BLOOM)) {
                        messages.send(other, "mycelium-whisper", Placeholder.unparsed("player", player.getName()), Placeholder.unparsed("text", text));
                    } else {
                        messages.actionBar(other, "mycelium-whisper-unclear");
                    }
                    play(other, "whisper");
                }
            }
            return true;
        }, Placeholder.unparsed("max", Integer.toString(length)));
    }

    private boolean tooLong(Player player, String text, int length) {
        if (!text.isBlank() && text.length() <= length) {
            return false;
        }
        messages.send(player, "mycelium-too-long", Placeholder.unparsed("max", Integer.toString(length)));
        return true;
    }

    /** @return how many there were */
    public int removeMarksOf(UUID author) {
        int before = marks.size();
        if (marks.removeIf(mark -> mark.author().equals(author))) {
            save();
        }
        return before - marks.size();
    }

    /** Sneaking and the key that swaps hands. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (player.isSneaking() && settings().enabled() && listens(player, Stage.BLOOM)
                && items.isFood(player.getInventory().getItemInMainHand())) {
            event.setCancelled(true);
            cough(player);
        }
    }

    /** On the food in the main hand, all of the stack: a part of it would not stack with the rest and be noticed. */
    public void cough(Player player) {
        if (!ensure(player)) {
            return;
        }
        ItemStack food = player.getInventory().getItemInMainHand();
        if (!items.isFood(food)) {
            messages.send(player, "mycelium-cough-food");
            play(player, "deny");
            return;
        }
        if (items.hasSpores(food)) {
            messages.actionBar(player, "mycelium-cough-already");
            return;
        }
        if (waiting(player, Wait.COUGH) || !pay(player, settings().cough().food())) {
            return;
        }
        wait(player, Wait.COUGH, settings().cough().cooldownSeconds());
        items.infect(food, player.getUniqueId());
        player.getInventory().setItemInMainHand(food);
        heard(player, "cough"); // others hear it, but not on what
        player.spawnParticle(Particle.DUST, player.getEyeLocation().add(player.getLocation().getDirection().multiply(0.6)), 12, 0.12, 0.1, 0.12, 0, BRIGHT);
        messages.actionBar(player, "mycelium-coughed", Placeholder.unparsed("count", Integer.toString(food.getAmount())));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        sensing.remove(player.getUniqueId());
        if (!settings().enabled() || !listens(player, Stage.BLOOM)) {
            return;
        }
        Location at = player.getLocation();
        String place = at.getWorld().getName() + " " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ();
        remember(new Memory.Entry(Memory.Kind.DEATH, player.getName(), place, now()));
        for (Player other : listeners(Stage.BLOOM)) {
            if (!other.equals(player)) {
                messages.send(other, "mycelium-died", Placeholder.unparsed("player", player.getName()), Placeholder.unparsed("place", place));
            }
        }
    }

    // ── price ────────────────────────────────────────────────────

    /** What something costs the player here and now. */
    public int price(Player player, int food) {
        return food * (burns(player) ? settings().sunFactor() : 1);
    }

    /** Whether the sun makes everything dearer. An implant cools the head it is in. */
    public boolean burns(Player player) {
        return sunlit(player) && !(settings().symbiosis().shade() && implants.hasImplant(player.getUniqueId()));
    }

    public boolean sunlit(Player player) {
        World world = player.getWorld();
        return world.getEnvironment() == World.Environment.NORMAL && world.isDayTime() && world.isClearWeather()
                && player.getEyeLocation().getBlock().getLightFromSky() == 15;
    }

    private boolean pay(Player player, int food) {
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return true;
        }
        int price = price(player, food);
        if (player.getFoodLevel() < price) {
            messages.send(player, burns(player) ? "mycelium-hungry-sun" : "mycelium-hungry");
            play(player, "deny");
            return false;
        }
        player.setFoodLevel(player.getFoodLevel() - price);
        return true;
    }

    private void wait(Player player, Wait what, int seconds) {
        waits.computeIfAbsent(what, key -> new HashMap<>()).put(player.getUniqueId(), now() + seconds * 1000L);
    }

    private boolean waiting(Player player, Wait what) {
        long left = waits.getOrDefault(what, Map.of()).getOrDefault(player.getUniqueId(), 0L) - now();
        if (left <= 0) {
            return false;
        }
        messages.send(player, "mycelium-wait", Placeholder.unparsed("left", duration(left)));
        play(player, "deny");
        return true;
    }

    // ── admin ────────────────────────────────────────────────────

    /** Puts the mycelium at the beginning of a stage. An implant stays, and has nothing to fight any more. */
    public void setStage(UUID playerId, Stage stage) {
        Player player = plugin.getServer().getPlayer(playerId);
        if (infection(playerId).noticed()) {
            virus.clear(playerId);
        }
        // The player is told about it by the next tick, or when they come back.
        change(playerId, infection -> infection.caught(now(), settings().growth().of(stage)));
        nextSymptom.remove(playerId);
        calm.remove(playerId);
        if (player != null) {
            player.updateCommands();
        }
    }

    /** @return false when there was nothing */
    public boolean clear(UUID playerId) {
        if (!infection(playerId).infected() && !infection(playerId).fighting()) {
            return false;
        }
        boolean told = infection(playerId).told() >= Stage.SIGNS.ordinal();
        change(playerId, Infection::cleaned);
        nextSymptom.remove(playerId);
        nextReminder.remove(playerId);
        nextWarning.remove(playerId);
        early.remove(playerId);
        calm.remove(playerId);
        sensing.remove(playerId);
        Player player = plugin.getServer().getPlayer(playerId);
        if (player != null) {
            player.updateCommands();
            if (told) {
                gui.close(player);
                messages.send(player, "mycelium-gone");
            }
        }
        return true;
    }

    // ── the rest ─────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        removeEffect(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        nextSymptom.remove(id);
        nextCough.remove(id);
        tire(event.getPlayer());
        nextReminder.remove(id);
        nextWarning.remove(id);
        early.remove(id);
        sensing.remove(id);
        rooted.remove(id);
        waits.values().forEach(each -> each.values().removeIf(until -> until < now())); // running ones outlive a rejoin
        displays.forget(event.getPlayer());
    }

    private void remember(Memory.Entry entry) {
        memory.addFirst(entry);
        while (memory.size() > settings().memorySize()) {
            memory.removeLast();
        }
        save();
    }

    private void save() {
        shared.save(memory, marks);
    }

    private void change(UUID playerId, java.util.function.UnaryOperator<Infection> change) {
        storage.updateProfile(playerId, profile -> profile.mycelium(change.apply(profile.mycelium())));
    }

    @Override
    public void play(Player player, String sound) {
        gui.play(player, settings().sound(sound));
    }

    private TagResolver left(long millis) {
        return Placeholder.unparsed("left", duration(millis));
    }

    /** Rounded up to minutes, or seconds when it is less than one. */
    public static String duration(long millis) {
        if (millis < MINUTE) {
            return Math.max(1, Math.ceilDiv(millis, 1000L)) + " с";
        }
        long minutes = Math.ceilDiv(millis, MINUTE);
        return minutes < 60 ? minutes + " мин" : minutes / 60 + " ч" + (minutes % 60 == 0 ? "" : " " + minutes % 60 + " мин");
    }

    private static long now() {
        return System.currentTimeMillis();
    }

    @Override
    public MyceliumSettings settings() {
        return config.settings().mycelium();
    }
}
