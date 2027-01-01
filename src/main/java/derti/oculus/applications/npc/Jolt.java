package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Part;

/**
 * What a blow does to a body before anybody can think about it: the trunk goes the way it was pushed and swings back, the
 * head and the arms follow later. It lies over whatever he does just now, so it is seen even in the middle of a talk.
 * No game classes.
 */
final class Jolt {

    /** Degrees in a tick the trunk gets, and its spring. */
    private static final double PUSH = 13;
    private static final double PULL = 0.15;
    private static final double BRAKE = 0.36;
    /** Nobody is thrown farther than this, however often he is hit. */
    private static final double MOST = 20;
    /** Part of the way the head and the arms make in a tick, and how much of their delay is seen. */
    private static final double HEAD_COMES = 0.3;
    private static final double ARMS_COME = 0.2;
    private static final double HEAD_STAYS = 0.9;
    private static final double ARMS_STAY = 1.7;
    private static final int HOP = 7;

    /** Forward and to his left, in degrees. */
    private final double[] at = new double[2];
    private final double[] speed = new double[2];
    private final double[] head = new double[2];
    private final double[] arms = new double[2];
    private double high;
    private int hop = HOP;

    /**
     * @param ahead,left the way he is pushed, as he sees it: together as long as one
     * @param much       1 is usual
     * @param high       how far he jumps, in pixels
     */
    void hit(double ahead, double left, double much, double high) {
        speed[0] = PUSH * much * ahead;
        speed[1] = PUSH * much * left;
        this.high = high;
        hop = high > 0 ? 0 : HOP;
    }

    /** As {@link #hit} wants it. @param yaw where he looks, as in the game @param x,z from whoever hit him to him; nothing: from before him */
    static double[] way(float yaw, double x, double z) {
        double far = Math.hypot(x, z);
        if (far < 0.1) {
            return new double[] {-1, 0};
        }
        double aheadX = -Math.sin(Math.toRadians(yaw));
        double aheadZ = Math.cos(Math.toRadians(yaw));
        return new double[] {(x * aheadX + z * aheadZ) / far, (x * aheadZ - z * aheadX) / far};
    }

    void tick() {
        hop = Math.min(HOP, hop + 1);
        for (int axis = 0; axis < 2; axis++) {
            speed[axis] += -PULL * at[axis] - BRAKE * speed[axis];
            at[axis] = Math.clamp(at[axis] + speed[axis], -MOST, MOST);
            head[axis] += (at[axis] - head[axis]) * HEAD_COMES;
            arms[axis] += (at[axis] - arms[axis]) * ARMS_COME;
        }
    }

    boolean still() {
        return hop >= HOP && Math.abs(at[0]) + Math.abs(at[1]) + Math.abs(speed[0]) + Math.abs(speed[1]) < 0.05;
    }

    /** @param much less for somebody who sits or leans @return another pose, this one stays as it is */
    NpcPose over(NpcPose pose, double much) {
        NpcPose now = pose.copy();
        now.add(Part.BODY, at[0] * much, 0.5 * at[1] * much, -at[1] * much);
        double[] stays = {(at[0] - head[0]) * HEAD_STAYS * much, (at[1] - head[1]) * HEAD_STAYS * much};
        now.add(Part.HEAD, -stays[0], -0.5 * at[1] * much, stays[1]);
        double swings = (at[0] - arms[0]) * ARMS_STAY * much;
        double aside = (at[1] - arms[1]) * ARMS_STAY * much;
        for (Part arm : new Part[] {Part.RIGHT_ARM, Part.LEFT_ARM}) {
            now.add(arm, -swings, 0, arm == Part.RIGHT_ARM ? Math.min(0, aside) : Math.max(0, aside)); // not into the trunk
        }
        double[] hips = now.hips();
        double up = hop >= HOP ? 0 : Math.sin(Math.PI * hop / HOP) * high * much;
        now.hips(hips[0], hips[1] + up, hips[2]);
        return now;
    }
}
