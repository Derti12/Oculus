package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Part;

/**
 * How the Broker stands when he does nothing: half turned away with the steel shoulder to the front, a thumb behind the
 * belt, the other arm under the cloak. From time to time he pulls the hood deeper into his face, tightens the strap of a
 * bracer, counts the implants on his chest or looks who is behind him. No game classes.
 */
final class BrokerPose {

    /** Ticks until all of it comes again, and from one foot to the other and back. */
    static final int ROUND = 900;
    private static final double SWAY = 450;
    /** When each of them begins and ends. */
    static final int[] HOOD = {110, 168};
    static final int[] STRAP = {290, 378};
    static final int[] BEHIND = {500, 590};
    static final int[] COUNT = {700, 800};
    /** Ticks in which a hand is there. */
    private static final int REACH = 14;

    /** How far the hips go to the side, in pixels, and the length of a leg. */
    private static final double ASIDE = 0.6;
    private static final double LEG = 12;
    /** Degrees he is turned away. */
    private static final double AWAY = 17;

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
        double strap = during(now, STRAP);
        double behind = alone ? during(now, BEHIND) : 0;
        double count = alone ? during(now, COUNT) : 0;

        pose.hips(ASIDE * side, 0, 0);
        double turned = AWAY + 20 * behind - 9 * strap;
        pose.mix(Part.BODY, 1, 2.5 + breath * 1.1 + 4 * strap, turned, 1.6 * side);
        double follow = Math.toDegrees(Math.asin(ASIDE * side / LEG)); // the boots stay where they are
        pose.mix(Part.RIGHT_LEG, 1, -7, -4, -follow - 3);
        pose.mix(Part.LEFT_LEG, 1, 5, 24, -follow + 4);

        // The right thumb behind the belt, the left arm under the cloak.
        pose.mix(Part.RIGHT_ARM, 1, 9 + 1.5 * breath, -6, -15);
        pose.mix(Part.RIGHT_FOREARM, 1, -58, 42, 0);
        pose.mix(Part.LEFT_ARM, 1, -6 - breath, -8, 7);
        pose.mix(Part.LEFT_FOREARM, 1, -50, -34, 0);

        double tug = Math.pow(Math.sin(Math.clamp((now - HOOD[0] - REACH) / 28, 0, 1) * Math.PI), 2);
        pose.mix(Part.RIGHT_ARM, hood, -136 + 8 * tug, 4, 0);
        pose.mix(Part.RIGHT_FOREARM, hood, -58 - 4 * tug, 18, 0);

        double pull = Math.pow(Math.sin((now - STRAP[0]) * 0.16), 2);
        pose.mix(Part.LEFT_ARM, strap, -52, -26, 2);
        pose.mix(Part.LEFT_FOREARM, strap, -52, -48, 0);
        pose.mix(Part.RIGHT_ARM, strap, -38, 24, 0);
        pose.mix(Part.RIGHT_FOREARM, strap, -62 - 9 * pull, 30 - 12 * pull, 0);

        double along = Math.sin((now - COUNT[0]) * 0.11);
        pose.mix(Part.RIGHT_ARM, count, -27 - 5 * along, 20, 0);
        pose.mix(Part.RIGHT_FOREARM, count, -88 - 8 * along, 34, 0);

        float[] head = pose.of(Part.HEAD);
        pose.mix(Part.HEAD, 1, head[0] + 5 + 7 * tug * hood, head[1] - turned, head[2] - 1.6 * side - 2);
        pose.mix(Part.HEAD, strap, alone ? 30 : 12, alone ? 6 : head[1], -4);
        pose.mix(Part.HEAD, count, 34, -6, 0);
        pose.mix(Part.HEAD, behind, 6, 62, 0);
        return pose;
    }

    /** From 0 to 1 and back again. */
    private static double during(double now, int[] when) {
        return NpcPose.smooth(Math.clamp(Math.min(now - when[0], when[1] - now) / REACH, 0, 1));
    }
}
