package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Part;

/**
 * How the Broker stands when he does nothing: the blade in his right hand points to the ground, away from him, the left
 * arm is under the cloak. He never lets go of the blade, so whatever he wants to show he shows with the left hand. From
 * time to time he pulls the hood deeper into his face or knocks on the ground with the point; when nobody talks to him he
 * also winds the cloth around the grip anew, looks along the edge and who is behind him. No game classes.
 */
final class BrokerPose {

    /** Ticks until all of it comes again, and from one foot to the other and back. */
    static final int ROUND = 900;
    private static final double SWAY = 450;
    /** When each of them begins and ends. */
    static final int[] HOOD = {110, 168};
    static final int[] STRAP = {250, 340};
    static final int[] KNOCK = {420, 462};
    static final int[] BEHIND = {530, 620};
    static final int[] EDGE = {720, 820};
    /** Ticks in which a hand is there. */
    private static final int REACH = 14;

    /** How far the hips go to the side, in pixels, and the length of a leg. */
    private static final double ASIDE = 0.6;
    private static final double LEG = 12;
    /** Degrees he is turned away. */
    private static final double AWAY = 9;
    /** How far the arm with the blade is away from him. */
    private static final double OUT = -43;

    private BrokerPose() {
    }

    /**
     * @param pose  as anybody would stand, with the head already turned to whom he looks at; it is changed
     * @param time  ticks
     * @param alone nobody talks to him, so he may look somewhere else
     */
    static NpcPose stand(NpcPose pose, double time, boolean alone) {
        double now = time % ROUND;
        double breath = Math.sin(time * 0.065);
        double side = Math.tanh(3 * Math.sin(time * Math.PI * 2 / SWAY)); // 1: on his left foot
        double hood = during(now, HOOD);
        double knock = during(now, KNOCK);
        double strap = alone ? during(now, STRAP) : 0;
        double behind = alone ? during(now, BEHIND) : 0;
        double edge = alone ? during(now, EDGE) : 0;

        pose.hips(ASIDE * side, 0, 0);
        double turned = AWAY + 20 * behind - 6 * strap;
        pose.mix(Part.BODY, 1, 4 + breath * 1.1 + 4 * strap, turned, 1.6 * side);
        double follow = Math.toDegrees(Math.asin(ASIDE * side / LEG)); // the boots stay where they are
        pose.mix(Part.RIGHT_LEG, 1, -7, -4, -follow - 3);
        pose.mix(Part.LEFT_LEG, 1, 5, 20, -follow + 4);

        blade(pose, 1, breath);
        pose.mix(Part.LEFT_ARM, 1, 1 - breath, 0, 3);
        pose.mix(Part.LEFT_FOREARM, 1, -7, 0, 0);

        double tug = Math.pow(Math.sin(Math.clamp((now - HOOD[0] - REACH) / 28, 0, 1) * Math.PI), 2);
        pose.mix(Part.LEFT_ARM, hood, -136 + 8 * tug, -4, 0);
        pose.mix(Part.LEFT_FOREARM, hood, -58 - 4 * tug, -18, 0);

        // Up a little and down again, twice.
        double up = Math.abs(Math.sin((now - KNOCK[0]) * Math.PI / 14)) * knock;
        pose.mix(Part.RIGHT_ARM, 1, pose.of(Part.RIGHT_ARM)[0] - 3 * up, pose.of(Part.RIGHT_ARM)[1], pose.of(Part.RIGHT_ARM)[2] - 6 * up);

        double pull = Math.pow(Math.sin((now - STRAP[0]) * 0.16), 2);
        pose.mix(Part.RIGHT_ARM, strap, -40, 34, -6);
        pose.mix(Part.RIGHT_FOREARM, strap, -34, 14, 0);
        pose.mix(Part.LEFT_ARM, strap, -52 - 4 * pull, -34, 0);
        pose.mix(Part.LEFT_FOREARM, strap, -40 - 12 * pull, -38, 0);

        double along = Math.sin((now - EDGE[0]) * 0.07);
        pose.mix(Part.RIGHT_ARM, edge, -58, -14 + 5 * along, -8);
        pose.mix(Part.RIGHT_FOREARM, edge, -74, 40 + 8 * along, 0);

        // On its way the blade would go through the ground: he lifts it over.
        double over = 4 * (strap * (1 - strap) + edge * (1 - edge));
        float[] arm = pose.of(Part.RIGHT_ARM);
        float[] forearm = pose.of(Part.RIGHT_FOREARM);
        pose.mix(Part.RIGHT_ARM, 1, arm[0] - 16 * over, arm[1], arm[2]);
        pose.mix(Part.RIGHT_FOREARM, 1, forearm[0] - 32 * over, forearm[1], forearm[2]);

        float[] head = pose.of(Part.HEAD);
        pose.mix(Part.HEAD, 1, head[0] + 2 + 7 * tug * hood, head[1] - turned, head[2] - 1.6 * side - 2);
        pose.mix(Part.HEAD, strap, 28, 12, 4);
        pose.mix(Part.HEAD, edge, 8 - 6 * along, 20, 6);
        pose.mix(Part.HEAD, behind, 6, 62, 0);
        return pose;
    }

    /**
     * Anything else he does with the blade in his hand: what the right hand would show the left one does.
     *
     * @param walks from 0 to 1: then the point is higher, and behind him
     */
    static NpcPose armed(NpcPose pose, double walks) {
        float[] right = pose.of(Part.RIGHT_ARM);
        NpcPose now = walks <= 0 && right[0] < pose.of(Part.LEFT_ARM)[0] - 8 ? pose.otherHand() : pose;
        blade(now, 1, 0);
        now.mix(Part.RIGHT_ARM, walks, 24, 0, -30);
        now.mix(Part.RIGHT_FOREARM, walks, -6, 0, 0);
        return now;
    }

    /** Down and away from him, the point just above the ground. */
    private static void blade(NpcPose pose, double share, double breath) {
        pose.mix(Part.RIGHT_ARM, share, -10 + breath, -4, OUT - 0.5 * breath);
        pose.mix(Part.RIGHT_FOREARM, share, -5, 0, 0);
    }

    /** From 0 to 1 and back again. */
    private static double during(double now, int[] when) {
        return NpcPose.smooth(Math.clamp(Math.min(now - when[0], when[1] - now) / REACH, 0, 1));
    }
}
