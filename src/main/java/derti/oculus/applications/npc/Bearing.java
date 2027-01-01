package derti.oculus.applications.npc;

import org.jspecify.annotations.Nullable;

/** In what way one of the characters moves and talks; everybody else still has the plain movements of {@link NpcPose}. */
enum Bearing {

    MECHANIC(SkinLibrary.MECHANIC, 1, 1, 1, 1, true, true),
    /** Quick and small, and her head is never straight. */
    AMELIE(SkinLibrary.AMELIE, 0.88, 1, 0.9, 1.15, true, false),
    /** Heavy and sparing: one hand is enough for him, the other one stays under the shawl, and so does his mouth. */
    BROKER(SkinLibrary.BROKER, 1.3, 1.16, 0.85, 0.45, false, false);

    /** Folder of the item models. */
    private final String models;
    /** How many times longer everything takes, and how much less he swings when he arrives. */
    final double slow;
    final double calm;
    /** How big his gestures are, and how much his head goes with his words. */
    final double size;
    final double tilt;
    /** What can be seen of his face while he talks. */
    final boolean mouth;
    final boolean brow;

    Bearing(String models, double slow, double calm, double size, double tilt, boolean mouth, boolean brow) {
        this.models = models;
        this.slow = slow;
        this.calm = calm;
        this.size = size;
        this.tilt = tilt;
        this.mouth = mouth;
        this.brow = brow;
    }

    static @Nullable Bearing of(String models) {
        for (Bearing bearing : values()) {
            if (bearing.models.equals(models)) {
                return bearing;
            }
        }
        return null;
    }
}
