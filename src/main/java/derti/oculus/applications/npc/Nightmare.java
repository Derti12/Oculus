package derti.oculus.applications.npc;

import derti.oculus.config.MyceliumSettings;
import derti.oculus.config.NightmareSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.hud.ActionBar;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The nightmare of somebody with an implant; {@link NightmarePath} knows what happens in it. */
final class Nightmare extends Vision implements Riddles.Listener {

    /** Enough time to have the skin, and not yet in the light. */
    private static final int DRESSES = NightmarePath.LIGHT - 12;
    private static final int MOTES = 26;
    private static final int MOTE_STEP = 30;
    private static final int SQUEAL_STEP = 2;
    private static final float LID_AT = 0.16f;
    /** How wide the light of the lamp is. */
    private static final float SPOT = 0.4f;
    private static final float FLICKER = 0.3f;
    private static final Vector3f COPY = new Vector3f(NightmarePath.APART, 1.5f, 0);

    /** An implant that is broken. */
    private static final TalkLook LOOK = TalkLook.hologram(TextColor.color(0xFF6A5E), TextColor.color(0xB98A86));

    private final NightmareSettings settings;
    private final MyceliumSettings.@Nullable Talk talk;
    private final double lettersPerSecond;
    private final String hint;
    private final SkinLibrary skins;
    private final String models;
    private final NightmarePath path = new NightmarePath();
    private final Stage copy;
    private final List<ItemDisplay> chairs = new ArrayList<>();
    private final List<ItemDisplay> motes = new ArrayList<>();
    private final ItemDisplay lid;
    private final ItemDisplay spot;
    private final ItemDisplay implant;
    private final ItemDisplay wires;
    private final ItemDisplay hole;
    private int shot = -1;
    private boolean flickering;
    private @Nullable Riddles riddles;

    /** @param talk what the double says in the end, if anything */
    Nightmare(JavaPlugin plugin, Player player, NightmareSettings settings, MyceliumSettings.@Nullable Talk talk, double lettersPerSecond, String hint,
              SkinLibrary skins, ActionBar actionBar, CameraPackets packets) {
        super(plugin, player, new Vector3f(0, 1.3f, 1), actionBar, packets);
        this.settings = settings;
        this.talk = talk;
        this.lettersPerSecond = lettersPerSecond;
        this.hint = hint;
        this.skins = skins;
        models = skins.wear(Conversation.skin(player));
        copy = new Stage(plugin, player, place);
        for (int i = 0; i < NightmarePath.chairs().size(); i++) {
            chairs.add(dark.thing(SkinLibrary.item("dream/seat")));
        }
        for (int i = 0; i < MOTES; i++) {
            motes.add(dark.thing(SkinLibrary.item("dream/mote")));
        }
        lid = dark.thing(SkinLibrary.item("dream/lid"));
        spot = dark.thing(SkinLibrary.item("dream/spotlight"));
        implant = copy.thing(SkinLibrary.item("dream/implant"));
        wires = copy.thing(SkinLibrary.item("dream/wires"));
        hole = copy.thing(SkinLibrary.item("dream/hole"));
        light(1);
        cover(path.view(), true); // before the client looks: the first picture must be black
    }

    /** Behind the lid. */
    private void furnish() {
        List<NightmarePath.Chair> places = NightmarePath.chairs();
        for (int i = 0; i < chairs.size(); i++) {
            dark.move(chairs.get(i), new Vector3f(places.get(i).at()).add(0, 0.5f, 0), new Quaternionf(), new Vector3f(1), 0);
        }
        for (int i = 0; i < MOTES; i++) {
            dark.move(motes.get(i), NightmarePath.mote(i, path.age()), new Quaternionf(), size(i), 0);
        }
    }

    private static Vector3f size(int mote) {
        return new Vector3f(0.12f + mote % 3 * 0.06f);
    }

    @Override
    @Nullable SoundSpec sound(String id) {
        return settings.sound(id);
    }

    /** Whether it still rings in the ears. */
    boolean rings() {
        return path.gone() >= NightmarePath.SQUEALS;
    }

    @Override
    boolean film() {
        path.tick();
        int now = path.age();
        if (now == DRESSES) {
            furnish();
            String wears = skins.ready(models) ? models : SkinLibrary.USUAL;
            dark.body(skins, wears);
            copy.body(skins, wears);
            light(1);
        }
        View view = path.view();
        boolean cut = view.shot() != shot;
        shot = view.shot();
        Location eye = dark.world(view.eye());
        if (path.still()) { // exactly, for the answers hang before it
            eye.setRotation(place.getYaw() + NightmarePath.TALK_YAW, NightmarePath.TALK_PITCH);
            listen(eye);
        } else {
            eye.setRotation(place.getYaw() + view.yaw(), view.pitch());
        }
        if (now <= NightmarePath.TALKS + 1 || path.gone() > 0) {
            camera.move(eye, cut);
        }
        looking = true;
        cover(view, cut || now == NightmarePath.LIGHT || path.gone() == NightmarePath.BLACK);
        if (now >= DRESSES) {
            bodies(now == DRESSES || now == NightmarePath.OWN ? 0 : path.sharp() ? 1 : 2);
        }
        if (now > DRESSES && now % MOTE_STEP == 1) {
            for (int i = 0; i < MOTES; i++) {
                dark.move(motes.get(i), NightmarePath.mote(i, now + MOTE_STEP), new Quaternionf(), size(i), MOTE_STEP);
            }
        }
        if (path.flickers() != flickering) {
            flickering = !flickering;
            light(flickering ? FLICKER : 1);
            if (flickering) {
                play("flicker", new Vector3f(0, 3, 0), 0.9f + 0.2f * ThreadLocalRandom.current().nextFloat());
            }
        }
        hear(now, view);
        if (riddles != null) {
            if (path.gone() == 0) {
                riddles.tick();
            }
        } else if (path.talks()) {
            if (talk == null) {
                over();
            } else {
                riddles = new Riddles(plugin, player, actionBar, LOOK, settings.name(), talk, lettersPerSecond, hint, eye, this);
            }
        }
        return path.gone() < NightmarePath.OVER;
    }

    /** What is right before the camera: nothing but black, or a round hole in it. */
    private void cover(View view, boolean cut) {
        Quaternionf turn = new Quaternionf().rotationY((float) Math.toRadians(-view.yaw())).rotateX((float) Math.toRadians(view.pitch()));
        Vector3f at = new Vector3f(view.aim()).sub(view.eye()).normalize().mul(LID_AT).add(view.eye());
        dark.move(lid, at, turn, path.dark() ? new Vector3f(1.4f, 1.2f, 1) : new Vector3f(), cut ? 0 : 2);
        dark.move(spot, at, turn, path.dark() || view.own() ? new Vector3f() : new Vector3f(SPOT), cut ? 0 : 2);
    }

    private void bodies(int ticks) {
        dark.pose(turned(path.place()), ticks);
        if (path.age() == NightmarePath.OWN) {
            dark.behead();
        }
        if (path.copied()) {
            copy.pose(turned(path.placeCopy()), ticks);
            copy.move(implant, path.implant().at(), path.implant().turn(), new Vector3f(path.there() ? NightmarePath.IMPLANT : 0), ticks);
            copy.move(hole, path.hole().at(), path.hole().turn(), new Vector3f(NightmarePath.IMPLANT * path.torn()), ticks);
            Vector3f[] ends = path.wires();
            Vector3f way = ends[1].sub(ends[0], new Vector3f());
            copy.move(wires, new Vector3f(ends[0]).lerp(ends[1], 0.5f), new Quaternionf().rotationTo(new Vector3f(1, 0, 0), way),
                    !path.wired() ? new Vector3f() : new Vector3f(way.length(), NightmarePath.IMPLANT, NightmarePath.IMPLANT), ticks);
        }
    }

    private java.util.Map<NpcPose.Part, NpcPose.Placed> turned(java.util.Map<NpcPose.Part, NpcPose.Placed> parts) {
        Puppet.turn(parts, dark.yaw);
        return parts;
    }

    /** @param much of the usual light */
    private void light(float much) {
        Display.Brightness bright = new Display.Brightness(Math.round(15 * much), Math.round(15 * much));
        dark.brightness(bright);
        copy.brightness(bright);
        List<NightmarePath.Chair> places = NightmarePath.chairs();
        for (int i = 0; i < chairs.size(); i++) {
            int level = Math.round(places.get(i).light() * much);
            chairs.get(i).setBrightness(new Display.Brightness(level, level));
        }
    }

    private void hear(int now, View view) {
        Vector3f here = view.eye();
        int tug = path.tug();
        if (now == 4) {
            play("dark", here, 1);
        } else if (now == NightmarePath.LIGHT) {
            play("lamp", here, 1);
        } else if (now == NightmarePath.OWN - 10 || now == NightmarePath.TURN - 4) {
            play("scratch", COPY, now < NightmarePath.OWN ? 0.9f : 1.1f);
        } else if (tug > 0) {
            play("tug", COPY, 0.9f + 0.1f * tug);
            play("groan", COPY, 0.9f + 0.08f * tug);
            sparks(path.hole().at(), 5 + 3 * tug);
        } else if (now == NightmarePath.TORN) {
            play("tear", COPY, 1);
            sparks(path.hole().at(), 26);
        } else if (now == NightmarePath.GIVES) {
            play("give", here, 1);
        } else if (now == NightmarePath.THROWS) {
            play("throw", here, 1);
        } else if (now == NightmarePath.LANDS) {
            play("land", path.implant().at(), 1);
        } else if (now >= NightmarePath.LAUGHS && now <= NightmarePath.LAUGHS + 24 && (now - NightmarePath.LAUGHS) % 6 == 0 || path.claps()) {
            play("clap", COPY, 0.9f + 0.2f * ThreadLocalRandom.current().nextFloat());
        }
        if (path.pull() > 0) {
            play("tug", here, 0.9f + 0.15f * path.pull());
            play(path.pull() == 1 ? "groan" : "tear", here, 1);
            sparks(path.temple(), 8 + 10 * path.pull());
        } else if (path.gone() == NightmarePath.TOUCHES) {
            play("scratch", here, 1.2f);
        }
        if (now == NightmarePath.LAUGHS || path.gone() == NightmarePath.TURNS + 10) {
            play("laugh", COPY, path.gone() > 0 ? 0.7f : 1);
        }
        if (now > NightmarePath.OWN && now < NightmarePath.LANDS && (now - NightmarePath.OWN) % (now < NightmarePath.SEES ? 22 : 14) == 6
                || path.gone() >= NightmarePath.TURNS && path.gone() < NightmarePath.BLACK && (path.gone() - NightmarePath.TURNS) % 10 == 4) {
            play("heart", here, 1);
        }
        if (path.gone() >= NightmarePath.SQUEALS && now % SQUEAL_STEP == 0) {
            play("squeal", here, 1);
        }
    }

    private void sparks(Vector3f at, int count) {
        player.spawnParticle(Particle.ELECTRIC_SPARK, dark.world(at), count, 0.05, 0.05, 0.05, 0.12);
    }

    // ── the conversation ─────────────────────────────────────────

    @Override
    public void voice(float pitch) {
        path.speak();
        play("voice", COPY, pitch);
    }

    @Override
    public void selected() {
        play("select", path.view().eye(), 1);
    }

    @Override
    public void chosen() {
        play("choose", path.view().eye(), 1);
    }

    @Override
    public void over() {
        path.go();
    }

    @Override
    @Nullable Riddles riddles() {
        return riddles;
    }

    @Override
    void close(boolean connected) {
        super.close(connected);
        copy.clear();
    }
}
