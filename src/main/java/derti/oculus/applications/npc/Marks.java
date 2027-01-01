package derti.oculus.applications.npc;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Little pictures that fly out of something: they pop up, rise to one side and then to the other, and become smaller. */
final class Marks {

    /** Notes from the speaker, signals from the antenna. */
    static final List<String> NOTES = List.of("note", "notes");
    static final List<String> SIGNALS = List.of("signal", "pulse");
    private static final int LIVES = 36;
    /** Ticks between two places. */
    private static final int GLIDE = 2;

    private static final class Mark {

        private final ItemDisplay display;
        private final Vector3f from;
        private final Vector3f way;
        private final float size;
        private final double sways = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        private int age;

        private Mark(ItemDisplay display, Vector3f from, Vector3f way, float size) {
            this.display = display;
            this.from = from;
            this.way = way;
            this.size = size;
        }
    }

    private final List<Mark> marks = new ArrayList<>();

    /** @param feet   without a turn @param from of them, in blocks @param way in which it flies, in blocks until its end */
    void send(JavaPlugin plugin, Location feet, String picture, Vector3f from, Vector3f way, List<Player> viewers) {
        if (viewers.isEmpty()) {
            return;
        }
        ItemDisplay display = feet.getWorld().spawn(feet, ItemDisplay.class, created -> {
            created.setVisibleByDefault(false);
            created.setPersistent(false);
            created.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            created.setBillboard(Display.Billboard.CENTER);
            created.setBrightness(new Display.Brightness(15, 15));
            created.setItemStack(SkinLibrary.item("npc/amelie/" + picture));
            created.setTransformation(new Transformation(new Vector3f(from), new Quaternionf(), new Vector3f(), new Quaternionf()));
        });
        viewers.forEach(viewer -> viewer.showEntity(plugin, display));
        marks.add(new Mark(display, new Vector3f(from), new Vector3f(way), (float) ThreadLocalRandom.current().nextDouble(0.2, 0.28)));
    }

    void tick() {
        for (Iterator<Mark> all = marks.iterator(); all.hasNext(); ) {
            Mark mark = all.next();
            if (++mark.age > LIVES || !mark.display.isValid()) {
                mark.display.remove();
                all.remove();
            } else if (mark.age % GLIDE == 1) {
                double part = Math.min(1, (mark.age + GLIDE) / (double) LIVES);
                double gone = 1 - (1 - part) * (1 - part); // quick at first
                float side = (float) (0.06 * part * Math.sin(mark.sways + mark.age * 0.3));
                Vector3f at = new Vector3f(mark.way).mul((float) gone).add(mark.from).add(side, 0, side);
                float size = mark.size * (float) (Math.min(1, part * 6) * Math.min(1, (1 - part) * 3.5));
                mark.display.setInterpolationDelay(0);
                mark.display.setInterpolationDuration(GLIDE);
                mark.display.setTransformation(new Transformation(at, new Quaternionf(), new Vector3f(size), new Quaternionf()));
            }
        }
    }

    void clear() {
        marks.forEach(mark -> mark.display.remove());
        marks.clear();
    }
}
