package derti.oculus.api;

/** How an action ended. */
public enum ActionResult {
    /** Done, and paid for if it costs something. */
    SUCCESS,
    /** Not possible: no money, no materials, no implant, switched off in the config, unknown id. */
    FAILED,
    /** There was nothing to do: the implant is already in, there is no virus, the firmware is the newest. */
    CANCELLED
}
