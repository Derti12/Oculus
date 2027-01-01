package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Part;

/**
 * Lets a body come to the pose it shall have as something with weight does: every joint is on a spring of its own. The
 * head is first, the trunk is slow, a forearm starts later than its upper arm, and whatever arrives fast goes a little
 * too far and comes back. No game classes.
 */
final class Motion {

    /** Ticks an arm pulls back before it goes somewhere, and how much of the way, in degrees at most. */
    static final int WINDS = 3;
    private static final double BACK = 0.16;
    private static final double BACK_MOST = 11;
    /** Shorter ways need no run-up. */
    private static final double SHORT = 24;
    /** Degrees in a tick: a long way takes longer. */
    static final double FASTEST = 25;
    /** The longest {@link Joint#later}, and one. */
    private static final int KEPT = 6;

    /** @param later ticks it starts after the others; {@code pull} and {@code brake}: of its spring, per tick */
    private record Joint(int later, double pull, double brake) {

        private static final Joint HEAD = new Joint(0, 0.24, 0.66);
        private static final Joint BODY = new Joint(0, 0.13, 0.5);
        private static final Joint ARM = new Joint(1, 0.16, 0.4);
        private static final Joint FOREARM = new Joint(3, 0.2, 0.39);
        /** The same for the hips, otherwise the feet would slide; they never go too far. */
        private static final Joint LEG = new Joint(0, 0.1, 0.64);

        static Joint of(Part part) {
            return switch (part) {
                case HEAD -> HEAD;
                case BODY -> BODY;
                case RIGHT_ARM, LEFT_ARM -> ARM;
                case RIGHT_FOREARM, LEFT_FOREARM -> FOREARM;
                default -> LEG;
            };
        }

        /** The same spring, but everything takes longer, and it swings less. */
        Joint of(Bearing bearing) {
            double slow = bearing.slow;
            return new Joint((int) Math.round(later * slow), pull / slow / slow, brake / slow * bearing.calm);
        }

        double speed(double speed, double way, double fastest) {
            return Math.clamp(speed * (1 - brake) + way * pull, -fastest, fastest);
        }
    }

    private final Joint[] joints = new Joint[Part.USUAL.size()];
    private final Joint hip;
    private final double fastest;
    private final int winds;
    private final float[][][] goals = new float[KEPT][][];
    private final double[][] speeds = new double[Part.USUAL.size()][3];
    private final double[] drift = new double[3];
    /** Where the arms were when they began to pull back, and ticks left of it. */
    private final float[][] from = new float[Part.USUAL.size()][];
    private int winding;

    Motion(Bearing bearing) {
        for (Part part : Part.USUAL) {
            joints[part.ordinal()] = Joint.of(part).of(bearing);
        }
        hip = Joint.LEG.of(bearing);
        fastest = FASTEST / bearing.slow;
        winds = (int) Math.round(WINDS * bearing.slow);
    }

    /** Something new begins, and the arms shall pull back before it. */
    void wind(NpcPose pose) {
        winding = winds;
        for (Part part : Part.USUAL) {
            from[part.ordinal()] = pose.of(part).clone();
        }
    }

    /** One tick. @param pose where he is; it is changed */
    void follow(NpcPose pose, NpcPose wanted) {
        System.arraycopy(goals, 0, goals, 1, KEPT - 1);
        goals[0] = new float[Part.USUAL.size()][];
        for (Part part : Part.USUAL) {
            goals[0][part.ordinal()] = goal(part, wanted.of(part));
        }
        winding = Math.max(0, winding - 1);
        for (Part part : Part.USUAL) {
            Joint joint = joints[part.ordinal()];
            float[][] then = goals[joint.later] == null ? goals[0] : goals[joint.later];
            float[] goal = then[part.ordinal()];
            float[] at = pose.of(part);
            double[] speed = speeds[part.ordinal()];
            for (int axis = 0; axis < 3; axis++) {
                speed[axis] = joint.speed(speed[axis], goal[axis] - at[axis], fastest);
                at[axis] += (float) speed[axis];
            }
        }
        double[] hips = pose.hips();
        double[] there = wanted.hips();
        for (int axis = 0; axis < 3; axis++) {
            drift[axis] = hip.speed(drift[axis], there[axis] - hips[axis], fastest);
            hips[axis] += drift[axis];
        }
        pose.hips(hips[0], hips[1], hips[2]);
    }

    private float[] goal(Part part, float[] wanted) {
        float[] goal = wanted.clone();
        boolean arm = part.name().endsWith("ARM");
        if (winding <= 0 || !arm) {
            return goal;
        }
        float[] start = from[part.ordinal()];
        for (int axis = 0; axis < 3; axis++) {
            double way = wanted[axis] - start[axis];
            goal[axis] = (float) (start[axis] - (Math.abs(way) < SHORT ? 0 : Math.clamp(way * BACK, -BACK_MOST, BACK_MOST)));
        }
        if (part == Part.RIGHT_FOREARM || part == Part.LEFT_FOREARM) {
            goal[0] = Math.min(goal[0], 0); // an elbow bends only one way
        }
        return goal;
    }

    /** He was moved by somebody else in this tick. */
    void rest() {
        winding = 0;
        java.util.Arrays.fill(goals, null);
        java.util.Arrays.fill(drift, 0);
        for (double[] speed : speeds) {
            java.util.Arrays.fill(speed, 0);
        }
    }
}
