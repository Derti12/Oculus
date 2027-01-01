package derti.oculus.applications.npc;

import derti.oculus.applications.npc.Mimic.Eyes;
import java.util.EnumSet;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** In what way one of the characters moves and talks; everybody else still has the plain movements of {@link NpcPose}. */
enum Bearing {

    MECHANIC(SkinLibrary.MECHANIC, 1, 1, 1, 1, EnumSet.of(Eyes.LOOK, Eyes.BLINK, Eyes.BROW, Eyes.CROSS), 1, 0),
    /** Quick, her head is never straight, and everything she thinks is seen on her face. */
    AMELIE(SkinLibrary.AMELIE, 0.88, 1, 1, 1.2, EnumSet.allOf(Eyes.class), 1.2, 1.7),
    /** Heavy: one hand is enough for him most of the time. His mouth is under the shawl, so his eyes say the rest. */
    BROKER(SkinLibrary.BROKER, 1.25, 1.16, 1, 0.7, EnumSet.of(Eyes.LOOK, Eyes.BLINK, Eyes.BROW, Eyes.CROSS, Eyes.LEFT, Eyes.RIGHT), 0.45, 0);

    /** Folder of the item models. */
    private final String models;
    /** How many times longer everything takes, and how much less he swings when he arrives. */
    final double slow;
    final double calm;
    /** How big his gestures are, and how much his head goes with his words. */
    final double size;
    final double tilt;
    /** What can be seen of his face: there is a model of each with every shape of the mouth. */
    final Set<Eyes> eyes;
    /** What a blow does to him, see {@link Jolt#hit}. */
    final double light;
    final double hop;

    Bearing(String models, double slow, double calm, double size, double tilt, Set<Eyes> eyes, double light, double hop) {
        this.models = models;
        this.slow = slow;
        this.calm = calm;
        this.size = size;
        this.tilt = tilt;
        this.eyes = eyes;
        this.light = light;
        this.hop = hop;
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
