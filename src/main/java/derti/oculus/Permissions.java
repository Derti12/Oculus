package derti.oculus;

import java.util.List;

/** Permission nodes declared in plugin.yml. */
public final class Permissions {

    public static final String USE = "oculus.use";
    /** {@code /radar}; an implant is needed as well. */
    public static final String RADAR = "oculus.radar";
    public static final String RADAR_INVISIBLE = "oculus.radar.invisible";
    public static final String ADMIN = "oculus.admin";
    public static final String NOTES_ADMIN = "oculus.notes.admin";
    public static final String ROUTES_ADMIN = "oculus.routes.admin";
    public static final String IMPLANT_ADMIN = "oculus.implant.admin";

    public static final String VIRUS_ADMIN = "oculus.virus.admin";
    /** Mushrooms, infection and marks of the mycelium. */
    public static final String MYCELIUM_ADMIN = "oculus.mycelium.admin";
    /** Makes a player a mechanic; the same can be done with {@code /oculus mechanic add}. */
    public static final String MECHANIC = "oculus.mechanic";
    /** Opens the bank with {@code /bank}. */
    public static final String BANK = "oculus.bank";
    public static final String BANK_FINE = "bank.fine";
    /** Opens the treasury; taking money out of it needs {@link #BANK_ADMIN}. */
    public static final String TREASURY = "bankkazna.use";
    public static final String BANK_ADMIN = "bank.admin";
    /** Hangs up contract boards. */
    public static final String BOARD_ADMIN = "oculus.board.admin";
    /** Places the mechanics who give implants. */
    public static final String NPC_ADMIN = "oculus.npc.admin";
    /** {@code /netherheat help} and {@code status}; needs no implant. */
    public static final String HEAT = "oculus.netherheat";
    /** Switches the heat of the Nether on and off. */
    public static final String HEAT_ADMIN = "oculus.netherheat.admin";
    /** Makes a player a guard: handcuffs, baton and a look into the inventory of others. */
    public static final String GUARD = "guard.use";
    /** Any of these makes {@code /oculus} visible; each branch then checks its own node. */
    public static final List<String> ROOT_VISIBLE = List.of(USE, ADMIN, NOTES_ADMIN, ROUTES_ADMIN, IMPLANT_ADMIN,
            VIRUS_ADMIN, MYCELIUM_ADMIN, MECHANIC, BOARD_ADMIN, NPC_ADMIN);

    private Permissions() {
    }
}
