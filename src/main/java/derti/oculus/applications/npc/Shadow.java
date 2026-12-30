package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import derti.oculus.config.MyceliumSettings;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The mycelium awake: somebody one can look through stands near a player, looks at them, says a few words and is gone.
 * Only this player sees and hears it, and they are free to walk away.
 */
final class Shadow {

    enum End { GOING, SEEN, MISSED }

    /** Levels of the skins in the pack, see tools/Mycel.java. */
    private static final int SHADES = 4;
    private static final int SHADE_TICKS = 5;
    /** Ticks it waits to be noticed. */
    private static final int PATIENCE = 400;
    /** Ticks its eyes rest on the player before it speaks. */
    private static final int STARES = 24;
    private static final double TOO_NEAR = 2.3;
    private static final double TOO_FAR = 24;
    private static final float PIXEL = NpcPose.SCALE / 16;
    private static final TextColor WORDS = TextColor.color(0x9FE0FF);
    private static final Particle.DustOptions DUST = new Particle.DustOptions(Color.fromRGB(0x2A57A6), 0.9f);
    private static final Particle.DustOptions LIGHT = new Particle.DustOptions(Color.fromRGB(0x86CCFF), 0.6f);

    /** A mushroom on it: where on which part, in pixels, and how big. */
    private record Grown(Part part, Vector3f at, float yaw, float size) {
    }

    private static final List<Grown> MUSHROOMS = List.of(new Grown(Part.HEAD, new Vector3f(2.4f, 9.6f, -1), 25, 0.3f),
            new Grown(Part.BODY, new Vector3f(-5.5f, 13.6f, 0), -30, 0.26f), new Grown(Part.BODY, new Vector3f(5, 13.2f, -1), 70, 0.19f));

    private final JavaPlugin plugin;
    private final Player player;
    private final MyceliumSettings settings;
    private final MyceliumSettings.Scene scene;
    private final double lettersPerSecond;
    private final BiPredicate<Player, String> lumi;
    private final Location stands;
    private final Stage stage;
    private final Map<Part, ItemDisplay> body = new EnumMap<>(Part.class);
    private final ItemDisplay[] mushrooms = new ItemDisplay[MUSHROOMS.size()];
    private final TextDisplay words;
    private final Deque<String> lines;

    private final NpcPose pose = new NpcPose();
    private Gesture gesture = Gesture.STAND;
    private int gestureAge;
    private float yaw;
    private int age;
    private int shade;
    private int shown;
    private int noticed = -1;
    private int goes = -1;
    private @Nullable Markup line;
    private double said;
    private int spoken;
    private int cue;
    private int pause;
    private double speed = 1;
    private int rests;

    /** @param stands on the ground, see {@link #place} */
    Shadow(JavaPlugin plugin, Player player, Location stands, MyceliumSettings settings, MyceliumSettings.Scene scene,
           double lettersPerSecond, BiPredicate<Player, String> lumi) {
        this.plugin = plugin;
        this.player = player;
        this.settings = settings;
        this.scene = scene;
        this.lettersPerSecond = lettersPerSecond;
        this.lumi = lumi;
        this.stands = stands.clone();
        this.stands.setRotation(0, 0);
        lines = new ArrayDeque<>(scene.lines());
        yaw = wanted();
        stage = new Stage(plugin, player, this.stands); // not turned: the pose is
        for (Part part : Part.USUAL) {
            body.put(part, stage.thing(SkinLibrary.item(model(1, part))));
        }
        for (int i = 0; i < mushrooms.length; i++) {
            mushrooms[i] = stage.thing(SkinLibrary.item("mycel/mushroom"));
        }
        stage.brightness(new Display.Brightness(11, 11));
        words = stands.getWorld().spawn(this.stands.clone().add(0, 2.35, 0), TextDisplay.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setBillboard(Display.Billboard.CENTER);
            created.setLineWidth(190);
            created.setShadowed(true);
            created.setBackgroundColor(Color.fromARGB(0));
            created.setBrightness(new Display.Brightness(15, 15));
        });
        player.showEntity(plugin, words);
        shade = 1;
        draw(0);
        play("shadow-come", 1);
    }

    Player player() {
        return player;
    }

    MyceliumSettings.Scene scene() {
        return scene;
    }

    private static String model(int shade, Part part) {
        return "npc/shadow_" + shade + "/" + part.model();
    }

    // ── time ─────────────────────────────────────────────────────

    End tick() {
        age++;
        gestureAge++;
        if (!player.getWorld().equals(stands.getWorld())) {
            return over();
        }
        double away = player.getLocation().distance(stands);
        if (goes < 0 && (away > TOO_FAR || away < TOO_NEAR)) {
            leave();
        }
        if (goes >= 0) {
            fade();
            if (shade == 0) {
                return over();
            }
        } else if (age % SHADE_TICKS == 0 && shade < SHADES) {
            shade(shade + 1);
        }
        if (goes < 0) {
            if (noticed < 0) {
                if (shade == SHADES && looksHere()) {
                    noticed = age;
                } else if (age > PATIENCE) {
                    leave();
                }
            } else if (age > noticed + STARES) {
                speak();
            }
        }
        draw(Stage.GLIDE);
        if (age % 5 == 0) {
            player.spawnParticle(Particle.DUST, stands.clone().add(0, 0.25, 0), 2, 0.28, 0.12, 0.28, 0, age % 10 == 0 ? DUST : LIGHT);
        }
        return End.GOING;
    }

    /** Whoever has never looked at it has not seen this scene. */
    private End over() {
        return noticed < 0 ? End.MISSED : End.SEEN;
    }

    private boolean looksHere() {
        Vector way = stands.clone().add(0, 1.4, 0).toVector().subtract(player.getEyeLocation().toVector());
        return player.getEyeLocation().getDirection().angle(way) < Math.toRadians(24) && player.hasLineOfSight(words);
    }

    /** Something has disturbed it, or it has said everything. */
    void leave() {
        if (goes < 0) {
            goes = age;
            words.text(Component.empty());
            words.setBackgroundColor(Color.fromARGB(0));
            play("shadow-leave", 1);
            player.spawnParticle(Particle.DUST, stands.clone().add(0, 1, 0), 26, 0.25, 0.5, 0.25, 0, DUST);
        }
    }

    private void fade() {
        if ((age - goes) % 4 == 0) {
            shade(shade - 1);
            player.spawnParticle(Particle.DUST, stands.clone().add(0, 1.1, 0), 9, 0.25, 0.5, 0.25, 0, LIGHT);
        }
    }

    void remove() {
        stage.clear();
        words.remove();
    }

    // ── words ────────────────────────────────────────────────────

    private void speak() {
        if (rests > 0) {
            rests--;
            return;
        }
        if (line == null) {
            next();
            return;
        }
        for (; cue < line.cues().size() && line.cues().get(cue).at() <= (int) said; cue++) {
            Markup.Cue now = line.cues().get(cue);
            if (now.gesture() != null) {
                perform(now.gesture());
            }
            pause += now.pause();
            speed = now.speed() > 0 ? now.speed() : speed;
        }
        if (pause > 0) {
            pause--;
            return;
        }
        String text = line.text();
        if (spoken < text.length()) {
            double most = cue < line.cues().size() ? line.cues().get(cue).at() : text.length();
            said = Math.min(most, said + lettersPerSecond * 0.7 * speed / 20);
            if ((int) said > spoken) {
                spoken = (int) said;
                show(text);
                if (spoken % 3 == 1 && Character.isLetter(text.charAt(spoken - 1))) {
                    play("shadow-voice", 0.92f + (text.charAt(spoken - 1) * 7 % 10) / 60f);
                }
            }
        } else {
            rests = 34 + text.length();
            line = null;
            if (lines.isEmpty()) { // the last words fade with it
                rests += 10;
            }
        }
    }

    private void next() {
        String next = lines.poll();
        if (next == null) {
            leave();
            return;
        }
        next = next.replace("<player>", player.getName()).strip();
        said = 0;
        spoken = 0;
        cue = 0;
        speed = 1;
        words.text(Component.empty());
        words.setBackgroundColor(Color.fromARGB(0));
        if (next.toLowerCase(java.util.Locale.ROOT).startsWith(MyceliumSettings.LUMI)) {
            if (lumi.test(player, next.substring(MyceliumSettings.LUMI.length()).strip())) { // it listens, and does not like it
                perform(Gesture.THINK);
                rests = 60;
            }
            return;
        }
        line = Markup.parse(next);
        if (line.cues().stream().noneMatch(cue -> cue.gesture() != null)) {
            perform(Gesture.STAND);
        }
    }

    /** What is not said yet has its place already, or the words would jump. */
    private void show(String text) {
        words.text(Component.text(text.substring(0, spoken), WORDS, TextDecoration.ITALIC)
                .append(Component.text(text.substring(spoken), TextColor.color(0x0A1030), TextDecoration.ITALIC)));
        words.setBackgroundColor(Color.fromARGB(0xB0, 0x05, 0x08, 0x18));
    }

    private void perform(Gesture next) {
        gesture = next.by(NpcPose.Build.HUMAN);
        gestureAge = 0;
    }

    private void play(String id, float pitch) {
        var sound = settings.sound(id);
        if (sound != null) {
            sound.play(player, stands.clone().add(0, 1.6, 0), sound.pitch() * pitch);
        }
    }

    // ── what is seen ─────────────────────────────────────────────

    private void shade(int next) {
        shade = Math.clamp(next, 0, SHADES);
        if (shade > 0) {
            body.forEach((part, display) -> display.setItemStack(SkinLibrary.item(model(shade, part))));
        }
    }

    /** The way to the eyes of the player. */
    private float wanted() {
        Vector way = player.getLocation().toVector().subtract(stands.toVector());
        return (float) Math.toDegrees(Math.atan2(-way.getX(), way.getZ()));
    }

    private void draw(int ticks) {
        Vector way = player.getEyeLocation().toVector().subtract(stands.toVector()).subtract(new Vector(0, 1.62, 0));
        float turned = Location.normalizeYaw(wanted() - yaw);
        if (Math.abs(turned) > 38) { // the head first, the body only when it has to
            yaw += Math.signum(turned) * Math.min(5, Math.abs(turned) - 38);
        }
        float head = Math.clamp(turned, -70, 70);
        float pitch = (float) Math.clamp(-Math.toDegrees(Math.atan2(way.getY(), Math.hypot(way.getX(), way.getZ()))), -40, 40);
        if (gesture.ticks > 0 && gestureAge >= gesture.ticks) {
            perform(Gesture.STAND);
        }
        NpcPose wanted = NpcPose.of(gesture, gestureAge, age, head, pitch);
        if (ticks == 0) {
            for (int i = 0; i < 20; i++) {
                pose.approach(wanted);
            }
        } else {
            pose.approach(wanted);
        }
        float floats = (float) (0.05 + 0.03 * Math.sin(age * 0.07));
        Map<Part, Placed> places = new EnumMap<>(Part.class);
        body.forEach((part, display) -> {
            Placed placed = pose.place(part, yaw);
            places.put(part, placed);
            stage.move(display, new Vector3f(placed.at()).add(0, floats, 0), placed.turn(), new Vector3f(NpcPose.SCALE), ticks);
        });
        float grown = shade / (float) SHADES;
        for (int i = 0; i < mushrooms.length; i++) {
            Grown each = MUSHROOMS.get(i);
            Placed on = places.get(each.part());
            Vector3f at = on.turn().transform(new Vector3f(each.at()).mul(PIXEL)).add(on.at()).add(0, floats, 0);
            stage.move(mushrooms[i], at, new Quaternionf(on.turn()).rotateY((float) Math.toRadians(each.yaw())), new Vector3f(each.size() * grown), ticks);
        }
    }

    // ── places ───────────────────────────────────────────────────

    /** Where the player can see it without turning round, on firm ground. @return null when there is no such place */
    static @Nullable Location place(Player player) {
        Location eyes = player.getEyeLocation();
        var random = java.util.concurrent.ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 40; attempt++) {
            double angle = Math.toRadians(eyes.getYaw() + (random.nextBoolean() ? 1 : -1) * random.nextDouble(8, attempt < 25 ? 55 : 110));
            double far = random.nextDouble(attempt < 25 ? 5.5 : 3.6, 9);
            Location at = player.getLocation().add(-Math.sin(angle) * far, 0, Math.cos(angle) * far);
            if (!at.isChunkLoaded()) {
                continue;
            }
            Location ground = ground(at);
            if (ground != null && ground.getWorld().rayTraceBlocks(eyes, ground.clone().add(0, 1.5, 0).toVector().subtract(eyes.toVector()),
                    eyes.distance(ground.clone().add(0, 1.5, 0)), FluidCollisionMode.NEVER, true) == null) {
                return ground;
            }
        }
        return null;
    }

    private static @Nullable Location ground(Location at) {
        for (int y = at.getBlockY() + 3; y >= at.getBlockY() - 4; y--) {
            var block = at.getWorld().getBlockAt(at.getBlockX(), y, at.getBlockZ());
            var floor = block.getRelative(0, -1, 0);
            if (free(block) && free(block.getRelative(0, 1, 0)) && !floor.isPassable() && !floor.getCollisionShape().getBoundingBoxes().isEmpty()) {
                double top = floor.getCollisionShape().getBoundingBoxes().stream().mapToDouble(box -> box.getMaxY()).max().orElse(1);
                return top > 1 ? null : new Location(at.getWorld(), at.getBlockX() + 0.5, y - 1 + top, at.getBlockZ() + 0.5);
            }
        }
        return null;
    }

    private static boolean free(org.bukkit.block.Block block) {
        return block.isPassable() && !block.isLiquid();
    }
}
