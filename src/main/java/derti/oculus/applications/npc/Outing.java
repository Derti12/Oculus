package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcCard.Point;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.World;
import org.jspecify.annotations.Nullable;

/**
 * One NPC away from his place because of a conversation: the errands one after another, and then the same way back.
 * While he talks to somebody he stays where he is.
 */
final class Outing {

    /** Ticks he stays at the end before he goes back. */
    private static final int LINGER = 160;

    private final Deque<Errand> errands = new ArrayDeque<>();
    /** Points of the way back; the last one is where he was before all of it. */
    private final Deque<Point> back = new ArrayDeque<>();
    private boolean going;
    private int linger;

    /** Whether he is not where he usually would be. */
    boolean away() {
        return !errands.isEmpty() || !back.isEmpty();
    }

    /** The one he is busy with now. */
    @Nullable Errand errand() {
        return errands.peek();
    }

    /** @return those of the same player that it replaces */
    List<Errand> add(Errand errand) {
        List<Errand> old = drop(errand.player());
        errands.add(errand);
        return old;
    }

    /** @return what will not happen any more */
    List<Errand> drop(UUID player) {
        List<Errand> gone = errands.stream().filter(errand -> errand.player().equals(player)).toList();
        gone.forEach(this::done);
        return gone;
    }

    void done(Errand errand) {
        going = going && errand != errands.peek();
        errands.remove(errand);
        linger = LINGER;
    }

    /** Forgets everything. @return the errands that were left */
    List<Errand> clear() {
        List<Errand> gone = List.copyOf(errands);
        errands.clear();
        back.clear();
        going = false;
        return gone;
    }

    /** Where he belongs; {@code null} when he is there. */
    @Nullable Point origin() {
        return back.peekLast();
    }

    /** One tick; only for somebody who has a body now and talks to nobody. */
    void tick(NpcFigure figure, World world) {
        figure.stay(20); // he does not sit down before he is back
        figure.pocket(20);
        Errand now = errands.peek();
        if (now != null) {
            if (!now.there()) {
                go(figure, world, now);
            }
        } else if (linger > 0) {
            linger--;
        } else if (!back.isEmpty() && Stroll.step(figure, world, back.peek(), NpcCard.Route.SPEED)) {
            Point point = back.pop();
            if (back.isEmpty()) {
                turn(figure, world, point.yaw());
            }
        }
    }

    private void go(NpcFigure figure, World world, Errand now) {
        if (!going) {
            Location place = figure.feet(world);
            back.push(new Point(place.getX(), place.getY(), place.getZ(), figure.ahead(), 0));
            going = true;
        }
        NpcCard.Step step = now.step();
        if (Stroll.step(figure, world, step.to(), step.speed())) {
            going = false;
            now.reached();
            if (now.there()) {
                turn(figure, world, step.to().yaw());
            }
        }
    }

    private static void turn(NpcFigure figure, World world, float yaw) {
        Location place = figure.feet(world);
        place.setYaw(yaw);
        figure.move(place);
    }
}
