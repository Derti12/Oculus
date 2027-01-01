package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Part;

/**
 * How Amélie stands when she does nothing: her hands are joined before her, her weight goes from one foot to the other,
 * and from time to time she pushes up her glasses, looks at her watch or turns the toe of a boot. No game classes.
 */
final class AmeliePose {

    /** Ticks until all of it comes again, and from one foot to the other and back. */
    static final int ROUND = 560;
    private static final double SWAY = 300;
    /** When each of them begins and ends. */
    static final int[] GLASSES = {130, 182};
    static final int[] TOE = {230, 300};
    static final int[] WATCH = {390, 466};
    /** Ticks in which a hand is there. */
    private static final int REACH = 12;

    /** How far the hips go to the side, in pixels, and the length of a leg. */
    private static final double ASIDE = 0.8;
    private static final double LEG = 12;

    private AmeliePose() {
    }

    /**
     * @param pose  as anybody would stand, with the head already turned to whom she looks at; it is changed
     * @param time  ticks
     * @param alone nobody talks to her: looking at a watch in a conversation would be rude
     */
    static NpcPose stand(NpcPose pose, double time, boolean alone) {
        double now = time % ROUND;
        double breath = Math.sin(time * 0.08);
        double side = Math.tanh(2.5 * Math.sin(time * Math.PI * 2 / SWAY)); // 1: on her left foot
        double glasses = during(now, GLASSES);
        double watch = alone ? during(now, WATCH) : 0;
        double toe = during(now, TOE);

        pose.hips(ASIDE * side, 0, 0);
        pose.mix(Part.BODY, 1, 1 + breath * 0.7, 4 * side, 2.6 * side);
        double follow = Math.toDegrees(Math.asin(ASIDE * side / LEG)); // the boots stay where they are
        double right = (1 + side) / 2;
        double left = 1 - right;
        double turn = 13 * toe * Math.sin((now - TOE[0]) * 0.27);
        pose.mix(Part.RIGHT_LEG, 1, -5 * right, -5 - 9 * right + turn * right, -follow - 2.5 * right);
        pose.mix(Part.LEFT_LEG, 1, -5 * left, 5 + 9 * left + turn * left, -follow + 2.5 * left);

        // One hand in the other.
        pose.mix(Part.RIGHT_ARM, 1, -17 + breath, 30, 0);
        pose.mix(Part.RIGHT_FOREARM, 1, -42, 24, 0);
        pose.mix(Part.LEFT_ARM, 1, -11 + breath, -30, 0);
        pose.mix(Part.LEFT_FOREARM, 1, -38, -24, 0);

        double push = Math.pow(Math.sin(Math.clamp((now - GLASSES[0] - REACH) / 26, 0, 1) * Math.PI), 2);
        pose.mix(Part.RIGHT_ARM, glasses, -86 - 4 * push, 9, 2);
        pose.mix(Part.RIGHT_FOREARM, glasses, -70, 10, 0);

        pose.mix(Part.LEFT_ARM, watch, -29, -14, 2);
        pose.mix(Part.LEFT_FOREARM, watch, -84, -18 + 5 * Math.sin(now * 0.35), 0);

        float[] head = pose.of(Part.HEAD);
        pose.mix(Part.HEAD, 1, head[0] + 5 * glasses - 6 * push, head[1] - 4 * side, head[2] - 5 * side);
        pose.mix(Part.HEAD, watch, 31, 9, 3);
        return pose;
    }

    /** From 0 to 1 and back again. */
    private static double during(double now, int[] when) {
        return NpcPose.smooth(Math.clamp(Math.min(now - when[0], when[1] - now) / REACH, 0, 1));
    }
}
