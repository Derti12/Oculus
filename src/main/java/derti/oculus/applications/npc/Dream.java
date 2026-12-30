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
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * A dream of somebody who carries the mycelium: darkness, and the mushroom that comes, answers questions with riddles
 * and flies into their head.
 */
final class Dream extends Vision {

    private enum Phase { FLOATING, TALKING, GOING }

    private static final int SPARKS = 44;
    private static final int SPARK_STEP = 30;
    private static final float LID_AT = 0.16f;
    private static final int REFRESH = 10;
    private static final int CLICK_GAP = 6;
    private static final int READING = 34;
    private static final int UNFOLD = 3;
    private static final int MENU_TIMEOUT = 60 * 20;
    private static final int ANSWER_WIDTH = 190;
    private static final float ANGLE = 360f / 256;

    private static final Particle.DustOptions BRIGHT = new Particle.DustOptions(Color.fromRGB(0x86CCFF), 0.5f);
    private static final Particle.DustOptions DEEP = new Particle.DustOptions(Color.fromRGB(0x3F7BE6), 0.7f);
    /** The see-through panels of the usual conversations, in the colors of the mushroom. */
    private static final TalkLook LOOK = new TalkLook(TalkStyle.OCULUS, TextColor.color(0x3C82CF), TextColor.color(0x86CCFF),
            NamedTextColor.WHITE, TextColor.color(0x7F9FD0), TextColor.color(0xC4E6FB), TextColor.color(0x0A1030), TextColor.color(0x5BA4F6));

    private final MyceliumSettings settings;
    private final MyceliumSettings.Talk talk;
    private final double lettersPerSecond;
    private final String hint;

    private final DreamPath path = new DreamPath();
    private final ItemDisplay thing;
    private final List<ItemDisplay> lids = new ArrayList<>();
    private final List<ItemDisplay> sparks = new ArrayList<>();
    private final Interaction clicks;

    private Phase phase = Phase.FLOATING;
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
    private boolean forward;
    private boolean backward;
    private boolean jump;

    Dream(JavaPlugin plugin, Player player, MyceliumSettings settings, MyceliumSettings.Talk talk,
          double lettersPerSecond, String hint, ActionBar actionBar, CameraPackets packets) {
        // The answers hang there at such angles.
        super(plugin, player, Math.round(Location.normalizeYaw(player.getLocation().getYaw()) / ANGLE) * ANGLE, new Vector3f(), actionBar, packets);
        this.settings = settings;
        this.talk = talk;
        this.lettersPerSecond = lettersPerSecond;
        this.hint = hint;
        left = new ArrayList<>(talk.questions());
        Input input = player.getCurrentInput();
        forward = input.isForward();
        backward = input.isBackward();
        jump = input.isJump();

        for (int i = 0; i < 2; i++) {
            lids.add(dark.thing(SkinLibrary.item("dream/lid")));
        }
        for (int i = 0; i < SPARKS; i++) {
            sparks.add(dark.thing(SkinLibrary.item("dream/spark")));
            dark.move(sparks.get(i), DreamPath.spark(i, 0), new Quaternionf(), new Vector3f(0.35f + i % 4 * 0.12f), 0);
        }
        thing = dark.thing(SkinLibrary.item("mycel/mushroom"));
        dark.brightness(new Display.Brightness(15, 15));
        drawLids(0);
        // Near the player, or the server would take no click on it; their client believes that it is around the camera.
        clicks = stood().getWorld().spawn(stood(), Interaction.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setInteractionWidth(3);
            created.setInteractionHeight(3);
        });
        player.showEntity(plugin, clicks);
    }

    // ── time ─────────────────────────────────────────────────────

    @Override
    boolean film() {
        path.tick();
        Location eye = dark.world(path.eye());
        eye.setRotation(place.getYaw() + path.yaw(), path.pitch());
        if (phase != Phase.TALKING || !looking || path.age() <= DreamPath.TALKS + 1) {
            camera.move(eye, !looking);
        }
        looking = true;
        if (age() % 10 == 0) {
            FilmCamera.pretend(player, clicks, place.clone().subtract(0, 1.5, 0));
        }
        drawLids(2);
        drawSparks();
        drawThing();
        hear();
        if (phase == Phase.TALKING) {
            talk();
        } else if (phase == Phase.FLOATING && path.talks()) {
            phase = Phase.TALKING;
            say(talk.greeting(), this::ask);
        }
        return path.gone() < DreamPath.OVER;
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

    @Override
    @Nullable SoundSpec sound(String id) {
        return settings.sound(id);
    }

    private void play(String id, float pitch) {
        play(id, new Vector3f(), pitch);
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
        screen = new TalkScreen(plugin, player, place, LOOK, true);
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

    // ── input ────────────────────────────────────────────────────

    @Override
    void click() {
        boolean held = age() - clickedAt < CLICK_GAP;
        clickedAt = age();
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

    @Override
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

    @Override
    void input(Input input) {
        super.input(input);
        if (input.isForward() && !forward && screen != null) {
            select(screen.selected() - 1);
        }
        if (input.isBackward() && !backward && screen != null) {
            select(screen.selected() + 1);
        }
        boolean jumped = input.isJump() && !jump;
        forward = input.isForward();
        backward = input.isBackward();
        jump = input.isJump();
        if (jumped) {
            confirm();
        }
    }

    @Override
    void close(boolean connected) {
        closeMenu();
        super.close(connected);
        clicks.remove();
    }
}
