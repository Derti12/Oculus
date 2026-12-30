package derti.oculus.applications.npc;

import derti.oculus.config.NightmareSettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.hud.ActionBar;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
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
final class Nightmare extends Vision {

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

    private final NightmareSettings settings;
    private final SkinLibrary skins;
    private final String models;
    private final NightmarePath path = new NightmarePath();
    private final Stage copy;
    private final List<ItemDisplay> chairs = new ArrayList<>();
    private final List<ItemDisplay> motes = new ArrayList<>();
    private final ItemDisplay lid;
    private final ItemDisplay spot;
    private final ItemDisplay implant;
    private final ItemDisplay torn;
    private final ItemDisplay hole;
    private int shot = -1;
    private boolean flickering;

    Nightmare(JavaPlugin plugin, Player player, NightmareSettings settings, SkinLibrary skins, ActionBar actionBar, CameraPackets packets) {
        super(plugin, player, player.getLocation().getYaw(), new Vector3f(0, 1.3f, 1), actionBar, packets);
        this.settings = settings;
        this.skins = skins;
        models = skins.wear(Conversation.skin(player));
        copy = new Stage(plugin, player, place);
        for (NightmarePath.Chair chair : NightmarePath.chairs()) {
            ItemDisplay seat = dark.thing(SkinLibrary.item("dream/seat"));
            dark.move(seat, new Vector3f(chair.at()).add(0, 0.5f, 0), new Quaternionf(), new Vector3f(1), 0);
            chairs.add(seat);
        }
        for (int i = 0; i < MOTES; i++) {
            motes.add(dark.thing(SkinLibrary.item("dream/mote")));
            dark.move(motes.get(i), NightmarePath.mote(i, 0), new Quaternionf(), size(i), 0);
        }
        lid = dark.thing(SkinLibrary.item("dream/lid"));
        spot = dark.thing(SkinLibrary.item("dream/spotlight"));
        implant = dark.thing(SkinLibrary.item("dream/implant"));
        torn = copy.thing(SkinLibrary.item("dream/implant"));
        hole = copy.thing(SkinLibrary.item("dream/hole"));
        light(1);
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
        return path.age() >= NightmarePath.TORN;
    }

    @Override
    boolean film() {
        path.tick();
        int now = path.age();
        if (now == DRESSES) {
            String wears = skins.ready(models) ? models : SkinLibrary.USUAL;
            dark.body(skins, wears);
            copy.body(skins, wears);
            light(1);
        }
        View view = path.view();
        boolean cut = view.shot() != shot;
        shot = view.shot();
        Location eye = dark.world(view.eye());
        eye.setRotation(place.getYaw() + view.yaw(), view.pitch());
        camera.move(eye, cut);
        looking = true;
        cover(view, cut || now == NightmarePath.LIGHT || now == NightmarePath.BLACK);
        if (now >= DRESSES) {
            bodies(now == DRESSES || now == NightmarePath.OWN ? 0 : path.sharp() ? 1 : 2);
        }
        if (now % MOTE_STEP == 1) {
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
        return now < NightmarePath.OVER;
    }

    /** What is right before the camera: nothing but black, or a round hole in it. */
    private void cover(View view, boolean cut) {
        Quaternionf turn = new Quaternionf().rotationY((float) Math.toRadians(-view.yaw())).rotateX((float) Math.toRadians(view.pitch()));
        Vector3f at = new Vector3f(view.aim()).sub(view.eye()).normalize().mul(LID_AT).add(view.eye());
        dark.move(lid, at, turn, path.dark() ? new Vector3f(1.4f, 1.2f, 1) : new Vector3f(), cut ? 0 : 2);
        dark.move(spot, at, turn, path.dark() || view.own() ? new Vector3f() : new Vector3f(SPOT), cut ? 0 : 2);
    }

    private void bodies(int ticks) {
        Vector3f size = new Vector3f(NightmarePath.IMPLANT);
        dark.pose(turned(path.place()), ticks);
        if (path.age() == NightmarePath.OWN) {
            dark.behead();
            dark.move(implant, new Vector3f(), new Quaternionf(), new Vector3f(), 0);
        } else if (path.age() < NightmarePath.OWN) {
            dark.move(implant, path.implant().at(), path.implant().turn(), size, ticks);
        }
        if (path.copied()) {
            copy.pose(turned(path.placeCopy()), ticks);
            copy.move(torn, path.torn().at(), path.torn().turn(), size, ticks);
            copy.move(hole, path.hole().at(), path.hole().turn(), size, ticks);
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
            sparks(5 + 3 * tug);
        } else if (now == NightmarePath.TORN) {
            play("tear", COPY, 1);
            sparks(26);
        }
        if (now > NightmarePath.OWN && now < NightmarePath.TORN && (now - NightmarePath.OWN) % (now < NightmarePath.SEES ? 22 : 14) == 6) {
            play("heart", here, 1);
        }
        if (now >= NightmarePath.TORN && now % SQUEAL_STEP == 0) {
            play("squeal", here, 1);
        }
    }

    private void sparks(int count) {
        player.spawnParticle(Particle.ELECTRIC_SPARK, dark.world(path.hole().at()), count, 0.05, 0.05, 0.05, 0.12);
    }

    @Override
    void close(boolean connected) {
        super.close(connected);
        copy.clear();
    }
}
