package derti.oculus.applications.npc;

import com.destroystokyo.paper.ClientOption;
import derti.oculus.api.ActionResult;
import derti.oculus.api.CloseReason;
import derti.oculus.api.NpcSkin;
import derti.oculus.api.OculusNpcApi;
import derti.oculus.applications.bank.BankManager;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.TalkCamera.Shot;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.config.Text;
import derti.oculus.gui.GuiManager;
import derti.oculus.gui.OculusMenu;
import derti.oculus.gui.applications.CatalogMenu;
import derti.oculus.hud.ActionBar;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * One player talking to a mechanic. The player really stands where they stood all the time; only
 * their client looks through a {@link TalkCamera} and sees a double in their place. Nothing of it is
 * visible to others, except that the mechanic turns to the player and moves his hands.
 */
final class Conversation {

    /** The slot held meanwhile. The wheel goes to a neighbour of it, keys 1-5 to the answers. */
    static final int NEUTRAL_SLOT = 6;

    private static final int TO_WIDE = 26;
    private static final int BETWEEN = 16;
    private static final int BACK = 14;
    /** The client looks through the first camera by then, so another one can take over. */
    private static final int SCENE_AT = 6;
    /** While the button is held, the client repeats the click every four ticks. */
    private static final int CLICK_GAP = 6;
    private static final int REFRESH = 10;
    /** The client looks through the camera by then, so it does not see its own jump. */
    private static final int STEP_AT = 5;
    private static final int STEP_TICKS = 14;
    /** The implant is not in before he has worked for a while. */
    private static final int WORK_TICKS = NpcPose.TOOL_READY + 30;
    private static final int MENU_TIMEOUT = 60 * 20;

    private static final int ANSWER_WIDTH = 190;
    /** Ticks a plate can be read at least when nothing is said meanwhile. */
    private static final int PLATE_TICKS = 50;
    /** Ticks after he has begun to look at them with narrow eyes. */
    private static final int REMARK_AT = 14;
    /** Ticks a line stays besides those for its letters. */
    private static final int READING = 26;
    /** Ticks between two steps of the panel while it unfolds or folds. */
    private static final int UNFOLD = 3;

    /**
     * A piece of what he says that fits on the panel.
     *
     * @param first runs when he begins to say it
     * @param hold  ticks it stays longer than usual
     * @param zoom  percent
     * @param strange a voice from the box on her shoulder
     */
    private record Line(Markup words, String speaker, Acting acting, @Nullable Runnable first, int hold, int zoom, boolean strange) {

        Line(Markup words, String speaker, Acting acting, @Nullable Runnable first, int hold, int zoom) {
            this(words, speaker, acting, first, hold, zoom, false);
        }

        String text() {
            return words.text();
        }
    }

    private final JavaPlugin plugin;
    private final Player player;
    private final NpcFigure figure;
    private final NpcSettings settings;
    /** What was set up for this NPC when the conversation began. */
    private final NpcCard card;
    private final String name;
    private final Director director = new Director(ThreadLocalRandom.current());
    private final Workshop workshop;
    /** Since the last visit. */
    private long daysAway;
    private final ActionBar actionBar;
    /** Tells the player what was exchanged. */
    private final Consumer<Terms> dealt;
    private final TalkLook look;
    private final boolean pack;
    private final boolean woken;

    /** Where the player stands during the conversation; a step away from {@link #came} if that was too near. */
    private final Location stood;
    private final Location came;
    private final boolean flew;
    private final int slot;
    private final Location stands;
    private final TalkCamera camera;
    private final Interaction clicks;
    private final Mannequin twin;
    private final TalkPlate plate;

    private final Deque<Line> lines = new ArrayDeque<>();
    private Runnable afterwards = () -> { };
    private @Nullable Line line;
    /** Letters that are shown, and how far he really is: a cue comes at its letter. */
    private int spoken;
    private double said;
    private int lineAge;
    private int cue;
    private int pause;
    private double speed;
    /** Ticks since everything of the line was said and done. */
    private int doneAge;
    /** Ticks until a gesture that ends by itself gives way to the one of the line. */
    private int aside;
    private @Nullable TalkScreen screen;
    private boolean choosing;
    private List<String> asked = List.of();
    private IntConsumer picked = index -> { };
    /** Of {@link #asked}: what is dim, and the one that turns the page; -1: there is none. */
    private List<Boolean> dim = List.of();
    private int turns = -1;
    /** The one that is chosen and still to be seen; -1: none. */
    private int kept = -1;
    /** What the player has asked in this conversation, see {@link Choices#key}. */
    private final Set<String> heard = new HashSet<>();
    /** Which questions to the mechanic are open, see {@link Workshop#ASIDE}; empty: the first ones. */
    private String opened = "";
    /** The keys are explained once in a conversation. */
    private boolean explained;
    private boolean explains;
    /** Ticks the panel has unfolded; -1: there is none. */
    private int panel;
    /** The question on the panel while the player chooses; empty: which keys to use. */
    private String prompt = "";
    /** When the player does not choose. */
    private Runnable silence = () -> { };
    /** Another plugin that leads the conversation. */
    private @Nullable TalkSession guide;
    private @Nullable CloseReason reason;
    /** What must not be called from inside of a call of that plugin. */
    private @Nullable Runnable soon;
    private int idle;
    /** Topics that led to this one. */
    private final List<String> trail = new ArrayList<>();
    /** Whether they had talked before this conversation. */
    private boolean met;
    /** Only some lines are played, to see how they look, and what happens after that. */
    private boolean rehearsal;
    private @Nullable Runnable curtain;
    /** The box on her shoulder may say something during the next lines. */
    private boolean listens;
    /** He goes somewhere, and there it goes on. */
    private @Nullable Errand errand;
    /** The firmware or theme he talks about, and what he wants for that or for his work. */
    private String firmware = "";
    private int price;
    /** He despises whoever is full of mycelium. */
    private final boolean scorn;
    /** The catalogue is open, or will be as soon as the camera is there. */
    private boolean browsing;
    private @Nullable Lens lens;
    /** The window of the catalogue that was open last, and since when. */
    private @Nullable OculusMenu shelf;
    private int shelfAge;
    /** The button of the catalogue was pressed; it goes away before that happens. */
    private @Nullable Runnable leafed;
    private int choice;
    private int menuAge;
    private boolean leaving;
    private boolean stepping;
    private int worked;
    private boolean twinShown;
    private boolean installed;
    /** He has already said what he thinks of whoever took out the implant. */
    private boolean scolded;
    private int age;
    private int clickedAt;
    private final SkinLibrary skins;
    /** The player's skin for {@link GiftScene}, asked for in time; empty: nobody here holds out anything. */
    private final String models;
    private @Nullable GiftScene scene;
    private @Nullable CheckupScene checkup;
    /** An implant is taken out. */
    private @Nullable ExtractionScene extraction;
    /** Pays for it and takes it out; {@code null}: that is done. */
    private @Nullable Supplier<@Nullable String> pulled;
    /** What comes after it, with the id of what he says when it could not be done after all. */
    private Consumer<@Nullable String> extracted = problem -> { };
    /** What the player gives for that instead of money. */
    private NpcSettings.@Nullable Find find;
    /** Gerbi on the shoulders of the player; {@code null}: somebody else, or the player has no pack. */
    private @Nullable PerchScene perch;
    /** He jumps off, and only then it is over. */
    private boolean parting;
    /** The merchant does not feel the mycelium of the player, because of a tincture. */
    private final boolean silent;
    /** What he says in the scene when the player does not want it, and ticks since he began with the first of it. */
    private final Deque<String> remarks = new ArrayDeque<>();
    private int remarkAge;
    /** What comes after it, and what the player is told then. */
    private Runnable afterScene = () -> { };
    private @Nullable Terms untold;
    private boolean forward;
    private boolean backward;
    private boolean jump;
    private boolean sneak;

    Conversation(JavaPlugin plugin, Player player, NpcFigure figure, NpcCard card, Location npcFeet, NpcSettings settings,
                 Workshop workshop, ActionBar actionBar, CameraPackets packets, boolean pack, SkinLibrary skins, Consumer<Terms> dealt) {
        this.dealt = dealt;
        this.skins = skins;
        models = pack ? skins.wear(skin(player)) : "";
        silent = card.isMerchant() && workshop.silenced(player);
        this.plugin = plugin;
        this.player = player;
        this.figure = figure;
        this.settings = settings;
        this.card = card;
        name = card.name().isEmpty() ? settings.name() : card.name();
        this.workshop = workshop;
        price = settings.curePrice();
        scorn = workshop.scorns(player);
        this.actionBar = actionBar;
        this.pack = pack;
        look = TalkLook.of(card.style(), workshop.theme(player));
        plate = new TalkPlate(player, look, pack);
        stands = npcFeet.clone();
        came = player.getLocation();
        boolean climbs = pack && settings.cameraMoves() && figure.build() == NpcPose.Build.STUMP;
        TalkCamera.Frame frame = climbs ? TalkCamera.Frame.PERCHED : figure.build().frame;
        Location back = StepBack.find(player, npcFeet, frame);
        stood = back == null ? came : back;
        flew = player.isFlying();
        slot = player.getInventory().getHeldItemSlot();
        Input input = player.getCurrentInput();
        forward = input.isForward();
        backward = input.isBackward();
        jump = input.isJump();
        sneak = input.isSneak();

        player.closeInventory();
        player.clearActiveItem();
        player.getInventory().setHeldItemSlot(NEUTRAL_SLOT);
        actionBar.hold(player);
        camera = new TalkCamera(plugin, player, stood, npcFeet, frame, packets);
        clicks = catchClicks();
        twin = twin(npcFeet);
        woken = figure.asleep();
        figure.attend(player);
        if (climbs) {
            perch = new PerchScene(plugin, player, figure, camera, skins, worn(), stood, npcFeet, settings, workshop.scarred(player));
        }
        quiet();
    }

    private String worn() {
        return skins.ready(models) ? models : SkinLibrary.USUAL;
    }

    /** The dialogue an admin has written, or the one from the config. */
    void greet() {
        begin();
        met = workshop.memory().met(player, figure.npc().id());
        workshop.memory().meet(player, figure.npc().id());
        if (card.speaks()) {
            if (silent) { // he does not wait as he does for others: he looks who that is
                play(written(workshop.variant("silent")), () -> choose(NpcCard.START));
            } else {
                topic(NpcCard.START);
            }
            return;
        }
        Workshop.Greeting greeting = workshop.greet(player);
        daysAway = greeting.days();
        if (woken && !scorn) {
            add("wake", null);
        }
        say(scorn ? "greeting" : greeting.id(), this::ask);
    }

    /** Lines of the config, as somebody says them whose gestures are in the text. */
    private List<NpcCard.Line> written(String id) {
        List<String> texts = settings.speech().getOrDefault(id, List.of());
        if (NpcSettings.ONE_OF.contains(id) && !texts.isEmpty()) {
            texts = List.of(texts.get(ThreadLocalRandom.current().nextInt(texts.size())));
        }
        return texts.stream().map(NpcCard.Line::of).toList();
    }

    /** Goes on where it stopped when he went away. */
    void resume(Errand from) {
        begin();
        installed = from.installed();
        curtain = from.curtain();
        rehearsal = from.rest().rehearsal();
        met = from.rest().met();
        trail.addAll(from.rest().trail());
        heard.addAll(from.rest().heard());
        play(from.rest().lines(), from.rest().topic(), from.rest().answer());
    }

    private void begin() {
        if (look.sheet()) {
            play(rustle());
        }
    }

    private @Nullable SoundSpec rustle() {
        return switch (look.style()) {
            case PAPER -> settings.paper();
            case CLOAK -> settings.cloak();
            default -> settings.grim();
        };
    }

    Player player() {
        return player;
    }

    NpcFigure figure() {
        return figure;
    }

    // ── what the player's client sees ────────────────────────────

    /** The camera is always inside of this box, so a click hits it wherever the camera looks. */
    private Interaction catchClicks() {
        double reach = 0;
        double low = 0;
        double high = 0;
        for (Location place : camera.places()) {
            reach = Math.max(reach, Math.max(Math.abs(place.getX() - stood.getX()), Math.abs(place.getZ() - stood.getZ())));
            low = Math.min(low, place.getY() - stood.getY());
            high = Math.max(high, place.getY() - stood.getY());
        }
        float width = (float) (reach + 2) * 2;
        float height = (float) (high - low + 4);
        Interaction box = stood.getWorld().spawn(stood.clone().add(0, low - 2, 0), Interaction.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setInteractionWidth(width);
            created.setInteractionHeight(height);
        });
        player.showEntity(plugin, box);
        return box;
    }

    private Mannequin twin(Location npcFeet) {
        Location place = came.clone();
        place.setDirection(npcFeet.toVector().subtract(stood.toVector()).setY(0));
        place.setPitch(0);
        return stood.getWorld().spawn(place, Mannequin.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setProfile(ResolvableProfile.resolvableProfile(player.getPlayerProfile()));
            created.setSkinParts(player.getClientOption(ClientOption.SKIN_PARTS));
            created.setMainHand(player.getClientOption(ClientOption.MAIN_HAND));
            created.setDescription(null);
            created.setImmovable(true);
            created.setGravity(false);
            created.setInvulnerable(true);
            created.setCollidable(false);
            created.setSilent(true);
            created.setBodyYaw(place.getYaw());
            EntityEquipment worn = created.getEquipment();
            for (EquipmentSlot part : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                worn.setItem(part, player.getInventory().getItem(part).clone(), true);
            }
        });
    }

    // ── what is said ─────────────────────────────────────────────

    private void say(String id, Runnable then) {
        say(id, null, then);
    }

    private void say(String id, @Nullable Runnable first, Runnable then) {
        add(id, first);
        afterwards = then;
        next();
    }

    private void add(String usual, @Nullable Runnable first) {
        String id = scorn && settings.speech().containsKey(usual + NpcSettings.SCORN) ? usual + NpcSettings.SCORN : usual;
        List<String> texts = settings.speech().getOrDefault(id, List.of());
        boolean one = NpcSettings.ONE_OF.contains(id) && !texts.isEmpty();
        int begin = one ? ThreadLocalRandom.current().nextInt(texts.size()) : 0;
        Runnable once = first;
        for (int i = begin; i < (one ? begin + 1 : texts.size()); i++) {
            Acting acting = Acting.of(id, i, settings.cameraMoves());
            for (Markup piece : pieces(Markup.parse(fill(texts.get(i))))) {
                lines.add(new Line(piece, name, acting, once, 0, card.zoom()));
                once = null;
            }
        }
        if (once != null) { // nothing to say, but something to do
            once.run();
        }
    }

    private List<Markup> pieces(Markup words) {
        return words.split(pieces(words.text()));
    }

    /** The usual line above the hotbar, without the pack, is only one. */
    private List<String> pieces(String text) {
        return pack ? NpcSettings.pieces(text, look.style().rows, look.style().letters) : NpcSettings.pieces(text, 1, NpcSettings.LINE);
    }

    private String fill(String text) {
        return workshop.fill(text, player, daysAway, firmware, price).replace("<find>", find == null ? "" : find.label())
                .replace("<finds>", String.join(", ", settings.removal().finds().stream().map(NpcSettings.Find::label).toList()));
    }

    private void next() {
        line = lines.poll();
        lineAge = 0;
        spoken = 0;
        said = 0;
        cue = 0;
        pause = 0;
        speed = 1;
        doneAge = 0;
        aside = 0;
        if (line == null) {
            act(Gesture.STAND);
            Runnable then = afterwards;
            afterwards = () -> { };
            then.run();
        } else {
            show(line.acting().shot(), line.zoom());
        }
    }

    /** Whatever hangs in front of the camera is only right for the place it was made for. */
    private void show(Shot shot, int zoom) {
        if (camera.shot() != shot || shot != Shot.FACE && camera.zoom() != zoom) {
            clearScreen();
            if (choosing || browsing || line == null || shot == Shot.FACE || camera.shot() == Shot.EYES) {
                quiet(); // otherwise the next words are there at once
            }
            camera.go(shot, camera.shot() == Shot.EYES ? TO_WIDE : BETWEEN, zoom);
        }
    }

    private void clearScreen() {
        if (screen != null) {
            screen.closeMenu();
            screen = null;
        }
    }

    private TalkScreen screen() {
        if (screen == null) {
            screen = new TalkScreen(plugin, player, camera.place(), look, pack);
        }
        return screen;
    }

    private void speak(Line now) {
        Gesture gesture = now.acting().gesture();
        if (lineAge == 0) {
            act(gesture);
            if (perch != null) {
                perch.speaker(now.speaker().equals(player.getName()));
            }
            if (!now.text().isEmpty()) {
                figure.mutter(settings);
            }
            if (now.first() != null) {
                now.first().run();
            }
        }
        lineAge++;
        if (now.strange() && !complete(now)) {
            figure.transmit();
        }
        if (aside > 0 && --aside == 0) {
            act(gesture);
        }
        int before = spoken;
        int length = now.text().length();
        int heard = (int) said;
        proceed(now.words());
        if (length > 0) {
            boolean listens = now.strange() || now.speaker().equals(player.getName());
            figure.utter(player, listens ? "" : now.text(), listens ? 0 : heard, listens ? 0 : (int) said);
        }
        spoken = pack ? Math.max(spoken, (int) said) : length;
        if (spoken != before || lineAge % REFRESH == 0) {
            write(now);
        }
        if (spoken != before && lineAge % 3 == 1) {
            SoundSpec foreign = now.strange() ? settings.radio().sounds().get("voice") : null;
            if (foreign != null) {
                play(foreign);
            } else {
                letter();
            }
        }
        if (gesture == Gesture.WORK && ++worked >= NpcPose.TOOL_READY && (worked - NpcPose.TOOL_READY) % 14 == 0) {
            play(settings.work());
            player.spawnParticle(Particle.ELECTRIC_SPARK, stood.clone().add(0, 1.7, 0), 6, 0.2, 0.15, 0.2, 0.05);
        }
        // Long enough to read it, for those who do not click.
        if (complete(now) && ++doneAge > READING + length + now.hold() && !busy(now)) {
            next();
        }
    }

    /** One tick of talking: letters up to the next cue, and the cue. */
    private void proceed(Markup words) {
        if (pause > 0) {
            pause--;
            return;
        }
        said = Math.min(words.text().length(), said + settings.lettersPerSecond() / 20.0 * speed);
        while (cue < words.cues().size() && pause == 0 && words.cues().get(cue).at() <= said) {
            Markup.Cue now = words.cues().get(cue++);
            said = now.pause() > 0 ? now.at() : said;
            pause = now.pause();
            speed = now.speed() > 0 ? now.speed() : speed;
            gesture(now);
        }
    }

    private void gesture(Markup.Cue now) {
        if (now.gesture() != null) {
            act(now.gesture());
            aside = now.gesture().ticks;
        }
    }

    private void act(Gesture gesture) {
        figure.perform(player, gesture);
        if (perch != null) {
            perch.act(gesture);
        }
    }

    private boolean complete(Line now) {
        return said >= now.text().length() && cue >= now.words().cues().size() && pause == 0;
    }

    /** The player does not want to wait: all the words, and the last gesture of them. */
    private void complete(Markup words) {
        words.cues().stream().skip(cue).filter(left -> left.gesture() != null).reduce((first, second) -> second).ifPresent(this::gesture);
        cue = words.cues().size();
        pause = 0;
        said = words.text().length();
        spoken = words.text().length();
    }
    /** The last words of the operation wait for his hands. */
    private boolean busy(Line said) {
        return said.acting().gesture() == Gesture.WORK && lines.isEmpty() && worked < WORK_TICKS;
    }

    private void write(Line said) {
        if (said.text().isEmpty()) {
            quiet();
        } else {
            boolean next = complete(said) && !busy(said) && doneAge / REFRESH % 2 == 0;
            actionBar.held(player, TalkText.speech(look, said.speaker(), said.text(), spoken, next, pack));
        }
    }

    /** Only the panel, as far as it has unfolded. */
    private void quiet() {
        int step = Math.floorDiv(panel, UNFOLD);
        actionBar.held(player, !pack || step < 0 ? Component.empty() : TalkText.panel(look, step));
    }

    /** One tick of the panel. It is there for words: while the player only chooses, and when the camera goes back, it folds. */
    private void unfold(boolean open) {
        int before = Math.floorDiv(panel, UNFOLD);
        panel = Math.clamp(panel + (open ? 1 : -1), -1, TalkText.OPEN * UNFOLD);
        if (pack && Math.floorDiv(panel, UNFOLD) != before) {
            quiet();
        }
    }

    private boolean unfolded() {
        return !pack || panel == TalkText.OPEN * UNFOLD;
    }

    // ── answers ──────────────────────────────────────────────────

    /** An answer as the player sees it. @param known whether they have heard already what follows; @param does more than a question */
    private record Choice(String label, boolean known, boolean does, Runnable then) {
    }

    private void ask() {
        price = settings.curePrice();
        ask(Workshop.ASIDE.getOrDefault(opened, workshop.options(player)));
    }

    private void ask(List<String> answers) {
        present(answers.stream().map(option -> {
            String label = label(option);
            boolean opens = Workshop.ASIDE.containsKey(option) || option.equals("back"); // only other questions
            return new Choice(label, known(option), !opens && !Workshop.asks(option), opens ? () -> answer(option) : () -> aloud(label, () -> answer(option)));
        }).toList(), answers.size() - 1, 0, () -> answer("bye"));
    }

    /** Whether the mechanic has nothing new to say to it. */
    private boolean known(String option) {
        return Workshop.ASIDE.containsKey(option) ? Workshop.ASIDE.get(option).stream().allMatch(each -> each.equals("back") || known(each))
                : Workshop.asks(option) && heard.contains(key(option));
    }

    /** What he would say to it: about the harm he says more every time. */
    private String key(String option) {
        return option.equals("harm") && !scorn ? Workshop.harm(workshop.doubts(player) + 1, settings) : option;
    }

    /** At most {@link Choices#MOST} of them at once. @param leaving the one that is always there, the last one; -1: none */
    private void present(List<Choice> all, int leaving, int page, Runnable unanswered) {
        List<Integer> shown = Choices.page(all.size(), index -> all.get(index).known(), leaving, page);
        List<String> labels = shown.stream().map(each -> Text.fit(each == Choices.MORE ? label("more") : all.get(each).label(), ANSWER_WIDTH)).toList();
        ask("", labels, index -> {
            if (shown.get(index) == Choices.MORE) {
                present(all, leaving, page + 1, unanswered);
            } else {
                all.get(shown.get(index)).then().run();
            }
        }, unanswered);
        dim = shown.stream().map(each -> each != Choices.MORE && each != leaving && all.get(each).known()).toList();
        turns = shown.indexOf(Choices.MORE);
        choice = Choices.first(shown, leaving, index -> !all.get(index).does(), index -> all.get(index).known());
    }

    /** What the player has chosen, in their own voice. */
    private void aloud(String words, Runnable then) {
        if (!settings.playerSpeaks()) {
            then.run();
            return;
        }
        Acting listening = new Acting(Shot.FACE, Gesture.STAND);
        for (Markup piece : pieces(Markup.parse(OculusNpcApi.escape(words)))) {
            lines.add(new Line(piece, player.getName(), listening, null, 0, NpcCard.ZOOM_USUAL));
        }
        afterwards = then;
        next();
    }

    private void ask(String question, List<String> labels, IntConsumer then, Runnable unanswered) {
        prompt = question;
        asked = labels;
        dim = labels.stream().map(each -> false).toList();
        turns = -1;
        choice = 0;
        picked = then;
        silence = unanswered;
        choosing = true;
        kept = -1;
        explains = !explained;
        menuAge = 0;
        show(Shot.FACE, NpcCard.ZOOM_USUAL);
    }

    private void choose() {
        if (kept >= 0) {
            if (screen == null || screen.gone()) {
                pick(kept);
            }
            return;
        }
        if (menuAge == 0) {
            screen().openMenu(asked, dim, Math.min(choice, asked.size() - 1));
            explained = true;
        }
        if (menuAge % REFRESH == 0 && !(prompt.isEmpty() && !explains)) {
            actionBar.held(player, prompt.isEmpty() ? TalkText.hint(look, name, settings.hint(), pack)
                    : TalkText.speech(look, name, prompt, prompt.length(), false, pack));
        } else if (menuAge == 0 && !pack) {
            quiet();
        }
        if (++menuAge > MENU_TIMEOUT) {
            closeMenu();
            silence.run();
        }
    }

    private String label(String option) {
        // Whoever has asked it twice does not believe him any more.
        return fill(settings.options().get(option.equals("harm") && workshop.doubts(player) >= 2 ? "harm-again" : option));
    }

    private void showPlate(String id, List<String> lines, int seconds) {
        plate.show(fill(settings.toasts().get(id).title()), lines, id.equals("installed") ? "info" : "done", seconds);
    }

    /** One that an admin has written. */
    private void showPlate(NpcCard.Plate written) {
        play(look.sheet() ? rustle() : settings.plate());
        plate.show(fill(written.title()), fill(written.text()).lines().toList(), written.sign(), written.seconds());
    }

    /** The plate that tells what was done. */
    private void done(String id) {
        play(settings.installed());
        showPlate(id, settings.toasts().get(id).lines().stream().map(this::fill).toList(), settings.toastSeconds());
    }

    private void refuse(String why) {
        say(why, this::ask);
    }

    /** What was chosen happens now. */
    private void pick(int chosen) {
        closeMenu();
        picked.accept(chosen);
    }

    private void closeMenu() {
        choosing = false;
        kept = -1;
        if (screen != null) {
            screen.closeMenu();
        }
    }

    private void answer(String option) {
        heard.add(key(option));
        switch (option) {
            case "talk", "people" -> {
                opened = option;
                ask();
            }
            case "back" -> {
                opened = opened.equals("people") ? "talk" : "";
                ask();
            }
            case "who" -> say(option, this::ask);
            case "harm" -> say(scorn ? "harm" : workshop.doubt(player), this::ask); // he tells secrets only to those he likes
            case "cure" -> say("cure-offer", () -> ask(List.of("cure-yes", "refuse")));
            case "cure-yes" -> pay(() -> work("cure-work", this::cure));
            case "upgrade" -> say("upgrade-offer", this::browse);
            case "diagnose" -> say("diagnose", this::examine);
            case "dose" -> {
                price = settings.tincture().price();
                pay(() -> {
                    String result = workshop.sellTincture(player);
                    if (result.equals("tincture-sold")) {
                        say(result, () -> done("tincture"), this::ask);
                    } else {
                        refuse(result);
                    }
                });
            }
            case "cut" -> {
                price = settings.purge().price();
                pay(() -> work("purge-work", this::purge));
            }
            case "leave-it" -> refuse("left-alone");
            case "gerbi", "merchant" -> say("about-" + option, this::ask);
            case "amelie" -> say(workshop.aboutAmelie(player), this::ask);
            case "amelie-news" -> say(option, () -> workshop.promise(player), this::ask);
            case "refuse" -> refuse("declined");
            case "install" -> {
                if (workshop.hasImplant(player)) {
                    say("already", this::ask);
                } else {
                    boolean angry = workshop.scarred(player) && (scolded || workshop.notices());
                    Runnable work = () -> work(angry ? "install-angry" : "install", () -> say(angry ? "installed-angry" : "installed", this::install, this::ask));
                    Runnable begin = workshop.overgrown(player) ? () -> say("overgrown", work) : work; // he has seen better heads, but it is not his
                    if (angry && !scolded) { // somebody else has been at his work
                        scolded = true;
                        say("scarred", begin);
                    } else {
                        begin.run();
                    }
                }
            }
            default -> say("bye", this::leave);
        }
    }

    // ── what is in the head of the player ────────────────────────

    /** He comes up to them; without the pack he only looks from where he is. */
    private void examine() {
        CheckupScene.Finding finding = workshop.examine(player);
        if (pack && settings.cameraMoves() && figure.build().human() && figure.minds(player)) {
            clearScreen();
            actionBar.held(player, Component.empty());
            remarks.clear();
            remarkAge = 0;
            written("diagnose-look").forEach(line -> pieces(Markup.parse(fill(line.text()))).forEach(piece -> remarks.add(piece.text())));
            checkup = new CheckupScene(plugin, player, figure, camera, skins, worn(), stood, stands, settings, finding, workshop.mushroom(), workshop.scarred(player));
            afterScene = () -> tell(finding);
        } else {
            say("diagnose-look", () -> tell(finding));
        }
    }

    private void endCheckup() {
        if (checkup != null) {
            remarks.clear();
            checkup.remove();
            checkup = null;
        }
    }

    // ── an implant is taken out ──────────────────────────────────

    /** He names his price, and the player chooses what to pay with. */
    private void remove(Runnable then) {
        String problem = workshop.idle(player);
        price = settings.removal().price();
        if (problem != null) {
            say(problem, then);
        } else {
            say("removal-offer", () -> bargain(then));
        }
    }

    private void bargain(Runnable then) {
        List<String> labels = new ArrayList<>(List.of(label("removal-pay")));
        List<NpcSettings.Find> finds = workshop.finds(player);
        for (NpcSettings.Find each : finds) {
            find = each;
            labels.add(label("removal-give"));
        }
        find = null;
        boolean asks = finds.isEmpty() && !settings.removal().finds().isEmpty();
        if (asks) {
            labels.add(label("removal-finds"));
        }
        labels.add(label("removal-refuse"));
        IntConsumer chosen = index -> aloud(labels.get(index), () -> {
            if (index == labels.size() - 1) {
                say("removal-declined", then);
            } else if (asks && index == 1) {
                say("removal-finds", () -> bargain(then));
            } else {
                find = index == 0 ? null : finds.get(index - 1);
                String problem = workshop.hinders(player, find);
                if (problem != null) {
                    say(problem, then);
                } else {
                    extract(failed -> {
                        if (failed == null) {
                            say("removed", () -> done("removed"), then);
                        } else {
                            say(failed, then);
                        }
                    });
                }
            }
        });
        List<Choice> all = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            int index = i;
            all.add(new Choice(labels.get(i), false, !asks || i != 1, () -> chosen.accept(index)));
        }
        present(all, all.size() - 1, 0, () -> leave(CloseReason.TIMEOUT));
    }

    /** As a scene; without the pack he only works. */
    private void extract(Consumer<@Nullable String> then) {
        NpcSettings.Find gives = find;
        Supplier<@Nullable String> pull = () -> {
            String problem = workshop.remove(player, gives, name);
            installed &= problem != null;
            return problem;
        };
        if (pack && settings.cameraMoves() && figure.build().human() && figure.minds(player)) {
            clearScreen();
            actionBar.held(player, Component.empty());
            remarks.clear();
            remarkAge = 0;
            written("removal-look").forEach(line -> pieces(Markup.parse(fill(line.text()))).forEach(piece -> remarks.add(piece.text())));
            pulled = pull;
            extracted = then;
            extraction = new ExtractionScene(plugin, player, figure, camera, skins, worn(), stood, stands, settings);
        } else {
            work("removal-work", () -> then.accept(pull.get()));
        }
    }

    /** One tick of that. */
    private void perform(ExtractionScene now) {
        if (now.works()) {
            remark();
        }
        boolean goesOn = now.tick();
        if (now.out() && pulled != null) {
            actionBar.held(player, Component.empty());
            goesOn &= pull();
        }
        if (!goesOn) {
            finish();
        }
    }

    /** It is out now, and only now it is paid. @return false when something has changed meanwhile: then it is over */
    private boolean pull() {
        String problem = pulled == null ? null : pulled.get();
        pulled = null;
        if (problem != null) {
            Consumer<@Nullable String> then = extracted;
            extracted = nothing -> then.accept(problem);
        }
        return problem == null;
    }

    private void finish() {
        if (pulled != null) { // the player does not want to see the rest of it
            pull();
        }
        endExtraction();
        extracted.accept(null);
    }

    /** Whoever goes away before it is out keeps the implant and what they wanted to give for that. */
    private void endExtraction() {
        pulled = null;
        if (extraction != null) {
            remarks.clear();
            actionBar.held(player, Component.empty());
            extraction.remove();
            extraction = null;
        }
    }

    /** What he has found, and then the player decides what becomes of it. */
    private void tell(CheckupScene.Finding finding) {
        List<String> ways = workshop.treatments(player);
        boolean cuts = ways.contains("cut");
        boolean doses = ways.contains("dose");
        Runnable then;
        if (finding == CheckupScene.Finding.VIRUS && settings.cure()) {
            then = () -> ask(List.of("cure-yes", "refuse"));
        } else if (cuts || doses) {
            then = () -> say(cuts && doses ? "offer-both" : cuts ? "offer-cut" : "tincture-offer", () -> ask(ways));
        } else {
            then = this::ask;
        }
        price = finding == CheckupScene.Finding.VIRUS ? settings.curePrice() : settings.tincture().price();
        if (finding == CheckupScene.Finding.CLEAN && workshop.scarred(player)) { // so near he cannot overlook it
            say(scolded ? "diagnose-clean" : "scarred", then);
            scolded = true;
            return;
        }
        String id = finding.name().toLowerCase(java.util.Locale.ROOT);
        say((finding == CheckupScene.Finding.FIGHT || finding == CheckupScene.Finding.EARLY ? "found-" : "diagnose-") + id, then);
    }

    /** He looks whether they could pay his price, and begins. */
    private void pay(Runnable then) {
        BankManager.Payment payment = workshop.afford(player, price);
        if (payment == BankManager.Payment.OK) {
            then.run();
        } else {
            refuse(Workshop.refusal(payment));
        }
    }

    private void work(String id, Runnable then) {
        worked = 0;
        say(id, then);
    }

    /** He is paid only now: whoever leaves in the middle keeps the money and the virus. */
    private void cure() {
        String result = workshop.cure(player);
        if (result.equals("cured")) {
            say(result, () -> done("cured"), this::ask);
        } else {
            refuse(result);
        }
    }

    private void purge() {
        String result = workshop.purge(player);
        if (result.equals("purged")) {
            say(result, () -> done("purged"), this::ask);
        } else {
            refuse(result);
        }
    }

    // ── the catalogue ────────────────────────────────────────────

    private void browse() {
        if (pack) {
            browsing = true;
            show(Shot.FACE, NpcCard.ZOOM_USUAL);
            return;
        }
        List<Offer> goods = workshop.goods(player).stream()
                .filter(each -> each.state() == Offer.State.FOR_SALE || each.state() == Offer.State.OWNED).limit(4).toList();
        List<String> labels = new ArrayList<>(goods.stream().map(each -> Text.fit(each.state() == Offer.State.OWNED ? each.name()
                : each.name() + ": " + BankManager.format(each.price()), ANSWER_WIDTH)).toList());
        labels.add(label("refuse"));
        ask("", labels, index -> {
            if (index == goods.size()) {
                answer("refuse");
            } else {
                take(goods.get(index));
            }
        }, () -> answer("bye"));
    }

    private void leaf() {
        OculusMenu open = GuiManager.menuOf(player.getOpenInventory());
        if (lens == null) {
            actionBar.held(player, Component.empty()); // the catalogue says itself what to do
            lens = new Lens(plugin, player, Lens.Kind.HOLOGRAM);
            shelf = workshop.catalogue(player, goods -> leafed = () -> take(goods), () -> leafed = this::ask);
            shelfAge = 0;
            player.openInventory(shelf.getInventory());
            play(clicks().confirm());
        } else if (leafed == null && !(open instanceof CatalogMenu)) { // the player has closed it
            leafed = this::ask;
        } else if (open != shelf) {
            shelf = open;
            shelfAge = 0;
        } else if (++shelfAge > MENU_TIMEOUT) {
            leafed = () -> answer("bye");
        }
        if (leafed != null) {
            Runnable then = leafed;
            endShelf();
            then.run();
        } else {
            lens.tick();
        }
    }

    private void endShelf() {
        browsing = false;
        leafed = null;
        shelf = null;
        if (lens != null) {
            if (GuiManager.menuOf(player.getOpenInventory()) instanceof CatalogMenu) {
                player.closeInventory();
            }
            lens.stop();
            lens = null;
        }
    }

    private void take(Offer goods) {
        firmware = goods.name();
        price = goods.price();
        if (goods.state() == Offer.State.OWNED) {
            workshop.wear(player, goods);
            say("designed", () -> done("designed"), this::ask);
            return;
        }
        pay(() -> work("upgrade-work", () -> {
            BankManager.Payment payment = workshop.buy(player, goods);
            if (payment != BankManager.Payment.OK) {
                refuse(Workshop.refusal(payment));
                return;
            }
            String said = goods.kind() == Offer.Kind.FIRMWARE ? "upgraded" : "designed";
            say(said, () -> done(said), this::ask);
        }));
    }

    /** The activation itself waits for the end of the conversation; if the player leaves, for the next join. */
    private void install() {
        installed |= workshop.install(player);
        done("installed");
    }

    /** Whether the implant was put in during this conversation. */
    boolean installed() {
        return installed;
    }

    // ── written by an admin ──────────────────────────────────────

    private void topic(String id) {
        NpcCard.Topic topic = card.topic(id);
        if (topic.empty()) {
            leave(CloseReason.FINISHED);
        } else {
            play(said(topic.lines()), id, null);
        }
    }

    /** Without the lines that are not for this player now. */
    private List<NpcCard.Line> said(List<NpcCard.Line> written) {
        return written.stream().filter(each -> workshop.memory().holds(each.when(), player, met)).toList();
    }

    private void choose(String id) {
        Predicate<NpcCard.Answer> open = answer -> workshop.memory().open(answer.terms(), player, met);
        List<NpcCard.Answer> answers = card.topic(id).answers().stream().filter(answer -> !answer.text().isBlank()).filter(open).toList();
        if (answers.isEmpty()) {
            leave(CloseReason.FINISHED);
            return;
        }
        List<Choice> all = new ArrayList<>();
        for (NpcCard.Answer answer : answers) {
            String text = Markup.parse(fill(answer.text())).text();
            Runnable then = () -> {
                heard.add(Choices.key(id, answer));
                deal(id, answer);
            };
            boolean opens = NpcCard.leads(answer) && answer.reply().isEmpty() && card.topic(answer.then()).lines().isEmpty(); // only more questions
            all.add(new Choice(text, Choices.known(card, id, answer, heard, open), Choices.does(answer), opens ? then : () -> aloud(text, then)));
        }
        int leaving = Choices.leaving(answers);
        if (silent && id.equals(NpcCard.START)) { // before the one with which they go
            String wonders = label("silent-ask");
            all.add(leaving < 0 ? all.size() : leaving, new Choice(wonders, heard.contains(wonders), false, () -> aloud(wonders, () -> {
                heard.add(wonders);
                play(written("silent-why"), () -> choose(id));
            })));
            leaving += leaving < 0 ? 0 : 1;
        }
        present(all, leaving, 0, () -> leave(CloseReason.TIMEOUT));
    }

    /** They exchange before he says anything to it, so whoever leaves in the middle has lost nothing. */
    private void deal(String id, NpcCard.Answer answer) {
        Terms terms = answer.terms();
        boolean shown = offers(terms);
        String problem = shown ? workshop.memory().problem(player, terms) : workshop.memory().trade(player, terms, name);
        if (problem != null) {
            refuse(problem, id);
            return;
        }
        onward();
        Runnable then = () -> play(said(answer.reply()), id, answer);
        if (shown) {
            offer(id, terms, then);
            return;
        }
        workshop.memory().remember(player, terms);
        if (terms.trades()) {
            play(settings.plate());
            dealt.accept(terms);
        }
        then.run();
    }

    /** Gerbi goes somewhere else before he answers. */
    private void onward() {
        if (perch != null) {
            perch.onward();
            if (camera.far(perch.hangs(), BETWEEN)) { // all of him has to be seen when he hangs
                clearScreen();
            }
        }
    }

    private void refuse(String problem, String id) {
        director.away();
        say(problem, () -> choose(id));
    }

    // ── the merchant holds out what is to be bought ──────────────

    private boolean offers(Terms terms) {
        return figure.build() == NpcPose.Build.MERCHANT && !models.isEmpty() && settings.cameraMoves() && !terms.gives().item().isEmpty() && figure.minds(player) && figure.fist() != null;
    }

    /** They exchange when the player has taken it. */
    private void offer(String id, Terms terms, Runnable then) {
        clearScreen();
        actionBar.held(player, Component.empty());
        remarks.clear();
        afterScene = () -> choose(id);
        prompt = "";
        asked = List.of(label("take"), label("leave"));
        dim = List.of(false, false);
        turns = -1;
        kept = -1;
        explains = true; // it is a choice of its own, and it costs
        picked = index -> {
            if (index == 0) {
                take(id, terms, then);
            } else {
                spurn();
            }
        };
        silence = this::spurn;
        choice = 0;
        scene = new GiftScene(plugin, player, figure, camera, skins, worn(),
                Memory.item(terms.gives().item()), stood, settings, workshop.hasImplant(player), workshop.scarred(player));
    }

    private void take(String id, Terms terms, Runnable then) {
        String problem = workshop.memory().trade(player, terms, name);
        if (problem != null) { // something has changed while they were thinking
            endScene();
            refuse(problem, id);
            return;
        }
        workshop.memory().remember(player, terms);
        untold = terms;
        afterScene = then;
        actionBar.held(player, Component.empty());
        if (scene != null) {
            scene.decide(true);
        }
    }

    private void spurn() {
        actionBar.held(player, Component.empty());
        List<String> texts = settings.speech().getOrDefault(NpcSettings.REFUSED, List.of());
        if (!texts.isEmpty()) {
            String text = texts.get(ThreadLocalRandom.current().nextInt(texts.size()));
            pieces(Markup.parse(fill(text))).forEach(piece -> remarks.add(piece.text()));
        }
        remarkAge = 0;
        if (scene != null) {
            scene.decide(false);
        }
    }

    /** One tick of the scene. @return false when it is over */
    private boolean perform(GiftScene now) {
        boolean goesOn = now.tick();
        if (now.asks()) {
            if (!choosing) {
                choosing = true;
                menuAge = 0;
                screen = new TalkScreen(plugin, player, now.place(), look, pack);
            }
            choose();
            return goesOn;
        }
        return now.squints() >= REMARK_AT && remark() || goesOn;
    }

    /** What he says while he puts it away. @return false when nothing is left */
    private boolean remark() {
        String text = remarks.peek();
        if (text == null) {
            return false;
        }
        if (remarkAge++ == 0) {
            figure.mutter(settings);
        }
        int letters = (int) Math.min(text.length(), remarkAge * settings.lettersPerSecond() / 20.0);
        if (letters < text.length() && remarkAge % 3 == 1) {
            letter();
        }
        actionBar.held(player, TalkText.speech(look, name, text, letters, false, pack));
        if (remarkAge > text.length() * 20.0 / settings.lettersPerSecond() + READING + text.length()) {
            remarks.poll();
            remarkAge = 0;
        }
        return true;
    }

    static NpcSkin skin(Player player) {
        return player.getPlayerProfile().getProperties().stream().filter(property -> property.getName().equals("textures")).findFirst()
                .map(property -> new NpcSkin(property.getValue(), null, Skins.slim(property.getValue()))).orElse(NpcSkin.DEFAULT);
    }

    /** Also when the player leaves in the middle: what they have taken is paid. */
    private void endScene() {
        if (scene == null) {
            return;
        }
        if (choosing) {
            closeMenu();
        }
        clearScreen();
        remarks.clear();
        scene.remove();
        scene = null;
        if (untold != null) {
            twin.getEquipment().setItemInMainHand(Memory.item(untold.gives().item()), true);
            dealt.accept(untold);
            untold = null;
        }
    }

    /** All lines were said. @param answer that they belong to; {@code null}: to the topic itself */
    private void goOn(String id, NpcCard.@Nullable Answer answer) {
        if (rehearsal) {
            leave(CloseReason.FINISHED);
        } else if (answer == null) {
            choose(id);
        } else {
            act(answer, () -> {
                switch (answer.then()) {
                    case NpcCard.AGAIN -> choose(id);
                    case NpcCard.BACK -> choose(trail.isEmpty() ? id : trail.removeLast());
                    case NpcCard.END -> {
                        if (silent) {
                            play(written("silent-bye"), () -> leave(CloseReason.FINISHED));
                        } else {
                            leave(CloseReason.FINISHED);
                        }
                    }
                    default -> {
                        int before = trail.indexOf(answer.then());
                        if (before >= 0) { // it goes round
                            trail.subList(before, trail.size()).clear();
                        } else if (!answer.then().equals(id)) {
                            trail.add(id);
                        }
                        topic(answer.then());
                    }
                }
            });
        }
    }

    /** What cannot be done he refuses with the words of the mechanic. */
    private void act(NpcCard.Answer answer, Runnable then) {
        if (Catalog.ACTION_OPTIONS.stream().noneMatch(option -> option.id().equals(answer.action()))) {
            then.run();
            return;
        }
        if (answer.action().equals(Catalog.REMOVE)) {
            remove(then);
            return;
        }
        ActionResult possible = check(answer.action());
        if (possible == ActionResult.SUCCESS) {
            act(answer.action(), result -> then.run());
            return;
        }
        director.away();
        say(switch (answer.action()) {
            case Catalog.IMPLANT -> "already";
            case Catalog.CURE -> possible == ActionResult.CANCELLED ? "healthy" : "poor";
            default -> "upgrade-poor";
        }, then);
    }

    /** Only these lines, to see how they look. */
    void rehearse(List<NpcCard.Line> written) {
        begin();
        rehearsal = true;
        met = workshop.memory().met(player, figure.npc().id());
        play(written.size() == 1 ? written : said(written), NpcCard.START, null);
    }

    /** What happens when all of it is over, also after the errands. */
    void curtain(Runnable afterwards) {
        curtain = afterwards;
    }

    @Nullable Runnable curtain() {
        return curtain;
    }

    /** Where he goes now that this part of the conversation is over. */
    @Nullable Errand errand() {
        return errand;
    }

    /** Up to where he goes away; the rest is said there. Several points in a row are one way. */
    private void play(List<NpcCard.Line> written, String topic, NpcCard.@Nullable Answer answer) {
        int walk = 0;
        while (walk < written.size() && !written.get(walk).walks()) {
            walk++;
        }
        if (walk == written.size()) {
            listens = figure.radio() && (answer != null || !topic.equals(NpcCard.START)) && !rehearsal && !written.isEmpty();
            play(written, () -> goOn(topic, answer));
            return;
        }
        int there = walk;
        while (there < written.size() && written.get(there).walks()) {
            there++;
        }
        List<NpcCard.Step> way = written.subList(walk, there).stream().map(NpcCard.Line::step).toList();
        Errand.Rest rest = new Errand.Rest(card, written.subList(there, written.size()), topic, answer, trail, rehearsal, met, heard);
        play(written.subList(0, walk), () -> {
            errand = new Errand(player.getUniqueId(), way, rest, installed, curtain);
            leave(CloseReason.FINISHED);
        });
    }

    /** The camera is not written down: the {@link Director} chooses. */
    private void play(List<NpcCard.Line> written, Runnable then) {
        List<Radio.Word> strange = listens ? workshop.overhear(player) : List.of();
        listens = false;
        int when = strange.isEmpty() ? -1 : ThreadLocalRandom.current().nextInt(written.size()) + 1;
        int said = 0;
        for (NpcCard.Line each : written) {
            if (said++ == when) {
                overhear(strange);
            }
            Gesture gesture = Catalog.GESTURES.getOrDefault(each.emotion(), Gesture.STAND);
            int zoom = Math.clamp((long) card.zoom() * each.zoom() / NpcCard.ZOOM_USUAL, NpcCard.ZOOM_MIN, NpcCard.ZOOM_MAX);
            Runnable first = each.plate() == null ? null : () -> showPlate(each.plate());
            if (each.step() != null) {
                Shot shot = settings.cameraMoves() ? director.next(gesture, "") : Shot.WIDE;
                lines.add(new Line(new Markup("", List.of()), name, new Acting(shot, gesture), null, each.step().seconds() * 20 - READING, zoom));
                continue;
            }
            for (Markup piece : pieces(Markup.parse(fill(each.text())))) {
                if (piece.text().isEmpty() && piece.cues().isEmpty() && first == null) {
                    continue;
                }
                int hold = piece.text().isEmpty() && first != null ? PLATE_TICKS : 0;
                if (each.player()) {
                    lines.add(new Line(piece, player.getName(), new Acting(Shot.FACE, gesture), first, hold, NpcCard.ZOOM_USUAL));
                    director.away();
                } else {
                    Shot shot = settings.cameraMoves() ? director.next(gesture, piece.text()) : Shot.WIDE;
                    lines.add(new Line(piece, name, new Acting(shot, gesture), first, hold, zoom));
                }
                first = null;
                gesture = gesture.ticks > 0 ? Gesture.STAND : gesture; // a nod is not for every piece of the line
            }
        }
        if (when == said) {
            overhear(strange);
        }
        afterwards = then;
        next();
    }

    /** The box on her shoulder interrupts, and she says something to that or nothing. */
    private void overhear(List<Radio.Word> strange) {
        for (Radio.Word word : strange) {
            Shot shot = !settings.cameraMoves() ? Shot.WIDE : word.strange() ? Shot.NPC : director.next(Gesture.THINK, word.text());
            for (Markup piece : pieces(Markup.parse(fill(word.text())))) {
                lines.add(new Line(piece, word.strange() ? word.speaker() : name, new Acting(shot, Gesture.STAND), null, 0, card.zoom(), word.strange()));
            }
        }
    }

    // ── led by another plugin ────────────────────────────────────

    void guide(TalkSession session) {
        guide = session;
    }

    @Nullable TalkSession guide() {
        return guide;
    }

    /** @param shot {@code null}: the camera stays; @param gesture {@code null}: he just talks */
    void tell(Markup words, @Nullable String speaker, @Nullable Shot shot, @Nullable Gesture gesture, Runnable then) {
        Shot from = shot != null ? shot : camera.shot() == Shot.EYES ? Shot.WIDE : camera.shot();
        Acting acting = new Acting(settings.cameraMoves() || from == Shot.FACE ? from : Shot.WIDE, gesture == null ? Gesture.TALK : gesture);
        pieces(words).forEach(piece -> lines.add(new Line(piece, speaker == null ? name : speaker, acting, null, 0, card.zoom())));
        afterwards = then;
        next();
    }

    /** What does not fit on the panel is said before the answers appear. */
    void question(String text, List<String> answers, IntConsumer then) {
        IntConsumer chosen = index -> {
            onward();
            then.accept(index);
        };
        List<String> labels = answers.stream().map(answer -> Text.fit(Markup.parse(OculusNpcApi.escape(answer)).text(), ANSWER_WIDTH)).toList();
        List<String> pieces = pieces(text);
        if (pieces.size() < 2) {
            ask(text, labels, chosen, () -> leave(CloseReason.TIMEOUT));
            return;
        }
        String last = pieces.getLast();
        tell(new Markup(String.join(" ", pieces.subList(0, pieces.size() - 1)), List.of()), null, null, null,
                () -> ask(last, labels, chosen, () -> leave(CloseReason.TIMEOUT)));
    }

    ActionResult check(String action) {
        return workshop.check(player, action);
    }

    void act(String action, Consumer<ActionResult> then) {
        ActionResult possible = check(action);
        if (possible != ActionResult.SUCCESS) {
            soon = () -> then.accept(possible);
            return;
        }
        if (action.equals(Catalog.REMOVE)) {
            find = null;
            extract(problem -> {
                if (problem != null) {
                    then.accept(ActionResult.FAILED);
                    return;
                }
                lines.add(silent(Shot.FACE, Gesture.STAND, () -> done("removed"), PLATE_TICKS));
                afterwards = () -> then.accept(ActionResult.SUCCESS);
                next();
            });
            return;
        }
        worked = 0;
        lines.add(silent(Shot.WIDE, Gesture.WORK, null, 0));
        afterwards = () -> {
            ActionResult result = switch (action) {
                case Catalog.IMPLANT -> {
                    boolean done = workshop.install(player);
                    installed |= done;
                    yield done ? ActionResult.SUCCESS : ActionResult.CANCELLED;
                }
                case Catalog.CURE -> switch (workshop.cure(player)) {
                    case "cured" -> ActionResult.SUCCESS;
                    case "healthy" -> ActionResult.CANCELLED;
                    default -> ActionResult.FAILED;
                };
                default -> workshop.upgrade(player) ? ActionResult.SUCCESS : ActionResult.FAILED;
            };
            if (result != ActionResult.SUCCESS) {
                then.accept(result);
                return;
            }
            firmware = workshop.firmware(player);
            String toast = switch (action) {
                case Catalog.IMPLANT -> "installed";
                case Catalog.CURE -> "cured";
                default -> "upgraded";
            };
            lines.add(silent(Shot.FACE, Gesture.STAND, () -> done(toast), PLATE_TICKS));
            afterwards = () -> then.accept(result);
            next();
        };
        next();
    }

    private Line silent(Shot shot, Gesture gesture, @Nullable Runnable first, int hold) {
        return new Line(new Markup("", List.of()), name, new Acting(shot, gesture), first, hold, card.zoom());
    }

    /** Whether the camera goes back already: nothing is said or asked any more. */
    boolean leaving() {
        return leaving || parting;
    }

    CloseReason reason(boolean connected) {
        return reason != null ? reason : connected ? CloseReason.INTERRUPTED : CloseReason.QUIT;
    }

    void leave(CloseReason why) {
        if (parting) {
            return;
        }
        endScene();
        endCheckup();
        endExtraction();
        endShelf();
        reason = why;
        lines.clear();
        line = null;
        choosing = false;
        soon = null;
        leave();
    }

    private void leave() {
        if (perch != null) { // he jumps off first
            if (!perch.films()) {
                parting = true;
                clearScreen();
                plate.hide();
                actionBar.held(player, Component.empty());
                perch.part();
                return;
            }
            endPerch();
        }
        leaving = true;
        clearScreen();
        plate.hide();
        if (!pack || parting) {
            panel = -1;
            actionBar.held(player, Component.empty());
        }
        figure.dismiss(player, settings);
        camera.go(Shot.EYES, BACK, NpcCard.ZOOM_USUAL);
    }

    private void endPerch() {
        if (perch != null) {
            perch.remove();
            perch = null;
        }
    }

    /** One tick of Gerbi. @return whether everything else waits for him */
    private boolean climb(PerchScene now) {
        if (age < SCENE_AT) {
            return true;
        }
        boolean before = now.films();
        now.tick();
        if (parting) {
            if (now.over()) {
                leave();
            }
            return true;
        }
        if (now.films()) {
            if (age % REFRESH == 0) {
                quiet();
            }
            return true;
        }
        if (before) { // from here on the conversation chooses what is seen
            Shot first = line != null && !choosing ? line.acting().shot() : Shot.FACE;
            camera.go(first, BETWEEN, NpcCard.ZOOM_USUAL);
        }
        return false;
    }

    // ── time ─────────────────────────────────────────────────────

    /** @return false when it is over and has to be closed */
    boolean tick() {
        age++;
        camera.tick();
        if (stood != came && age >= STEP_AT && age <= STEP_AT + STEP_TICKS) {
            stepBack();
        }
        boolean inside = scene != null || checkup != null || extraction != null || perch != null && age >= SCENE_AT || camera.insideHead(twin.getLocation());
        if (inside == twinShown) { // a head right in front of the camera is no good sight
            twinShown = !inside;
            if (twinShown) {
                player.showEntity(plugin, twin);
            } else {
                player.hideEntity(plugin, twin);
            }
        }
        if (screen != null) {
            screen.tick();
        }
        plate.tick();
        if (!parting && checkup == null && extraction == null && scene == null) { // at first the camera is still on its way, nobody has begun to speak
            unfold(!leaving && !browsing && (!choosing || explains || !prompt.isEmpty()));
        }
        if (perch != null && climb(perch)) {
            return true;
        }
        if (guide != null && !leaving) {
            lead();
        }
        if (checkup != null) {
            if (checkup.looks()) {
                remark();
            }
            if (!checkup.tick()) {
                endCheckup();
                afterScene.run();
            }
            return true;
        }
        if (extraction != null) {
            perform(extraction);
            return true;
        }
        if (scene != null) {
            if (!perform(scene)) {
                endScene();
                afterScene.run();
            }
            return true;
        }
        if ((leaving || choosing || browsing ? !camera.arrived() : !camera.ready()) || !leaving && !figure.risen()) { // he gets up first
            if (!leaving && age % REFRESH == 0) {
                quiet();
            }
            return true;
        }
        if (leaving) {
            return false;
        }
        if (browsing) {
            leaf();
        } else if (choosing) {
            choose();
        } else if (line != null && (unfolded() || line.text().isEmpty())) {
            speak(line);
        }
        return true;
    }

    private void lead() {
        if (soon != null) {
            Runnable now = soon;
            soon = null;
            now.run();
        }
        if (leaving || line != null || choosing || browsing || extraction != null) {
            idle = 0;
        } else if (++idle > MENU_TIMEOUT) {
            leave(CloseReason.TIMEOUT);
        } else if (idle > 1 && camera.shot() == Shot.EYES) {
            show(Shot.WIDE, card.zoom()); // the plugin has said nothing yet
        }
    }

    /** The player is there at once, the double that they see walks. */
    private void stepBack() {
        if (age == STEP_AT) {
            stepping = true;
            player.teleport(stood);
            stepping = false;
        }
        Location place = came.clone().add(stood.clone().subtract(came).multiply(NpcPose.smooth((age - STEP_AT) / (double) STEP_TICKS)));
        place.setRotation(twin.getYaw(), 0);
        twin.teleport(place);
    }

    /** Whether the teleport that happens now is a part of the conversation. */
    boolean stepping() {
        return stepping;
    }

    /** Gives the player everything back. @param connected false when they have just left the server */
    void close(boolean connected) {
        endScene();
        endCheckup();
        endExtraction();
        endPerch();
        endShelf();
        clearScreen();
        figure.dismiss(player, settings);
        player.getInventory().setHeldItemSlot(slot);
        actionBar.release(player);
        if (connected) {
            plate.remove();
            camera.remove();
            if (flew && player.getAllowFlight()) {
                player.setFlying(true);
            }
            player.sendActionBar(Component.empty());
        } else {
            camera.discard();
        }
        twin.remove();
        clicks.remove();
    }

    /** Where the player stood and looked: the mouse turned them all the time. */
    Location stood() {
        return stood;
    }

    // ── input ────────────────────────────────────────────────────

    void click() {
        boolean held = age - clickedAt < CLICK_GAP;
        clickedAt = age;
        if (!held) {
            confirm();
        }
    }

    private void confirm() {
        if (leaving || parting || checkup != null || extraction != null || perch != null && perch.films() || (scene != null ? !choosing : !figure.risen() || (choosing ? !camera.arrived() : !camera.ready()))) {
            return;
        }
        if (choosing) {
            if (kept >= 0) { // they do not want to wait
                pick(kept);
            } else if (menuAge > 0 && screen != null && screen.open()) {
                play(clicks().confirm());
                if (screen.selected() == turns) {
                    pick(turns);
                } else {
                    kept = screen.selected();
                    screen.keep();
                }
            }
        } else if (line != null && lineAge > 0) {
            if (pack && !complete(line)) {
                complete(line.words());
                write(line);
            } else if (!busy(line)) {
                next();
            }
        }
    }

    /** The wheel or a number key. */
    void slot(int wanted) {
        if (!choosing || kept >= 0 || menuAge == 0 || screen == null || wanted == NEUTRAL_SLOT) {
            return;
        }
        if (wanted < NEUTRAL_SLOT - 1) {
            if (wanted < asked.size()) {
                select(wanted);
            }
        } else {
            select(screen.selected() + (wanted > NEUTRAL_SLOT ? 1 : -1));
        }
    }

    void input(Input input) {
        if (choosing && kept < 0 && menuAge > 0 && screen != null) {
            if (input.isForward() && !forward) {
                select(screen.selected() - 1);
            }
            if (input.isBackward() && !backward) {
                select(screen.selected() + 1);
            }
        }
        boolean jumped = input.isJump() && !jump;
        boolean ducked = input.isSneak() && !sneak;
        forward = input.isForward();
        backward = input.isBackward();
        jump = input.isJump();
        sneak = input.isSneak();
        if (parting) {
            if (!leaving && (jumped || ducked)) { // enough of it
                leave();
            }
        } else if (jumped && checkup != null) {
            endCheckup();
            afterScene.run();
        } else if (jumped && extraction != null) {
            finish();
        } else if (jumped && scene != null && !choosing) {
            if (!scene.decided()) {
                return; // the player has to see what they are asked
            }
            endScene();
            afterScene.run();
        } else if (jumped) {
            confirm();
        } else if (ducked && browsing) {
            leafed = this::ask;
        } else if (ducked && !leaving) {
            leave(CloseReason.LEFT);
        }
    }

    private void select(int option) {
        if (screen != null) {
            screen.select(option);
            play(clicks().select());
        }
    }

    private NpcSettings.Clicks clicks() {
        return look.sheet() ? settings.usual() : settings.oculus();
    }

    /** Some letters appear. On the hologram no two of them sound the same, as in the nightmare of an implant. */
    private void letter() {
        SoundSpec voice = clicks().voice();
        if (voice != null) {
            voice.play(player, look.sheet() ? 1 : 0.85f + 0.3f * ThreadLocalRandom.current().nextFloat());
        }
    }

    private void play(@Nullable SoundSpec sound) {
        if (sound != null) {
            sound.play(player);
        }
    }
}
