package derti.oculus.applications.npc;

import derti.oculus.applications.npc.Held.Kind;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How he holds a thing in his right hand, uses it and puts it away, on top of any stance. Like {@link NpcPose}
 * without game classes.
 */
final class HeldPose {

    /** Ticks in which he takes it out of the pocket or puts it back. */
    static final int REACH = 14;
    private static final float PIXEL = NpcPose.SCALE / 16;
    private static final float LAMP = 0.52f;

    private HeldPose() {
    }

    /** How big it is: it comes out of the pocket. @param grip 0 in the pocket, 1 in the hand */
    static float size(double grip) {
        return (float) NpcPose.smooth(Math.clamp((grip - 0.4) / 0.2, 0, 1));
    }

    /**
     * @param done  the part of the use that is over; below zero: he only holds it
     * @param clock for breathing
     * @param eyes  how much he looks at it by himself, from 0 to 1
     */
    static void apply(NpcPose pose, Kind kind, double grip, double done, double clock, double eyes) {
        double holds = NpcPose.smooth(Math.clamp(grip * 2 - 1, 0, 1));
        double part = done < 0 ? 0 : Math.clamp(done, 0, 1);
        double use = done < 0 ? 0 : NpcPose.smooth(Math.min(1, Math.min(part, 1 - part) * 4)) * holds;
        head(pose, kind, holds, use, part, eyes);
        arms(pose, kind, grip, done, clock);
    }

    private static void head(NpcPose pose, Kind kind, double holds, double use, double part, double eyes) {
        switch (kind) {
            case BOTTLE -> pose.mix(Part.HEAD, use, -13 - pose.of(Part.BODY)[0], 0, 0);
            case BREAD -> pose.mix(Part.HEAD, use, 7 + 3 * Math.sin(part * Math.PI * 14) - pose.of(Part.BODY)[0], -4, 0);
            case BOOK -> pose.mix(Part.HEAD, holds * eyes, 30 - pose.of(Part.BODY)[0] * 0.8, -5 + 7 * Math.sin(part * Math.PI * 2), 0);
            case ROD -> pose.mix(Part.HEAD, holds * eyes * 0.7, 17 - pose.of(Part.BODY)[0] * 0.8, 0, 0);
            case TOOL, OWN -> pose.mix(Part.HEAD, use, 22 - pose.of(Part.BODY)[0] * 0.8, -13, 5 * Math.sin(part * Math.PI * 4));
            case LANTERN -> pose.mix(Part.HEAD, use * eyes, 2, 34 * Math.sin(part * Math.PI * 2), 0);
            default -> { }
        }
    }

    /** Without the head; for the one who walks, too. */
    static void arms(NpcPose pose, Kind kind, double grip, double done, double clock) {
        if (kind == Kind.NONE || grip <= 0) {
            return;
        }
        double holds = NpcPose.smooth(Math.clamp(grip * 2 - 1, 0, 1));
        double part = done < 0 ? 0 : Math.clamp(done, 0, 1);
        double use = done < 0 ? 0 : NpcPose.smooth(Math.min(1, Math.min(part, 1 - part) * 4)) * holds;
        double breath = Math.sin(clock * 0.08);
        right(pose, NpcPose.smooth(Math.min(1, grip * 2)), 22, 0, 3, 12, 0); // at the pocket
        switch (kind) {
            case BOTTLE -> {
                right(pose, holds, -24 + breath, 2, 5, 58, 12);
                right(pose, use, -70, 16, 2, 56 + 5 * Math.sin(part * Math.PI * 6), 30);
            }
            case BREAD -> {
                right(pose, holds, -22 + breath, 2, 5, 62, 14);
                right(pose, use, -62, 16, 2, 52 + 8 * Math.sin(part * Math.PI * 6), 30);
            }
            case BOOK -> {
                right(pose, holds, -22 + breath, 8, 2, 58, 34);
                left(pose, holds, -22 + breath, 8, 2, 58, 34);
                double leaf = Math.sin(part * Math.PI * 2);
                left(pose, use, -30 - 5 * leaf, 14, 0, 66 + 10 * leaf, 40 - 20 * leaf); // turns the page
            }
            case ROD -> {
                right(pose, holds, -28 + breath, 6, 2, 34, 14);
                left(pose, holds, -30 + breath, 12, 0, 46, 38);
                double pull = use * Math.pow(Math.sin(part * Math.PI * 3), 2);
                right(pose, pull, -50, 6, 2, 30, 14);
                left(pose, pull, -52, 12, 0, 40, 38);
            }
            case TOOL, OWN -> {
                right(pose, holds, -14 + breath, 0, 5, 42, 6);
                right(pose, use, -36, 4, 4, 42 + 8 * Math.sin(part * Math.PI * 6), 26);
            }
            default -> { // LANTERN
                double low = Math.clamp((-3 - pose.lift()) / 5, 0, 1); // who sits must lift it off the ground
                right(pose, holds, -34 - 48 * low + breath, 0, 12, 40 - 32 * low, 0);
                right(pose, use, -84, -14 * Math.sin(part * Math.PI * 2), 8, 24, 0);
            }
        }
    }

    // The angles are those in the world: however far he leans forward, the bottle stays upright.

    private static void right(NpcPose pose, double part, double x, double in, double out, double bend, double across) {
        pose.mix(Part.RIGHT_ARM, part, x - pose.of(Part.BODY)[0], in, -out);
        pose.mix(Part.RIGHT_FOREARM, part, -bend, across, 0);
    }

    private static void left(NpcPose pose, double part, double x, double in, double out, double bend, double across) {
        pose.mix(Part.LEFT_ARM, part, x - pose.of(Part.BODY)[0], -in, out);
        pose.mix(Part.LEFT_FOREARM, part, -bend, -across, 0);
    }

    /** Of an item that is shown as in the right hand of a player: the game turns it itself, each in its own way. */
    static Placed item(NpcPose pose, float yaw) {
        Placed arm = pose.place(Part.RIGHT_FOREARM, yaw);
        Vector3f hand = arm.turn().transform(new Vector3f(-0.5f, -NpcPose.HAND, 2)).mul(PIXEL);
        return new Placed(hand.add(arm.at()), new Quaternionf(arm.turn()).rotateX((float) Math.PI / 2));
    }

    /** Of the block of a lantern: it hangs from the hand, whatever the arm does. */
    static Placed lamp(NpcPose pose, float yaw, double clock, float size) {
        Placed arm = pose.place(Part.RIGHT_FOREARM, yaw);
        Vector3f hand = arm.turn().transform(new Vector3f(-0.5f, -NpcPose.HAND + 0.8f, 0)).mul(PIXEL).add(arm.at());
        Quaternionf turn = new Quaternionf().rotationY((float) Math.toRadians(-yaw))
                .rotateX((float) Math.toRadians(4 * Math.sin(clock * 0.09))).rotateZ((float) Math.toRadians(3 * Math.sin(clock * 0.07)));
        return new Placed(turn.transform(new Vector3f(-0.5f, -1, -0.5f)).mul(size * LAMP).add(hand), turn);
    }

    static float lampSize(double grip) {
        return size(grip) * LAMP;
    }
}
