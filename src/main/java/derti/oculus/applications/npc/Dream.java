package derti.oculus.applications.npc;

import derti.oculus.config.MyceliumSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.hud.ActionBar;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * A dream of somebody who carries the mycelium: darkness, in which they see nothing but their own body, and the mushroom that comes, answers questions with riddles,
 * becomes the shadow and pushes them back into their bed.
 */
final class Dream extends Vision implements Riddles.Listener {

    private enum Phase { FLOATING, TALKING, GOING }

    private static final int SPARKS = 44;
    private static final int SPARK_STEP = 30;
    private static final float LID_AT = 0.16f;
    /** Enough time to have the skin, and their eyes are still shut. */
    private static final int DRESSES = 10;

    private static final Particle.DustOptions BRIGHT = new Particle.DustOptions(Color.fromRGB(0x86CCFF), 0.5f);
    private static final Particle.DustOptions DEEP = new Particle.DustOptions(Color.fromRGB(0x3F7BE6), 0.7f);
    private static final TalkLook LOOK = TalkLook.of(TalkStyle.MYCEL, null);

    private final MyceliumSettings settings;
    private final MyceliumSettings.Talk talk;
    private final double lettersPerSecond;
    private final String hint;

    private final DreamPath path = new DreamPath();
    private final ItemDisplay thing;
    private final List<ItemDisplay> lids = new ArrayList<>();
    private final List<ItemDisplay> sparks = new ArrayList<>();
    private final Map<NpcPose.Part, ItemDisplay> shadow = new EnumMap<>(NpcPose.Part.class);
    private final List<ItemDisplay> grown = new ArrayList<>();

    private Phase phase = Phase.FLOATING;
    private final SkinLibrary skins;
    private final String models;
    /** The player, without a head: they look out of it. */
    private final Stage self;
    private int shade;
    /** Whether the lids were out of the way in the tick before: then they come from nowhere at once. */
    private boolean away;
    private @Nullable Riddles riddles;

    Dream(JavaPlugin plugin, Player player, MyceliumSettings settings, MyceliumSettings.Talk talk,
          double lettersPerSecond, String hint, SkinLibrary skins, ActionBar actionBar, CameraPackets packets) {
        super(plugin, player, new Vector3f(), actionBar, packets);
        this.settings = settings;
        this.talk = talk;
        this.lettersPerSecond = lettersPerSecond;
        this.hint = hint;
        this.skins = skins;
        models = skins.wear(Conversation.skin(player));
        self = new Stage(plugin, player, place);
        for (int i = 0; i < 2; i++) {
            lids.add(dark.thing(SkinLibrary.item("dream/lid")));
        }
        for (int i = 0; i < SPARKS; i++) {
            sparks.add(dark.thing(SkinLibrary.item("dream/spark")));
            dark.move(sparks.get(i), DreamPath.spark(i, 0), new Quaternionf(), new Vector3f(0.35f + i % 4 * 0.12f), 0);
        }
        thing = dark.thing(SkinLibrary.item("mycel/mushroom"));
        for (NpcPose.Part part : NpcPose.Part.USUAL) {
            shadow.put(part, dark.thing(SkinLibrary.item(Shadow.model(1, part))));
        }
        for (int i = 1; i < Grown.ALL.size(); i++) {
            grown.add(dark.thing(SkinLibrary.item("mycel/mushroom")));
        }
        dark.brightness(new Display.Brightness(15, 15));
        drawLids(true);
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
        listen(place);
        drawLids(false);
        drawSelf();
        drawSparks();
        drawThing();
        drawShadow();
        hear();
        if (phase == Phase.TALKING && riddles != null) {
            riddles.tick();
        } else if (phase == Phase.FLOATING && path.talks()) {
            phase = Phase.TALKING;
            riddles = new Riddles(plugin, player, actionBar, LOOK, settings.dream().name(), talk, lettersPerSecond, hint, place, this);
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
        if (gone == 12) {
            play("dream-rush", 1);
        } else if (gone == DreamPath.BECOMES) {
            play("shadow-come", 1);
        } else if (gone == DreamPath.PUSHES - 2) {
            play("dream-fly", 1.3f);
        } else if (gone == DreamPath.HITS) {
            play("dream-push", 1);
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

    /** Right before the eyes, wherever they are; when they are open, there is nothing that could be seen from the side. */
    private void drawLids(boolean first) {
        boolean open = path.open() > 0.999;
        Quaternionf turn = new Quaternionf().rotationY((float) Math.toRadians(-path.yaw())).rotateX((float) Math.toRadians(path.pitch()));
        for (int i = 0; i < 2; i++) {
            float up = (i == 0 ? 1 : -1) * (0.3f + 0.3f * (float) path.open());
            Vector3f at = turn.transform(new Vector3f(0, up, LID_AT)).add(path.eye());
            dark.move(lids.get(i), at, turn, open ? new Vector3f() : new Vector3f(1.4f, 0.6f, 1), first || open || away ? 0 : 2);
        }
        away = open;
    }

    private void drawSelf() {
        int now = path.age();
        if (now < DRESSES) {
            return;
        }
        if (now == DRESSES) { // behind the lids
            self.body(skins, skins.ready(models) ? models : SkinLibrary.USUAL);
            self.behead();
            self.brightness(new Display.Brightness(12, 12));
        }
        Map<NpcPose.Part, NpcPose.Placed> parts = path.body();
        Puppet.turn(parts, self.yaw);
        self.pose(parts, now == DRESSES ? 0 : 2);
    }

    @Override
    void close(boolean connected) {
        super.close(connected);
        self.clear();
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
        if (path.gone() == DreamPath.BECOMES) {
            player.spawnParticle(Particle.DUST, at, 40, 0.25, 0.35, 0.2, 0, DEEP);
            player.spawnParticle(Particle.DUST, at, 24, 0.2, 0.3, 0.2, 0, BRIGHT);
        } else if (path.gone() > 8 && path.gone() < DreamPath.BECOMES) { // it falls to pieces
            player.spawnParticle(Particle.DUST, at, 1 + path.gone() / 12, 0.16, 0.16, 0.12, 0, path.gone() % 2 == 0 ? BRIGHT : DEEP);
        }
        if (path.gone() == 0 && path.age() > DreamPath.NEAR - 20 && path.age() < DreamPath.ROUND) {
            player.spawnParticle(Particle.DUST, at, 3, 0.06, 0.06, 0.06, 0, path.age() % 2 == 0 ? BRIGHT : DEEP);
        } else if (path.age() % 7 == 0) {
            player.spawnParticle(Particle.DUST, at.subtract(0, 0.1, 0), 1, 0.18, 0.1, 0.18, 0, path.age() % 14 == 0 ? BRIGHT : DEEP);
        }
    }

    private void drawShadow() {
        int now = path.shade();
        if (now == 0) {
            return;
        }
        boolean first = shade == 0;
        if (now != shade) {
            shade = now;
            shadow.forEach((part, display) -> display.setItemStack(SkinLibrary.item(Shadow.model(shade, part))));
        }
        var parts = path.shadow();
        int ticks = first ? 0 : path.gone() >= DreamPath.PUSHES ? 1 : 2;
        shadow.forEach((part, display) -> dark.move(display, parts.get(part).at(), parts.get(part).turn(), new Vector3f(NpcPose.SCALE), ticks));
        for (int i = 0; i < grown.size(); i++) {
            Grown each = Grown.ALL.get(i + 1);
            NpcPose.Placed at = each.place(parts);
            dark.move(grown.get(i), at.at(), at.turn(), new Vector3f(each.size() * shade / Shadow.SHADES), ticks);
        }
    }

    // ── the conversation ─────────────────────────────────────────

    @Override
    public void voice(float pitch) {
        path.speak();
        play("dream-voice", pitch);
    }

    @Override
    public void selected() {
        play("dream-select", 1);
    }

    @Override
    public void chosen() {
        play("dream-choose", 1);
    }

    @Override
    public void over() {
        phase = Phase.GOING;
        path.go();
    }

    @Override
    @Nullable Riddles riddles() {
        return riddles;
    }
}
