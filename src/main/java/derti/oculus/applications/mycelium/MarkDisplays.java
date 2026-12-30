package derti.oculus.applications.mycelium;

import derti.oculus.applications.mycelium.Memory.Mark;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The marks as they stand in the world: a glowing mushroom with words above it. They exist only while an infected player is near. */
final class MarkDisplays {

    private static final TextColor WORDS = TextColor.color(0xBFEFFF);
    private static final TextColor AUTHOR = TextColor.color(0x6E8FC8);

    private record Shown(List<Entity> entities, Set<UUID> viewers) {
    }

    private final JavaPlugin plugin;
    private final MyceliumItems items;
    private final Map<UUID, Shown> shown = new HashMap<>();

    MarkDisplays(JavaPlugin plugin, MyceliumItems items) {
        this.plugin = plugin;
        this.items = items;
    }

    /** @param infected those who can see marks now */
    void update(List<Mark> marks, List<Player> infected, int range) {
        Set<UUID> left = new HashSet<>(shown.keySet());
        for (Mark mark : marks) {
            World world = plugin.getServer().getWorld(mark.world());
            if (world == null) {
                continue;
            }
            Location at = new Location(world, mark.x(), mark.y(), mark.z());
            List<Player> near = new ArrayList<>();
            for (Player player : infected) {
                if (player.getWorld().equals(world) && player.getLocation().distanceSquared(at) <= (double) range * range) {
                    near.add(player);
                }
            }
            if (near.isEmpty() || !world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
                continue;
            }
            Shown now = shown.get(mark.id());
            if (now == null || now.entities().stream().anyMatch(entity -> !entity.isValid())) { // its chunk was unloaded meanwhile
                remove(mark.id());
                now = spawn(mark, at);
                shown.put(mark.id(), now);
            }
            left.remove(mark.id());
            show(now, near);
        }
        left.forEach(this::remove);
    }

    private void show(Shown mark, List<Player> near) {
        Set<UUID> ids = new HashSet<>();
        for (Player player : near) {
            ids.add(player.getUniqueId());
            if (mark.viewers().add(player.getUniqueId())) {
                mark.entities().forEach(entity -> player.showEntity(plugin, entity));
            }
        }
        for (UUID id : List.copyOf(mark.viewers())) {
            if (!ids.contains(id)) {
                mark.viewers().remove(id);
                Player player = plugin.getServer().getPlayer(id);
                if (player != null) {
                    mark.entities().forEach(entity -> player.hideEntity(plugin, entity));
                }
            }
        }
    }

    private Shown spawn(Mark mark, Location at) {
        World world = at.getWorld();
        Entity mushroom = world.spawn(at.clone().add(0, 0.35, 0), ItemDisplay.class, (Consumer<ItemDisplay>) display -> {
            hidden(display);
            display.setItemStack(items.mushroom());
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.6f), new Quaternionf()));
        });
        Entity words = world.spawn(at.clone().add(0, 0.8, 0), TextDisplay.class, (Consumer<TextDisplay>) display -> {
            hidden(display);
            display.text(Component.text(mark.text(), WORDS).appendNewline().append(Component.text(mark.name(), AUTHOR)));
            display.setLineWidth(160);
            display.setBackgroundColor(Color.fromARGB(110, 8, 14, 40));
        });
        return new Shown(List.of(mushroom, words), new HashSet<>());
    }

    private static void hidden(Display display) {
        display.setVisibleByDefault(false);
        display.setPersistent(false);
        display.setBillboard(Display.Billboard.VERTICAL);
        display.setBrightness(new Display.Brightness(15, 15));
    }

    private void remove(UUID mark) {
        Shown gone = shown.remove(mark);
        if (gone != null) {
            gone.entities().forEach(Entity::remove);
        }
    }

    /** After they come back they must be shown everything again. */
    void forget(Player player) {
        shown.values().forEach(mark -> mark.viewers().remove(player.getUniqueId()));
    }

    void clear() {
        List.copyOf(shown.keySet()).forEach(this::remove);
    }
}
