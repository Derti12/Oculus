package derti.oculus.applications.npc;

import com.destroystokyo.paper.profile.ProfileProperty;
import derti.oculus.Permissions;
import derti.oculus.api.NpcBody;
import derti.oculus.api.NpcInfo;
import derti.oculus.api.NpcSession;
import derti.oculus.api.NpcSkin;
import derti.oculus.api.OculusNpcInteractEvent;
import derti.oculus.applications.guard.GuardManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.ThemeSpec;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.implant.ImplantActivation;
import derti.oculus.storage.NpcStorage;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.UnaryOperator;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.jspecify.annotations.Nullable;

/**
 * The mechanics who give implants ({@code /oculus npc}), the NPCs an admin has made ({@code /onpc}), everybody who talks to them, and the bodies of NPCs of
 * other plugins.
 */
public final class NpcManager implements Listener {

    private static final int CHECK_TICKS = 20;
    /** From the end of the conversation to the moment the implant starts. */
    private static final long ACTIVATION_DELAY = 40L;

    private static final long AFTER_TALK = 20L;
    /** Blocks from which another plugin may begin a conversation. */
    private static final double REACH = 6;
    /** Ticks between his arrival and his next words, and how long he waits for the player. */
    private static final int ARRIVAL = 12;
    private static final int WAITS = 120 * 20;
    /** Ticks for the way to one point. */
    private static final int LOST = 90 * 20;
    private static final int REMIND = 60;
    /** From here he hears an explosion. */
    private static final double EARSHOT = 16;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final NpcStorage storage;
    private final Workshop workshop;
    private final ImplantActivation activation;
    private final ResourcePackTracker packs;
    private final ActionBar actionBar;
    private final GuardManager guards;
    private final @Nullable CameraPackets packets = CameraPackets.create();
    private final SkinLibrary skins;
    private final Map<Npc, NpcFigure> npcs = new LinkedHashMap<>();
    /** What was set up for them, and where they are on their routes; by id. */
    private final Map<String, NpcCard> cards = new HashMap<>();
    private final Map<String, Stroll> strolls = new HashMap<>();
    /** Those who are away because of a conversation; by id. */
    private final Map<String, Outing> outings = new HashMap<>();
    private final RouteRecorder routes = new RouteRecorder();
    /** Opens the settings of an NPC for a player. */
    private BiConsumer<Player, String> editor = (player, id) -> { };
    /** By the mannequins they are drawn for. */
    private final Map<UUID, Body> bodies = new LinkedHashMap<>();
    private final Map<UUID, Conversation> conversations = new HashMap<>();
    /** Conversations that something interrupted; they end with the next tick. */
    private final Set<UUID> interrupted = new HashSet<>();
    /** What waits for the end of a conversation. */
    private final Map<UUID, Runnable> later = new HashMap<>();
    /** Who looks through another camera. */
    private java.util.function.Predicate<Player> busy = player -> false;
    private int ticks;
    /** Whose blow a player gets right now; if they die of it, everybody shall know. */
    private @Nullable NpcFigure striker;

    public NpcManager(JavaPlugin plugin, ConfigManager config, Messages messages, NpcStorage storage, Workshop workshop,
                      ImplantActivation activation, ResourcePackTracker packs, SkinLibrary skins, ActionBar actionBar, GuardManager guards) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.storage = storage;
        this.workshop = workshop;
        this.activation = activation;
        this.packs = packs;
        this.skins = skins;
        this.actionBar = actionBar;
        this.guards = guards;
    }

    /** An item as a card keeps it; {@code null} when there is too much in it. */
    public static @Nullable String copy(org.bukkit.inventory.ItemStack item) {
        return Memory.copy(item);
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        if (packets == null) {
            plugin.getLogger().warning("The camera does not work on this server version: mechanics (/oculus npc) will not talk.");
        }
        storage.load().forEach(this::enter);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void shutdown() {
        clear();
    }

    /** Ends all conversations and removes the bodies; with the next check they are back, with the new settings. */
    public void clear() {
        List.copyOf(conversations.values()).forEach(talk -> end(talk, true));
        npcs.values().forEach(this::home);
        figures().forEach(NpcFigure::remove);
    }

    /** At once, from whatever a conversation has sent him to. */
    private void home(NpcFigure figure) {
        Outing outing = outings.remove(figure.npc().id());
        World world = figure.world();
        if (outing == null) {
            return;
        }
        NpcCard.Point origin = outing.origin();
        if (origin != null) {
            figure.move(new Location(world, origin.x(), origin.y(), origin.z(), origin.yaw(), 0));
        }
        outing.clear().forEach(this::over);
    }

    /** All of them; a copy. */
    private List<NpcFigure> figures() {
        List<NpcFigure> all = new ArrayList<>(npcs.values());
        bodies.values().forEach(body -> all.add(body.figure()));
        return all;
    }

    private void tick() {
        ticks++;
        for (Conversation talk : List.copyOf(conversations.values())) {
            Player player = talk.player();
            if (interrupted.contains(player.getUniqueId()) || guards.isDetained(player) || guards.isStunned(player) || !talk.tick()) {
                end(talk, true);
            }
        }
        routes.tick(plugin.getServer()::getPlayer);
        for (NpcFigure figure : List.copyOf(npcs.values())) {
            if (!out(figure)) {
                stroll(figure);
            }
        }
        for (NpcFigure figure : figures()) {
            figure.tick(settings());
            figure.struck().forEach(player -> strike(figure, player));
            if (figure.jumped() || ticks % CHECK_TICKS == 0) {
                check(figure);
            }
        }
    }

    /** Nobody sees him walk where nobody is, so there he waits. */
    private void stroll(NpcFigure figure) {
        Stroll stroll = strolls.get(figure.npc().id());
        World world = stroll == null || figure.busy() || figure.angry() || !figure.present() ? null : figure.world();
        if (world != null && !figure.previews()) {
            stroll.tick(figure, world);
        }
    }

    // ── errands ──────────────────────────────────────────────────

    /** @return whether he is away because of a conversation */
    private boolean out(NpcFigure figure) {
        Outing outing = outings.get(figure.npc().id());
        World world = figure.world();
        if (outing == null || world == null) {
            return false;
        }
        if (!outing.away()) {
            outings.remove(figure.npc().id());
            return false;
        }
        if (figure.busy()) { // he stays where he talks; the others wait
            return true;
        }
        Errand errand = outing.errand();
        if (errand != null) {
            pursue(figure, outing, errand);
        } else if (!figure.present()) { // nobody sees how he comes back
            home(figure);
            return true;
        }
        if (figure.present() && !figure.busy() && !figure.previews() && !figure.angry()) {
            outing.tick(figure, world);
        }
        return true;
    }

    /** He goes, or he is there and waits for the player to come. */
    private void pursue(NpcFigure figure, Outing outing, Errand errand) {
        Player player = plugin.getServer().getPlayer(errand.player());
        int age = errand.grow();
        if (player == null || age > (errand.there() ? WAITS : LOST) || errand.there() && errand.rest().pointless()) {
            outing.done(errand);
            over(errand);
        } else if (errand.there() && age >= ARRIVAL && age % 5 == 0 && follows(player, figure)) {
            resume(player, figure, outing, errand);
        } else if (errand.there() && age % REMIND == ARRIVAL && !conversations.containsKey(player.getUniqueId())) {
            messages.actionBar(player, "npc-waits", Placeholder.unparsed("name", name(figure.npc())));
        }
    }

    /** Whether the player is near and does nothing else. */
    private boolean follows(Player player, NpcFigure figure) {
        InventoryType open = player.getOpenInventory().getType();
        if (figure.angry() || conversations.containsKey(player.getUniqueId()) || !reaches(player, figure) || !settled(player) || !able(player)
                || open != InventoryType.CRAFTING && open != InventoryType.CREATIVE) {
            return false;
        }
        Location head = figure.feet(player.getWorld()).add(0, 1.6, 0);
        Vector way = head.toVector().subtract(player.getEyeLocation().toVector());
        return way.lengthSquared() < 0.01
                || player.getWorld().rayTraceBlocks(player.getEyeLocation(), way, way.length(), FluidCollisionMode.NEVER, true) == null;
    }

    private void resume(Player player, NpcFigure figure, Outing outing, Errand errand) {
        Conversation talk = begin(player, figure, errand.rest().card());
        if (talk != null) {
            outing.done(errand);
            talk.resume(errand);
        }
    }

    /** The conversation will not go on: what waited for its end happens now. */
    private void over(Errand errand) {
        Player player = plugin.getServer().getPlayer(errand.player());
        if (player == null || !plugin.isEnabled()) {
            return;
        }
        if (errand.installed()) {
            activation.start(player, ACTIVATION_DELAY);
        }
        if (errand.curtain() != null) {
            soon(player, errand.curtain());
        }
    }

    private void soon(Player player, Runnable action) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                action.run();
            }
        }, AFTER_TALK);
    }

    private void check(NpcFigure figure) {
        Mannequin host = figure.host();
        if (host != null && !host.isValid()) {
            figure.remove();
            bodies.remove(host.getUniqueId());
            return;
        }
        World world = figure.world();
        Location feet = world == null ? null : figure.feet(world);
        Collection<Player> near = host == null && !settings().enabled() || feet == null
                || !world.isChunkLoaded(feet.getBlockX() >> 4, feet.getBlockZ() >> 4)
                ? List.of() : world.getNearbyPlayers(feet, settings().range());
        if (host != null) { // for a body that nobody can see there need not be one
            near = near.stream().filter(player -> skins.seenBy(player, figure.models(), packs)).toList();
        }
        if (near.isEmpty()) {
            figure.remove();
            return;
        }
        figure.appear(feet, skins);
        figure.showTo(near, skins, packs);
    }

    // ── admin ────────────────────────────────────────────────────

    public Collection<Npc> npcs() {
        return List.copyOf(npcs.keySet());
    }

    /** @return false when one stands exactly there */
    public boolean add(Npc npc) {
        if (npcs.keySet().stream().anyMatch(npc::samePlace)) {
            return false;
        }
        enter(npc, NpcCard.MECHANIC);
        save();
        check(npcs.get(npc));
        return true;
    }

    private void enter(Npc npc, NpcCard card) {
        NpcFigure figure = new NpcFigure(plugin, npc, settings());
        npcs.put(npc, figure);
        figure.manner(card.manner());
        cards.put(npc.id(), card);
        strolls.put(npc.id(), new Stroll(card.route()));
        if (card.look() != null) {
            dress(figure, card.look());
        }
    }

    private void save() {
        Map<Npc, NpcCard> all = new LinkedHashMap<>();
        npcs.keySet().forEach(npc -> all.put(npc, card(npc.id())));
        storage.save(all);
    }

    private void dress(NpcFigure figure, NpcCard.@Nullable Look look) {
        if (look == null) {
            figure.wear(SkinLibrary.MECHANIC, null);
        } else if (look.merchant()) {
            figure.wear(SkinLibrary.MERCHANT, null);
        } else if (look.stump()) {
            figure.wear(SkinLibrary.STUMP, null);
        } else if (look.amelie()) {
            figure.wear(SkinLibrary.AMELIE, null);
        } else if (look.broker()) {
            figure.wear(SkinLibrary.BROKER, null);
        } else if (look.picture() != null) { // the client takes no pictures for a mannequin, so without a pack it has the usual skin
            figure.wear(skins.wear(look.picture(), look.slim(), look.label()), null);
        } else if (look.texture() == null) {
            figure.wear(SkinLibrary.USUAL, null);
        } else {
            figure.wear(skins.wear(new NpcSkin(look.texture(), null, look.slim())), ResolvableProfile.resolvableProfile()
                    .addProperty(new ProfileProperty("textures", look.texture(), look.signature())).build());
        }
    }

    // ── NPCs an admin sets up ────────────────────────────────────

    public void onEdit(BiConsumer<Player, String> open) {
        editor = open;
    }

    /** Stands where the admin stands and looks the same way. */
    public Npc create(Location place, NpcCard card) {
        Npc npc = Npc.at(place).withId("npc-" + Npc.newId().substring("mechanic-".length()));
        enter(npc, card);
        save();
        check(npcs.get(npc));
        return npc;
    }

    public @Nullable Npc find(String id) {
        NpcFigure figure = figure(id);
        return figure == null ? null : figure.npc();
    }

    /** One that nobody has set up is a mechanic. */
    public NpcCard card(String id) {
        return cards.getOrDefault(id, NpcCard.MECHANIC);
    }

    public String name(Npc npc) {
        String own = card(npc.id()).name();
        return own.isEmpty() ? settings().name() : own;
    }

    /** Saved at once. Conversations that go on are led to their end as they began. */
    public void update(String id, UnaryOperator<NpcCard> edit) {
        NpcFigure figure = figure(id);
        if (figure == null) {
            return;
        }
        NpcCard before = card(id);
        NpcCard now = edit.apply(before);
        if (now.equals(before)) {
            return;
        }
        cards.put(id, now);
        figure.manner(now.manner());
        if (!now.route().equals(before.route())) {
            strolls.put(id, new Stroll(now.route()));
            if (before.route().on() && !now.route().on() && !figure.busy()) {
                home(figure);
                figure.settle(figure.npc()); // home
            }
        }
        if (!java.util.Objects.equals(now.look(), before.look())) {
            dress(figure, now.look());
        }
        save();
    }

    /** Where he is now. {@code null} while the world is not loaded. */
    public @Nullable Location place(String id) {
        NpcFigure figure = figure(id);
        World world = figure == null ? null : figure.world();
        return world == null ? null : figure.feet(world);
    }

    /** Whether the pictures of the pack are there for a player. */
    boolean sees(Player player) {
        return packs.hasOculusPack(player);
    }

    /** Whether anybody can have the pack; without it all NPCs are plain mannequins. */
    public boolean bodiesWork() {
        return config.settings().resourcePackEnabled();
    }

    public ThemeSpec theme(Player player) {
        return workshop.theme(player);
    }

    /** Begins the dialogue as a click would, or only plays some lines. @return false when that is not possible now */
    public boolean rehearse(Player player, String id, @Nullable List<NpcCard.Line> lines, Runnable afterwards) {
        NpcFigure figure = figure(id);
        if (figure == null || lines != null && lines.isEmpty() || lines == null && !card(id).speaks() && !card(id).mechanic()
                || !reaches(player, figure) || conversations.containsKey(player.getUniqueId()) || walks(id)) {
            return false;
        }
        Conversation talk = begin(player, figure, card(id));
        if (talk == null) {
            return false;
        }
        talk.curtain(afterwards);
        if (lines == null) {
            talk.greet();
        } else {
            talk.rehearse(lines);
        }
        return true;
    }

    /** Shows an emotion for some seconds. @return seconds, 0 when he is not there or talks */
    public int preview(Player player, String id, String emotion) {
        NpcPose.Gesture gesture = Catalog.GESTURES.get(emotion);
        return gesture != null && preview(player, id, gesture) ? 1 + (Math.max(60, gesture.ticks) + java.util.Objects.requireNonNull(figure(id)).rises()) / 20 : 0;
    }

    /** @return false in another world than his */
    public boolean record(Player player, String id) {
        Npc npc = find(id);
        if (npc == null || !npc.world().equals(player.getWorld().getName())) {
            return false;
        }
        routes.start(player, id);
        return true;
    }

    public @Nullable String recorded(Player player) {
        return routes.recorded(player);
    }

    /** @return the id of the NPC who walks there now; {@code null} when it was no way */
    public @Nullable String stopRecording(Player player) {
        String id = routes.recorded(player);
        NpcCard.Route walked = id == null ? null : routes.stop(player, card(id).route());
        if (walked == null) {
            return null;
        }
        update(id, card -> card.withRoute(walked));
        showRoute(player, id);
        return id;
    }

    public void cancelRecording(Player player) {
        routes.forget(player);
    }

    /** Dots in the air that only this player sees. */
    public void showRoute(Player player, String id) {
        Npc npc = find(id);
        if (npc != null) {
            routes.show(player, npc.world(), card(id).route(), 20);
        }
    }

    /** At the end of his route. @return false in another world */
    public boolean addPoint(Player player, String id) {
        Npc npc = find(id);
        if (npc == null || !npc.world().equals(player.getWorld().getName())) {
            return false;
        }
        update(id, card -> {
            List<NpcCard.Point> points = new ArrayList<>(card.route().points());
            points.add(RouteRecorder.point(player));
            return card.withRoute(card.route().withPoints(points));
        });
        showRoute(player, id);
        return true;
    }

    /** Where the player stands, for a step of a dialogue. {@code null} in another world */
    public NpcCard.@Nullable Point point(Player player, String id) {
        Npc npc = find(id);
        return npc == null || !npc.world().equals(player.getWorld().getName()) ? null : RouteRecorder.point(player);
    }

    private static boolean reaches(Player player, NpcFigure figure) {
        return figure.present() && figure.npc().world().equals(player.getWorld().getName())
                && figure.feet(player.getWorld()).distance(player.getLocation()) <= REACH;
    }

    /** The nearest one where he is now, not where he lives. */
    public @Nullable Npc nearest(Location place, double reach) {
        return nearest(place, reach, card -> true);
    }

    public @Nullable Npc nearest(Location place, double reach, java.util.function.Predicate<NpcCard> who) {
        return npcs.values().stream().filter(figure -> who.test(card(figure.npc().id())))
                .filter(figure -> place.getWorld().equals(figure.world()) && figure.feet(place.getWorld()).distance(place) <= reach)
                .min(Comparator.comparingDouble(figure -> figure.feet(place.getWorld()).distance(place)))
                .map(NpcFigure::npc).orElse(null);
    }

    /** Name and distance of the nearest mechanic in this world; empty when there is none. */
    public String wayToMechanic(Player player) {
        Npc mechanic = !settings().enabled() ? null : nearest(player.getLocation(), Double.MAX_VALUE, NpcCard::mechanic);
        if (mechanic == null) {
            return "";
        }
        String name = card(mechanic.id()).name().isEmpty() ? settings().name() : card(mechanic.id()).name();
        long distance = Math.round(npcs.get(mechanic).feet(player.getWorld()).distance(player.getLocation()));
        return messages.raw("mycelium-mechanic-near").replace("<name>", name).replace("<distance>", Long.toString(distance));
    }

    /** @return false when there is none */
    public boolean remove(Npc npc) {
        NpcFigure figure = npcs.remove(npc);
        if (figure == null) {
            return false;
        }
        conversations.values().stream().filter(talk -> talk.figure() == figure).toList().forEach(talk -> end(talk, true));
        Outing outing = outings.remove(npc.id());
        if (outing != null) {
            outing.clear().forEach(this::over);
        }
        figure.remove();
        cards.remove(npc.id());
        strolls.remove(npc.id());
        save();
        return true;
    }

    // ── conversations ────────────────────────────────────────────

    /** Clicks are not ignored when another plugin has cancelled them: nothing is changed in the world. */
    @EventHandler(priority = EventPriority.LOW)
    public void onClick(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        Conversation talk = conversations.get(player.getUniqueId());
        if (talk != null) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) {
                talk.click();
            }
            return;
        }
        NpcFigure figure = figure(event.getRightClicked());
        if (figure != null && figure.host() != null) {
            event.setCancelled(true);
            new PlayerInteractEntityEvent(player, figure.host(), event.getHand()).callEvent();
        } else if (figure != null) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) {
                meet(player, figure);
            }
        }
    }

    private @Nullable NpcFigure figure(Entity entity) {
        return figures().stream().filter(figure -> figure.owns(entity)).findFirst().orElse(null);
    }

    /** Another plugin may want to lead the conversation. */
    private void meet(Player player, NpcFigure figure) {
        boolean admin = player.hasPermission(Permissions.NPC_ADMIN);
        if (admin && player.isSneaking()) {
            editor.accept(player, figure.npc().id());
            return;
        }
        if (refuses(player, figure)) {
            return;
        }
        Outing outing = outings.get(figure.npc().id());
        Errand errand = outing == null ? null : outing.errand();
        if (errand != null && !errand.there()) {
            messages.actionBar(player, "npc-goes", Placeholder.unparsed("name", name(figure.npc())));
            return;
        }
        if (errand != null && errand.player().equals(player.getUniqueId()) && !errand.rest().pointless()) {
            resume(player, figure, outing, errand);
            return;
        }
        boolean free = new OculusNpcInteractEvent(player, figure.npc().id()).callEvent();
        if (free && !conversations.containsKey(player.getUniqueId()) && npcs.containsValue(figure)) {
            if (!card(figure.npc().id()).mechanic() && !card(figure.npc().id()).speaks()) {
                figure.preview(player, NpcPose.Gesture.NOD);
                if (admin) {
                    messages.actionBar(player, "npc-silent");
                }
                return;
            }
            Conversation talk = begin(player, figure, card(figure.npc().id()));
            if (talk != null) {
                talk.greet();
            }
        }
    }

    /** A copy of what the player has in the hand; it stays there. @return what is wrong, or null */
    public @Nullable String give(String id, Player from) {
        ItemStack item = from.getInventory().getItemInMainHand();
        if (item.isEmpty()) {
            return "Возьми в руку предмет, который дать NPC.";
        }
        String copy = Memory.copy(item);
        if (copy == null) {
            return "В этом предмете слишком много данных. Возьми такой же, но пустой.";
        }
        update(id, card -> card.withManner(card.manner().withHeld(Held.own(copy))));
        return null;
    }

    /** The player is a stranger to him again. */
    public void forget(Player player, String id) {
        workshop.memory().forget(player.getUniqueId(), id, card(id));
    }

    /** All marks that some answer leaves or takes away. */
    java.util.SortedSet<String> marks() {
        java.util.SortedSet<String> marks = new java.util.TreeSet<>();
        cards.values().stream().flatMap(card -> card.topics().values().stream()).flatMap(topic -> topic.answers().stream()).forEach(answer -> {
            marks.add(answer.terms().mark());
            marks.add(answer.terms().forget());
        });
        marks.remove("");
        return marks;
    }

    private void dealt(Player player, Terms terms) {
        if (!terms.takes().nothing()) {
            messages.send(player, "npc-deal-gave", Placeholder.component("goods", Memory.name(terms.takes())));
        }
        if (!terms.gives().nothing()) {
            messages.send(player, "npc-deal-got", Placeholder.component("goods", Memory.name(terms.gives())));
        }
    }

    /** The stance he cannot take well where he is: there is no wall or no edge. */
    @Nullable Stance misplaced(String id) {
        NpcFigure figure = figure(id);
        return figure == null || figure.busy() ? null : figure.misplaced();
    }

    private boolean able(Player player) {
        return packets != null && player.getGameMode() != GameMode.SPECTATOR && !player.isDead() && !player.isSleeping() && !busy.test(player)
                && !guards.isDetained(player) && !guards.isStunned(player);
    }

    /** During a conversation the client does not move, so the player must not be in the middle of a movement. */
    private static boolean settled(Player player) {
        return !player.isInsideVehicle() && !player.isGliding() && ((Entity) player).isOnGround();
    }

    /** Whether he is too angry to talk; tells the player so. */
    private boolean refuses(Player player, NpcFigure figure) {
        if (figure.angry()) {
            messages.actionBar(player, "npc-angry", Placeholder.unparsed("name", name(figure.npc())));
        }
        return figure.angry();
    }

    /** Whether he is on his way somewhere, so that nobody can talk to him. */
    private boolean walks(String id) {
        Outing outing = outings.get(id);
        return outing != null && outing.errand() != null && !outing.errand().there();
    }

    private @Nullable Conversation begin(Player player, NpcFigure figure, NpcCard card) {
        if (!able(player)) {
            return null;
        }
        if (refuses(player, figure)) {
            return null;
        }
        if (!settled(player)) {
            messages.actionBar(player, "npc-stand");
            return null;
        }
        Conversation talk = new Conversation(plugin, player, figure, card, figure.stand(player.getWorld()),
                settings(), workshop, actionBar, packets, packs.hasOculusPack(player), skins, terms -> dealt(player, terms));
        conversations.put(player.getUniqueId(), talk);
        return talk;
    }

    // ── for other plugins ────────────────────────────────────────

    List<NpcInfo> infos() {
        return npcs.entrySet().stream().map(entry -> {
            Npc npc = entry.getKey();
            World world = plugin.getServer().getWorld(npc.world());
            if (world == null) {
                return new NpcInfo(npc.id(), name(npc), null, null);
            }
            Location place = entry.getValue().feet(world);
            place.setYaw(entry.getValue().ahead());
            Location home = npc.feet(world);
            home.setYaw(npc.yaw());
            return new NpcInfo(npc.id(), name(npc), place, home);
        }).toList();
    }

    boolean talking(String id) {
        NpcFigure figure = figure(id);
        return figure != null && figure.busy();
    }

    boolean move(String id, Location to) {
        NpcFigure figure = figure(id);
        if (figure == null || figure.busy() || outings.containsKey(id) || card(id).route().on() || to.getWorld() == null || !to.getWorld().getName().equals(figure.npc().world())) {
            return false;
        }
        figure.move(to);
        return true;
    }

    /** His new home; he is there at once. @return false while he talks to somebody */
    public boolean settle(String id, Location home) {
        NpcFigure figure = figure(id);
        if (figure == null || figure.busy() || home.getWorld() == null) {
            return false;
        }
        home(figure);
        Npc moved = Npc.at(home).withId(id);
        if (!moved.world().equals(figure.npc().world())) {
            figure.remove();
        }
        figure.settle(moved);
        Map<Npc, NpcFigure> before = new LinkedHashMap<>(npcs);
        npcs.clear(); // in the same order as before
        before.values().forEach(each -> npcs.put(each.npc(), each));
        save();
        return true;
    }

    NpcBody dress(Plugin owner, Mannequin host, NpcSkin skin) {
        Body old = bodies.get(host.getUniqueId());
        if (old != null) {
            undress(old);
        }
        Body body = new Body(this, new NpcFigure(plugin, host, skins.wear(skin), settings()), owner);
        if (owner.isEnabled() && host.isValid()) {
            bodies.put(host.getUniqueId(), body);
            check(body.figure());
        }
        return body;
    }

    boolean wears(Body body) {
        Mannequin host = body.figure().host();
        return host != null && host.isValid() && bodies.get(host.getUniqueId()) == body;
    }

    void undress(Body body) {
        Mannequin host = body.figure().host();
        if (host != null && bodies.remove(host.getUniqueId(), body)) {
            body.figure().remove();
        }
    }

    void dismiss(NpcFigure figure, Player player) {
        figure.dismiss(player, settings());
    }

    private @Nullable NpcFigure figure(String id) {
        return npcs.values().stream().filter(figure -> figure.npc().id().equals(id)).findFirst().orElse(null);
    }

    boolean preview(Player player, String id, NpcPose.Gesture gesture) {
        NpcFigure figure = figure(id);
        return figure != null && figure.preview(player, gesture);
    }

    @Nullable NpcSession open(Plugin owner, Player player, String id) {
        NpcFigure figure = figure(id);
        if (!owner.isEnabled() || !player.isOnline() || figure == null || !reaches(player, figure)
                || conversations.containsKey(player.getUniqueId()) || walks(id)) {
            return null;
        }
        Conversation talk = begin(player, figure, card(id));
        return talk == null ? null : new TalkSession(owner, talk, id);
    }

    /** Nobody would answer the player any more. */
    @EventHandler
    public void onDisable(PluginDisableEvent event) {
        bodies.values().stream().filter(body -> body.owner() == event.getPlugin()).toList().forEach(this::undress);
        for (Conversation talk : List.copyOf(conversations.values())) {
            if (talk.guide() != null && talk.guide().owner() == event.getPlugin()) {
                end(talk, true);
            }
        }
    }

    /** @param connected false when the player is leaving the server */
    private void end(Conversation talk, boolean connected) {
        Player player = talk.player();
        conversations.remove(player.getUniqueId()); // first: the teleport below is ours
        interrupted.remove(player.getUniqueId());
        talk.close(connected);
        Runnable waiting = later.remove(player.getUniqueId());
        if (connected) {
            giveBack(talk, player, waiting);
        }
        if (talk.guide() != null) { // last: it may begin another conversation
            talk.guide().closed(talk.reason(connected));
        }
    }

    private void giveBack(Conversation talk, Player player, @Nullable Runnable waiting) {
        if (!player.isDead() && player.getWorld().equals(talk.stood().getWorld()) && player.getLocation().distanceSquared(talk.stood()) < 1) {
            Location back = player.getLocation();
            back.setRotation(talk.stood().getYaw(), talk.stood().getPitch());
            player.teleport(back);
        }
        if (!plugin.isEnabled()) {
            return;
        }
        NpcFigure figure = talk.figure();
        if (talk.errand() != null && npcs.containsValue(figure)) {
            figure.part(player);
            outings.computeIfAbsent(figure.npc().id(), id -> new Outing()).add(talk.errand()).forEach(this::over);
        } else {
            if (talk.installed()) {
                activation.start(player, ACTIVATION_DELAY);
            }
            if (talk.curtain() != null) {
                soon(player, talk.curtain());
            }
        }
        if (waiting != null) {
            soon(player, waiting);
        }
    }

    void busy(java.util.function.Predicate<Player> others) {
        busy = others;
    }

    /** Whether the player looks through a camera already: they talk to somebody, or Oculus is open beside them. */
    public boolean talks(Player player) {
        return conversations.containsKey(player.getUniqueId()) || busy.test(player);
    }

    /** Runs it now or, when the player looks through the camera of a conversation, soon after that. */
    public void afterTalk(Player player, Runnable action) {
        if (conversations.containsKey(player.getUniqueId())) {
            later.put(player.getUniqueId(), action);
        } else {
            action.run();
        }
    }

    private void interrupt(Player player) {
        if (conversations.containsKey(player.getUniqueId())) {
            interrupted.add(player.getUniqueId());
        }
    }

    // ── input ────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWheel(PlayerItemHeldEvent event) {
        Conversation talk = conversations.get(event.getPlayer().getUniqueId());
        if (talk != null) {
            event.setCancelled(true);
            talk.slot(event.getNewSlot());
        }
    }

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        Conversation talk = conversations.get(event.getPlayer().getUniqueId());
        if (talk != null) {
            talk.input(event.getInput());
        }
    }

    /** A click that hit no entity still is a click. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        Conversation talk = conversations.get(event.getPlayer().getUniqueId());
        if (talk != null) {
            event.setCancelled(true);
            if (event.getAction().isRightClick() && event.getHand() == EquipmentSlot.HAND) {
                talk.click();
            }
        }
    }

    private void deny(Cancellable event, Entity entity) {
        if (conversations.containsKey(entity.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        deny(event, event.getPlayer());
        NpcFigure hit = event.isCancelled() ? null : figure(event.getAttacked());
        if (hit == null) {
            return;
        }
        if (!hit.grudges(settings())) {
            hit.startle(event.getPlayer(), settings());
        } else if (hit.provoke(event.getPlayer(), settings())) {
            conversations.values().stream().filter(talk -> talk.figure() == hit).toList().forEach(talk -> end(talk, true));
        }
    }

    /** What a blow with the crook does: it hurts, and it throws the player away from him. */
    private void strike(NpcFigure figure, Player player) {
        NpcSettings.Anger anger = settings().anger();
        Location feet = figure.feet(player.getWorld());
        if (anger.damage() > 0) {
            striker = figure;
            player.damage(anger.damage(), DamageSource.builder(DamageType.MOB_ATTACK).withDamageLocation(feet).build());
            striker = null;
        }
        if (anger.push() > 0 && !player.isDead() && !player.isInsideVehicle() && player.getGameMode() != GameMode.SPECTATOR) {
            Vector away = player.getLocation().toVector().subtract(feet.toVector()).setY(0);
            if (away.lengthSquared() < 0.01) {
                away = Seat.way(figure.ahead());
            }
            player.setVelocity(away.normalize().multiply(anger.push()).setY(0.42));
        }
    }

    /** The game would call nobody by name. Whoever has hidden the message before keeps it hidden. */
    @EventHandler(priority = EventPriority.LOW)
    public void onSlain(PlayerDeathEvent event) {
        if (striker != null && event.deathMessage() != null) {
            event.deathMessage(messages.component("npc-slain", Placeholder.component("player", event.getEntity().displayName()),
                    Placeholder.unparsed("name", name(striker.npc()))));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplosion(EntityExplodeEvent event) {
        bang(event.getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplosion(BlockExplodeEvent event) {
        bang(event.getBlock().getLocation());
    }

    private void bang(Location place) {
        for (NpcFigure figure : figures()) {
            if (place.getWorld().equals(figure.world()) && figure.feet(place.getWorld()).distance(place) <= EARSHOT) {
                figure.startle(null, settings());
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventory(InventoryClickEvent event) {
        deny(event, event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        deny(event, event.getWhoClicked());
    }

    // ── interruptions ────────────────────────────────────────────

    /** Nobody is protected by a conversation, and whoever is hit must see it. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            interrupt(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        interrupt(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Conversation talk = conversations.get(event.getPlayer().getUniqueId());
        if (talk != null && talk.stepping()) {
            return;
        }
        interrupt(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        interrupt(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Conversation talk = conversations.get(event.getPlayer().getUniqueId());
        if (talk != null) {
            end(talk, false);
        }
        outings.values().forEach(outing -> outing.drop(event.getPlayer().getUniqueId()));
    }

    private NpcSettings settings() {
        return config.settings().npc();
    }
}
