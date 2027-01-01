package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Part;

/**
 * How the Broker stands when he does nothing: his weight on one foot, the left hand at the sash under the shawl, the
 * right one hangs. From time to time he pulls the shawl up to his nose; when nobody talks to him he also throws it over
 * his shoulder anew, winds the strap around his wrist and looks who is behind him. No game classes.
 */
final class BrokerPose {

    /** Ticks until all of it comes again, and from one foot to the other and back. */
    static final int ROUND = 900;
    private static final double SWAY = 450;
    /** When each of them begins and ends. */
    static final int[] COLLAR = {110, 168};
    static final int[] SHOULDER = {270, 340};
    static final int[] BEHIND = {490, 580};
    static final int[] WRIST = {700, 800};
    /** Ticks in which a hand is there. */
    private static final int REACH = 14;

    /** How far the hips go to the side, in pixels, and the length of a leg. */
    private static final double ASIDE = 0.6;
    private static final double LEG = 12;
    /** Degrees he is turned away. */
    private static final double AWAY = 9;

    private BrokerPose() {
    }

    /**
     * @param pose  as anybody would stand, with the head already turned to whom he looks at; it is changed
     * @param time  ticks
     * @param alone nobody talks to him, so he may look somewhere else
     */
    static NpcPose stand(NpcPose pose, double time, boolean alone) {
        rests(pose, time, side(time));
        passes(pose, time, alone);
        return pose;
    }

    /** The foot he stands on, from -1 to 1: his left one. */
    static double side(double time) {
        return Math.tanh(3 * Math.sin(time * Math.PI * 2 / SWAY));
    }

    /** The boots stay where they are. */
    static void feet(NpcPose pose, double side) {
        pose.hips(ASIDE * side, 0, 0);
        double follow = Math.toDegrees(Math.asin(ASIDE * side / LEG));
        pose.mix(Part.RIGHT_LEG, 1, -7, -4, -follow - 3);
        pose.mix(Part.LEFT_LEG, 1, 5, 20, -follow + 4);
    }

    /** Without anything he does from time to time. */
    static void rests(NpcPose pose, double time, double side) {
        double breath = Math.sin(time * 0.065);
        feet(pose, side);
        pose.mix(Part.BODY, 1, 4 + breath * 1.1, AWAY, 1.6 * side);
        pose.mix(Part.RIGHT_ARM, 1, 2 - breath, 0, -5);
        pose.mix(Part.RIGHT_FOREARM, 1, -12, 0, 0);
        pose.mix(Part.LEFT_ARM, 1, 4 - breath, 0, 9);
        pose.mix(Part.LEFT_FOREARM, 1, -66 - breath, -42, 0);
        pose.add(Part.HEAD, 2, -AWAY, -1.6 * side - 2);
    }

    /** What he does from time to time. */
    static void passes(NpcPose pose, double time, boolean alone) {
        double now = time % ROUND;
        double collar = during(now, COLLAR);
        double shoulder = alone ? during(now, SHOULDER) : 0;
        double behind = alone ? during(now, BEHIND) : 0;
        double wrist = alone ? during(now, WRIST) : 0;
        double turned = 20 * behind - 6 * shoulder;
        pose.add(Part.BODY, 2 * wrist, turned, 0);

        double tug = Math.pow(Math.sin(Math.clamp((now - COLLAR[0] - REACH) / 28, 0, 1) * Math.PI), 2);
        pose.mix(Part.RIGHT_ARM, collar, -52 - 8 * tug, 20, 0);
        pose.mix(Part.RIGHT_FOREARM, collar, -94 - 4 * tug, 16, 0);

        double thrown = Math.pow(Math.sin((now - SHOULDER[0]) * 0.13), 2);
        pose.mix(Part.RIGHT_ARM, shoulder, -72 - 10 * thrown, 42, 0);
        pose.mix(Part.RIGHT_FOREARM, shoulder, -62, 24, 0);

        double winds = (now - WRIST[0]) * 0.3;
        pose.mix(Part.RIGHT_ARM, wrist, -34, 22, 0);
        pose.mix(Part.RIGHT_FOREARM, wrist, -52, 20, 0);
        pose.mix(Part.LEFT_ARM, wrist, -36 + 5 * Math.sin(winds), -22, 0);
        pose.mix(Part.LEFT_FOREARM, wrist, -62 + 7 * Math.cos(winds), -40, 0);

        pose.add(Part.HEAD, 5 * tug * collar, -turned, 0);
        pose.mix(Part.HEAD, shoulder, 12, 22, 4);
        pose.mix(Part.HEAD, wrist, 26, -4, 0);
        pose.mix(Part.HEAD, behind, 6, 62, 0);
    }

    /** From 0 to 1 and back again. */
    private static double during(double now, int[] when) {
        return NpcPose.smooth(Math.clamp(Math.min(now - when[0], when[1] - now) / REACH, 0, 1));
    }
}
