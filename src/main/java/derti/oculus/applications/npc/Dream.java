package derti.oculus.applications.npc;

import derti.oculus.config.MyceliumSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.config.Text;
import derti.oculus.hud.ActionBar;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.WeatherType;
import org.bukkit.block.data.type.Bed;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * A dream of somebody who carries the mycelium: darkness, the mushroom that comes and answers questions with riddles,
 * and waking up with a start. The player stands beside the bed all the time. The darkness is a black box high above
 * the world, where nothing else is; only their client looks there.
 */
final class Dream {

    private enum Phase { FLOATING, TALKING, GOING, WAKING }

    /** Above the highest block, so that neither clouds nor buildings are in the box. */
    private static final int ABOVE = 70;
    /** The client learns about the things before it looks at them. */
    private static final int WARM_UP = 3;
    private static final int SPARKS = 44;
    private static final int SPARK_STEP = 30;
    /** The box is a model of three blocks. */
    private static final float BOX = 7.5f;
    private static final float LID_AT = 0.16f;
    private static final int REFRESH = 10;
    private static final int CLICK_GAP = 6;
    private static final int READING = 34;
    private static final int UNFOLD = 3;
    private static final int MENU_TIMEOUT = 60 * 20;
    private static final int ANSWER_WIDTH = 190;
    private static final float ANGLE = 360f / 256;
    private static final double BED = 0.5625;
    private static final double[] WAKING_ANGLES = {38, 55, 20, 70, 0, -25, 90, -50, 115, -80};
    private static final double WAKING_FAR = 2.5;
    private static final double WAKING_NEAREST = 1.2;

    private static final Particle.DustOptions BRIGHT = new Particle.DustOptions(Color.fromRGB(0x86CCFF), 0.5f);
    private static final Particle.DustOptions DEEP = new Particle.DustOptions(Color.fromRGB(0x3F7BE6), 0.7f);
    /** The see-through panels of the usual conversations, in the colors of the mushroom. */
    private static final TalkLook LOOK = new TalkLook(TalkStyle.OCULUS, TextColor.color(0x3C82CF), TextColor.color(0x86CCFF),
            NamedTextColor.WHITE, TextColor.color(0x7F9FD0), TextColor.color(0xC4E6FB), TextColor.color(0x0A1030), TextColor.color(0x5BA4F6));

    private final JavaPlugin plugin;
    private final Player player;
    private final MyceliumSettings settings;
    private final MyceliumSettings.Talk talk;
    private final double lettersPerSecond;
    private final String hint;
    private final SkinLibrary skins;
    private final String models;
    private final ActionBar actionBar;
    private final CameraPackets packets;
    private final FilmCamera camera;
    private final @Nullable Location bed;
    private final Location stood;
    private final int slot;
    private final boolean ignored;

    private final DreamPath path = new DreamPath();
    /** What the player looks from in the dark. */
    private final Location eyes;
    private final Stage dark;
    private final ItemDisplay thing;
    private final List<ItemDisplay> lids = new ArrayList<>();
    private final List<ItemDisplay> sparks = new ArrayList<>();
    private final Interaction clicks;

    private Phase phase = Phase.FLOATING;
    private int age;
    private boolean looking;
    // the conversation
    private final List<MyceliumSettings.Question> left;
    private final Deque<Markup> lines = new ArrayDeque<>();
    private Runnable afterwards = () -> { };
    private @Nullable Markup line;
    private String speaker = "";
    private double said;
    private int spoken;
    private int lineAge;
    private int cue;
    private int pause;
    private double speed = 1;
    private int doneAge;
    private @Nullable TalkScreen screen;
    private int menuAge;
    private int clickedAt;
    // waking up
    private @Nullable Waking waking;
    private @Nullable Stage room;
    private double angle;
    private boolean forward;
    private boolean backward;
    private boolean jump;
    private boolean sneak;

    /** @param bed where the player has slept; {@code null}: they wake up on the ground */
    Dream(JavaPlugin plugin, Player player, @Nullable Location bed, MyceliumSettings settings, MyceliumSettings.Talk talk,
          double lettersPerSecond, String hint, SkinLibrary skins, ActionBar actionBar, CameraPackets packets) {
        this.plugin = plugin;
        this.player = player;
        this.bed = bed;
        this.settings = settings;
        this.talk = talk;
        this.lettersPerSecond = lettersPerSecond;
        this.hint = hint;
        this.skins = skins;
        this.actionBar = actionBar;
        this.packets = packets;
        models = skins.wear(Conversation.skin(player));
        left = new ArrayList<>(talk.questions());
        stood = player.getLocation();
        slot = player.getInventory().getHeldItemSlot();
        ignored = player.isSleepingIgnored();
        Input input = player.getCurrentInput();
        forward = input.isForward();
        backward = input.isBackward();
        jump = input.isJump();
        sneak = input.isSneak();

        player.closeInventory();
        player.clearActiveItem();
        player.getInventory().setHeldItemSlot(Conversation.NEUTRAL_SLOT);
        player.setSleepingIgnored(true); // the others can still sleep through the night
        player.setPlayerWeather(WeatherType.CLEAR); // rain falls up there too
        actionBar.hold(player);
        actionBar.held(player, Component.empty());

        eyes = stood.clone();
        eyes.setY(Math.max(stood.getWorld().getMaxHeight(), stood.getY()) + ABOVE);
        eyes.setRotation(Math.round(Location.normalizeYaw(stood.getYaw()) / ANGLE) * ANGLE, 0); // the answers hang there at such angles
        dark = new Stage(plugin, player, eyes);
        dark.move(dark.thing(SkinLibrary.item("dream/void")), new Vector3f(), new Quaternionf(), new Vector3f(BOX), 0);
        for (int i = 0; i < 2; i++) {
            lids.add(dark.thing(SkinLibrary.item("dream/lid")));
        }
        for (int i = 0; i < SPARKS; i++) {
            sparks.add(dark.thing(SkinLibrary.item("dream/spark")));
            dark.move(sparks.get(i), DreamPath.spark(i, 0), new Quaternionf(), new Vector3f(0.35f + i % 4 * 0.12f), 0);
        }
        thing = dark.thing(SkinLibrary.item("mycel/mushroom_solid"));
        dark.brightness(new Display.Brightness(15, 15));
        drawLids(0);
        camera = new FilmCamera(player, packets);
        // Near the player, or the server would take no click on it; their client believes that it is around the camera.
        clicks = stood.getWorld().spawn(stood, Interaction.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setInteractionWidth(3);
            created.setInteractionHeight(3);
        });
        player.showEntity(plugin, clicks);
    }

    Player player() {
        return player;
    }

    Location stood() {
        return stood;
    }

    // ── time ─────────────────────────────────────────────────────

    /** @return false when it is over */
    boolean tick() {
        age++;
        if (age < WARM_UP) {
            return true;
        }
        if (phase == Phase.WAKING) {
            return wake();
        }
        path.tick();
        float yaw = eyes.getYaw() + path.yaw();
        Location eye = dark.world(path.eye());
        eye.setRotation(yaw, path.pitch());
        if (phase != Phase.TALKING || !looking || path.age() <= DreamPath.TALKS + 1) {
            camera.move(eye, !looking);
        }
        looking = true;
        if (age % 10 == 0) {
            FilmCamera.pretend(player, clicks, eyes.clone().subtract(0, 1.5, 0));
        }
        drawLids(2);
        drawSparks();
        drawThing();
        hear();
        switch (phase) {
            case FLOATING -> {
                if (path.talks()) {
                    phase = Phase.TALKING;
                    say(talk.greeting(), this::ask);
                }
            }
            case TALKING -> talk();
            default -> {
                if (path.gone() >= DreamPath.OVER) {
                    startle();
                    return phase == Phase.WAKING;
                }
            }
        }
        return true;
    }

    private void hear() {
        int now = path.age();
        int gone = path.gone();
        if (now == 4) {
            play("dream-fall", 1);
        } else if (now == DreamPath.GLINT) {
            play("dream-light", 1);
        } else if (now == DreamPath.NEAR - 8 || now == DreamPath.NEAR + 26) {
            play("dream-fly", now < DreamPath.NEAR ? 1 : 1.25f);
        } else if (now == DreamPath.ROUND) {
            play("dream-arrive", 1);
        }
        if (gone == DreamPath.RUSH - 14) {
            play("dream-rush", 1);
        }
        if (now > 60 && now < DreamPath.NEAR && now % 26 == 0 || gone > 0 && gone < DreamPath.BLACK && gone % 8 == 2) {
            play("dream-heart", 1);
        }
    }

    /** Where the player hears it: their ears are at the camera. */
    private void play(String id, float pitch) {
        @Nullable SoundSpec sound = settings.sound(id);
        if (sound != null) {
            sound.play(player, phase == Phase.WAKING || eyes.getWorld() != player.getWorld() ? stood : eyes, sound.pitch() * pitch);
        }
    }

    // ── what is seen in the dark ─────────────────────────────────

    private void drawLids(int ticks) {
        for (int i = 0; i < 2; i++) {
            float up = (i == 0 ? 1 : -1) * (0.3f + 0.3f * (float) path.open());
            dark.move(lids.get(i), new Vector3f(0, up, LID_AT), new Quaternionf(), new Vector3f(1.4f, 0.6f, 1), ticks);
        }
    }

    private void drawSparks() {
        if (path.age() % SPARK_STEP == 1) {
            for (int i = 0; i < SPARKS; i++) {
                dark.move(sparks.get(i), DreamPath.spark(i, path.age() + SPARK_STEP), new Quaternionf(), new Vector3f(0.35f + i % 4 * 0.12f), SPARK_STEP);
            }
        }
    }

    private void drawThing() {
        if (!path.shown()) {
            dark.move(thing, path.thing(), new Quaternionf(), new Vector3f(), 0);
            return;
        }
        boolean flies = path.age() < DreamPath.TALKS || path.gone() > 0;
        dark.move(thing, path.thing(), path.turn(), path.size(), path.age() == DreamPath.GLINT ? 0 : flies ? 2 : Stage.GLIDE);
        Location at = dark.world(path.thing());
        if (path.gone() == 0 && path.age() > DreamPath.NEAR - 20 && path.age() < DreamPath.ROUND) {
            player.spawnParticle(Particle.DUST, at, 3, 0.06, 0.06, 0.06, 0, path.age() % 2 == 0 ? BRIGHT : DEEP);
        } else if (path.age() % 7 == 0) {
            player.spawnParticle(Particle.DUST, at.subtract(0, 0.1, 0), 1, 0.18, 0.1, 0.18, 0, path.age() % 14 == 0 ? BRIGHT : DEEP);
        }
    }

    // ── the conversation ─────────────────────────────────────────

    private void say(List<String> texts, Runnable then) {
        speaker = settings.dream().name();
        for (String text : texts) {
            Markup words = Markup.parse(text.replace("<player>", player.getName()));
            lines.addAll(words.split(derti.oculus.config.NpcSettings.pieces(words.text(), LOOK.style().rows, LOOK.style().letters)));
        }
        afterwards = then;
        next();
    }

    private void next() {
        line = lines.poll();
        said = 0;
        spoken = 0;
        lineAge = 0;
        cue = 0;
        pause = 0;
        speed = 1;
        doneAge = 0;
        if (line == null) {
            Runnable then = afterwards;
            afterwards = () -> { };
            then.run();
        }
    }

    private void talk() {
        if (screen != null) {
            screen.tick();
            if (menuAge % REFRESH == 0) {
                actionBar.held(player, TalkText.hint(LOOK, settings.dream().name(), hint, true));
            }
            if (++menuAge > MENU_TIMEOUT) {
                farewell();
            }
        } else if (line != null) {
            speak(line);
        }
    }

    private void speak(Markup words) {
        int length = words.text().length();
        if (lineAge < TalkText.OPEN * UNFOLD && lineAge % UNFOLD == 0 && path.age() < DreamPath.TALKS + 10) {
            actionBar.held(player, TalkText.panel(LOOK, lineAge / UNFOLD));
        }
        lineAge++;
        int before = spoken;
        if (pause > 0) {
            pause--;
        } else {
            said = Math.min(length, said + lettersPerSecond / 20 * speed);
            while (cue < words.cues().size() && pause == 0 && words.cues().get(cue).at() <= said) {
                Markup.Cue now = words.cues().get(cue++);
                said = now.pause() > 0 ? now.at() : said;
                pause = now.pause();
                speed = now.speed() > 0 ? now.speed() : speed;
            }
        }
        spoken = Math.max(spoken, (int) said);
        boolean mushroom = !speaker.equals(player.getName());
        if (spoken != before && lineAge % 3 == 1 && mushroom) {
            path.speak();
            play("dream-voice", 0.85f + 0.3f * ThreadLocalRandom.current().nextFloat());
        }
        if (spoken != before || lineAge % REFRESH == 0) {
            write(words);
        }
        if (complete(words) && ++doneAge > READING + (mushroom ? length : length / 2)) {
            next();
        }
    }

    private boolean complete(Markup words) {
        return said >= words.text().length() && cue >= words.cues().size() && pause == 0;
    }

    private void write(Markup words) {
        actionBar.held(player, TalkText.speech(LOOK, speaker, words.text(), spoken, complete(words) && doneAge / REFRESH % 2 == 0, true));
    }

    /** Everything that was not asked yet; when nothing is left, it is over. */
    private void ask() {
        if (left.isEmpty()) {
            farewell();
            return;
        }
        menuAge = 0;
        screen = new TalkScreen(plugin, player, eyes, LOOK, true);
        screen.openMenu(left.stream().map(question -> Text.fit(question.ask(), ANSWER_WIDTH)).toList(), 0);
    }

    private void closeMenu() {
        if (screen != null) {
            screen.closeMenu();
            screen = null;
        }
    }

    private void choose() {
        if (screen == null || !screen.open()) {
            return;
        }
        MyceliumSettings.Question question = left.remove(screen.selected());
        play("dream-choose", 1);
        closeMenu();
        speaker = player.getName();
        lines.add(new Markup(question.ask(), List.of()));
        afterwards = () -> say(question.reply(), this::ask);
        next();
    }

    private void farewell() {
        closeMenu();
        say(talk.farewell(), this::go);
    }

    private void go() {
        closeMenu();
        lines.clear();
        line = null;
        phase = Phase.GOING;
        actionBar.held(player, Component.empty());
        path.go();
    }

    // ── waking up ────────────────────────────────────────────────

    /** Out of the dark into the room. When there is no place for a camera, the player just opens their eyes. */
    private void startle() {
        phase = Phase.WAKING;
        closeMenu();
        actionBar.held(player, Component.empty());
        Location floor = floor();
        Stage around = new Stage(plugin, player, floor);
        waking = new Waking(slept() ? BED : 0, around.local(stood.toVector()).x);
        double best = 0;
        for (double each : WAKING_ANGLES) {
            double room = Math.min(free(around, waking, each), free(around, waking.standing(), each));
            if (room > best + 0.15) {
                best = room;
                angle = each;
            }
        }
        if (best < WAKING_NEAREST) {
            waking = null;
            play("dream-wake", 1);
            return;
        }
        room = around;
        room.body(skins, skins.ready(models) ? models : SkinLibrary.USUAL);
        if (floor.getBlock().getLightLevel() < 6) { // at night nobody would see anything
            room.brightness(new Display.Brightness(6, floor.getBlock().getLightFromSky()));
        }
        room.pose(waking.place(room.yaw), 0);
    }

    private static double free(Stage around, Waking waking, double angle) {
        Location aim = around.world(waking.aim());
        return Stage.free(aim, around.world(waking.eye(angle, WAKING_FAR)).toVector().subtract(aim.toVector()));
    }

    private boolean slept() {
        return bed != null && bed.getBlock().getBlockData() instanceof Bed;
    }

    /** Under the middle of the bed, with the way from the pillow to the foot of it. */
    private Location floor() {
        if (bed != null && bed.getBlock().getBlockData() instanceof Bed data) {
            Vector toHead = data.getFacing().getDirection();
            Location middle = bed.getBlock().getLocation().add(0.5, 0, 0.5).add(toHead.clone().multiply(data.getPart() == Bed.Part.HEAD ? -0.5 : 0.5));
            return middle.setDirection(toHead.multiply(-1));
        }
        Location ground = stood.clone();
        ground.setPitch(0);
        return ground;
    }

    private boolean wake() {
        if (waking == null || room == null) {
            return false;
        }
        waking.tick();
        int now = waking.age();
        if (now <= 2) { // the client learns about the body; it is still dark
            return true;
        }
        View view = View.of(0, waking.eye(angle, WAKING_FAR), waking.aim());
        camera.move(room.world(view), now == 3);
        if (now == 4) {
            dark.clear();
        }
        room.pose(waking.place(room.yaw), 2);
        if (now == Waking.STARTS) {
            play("dream-wake", 1);
        } else if (waking.inhales()) {
            play("dream-breath", 0.95f + 0.1f * ThreadLocalRandom.current().nextFloat());
        }
        if (now > Waking.STARTS && now < Waking.LEAVES && now % 22 == 0) {
            play("dream-heart", 1);
        }
        return now < Waking.END;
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
        if (phase != Phase.TALKING) {
            return;
        }
        if (screen != null) {
            choose();
        } else if (line != null && lineAge > 0) {
            if (complete(line)) {
                next();
            } else {
                said = line.text().length();
                spoken = line.text().length();
                cue = line.cues().size();
                pause = 0;
                write(line);
            }
        }
    }

    /** The wheel or a number key. */
    void slot(int wanted) {
        if (screen == null || wanted == Conversation.NEUTRAL_SLOT) {
            return;
        }
        if (wanted >= Conversation.NEUTRAL_SLOT - 1) {
            select(screen.selected() + (wanted > Conversation.NEUTRAL_SLOT ? 1 : -1));
        } else if (wanted < left.size()) {
            select(wanted);
        }
    }

    private void select(int option) {
        if (screen != null) {
            screen.select(option);
            play("dream-select", 1);
        }
    }

    void input(Input input) {
        if (input.isForward() && !forward && screen != null) {
            select(screen.selected() - 1);
        }
        if (input.isBackward() && !backward && screen != null) {
            select(screen.selected() + 1);
        }
        boolean jumped = input.isJump() && !jump;
        boolean ducked = input.isSneak() && !sneak;
        forward = input.isForward();
        backward = input.isBackward();
        jump = input.isJump();
        sneak = input.isSneak();
        if (jumped) {
            confirm();
        } else if (ducked) {
            leave();
        }
    }

    /** Wakes up now; when the player does that already, it is over. */
    private void leave() {
        lines.clear();
        line = null;
        if (phase == Phase.WAKING) {
            waking = null;
        } else {
            startle();
        }
    }

    // ── the end ──────────────────────────────────────────────────

    /** Gives the player everything back. @param connected false when they have just left the server */
    void close(boolean connected) {
        closeMenu();
        player.getInventory().setHeldItemSlot(slot);
        player.setSleepingIgnored(ignored);
        actionBar.release(player);
        if (connected) {
            player.resetPlayerWeather();
            if (looking) {
                packets.restore(player);
            }
            camera.remove();
            player.sendActionBar(Component.empty());
        }
        dark.clear();
        if (room != null) {
            room.clear();
        }
        clicks.remove();
    }
}
