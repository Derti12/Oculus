package derti.oculus.applications.npc;

import derti.oculus.config.MyceliumSettings;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.Text;
import derti.oculus.hud.ActionBar;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * A conversation in a sleep: somebody greets the player, answers every question they can ask with a riddle, and says
 * farewell. The camera must stand still all the time, for the questions hang right before it.
 */
final class Riddles {

    /** What the scene does when something is said or chosen. */
    interface Listener {

        /** A letter was said by the other one. */
        void voice(float pitch);

        void selected();

        void chosen();

        /** Everything is said. */
        void over();
    }

    /** The answers hang at angles the client is told in such steps. */
    static final float ANGLE = 360f / 256;
    private static final int REFRESH = 10;
    private static final int CLICK_GAP = 6;
    private static final int READING = 34;
    private static final int UNFOLD = 3;
    private static final int MENU_TIMEOUT = 60 * 20;
    private static final int ANSWER_WIDTH = 190;

    private final JavaPlugin plugin;
    private final Player player;
    private final ActionBar actionBar;
    private final TalkLook look;
    private final String name;
    private final MyceliumSettings.Talk talk;
    private final double lettersPerSecond;
    private final String hint;
    private final Location camera;
    private final Listener listener;

    private final List<MyceliumSettings.Question> left;
    private final Deque<Markup> lines = new ArrayDeque<>();
    private Runnable afterwards = () -> { };
    private @Nullable Markup line;
    /** Whether the player says it. */
    private boolean own;
    private double said;
    private int spoken;
    private int lineAge;
    private int cue;
    private int pause;
    private double speed = 1;
    private int doneAge;
    private @Nullable TalkScreen screen;
    private int menuAge;
    private int age;
    private int clickedAt;
    private boolean forward;
    private boolean backward;
    private boolean jump;

    /** @param camera where it stands, turned in steps of {@link #ANGLE} */
    Riddles(JavaPlugin plugin, Player player, ActionBar actionBar, TalkLook look, String name, MyceliumSettings.Talk talk,
            double lettersPerSecond, String hint, Location camera, Listener listener) {
        this.plugin = plugin;
        this.player = player;
        this.actionBar = actionBar;
        this.look = look;
        this.name = name.replace("<player>", player.getName());
        this.talk = talk;
        this.lettersPerSecond = lettersPerSecond;
        this.hint = hint;
        this.camera = camera;
        this.listener = listener;
        left = new ArrayList<>(talk.questions());
        Input input = player.getCurrentInput();
        forward = input.isForward();
        backward = input.isBackward();
        jump = input.isJump();
        say(talk.greeting(), this::ask);
    }

    // ── words ────────────────────────────────────────────────────

    private void say(List<String> texts, Runnable then) {
        own = false;
        for (String text : texts) {
            Markup words = Markup.parse(text.replace("<player>", player.getName()));
            lines.addAll(words.split(NpcSettings.pieces(words.text(), look.style().rows, look.style().letters)));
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

    void tick() {
        age++;
        if (screen != null) {
            screen.tick();
            if (menuAge % REFRESH == 0) {
                actionBar.held(player, TalkText.hint(look, name, hint, true));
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
        if (age <= TalkText.OPEN * UNFOLD) { // the panel first
            if (age % UNFOLD == 1) {
                actionBar.held(player, TalkText.panel(look, age / UNFOLD));
            }
            return;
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
        if (spoken != before && lineAge % 3 == 1 && !own) {
            listener.voice(0.85f + 0.3f * ThreadLocalRandom.current().nextFloat());
        }
        if (spoken != before || lineAge % REFRESH == 0) {
            write(words);
        }
        if (complete(words) && ++doneAge > READING + (own ? length / 2 : length)) {
            next();
        }
    }

    private boolean complete(Markup words) {
        return said >= words.text().length() && cue >= words.cues().size() && pause == 0;
    }

    private void write(Markup words) {
        actionBar.held(player, TalkText.speech(look, own ? player.getName() : name, words.text(), spoken,
                complete(words) && doneAge / REFRESH % 2 == 0, true));
    }

    // ── questions ────────────────────────────────────────────────

    /** Everything that was not asked yet; when nothing is left, it is over. */
    private void ask() {
        if (left.isEmpty()) {
            farewell();
            return;
        }
        menuAge = 0;
        screen = new TalkScreen(plugin, player, camera, look, true);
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
        listener.chosen();
        closeMenu();
        own = true;
        lines.add(new Markup(question.ask(), List.of()));
        afterwards = () -> say(question.reply(), this::ask);
        next();
    }

    private void farewell() {
        closeMenu();
        say(talk.farewell(), () -> {
            actionBar.held(player, Component.empty());
            listener.over();
        });
    }

    /** Nothing of it stays. */
    void close() {
        closeMenu();
        lines.clear();
        line = null;
        afterwards = () -> { };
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
            listener.selected();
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
        forward = input.isForward();
        backward = input.isBackward();
        jump = input.isJump();
        if (jumped) {
            confirm();
        }
    }
}
