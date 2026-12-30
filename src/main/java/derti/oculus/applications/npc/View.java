package derti.oculus.applications.npc;

import org.joml.Vector3f;

/**
 * What a camera sees in one tick of a scene.
 *
 * @param shot when it is another one than in the tick before, the picture changes at once
 * @param own  through the eyes of the player, who cannot see their own head
 */
record View(int shot, Vector3f eye, Vector3f aim, boolean own) {

    static View of(int shot, Vector3f eye, Vector3f aim) {
        return new View(shot, eye, aim, false);
    }

    /** Between two places of the same shot. @param part from 0 to 1 */
    static View between(int shot, Vector3f eye, Vector3f eyeThen, Vector3f aim, Vector3f aimThen, double part) {
        return new View(shot, new Vector3f(eye).lerp(eyeThen, (float) part), new Vector3f(aim).lerp(aimThen, (float) part), false);
    }

    /** As the game counts it, with +Z as 0. */
    float yaw() {
        Vector3f way = new Vector3f(aim).sub(eye);
        return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    float pitch() {
        Vector3f way = new Vector3f(aim).sub(eye);
        return (float) Math.toDegrees(-Math.atan2(way.y, Math.hypot(way.x, way.z)));
    }
}
