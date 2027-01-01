package derti.oculus.applications.npc;

import java.util.Arrays;

/**
 * Moves a body in a scene: the scene says where everything wants to be, and it comes there as something with weight
 * does. Nothing begins with a jerk, the head is first, the trunk is heavy, and the hands come last and in a bow, for up
 * and down they take longer. Every tick once. No game classes.
 */
final class Springs {

    /** @param soft part of the way to a new goal that the goal itself goes in a tick */
    private enum Limb {
        HEAD(0.55, 0.19, 0.58), TRUNK(0.5, 0.13, 0.47), HAND(0.48, 0.17, 0.5), RISE(0.42, 0.14, 0.46);

        private final double soft;
        private final double pull;
        private final double brake;

        Limb(double soft, double pull, double brake) {
            this.soft = soft;
            this.pull = pull;
            this.brake = brake;
        }
    }

    /** The same for what has to be there at once. */
    private static final double QUICK_PULL = 0.42;
    private static final double QUICK_BRAKE = 0.72;

    final double[] at;
    final double[] goal;
    private final double[] speed;
    private final double[] pulls;
    private final Limb[] limbs;

    Springs(int axes) {
        at = new double[axes];
        goal = new double[axes];
        speed = new double[axes];
        pulls = new double[axes];
        limbs = new Limb[axes];
        Arrays.fill(limbs, Limb.TRUNK);
    }

    /** Three axes from here on are those of a head. */
    Springs head(int first) {
        Arrays.fill(limbs, first, first + 3, Limb.HEAD);
        return this;
    }

    /** Three axes from here on are the place of a hand: to the side, up, to the front. */
    Springs hand(int first) {
        Arrays.fill(limbs, first, first + 3, Limb.HAND);
        limbs[first + 1] = Limb.RISE;
        return this;
    }

    /** It is where it wants to be, and does not move. */
    void settle() {
        System.arraycopy(goal, 0, at, 0, at.length);
        System.arraycopy(goal, 0, pulls, 0, at.length);
        Arrays.fill(speed, 0);
    }

    /** @param quick from 0 to 1: how suddenly all of it happens */
    void move(double quick) {
        for (int i = 0; i < at.length; i++) {
            Limb limb = limbs[i];
            pulls[i] += (goal[i] - pulls[i]) * mix(limb.soft, 1, Math.min(1, 1.6 * quick));
            speed[i] += (pulls[i] - at[i]) * mix(limb.pull, QUICK_PULL, quick) - speed[i] * mix(limb.brake, QUICK_BRAKE, quick);
            at[i] += speed[i];
        }
    }

    /** Somebody holds it there, whatever it wants. */
    void hold(int axis, double value) {
        at[axis] = value;
        pulls[axis] = value;
        speed[axis] = 0;
    }

    private static double mix(double from, double to, double part) {
        return from + (to - from) * part;
    }
}
