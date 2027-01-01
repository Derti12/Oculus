package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.MerchantPose.aim;
import static derti.oculus.applications.npc.MerchantPose.bend;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.EnumMap;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The body of a player in a scene: told where hips, hands and feet are, it finds elbows and knees by itself. In pixels
 * of the model from a point on the ground; it looks to the south (+Z), its left is east. No game classes.
 */
final class Puppet {

    static final float PIXEL = NpcPose.SCALE / 16;
    private static final float THIGH = 6;
    /** A hand does not come nearer to its shoulder. */
    private static final float ROUND = 5.5f;

    final Vector3f hip = new Vector3f(0, 12, 0);
    Quaternionf body = new Quaternionf();
    Quaternionf head = new Quaternionf();
    /** Right one first. */
    final Vector3f[] hands = {new Vector3f(-6.4f, 12.4f, 1), new Vector3f(6.4f, 12.4f, 1)};
    final Vector3f[] soles = {new Vector3f(-2, 0, 0), new Vector3f(2, 0, 0)};
    /** Where the knees go; {@code null}: to the front of the body. */
    @org.jspecify.annotations.Nullable Vector3f knees;
    /** From 0 to 1: the elbows go out to the sides instead of down. */
    float spread;

    /** In blocks. */
    Map<Part, Placed> place() {
        Map<Part, Placed> parts = new EnumMap<>(Part.class);
        parts.put(Part.BODY, placed(hip, new Quaternionf(body)));
        parts.put(Part.HEAD, placed(body.transform(new Vector3f(0, 12, 0)).add(hip), new Quaternionf(head)));
        for (int i = 0; i < 2; i++) {
            boolean right = i == 0;
            int side = right ? -1 : 1;
            Vector3f shoulder = body.transform(new Vector3f(side * 5, 10, 0)).add(hip);
            Vector3f hand = new Vector3f(hands[i]);
            MerchantPose.ease(shoulder, hand, NpcPose.ELBOW + NpcPose.HAND);
            float near = Math.max(0, 1 - hand.distance(shoulder) / ROUND);
            if (near > 0) { // round the shoulder and not through it, or the elbow would not know where to go
                hand.add(body.transform(new Vector3f(side * 0.5f, -0.35f, 0.8f)).mul(ROUND * (float) NpcPose.smooth(near)));
            }
            Vector3f back = MerchantPose.elbow(body, side, new Vector3f(hand).sub(shoulder), new Vector3f(side * 0.55f, -0.75f, -0.45f), spread);
            Vector3f elbow = bend(shoulder, hand, NpcPose.ELBOW, NpcPose.HAND, back);
            Vector3f front = new Vector3f(back).negate();
            parts.put(right ? Part.RIGHT_ARM : Part.LEFT_ARM, placed(shoulder, aim(new Vector3f(elbow).sub(shoulder), front)));
            parts.put(right ? Part.RIGHT_FOREARM : Part.LEFT_FOREARM, placed(elbow, aim(new Vector3f(hand).sub(elbow), front)));

            Vector3f joint = knees == null ? new Vector3f(side * 2, 0, 0).add(hip) : body.transform(new Vector3f(side * 2, 0, 0)).add(hip);
            Vector3f sole = new Vector3f(soles[i]);
            Vector3f ahead = knees == null ? new Vector3f(side * 0.12f, 0, 1).normalize() : new Vector3f(knees);
            Vector3f knee = bend(joint, sole, THIGH, THIGH, ahead);
            parts.put(right ? Part.RIGHT_LEG : Part.LEFT_LEG, placed(joint, aim(new Vector3f(knee).sub(joint), ahead)));
            parts.put(right ? Part.RIGHT_SHIN : Part.LEFT_SHIN, placed(knee, aim(new Vector3f(sole).sub(knee), ahead)));
        }
        return parts;
    }

    private static Placed placed(Vector3f pixels, Quaternionf turn) {
        return new Placed(new Vector3f(pixels).mul(PIXEL), turn);
    }

    /** All of it around the point on the ground. @param yaw as the game counts it */
    static void turn(Map<Part, Placed> parts, float yaw) {
        Quaternionf root = new Quaternionf().rotationY((float) Math.toRadians(-yaw));
        parts.replaceAll((part, placed) -> new Placed(root.transform(new Vector3f(placed.at())), new Quaternionf(root).mul(placed.turn())));
    }
}
