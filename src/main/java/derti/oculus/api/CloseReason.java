package derti.oculus.api;

/** Why a session ended. */
public enum CloseReason {
    /** {@link NpcSession#close()} was called. */
    FINISHED,
    /** The player pressed Shift. */
    LEFT,
    /** For a minute the player chose nothing or the plugin gave no next line. */
    TIMEOUT,
    /** Damage, death, a teleport, a change of the game mode, a reload, the NPC was removed, a callback failed. */
    INTERRUPTED,
    /** The player left the server. */
    QUIT
}
