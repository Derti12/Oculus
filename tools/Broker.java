import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The Broker, who takes implants out of heads and belongs to nobody, after the picture the user has chosen: a striped
 * hood so deep that there is hardly a face in it, a heavy cloak over his left side that ends in long torn ribbons, plates
 * on the right shoulder, a blade in the right hand whose grip is wrapped in cloth, a broad sword in a sheath across the
 * back, a big lamp with something violet in it at the belt, steel on the shins.
 *
 * <p>Muted colors whose shadows turn to violet, folds as uneven stripes, torn edges, two layers. The cloth is woven by
 * numbers, see {@link #cloth}, and every piece of it gets its own place on the picture of the cloak.
 */
final class Broker {

    private static final String SKIN = "broker";
    private static final String GEAR = "broker_gear";
    private static final String CLOAK = "broker_cloak";
    private static final int CLOAK_SIZE = 128;

    // from dark to light
    private static final int[] MAROON = {0x25121B, 0x38191F, 0x4B2127, 0x5C2B2B, 0x6D3830, 0x7F4837};
    private static final int[] SOOT = {0x120E15, 0x1B141B, 0x271A21, 0x351F26, 0x44262A};
    private static final int[] DARK = {0x121118, 0x1A1922, 0x24232E, 0x2F303C, 0x3C3E4B};
    private static final int[] STEEL = {0x262D44, 0x3B4862, 0x56697F, 0x7690A0, 0x9DB5BA, 0xCBD9D6};
    private static final int[] LEATHER = {0x22140F, 0x352016, 0x493019, 0x5C431F, 0x755A34};
    private static final int[] WRAP = {0x7C685C, 0xA38B76, 0xC2AC90, 0xDCCBAE};
    /** What he has sewn it up with, and what he has hunted. */
    private static final int[] MOSS = {0x1F221C, 0x2D3226, 0x3C4330, 0x4D553B};
    private static final int[] SLATE = {0x22242E, 0x31343F, 0x424652, 0x555A66};
    private static final int[] BONE = {0x6E5F4E, 0x9A8A70, 0xC4B595, 0xE4DABD};
    private static final int[] FUR = {0x1E1715, 0x332722, 0x4B3A30, 0x665142, 0x857060};
    private static final int[] GLOW = {0x8A2A9A, 0xC94BD0, 0xEE82F0, 0xFAC4F8};

    private static final BufferedImage WOVEN = new BufferedImage(CLOAK_SIZE, CLOAK_SIZE, BufferedImage.TYPE_INT_ARGB);
    /** Where the next piece of cloth goes. */
    private static int nextX;
    private static int nextY;
    private static int rowHeight;
    private static int pieces;

    private Broker() {
    }

    static void write() throws IOException {
        PackGenerator.image("assets/oculus/textures/item/npc/" + SKIN + ".png", skin());
        PackGenerator.image("assets/oculus/textures/item/npc/" + GEAR + ".png", gear());
        save("head", Npc.box(4, 8, 4, 8, 8, 8, 0, 0, 0), Npc.box(4, 8, 4, 8, 8, 8, 32, 0, 0.7), hood());
        save("body", Npc.box(4, 8, 6, 8, 12, 4, 16, 16, 0), Npc.box(4, 8, 6, 8, 12, 4, 16, 32, 0.3), torso());
        save("right_arm", Npc.limb(7, 4, 4, 6, 40, 16, 0, 0), Npc.limb(7, 4, 4, 6, 40, 32, 0, 0.27), pauldron());
        save("right_forearm", Npc.limb(7, 2, 4, 8, 40, 16, 4, 0), Npc.limb(7, 2, 4, 8, 40, 32, 4, 0.3), bracer());
        List<String> armed = bracer();
        armed.addAll(blade());
        save("right_forearm_armed", Npc.limb(7, 2, 4, 8, 40, 16, 4, 0), Npc.limb(7, 2, 4, 8, 40, 32, 4, 0.3), armed);
        save("left_arm", Npc.limb(5, 4, 4, 6, 32, 48, 0, 0), Npc.limb(5, 4, 4, 6, 48, 48, 0, 0.27), List.of());
        save("left_forearm", Npc.limb(5, 2, 4, 8, 32, 48, 4, 0), Npc.limb(5, 2, 4, 8, 48, 48, 4, 0.3), List.of());
        save("right_leg", Npc.limb(6, 2, 4, 6, 0, 16, 0, 0), Npc.limb(6, 2, 4, 6, 0, 32, 0, 0.34), List.of());
        save("right_shin", Npc.limb(6, 2, 4, 8, 0, 16, 4, 0), Npc.limb(6, 2, 4, 8, 0, 32, 4, 0.3), greave());
        save("left_leg", Npc.limb(6, 2, 4, 6, 16, 48, 0, 0), Npc.limb(6, 2, 4, 6, 0, 48, 0, 0.33), List.of());
        save("left_shin", Npc.limb(6, 2, 4, 8, 16, 48, 4, 0), Npc.limb(6, 2, 4, 8, 0, 48, 4, 0.29), splint());
        // The blade alone: it waits in the ground while he works. Its point is as far from the middle as in his hand.
        model("blade", String.join(",\n", blade()));
        implant();
        marks();
        PackGenerator.image("assets/oculus/textures/item/npc/" + CLOAK + ".png", WOVEN);
    }

    // ── what is more than a skin ─────────────────────────────────

    /** The brim hangs down to the eyes; corners and rims are torn and stand off. */
    private static List<String> hood() {
        List<String> all = new ArrayList<>();
        cloth(all, 3.1, 12.1, 2.5, 12.9, 16.9, 3.3, MAROON, 0.5, true, "");
        cloth(all, 3.1, 11.5, 2.2, 12.9, 12.9, 3, MAROON, 0.68, false, "");
        cloth(all, 3, 7.3, 2.6, 4.4, 12.2, 4.4, MAROON, 0.42, true, "");
        cloth(all, 11.6, 7, 2.6, 13, 12.2, 4.4, MAROON, 0.5, true, "");
        // On top, and behind it is higher.
        cloth(all, 3.8, 16.5, 3.4, 12.2, 17.3, 12.4, MAROON, 0.62, true, "");
        cloth(all, 4.6, 17.2, 7.4, 11.4, 17.8, 12.6, MAROON, 0.4, true, "");
        // Down the back.
        cloth(all, 3.6, 8.6, 12.5, 12.4, 16.8, 13.2, MAROON, 0.44, true, tilt(8, 16.8, 12.5, -3, 0));
        cloth(all, 4.6, 6.6, 12.9, 11, 12.6, 13.6, MAROON, 0.56, true, tilt(8, 12.6, 12.9, -8, 0));
        // Sewn up with whatever there was.
        cloth(all, 4.3, 13.6, 2.2, 6.8, 16, 2.6, SLATE, 0.55, false, tilt(5.5, 15, 2.4, 0, 6));
        stitches(all, 4.2, 13.5, 2, 2.6);
        cloth(all, 12.8, 11.4, 6.4, 13.2, 14.4, 9.6, MOSS, 0.55, false, "");
        // What is torn.
        for (double[] at : new double[][] {{12.3, 15.6, 6, 1.1, 2}, {12.5, 11, 9, 0.9, 1.6}, {2.5, 14.9, 8, 0.9, 2.3}, {2.4, 10.3, 5.4, 0.9, 1.5},
                {2.5, 8.2, 10.4, 0.8, 2.6}, {12.5, 7.6, 6.4, 0.8, 2.2}, {3.2, 16.6, 11.2, 1, 1.2}, {11.4, 16.7, 11.4, 1, 1.1}}) {
            cloth(all, at[0], at[1], at[2], at[0] + at[3], at[1] + at[4], at[2] + 1.6, SOOT, 0.7, true, "");
        }
        return all;
    }

    private static List<String> torso() {
        List<String> all = new ArrayList<>();
        // A scarf from his left shoulder down to the right; it hides the chin.
        cloth(all, 2.6, 18, 4.4, 12.6, 20.6, 6.6, MAROON, 0.6, false, tilt(8, 19, 5.5, 0, -9));
        cloth(all, 3.4, 16.2, 4.9, 12.5, 18.6, 6, MAROON, 0.42, false, tilt(8, 17.5, 5.5, 0, -14));
        cloth(all, 3, 18.2, 6.6, 12.8, 20.5, 11.3, MAROON, 0.45, false, "");
        // Its ends on the chest, one shorter than the other.
        double[][] ends = {{11, 9.4, 1.5, -2}, {9.3, 11.6, 1.5, 3}, {7.4, 10.2, 1.6, 0}, {5.9, 12.4, 1.4, 5}};
        for (double[] end : ends) {
            cloth(all, end[0], end[1], 5, end[0] + end[2], 17.4, 5.5, MAROON, 0.6, true, tilt(end[0], 17.4, 5.2, 2, end[3]));
        }

        // The cloak lies on his left shoulder and covers the arm: a cap, the front, the side, the back.
        cloth(all, -1.1, 19.2, 4.2, 5.4, 20.6, 11.8, MAROON, 0.66, false, tilt(5.4, 20.4, 8, 0, 6));
        cloth(all, -1, 7.4, 4.1, 5.2, 20, 4.8, MAROON, 0.52, true, tilt(3, 20, 4.5, 2, 2));
        cloth(all, -1.3, 7, 4.3, -0.6, 19.6, 11.7, MAROON, 0.48, true, tilt(-0.8, 19.6, 8, 0, -4));
        cloth(all, -0.9, 7.2, 11.4, 7.6, 20, 12.1, MAROON, 0.44, true, tilt(4, 20, 11.6, -4, 0));
        cloth(all, 7.4, 9, 11, 12.6, 19.8, 11.7, MAROON, 0.34, true, tilt(9, 19.8, 11.2, -4, 0));
        // And from there on there are only ribbons, black below.
        double[][] front = {{-1.1, 7.6, 1.5, 9, 3}, {0.4, 7.9, 1.2, 6.2, 2}, {1.7, 7.8, 1.5, 7.6, 2}, {3.3, 7.8, 1.3, 4.4, 1}};
        for (double[] r : front) {
            ribbon(all, r[0], r[1], 3.8, r[2], r[3], tilt(r[0], r[1], 4, 3, r[4]), pieces % 2 == 0);
        }
        double[][] side = {{4.3, 9.6}, {5.9, 11}, {7.4, 8.2}, {8.9, 11.2}, {10.3, 9.4}};
        for (double[] r : side) {
            cloth(all, -2.1, 7.4 - r[1], r[0], -1.5, 7.6, r[0] + 1.3, pieces % 2 == 0 ? SOOT : MAROON, 0.45, true, tilt(-1.8, 7.6, 8, 0, -6));
        }
        double[][] back = {{-1, 11.2, 1.6, -5, 1}, {0.8, 10, 1.3, -3, 1}, {2.3, 11.4, 1.6, -2, 0}, {4.1, 9, 1.4, 0, 1}, {5.7, 10.8, 1.6, 1, 0},
                {7.5, 11.6, 1.5, 2, 0}, {9.2, 12.2, 1.5, 4, 0}, {10.8, 12.8, 1.7, 7, 0}};
        for (double[] r : back) {
            ribbon(all, r[0], r[4] == 1 ? 8 : 9.4, 11.9, r[2], r[1], tilt(r[0], 9, 12, -9, r[3]), r[4] == 1);
        }
        // One long end at his right heel; it lies on the ground.
        cloth(all, 12.3, -2.6, 10.6, 14, 9.6, 11.2, MAROON, 0.66, true, tilt(13, 9.6, 11, -5, 8));
        cloth(all, 13.9, -3.6, 11.6, 17.2, -2, 12.3, MAROON, 0.7, false, "");
        cloth(all, 13.8, 0.2, 11.3, 15.4, 1.2, 11.9, MAROON, 0.6, false, "");

        // A pelt lies over all of it; it ends in tufts.
        box(all, "fur", -2.2, 18.4, 10.8, 13.6, 21.6, 13.4, tilt(8, 20, 12, -4, 0), 0);
        box(all, "fur", -2.4, 18.6, 3.4, 0.6, 21.3, 12.4, tilt(0, 20, 8, 0, 5), 0);
        box(all, "fur", -1.6, 18.2, 3, 5.2, 20.4, 4.4, tilt(3, 19, 4, 0, 5), 0);
        double[][] tufts = {{-2.3, 3.5, 12.6}, {0.3, 2.6, 12.8}, {2.7, 4.1, 12.6}, {5.3, 2.8, 12.8}, {7.9, 3.8, 12.6}, {10.6, 2.9, 12.7}};
        for (double[] tuft : tufts) {
            box(all, "fur", tuft[0], 18.8 - tuft[1], tuft[2] - 1, tuft[0] + 2.1, 19.2, tuft[2] + 0.5, tilt(tuft[0] + 1, 19, 12.4, -9, tuft[0] < 5 ? 4 : -4), 0);
        }
        for (int i = 0; i < 3; i++) {
            box(all, "fur", -2.9, 15.8 + i % 2, 4 + 2.9 * i, -1.7, 19, 6.2 + 2.9 * i, tilt(-2, 19, 8, 0, -7), 0);
        }
        skull(all);
        // Teeth on a string, of those who wanted to eat him.
        double[][] teeth = {{10.8, 15.9, 1.6}, {9.3, 15.1, 2.2}, {7.6, 14.9, 1.9}, {6.2, 15.6, 1.5}};
        for (double[] tooth : teeth) {
            box(all, "bone", tooth[0], tooth[1] - tooth[2], 4.4, tooth[0] + 0.8, tooth[1], 5.1, "", 0);
        }
        // Patches on the cloak, before and behind.
        cloth(all, 0.3, 8.4, 3.75, 3.5, 11.6, 4.15, MOSS, 0.6, false, tilt(2, 10, 4, 2, 7));
        stitches(all, 0.2, 8.3, 3.55, 3.4);
        cloth(all, 9.3, 5.4, 12.5, 12.5, 9.4, 12.9, SLATE, 0.6, false, tilt(11, 9, 12.5, -9, -8));
        cloth(all, -1.7, 9.6, 6, -1.35, 13.4, 9.2, SLATE, 0.5, false, tilt(-0.8, 19.6, 8, 0, -4));

        // Where he sleeps and what he eats from: a roll below the sheath, a kettle at the right hip.
        box(all, "hide", -1.6, 4.6, 15.9, 16.6, 8.8, 20, tilt(8, 7, 18, 0, 4), 0);
        box(all, "fur", -2, 4.9, 16.2, -1.5, 8.5, 19.7, tilt(8, 7, 18, 0, 4), 0);
        box(all, "fur", 16.5, 4.9, 16.2, 17, 8.5, 19.7, tilt(8, 7, 18, 0, 4), 0);
        for (double strap : new double[] {1.6, 12}) {
            box(all, "wrap", strap, 4.3, 15.6, strap + 1.3, 9.1, 20.3, tilt(8, 7, 18, 0, 4), 0);
        }
        box(all, "iron", 13.1, 3.2, 7.2, 16.3, 6.4, 10.4, tilt(14, 8, 9, 0, 6), 0);
        box(all, "steel", 12.9, 6.3, 7, 16.5, 7, 10.6, tilt(14, 8, 9, 0, 6), 0);
        box(all, "iron", 14.5, 7, 7.3, 15, 9, 7.8, tilt(14, 8, 9, 0, 6), 0);
        box(all, "iron", 14.5, 7, 9.8, 15, 9, 10.3, tilt(14, 8, 9, 0, 6), 0);
        box(all, "iron", 14.5, 8.8, 7.3, 15, 9.3, 10.3, tilt(14, 8, 9, 0, 6), 0);

        // Two clasps that hold it on his chest.
        for (double y : new double[] {15.6, 13}) {
            box(all, "steel", 2.6, y, 3.5, 4.9, y + 1.1, 4.3, tilt(3, y, 4, 0, -4), 0);
            box(all, "steel", 1, y + 0.1, 3.6, 2.2, y + 1, 4.3, tilt(3, y, 4, 0, -4), 0);
        }
        // The belt.
        box(all, "leather", 3.4, 8.3, 5.2, 12.6, 10.3, 10.8, tilt(8, 9, 8, 0, 3), 0);
        box(all, "plate", 7, 8, 4.7, 9.3, 10.7, 5.4, "", 0);
        box(all, "wrap", 10.6, 7.6, 4.9, 11.9, 8.9, 5.5, "", 0);
        // The lamp, in a frame as thick as a finger.
        double x = 3.5;
        box(all, "steel", x, 8.2, 2.6, x + 3.6, 9.2, 5.2, "", 0);
        box(all, "steel", x, 3.4, 2.6, x + 3.6, 4.4, 5.2, "", 0);
        for (double at : new double[] {x, x + 2.8}) {
            box(all, "steel", at, 4.4, 2.6, at + 0.8, 8.2, 3.4, "", 0);
            box(all, "steel", at, 4.4, 4.4, at + 0.8, 8.2, 5.2, "", 0);
        }
        box(all, "glow", x + 0.8, 4.4, 3, x + 2.8, 7.5, 4.8, "", 15);
        box(all, "steel", x + 1.2, 9.2, 3.4, x + 2.4, 10.1, 4.4, "", 0);

        // The broad sheath: the hilt is above his right shoulder, its end beside the left knee.
        String slung = tilt(8, 12, 13.6, 0, -30);
        box(all, "leather", 5.4, 0.4, 12.6, 10.6, 21, 15.4, slung, 0);
        box(all, "pouch", 5.1, 18.6, 12.4, 10.9, 21.4, 15.6, slung, 0);
        for (double y : new double[] {3, 5, 15, 17}) {
            box(all, "wrap", 5.2, y, 12.4, 10.8, y + 0.9, 15.6, slung, 0);
        }
        box(all, "steel", 3.7, 21.4, 12.9, 12.3, 23, 15.1, slung, 0);
        box(all, "wrap", 7, 23, 13.2, 9, 28.2, 14.8, slung, 0);
        box(all, "leather", 6.9, 24.2, 13.1, 9.1, 25.2, 14.9, slung, 0);
        box(all, "leather", 6.9, 26.4, 13.1, 9.1, 27.3, 14.9, slung, 0);
        box(all, "steel", 5.8, 28.2, 13, 10.2, 29.6, 15, slung, 0);
        // Strips of cloth across it, and their ends.
        box(all, "wrap", 2.6, 11.6, 15.3, 13.4, 12.8, 15.9, tilt(8, 12, 15.5, 0, -7), 0);
        box(all, "wrap", 1.8, 13, 15.5, 9.4, 14.1, 16.1, tilt(7, 13, 15.5, 0, -48), 0);
        box(all, "wrap", 6.2, 13, 15.7, 11.6, 14.1, 16.3, tilt(7, 13, 15.5, 0, 46), 0);
        box(all, "wrap", 7.4, 4.4, 15.6, 8.7, 11.8, 16.2, tilt(8, 11.8, 15.8, -2, 0), 0);
        // Something long and black that stands off from the belt to his left.
        box(all, "iron", -7.4, 9.4, 13.4, 8.6, 10.5, 14.6, tilt(8, 10, 14, 0, -11), 0);
        box(all, "iron", 8.2, 9.1, 13.1, 9.8, 10.8, 14.9, tilt(8, 10, 14, 0, -11), 0);
        return all;
    }

    /** Of a beast, on his left shoulder, looking to where he looks: one horn is broken. */
    private static void skull(List<String> all) {
        String lies = tilt(0.2, 21, 8, 8, 8);
        box(all, "bone", -2.6, 21, 5.4, 2.2, 24.6, 10.4, lies, 0);
        box(all, "bone", -1.7, 21, 1.4, 1.3, 23.2, 5.6, lies, 0);
        box(all, "socket", -2.1, 22.6, 5, -0.9, 23.9, 5.7, lies, 0);
        box(all, "socket", 0.5, 22.6, 5, 1.7, 23.9, 5.7, lies, 0);
        box(all, "socket", -0.8, 22, 1.2, 0.4, 22.9, 1.7, lies, 0);
        for (double x : new double[] {-1.7, -0.5, 0.7}) {
            box(all, "bone", x, 19.9, 1.6, x + 0.6, 21, 2.2, lies, 0);
        }
        box(all, "fur", -5, 23.2, 7.6, -2.5, 24.6, 9, lies, 0);
        box(all, "bone", -6, 23.4, 7.7, -4.7, 27, 8.9, lies, 0);
        box(all, "bone", -5.7, 27, 7.9, -4.9, 28.6, 8.7, lies, 0);
        box(all, "fur", 1.2, 24.4, 7.6, 2.5, 25.6, 9, lies, 0);
    }

    /** Coarse ones along the lower and the left edge of a patch. */
    private static void stitches(List<String> all, double x, double y, double z, double size) {
        for (double at = 0.3; at < size; at += 1.1) {
            box(all, "wrap", x + at, y - 0.3, z, x + at + 0.35, y + 0.5, z + 0.4, "", 0);
            box(all, "wrap", x - 0.3, y + at, z, x + 0.5, y + at + 0.35, z + 0.4, "", 0);
        }
    }

    /** One over the other down the right arm; the first stands off from the neck. */
    private static List<String> pauldron() {
        List<String> all = new ArrayList<>();
        box(all, "plate", 6.9, 9.6, 4.9, 12.4, 11.2, 11.1, tilt(7, 11, 8, 0, -20), 0);
        box(all, "steel", 10.9, 9, 4.7, 12.1, 13.2, 11.3, tilt(11, 9, 8, 0, 14), 0);
        box(all, "leather", 6.7, 7.5, 5.7, 11.4, 9.2, 10.3, "", 0);
        box(all, "steel", 6.6, 5.9, 5.4, 12, 7.5, 10.6, tilt(11, 7, 8, 0, 6), 0);
        box(all, "steel", 6.6, 3.5, 5.4, 11.9, 5.1, 10.6, tilt(11, 5, 8, 0, 6), 0);
        return all;
    }

    private static List<String> bracer() {
        List<String> all = new ArrayList<>();
        box(all, "steel", 10.4, 7.2, 5.6, 12, 9.6, 10.4, tilt(11, 9, 8, 0, 16), 0);
        box(all, "steel", 6.6, 5, 5.5, 11.5, 6.6, 10.5, "", 0);
        box(all, "wrap", 6.6, 2.6, 5.5, 11.5, 3.6, 10.5, "", 0);
        for (int i = 0; i < 3; i++) { // claws on the outside
            box(all, "bone", 11.2, 4.6 + 1.7 * i, 7.5, 13.4 - 0.4 * i, 5.4 + 1.7 * i, 8.5, tilt(11, 5 + 1.7 * i, 8, 0, 28), 0);
        }
        return all;
    }

    /** In the line of the forearm, the fist is at the height of 3. Two edges with a dark groove, cloth around the upper half. */
    private static List<String> blade() {
        List<String> all = new ArrayList<>();
        box(all, "blade", 8.1, -13.6, 6.5, 9.9, 2, 7.6, "", 0);
        box(all, "blade", 8.1, -13.6, 8.4, 9.9, 2, 9.5, "", 0);
        box(all, "iron", 8.4, -12, 7.5, 9.6, 2, 8.5, "", 0);
        box(all, "blade", 8.2, -15, 7, 9.8, -12, 8.2, "", 0);
        double[] wraps = {0.2, -2, -4.6, -7};
        for (int i = 0; i < wraps.length; i++) {
            box(all, "wrap", 7.8, wraps[i], 6.2, 10.2, wraps[i] + 1.3, 9.8, tilt(9, wraps[i], 8, i % 2 == 0 ? 9 : -7, 0), 0);
        }
        // Loose ends.
        box(all, "wrap", 9.9, -7.4, 5, 10.4, -2.6, 6.2, tilt(10, -2.6, 6, -34, 0), 0);
        box(all, "wrap", 9.9, -11.6, 5, 10.4, -6, 6.2, tilt(10, -6, 6, -40, 0), 0);
        return all;
    }

    private static List<String> greave() {
        List<String> all = new ArrayList<>();
        box(all, "steel", 6.5, 2.2, 5.1, 9.5, 6.2, 5.8, "", 0);
        box(all, "steel", 6.2, 7.6, 5.2, 9.8, 9.1, 5.9, "", 0);
        box(all, "wrap", 5.6, 9, 5.5, 10.4, 10.2, 10.5, tilt(8, 9, 8, 0, 3), 0);
        return all;
    }

    /** The other leg has lost its steel: fur, and two sticks tied around it. */
    private static List<String> splint() {
        List<String> all = new ArrayList<>();
        box(all, "fur", 5.5, 1.9, 5.5, 10.5, 8.6, 10.5, "", 0);
        for (double x : new double[] {6, 8.9}) {
            box(all, "hide", x, 1.4, 4.9, x + 1.1, 9.6, 5.7, tilt(x, 5, 5, 0, x < 7 ? 2 : -3), 0);
        }
        box(all, "wrap", 5.3, 6.6, 4.7, 10.7, 7.6, 10.7, tilt(8, 7, 8, 0, 5), 0);
        box(all, "wrap", 5.3, 3, 4.7, 10.7, 4, 10.7, tilt(8, 3, 8, 0, -4), 0);
        return all;
    }

    private static String tilt(double x, double y, double z, double forward, double aside) {
        return String.format(Locale.ROOT, ", \"rotation\": { \"origin\": [%s, %s, %s], \"x\": %s, \"y\": 0, \"z\": %s }", x, y, z, forward, aside);
    }

    /** As dream/implant. The one without light is dead. */
    private static void implant() throws IOException {
        for (String name : List.of("implant", "implant_live")) {
            List<String> all = new ArrayList<>();
            box(all, name, 7.4, 6, 6, 8.6, 10, 10, "", 0);
            box(all, "steel", 8.6, 6.6, 6.6, 9, 9.4, 9.4, "", 0);
            box(all, name, 9, 7.2, 7.2, 9.3, 8.8, 8.8, "", name.equals("implant") ? 0 : 15);
            model(name, String.join(",\n", all));
        }
    }

    /**
     * What lies on the skin of the left temple, like dream/hole: +X is outside. "glow" is the light of the implant
     * through the skin. "stain" is what stays when it is out: a few pixels as big as those of a skin, no wound.
     */
    private static void marks() throws IOException {
        flat("stain", 0, new int[] {0x4A1518, 0x6E2222, 0x8A302A}, "................", "................", "................", "................", "................", "................",
                ".......01.......", ".......10.......", "........1.......", "........2.......");
        flat("glow", 1, new int[] {0x3FC4D8, 0x6FE4EE, 0xB6FAFA}, "................", "................", "................", "................", ".....0000.......",
                "....001100......", "....012210......", "....012210......", "....001100......", ".....0000.......");
    }

    /** @param rows digits are colors @param shines 1: half transparent and bright */
    private static void flat(String name, int shines, int[] colors, String... rows) throws IOException {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                if (rows[y].charAt(x) != '.') {
                    int digit = rows[y].charAt(x) - '0';
                    image.setRGB(x, y, (shines == 1 ? 0x34 + 0x26 * digit : 0xFF) << 24 | colors[digit]);
                }
            }
        }
        PackGenerator.image("assets/oculus/textures/item/npc/broker_" + name + ".png", image);
        PackGenerator.write("assets/oculus/models/item/npc/broker/" + name + ".json", """
                {
                  "textures": { "flat": "oculus:item/npc/broker_%s", "particle": "oculus:item/npc/broker_%s" },
                  "elements": [
                    { "from": [8, 0, 0], "to": [8, 16, 16], "shade": false%s, "faces": {
                      "east": { "uv": [0, 0, 16, 16], "texture": "#flat" },
                      "west": { "uv": [0, 0, 16, 16], "texture": "#flat" } } }
                  ]
                }
                """.formatted(name, name, shines == 1 ? ", \"light_emission\": 15" : ""));
        item(name);
    }

    /** From y downwards. */
    private static void ribbon(List<String> to, double x, double y, double z, double wide, double length, String turn, boolean black) {
        cloth(to, x, y - length, z, x + wide, y + 0.2, z + 0.6, black ? SOOT : MAROON, 0.5, true, turn);
    }

    /** A piece of cloth; its narrow sides have the color of the pixels beside them. */
    private static void cloth(List<String> to, double x0, double y0, double z0, double x1, double y1, double z1, int[] colors, double light, boolean hangs, String turn) {
        boolean flat = x1 - x0 > z1 - z0;
        int w = (int) Math.max(1, Math.round(Math.max(x1 - x0, z1 - z0)));
        int h = (int) Math.max(1, Math.round(y1 - y0));
        boolean lies = hangs && y1 - y0 < Math.min(x1 - x0, z1 - z0); // on top of the hood
        int deep = lies ? (int) Math.round(z1 - z0) : h;
        if (nextX + w > CLOAK_SIZE) {
            nextX = 0;
            nextY += rowHeight + 1;
            rowHeight = 0;
        }
        int u = nextX;
        int v = nextY;
        nextX += w + 1;
        rowHeight = Math.max(rowHeight, deep);
        cloth(WOVEN, u, v, w, deep, colors, hangs, light, pieces++ * 17 + 101);
        String wide = uv("cloak", u, v, w, h);
        String left = uv("cloak", u, v, 1, h);
        String right = uv("cloak", u + w - 1, v, 1, h);
        String top = uv("cloak", u, v, w, lies ? deep : 1);
        String edge = uv("cloak", u, v + deep - 1, w, 1);
        boolean thick = Math.min(x1 - x0, z1 - z0) > 2; // it is seen from every side
        element(to, x0, y0, z0, x1, y1, z1, turn, 0, flat || thick ? wide : left, flat || thick ? wide : right, flat && !thick ? left : wide,
                flat && !thick ? right : wide, top, edge);
    }

    private static final List<String> MATERIALS = List.of("steel", "plate", "leather", "pouch", "wrap", "glow", "implant", "blade", "iron", "implant_live", "bone", "fur", "hide", "socket");

    /** Something hard: every side is cut out of the patch of this material. */
    private static void box(List<String> to, String material, double x0, double y0, double z0, double x1, double y1, double z1, String turn, int light) {
        int patch = MATERIALS.indexOf(material);
        int u = patch % 4 * 8;
        int v = patch / 4 * 8;
        boolean implant = material.startsWith("implant");
        boolean whole = material.equals("plate") || material.equals("pouch") || implant;
        String[] faces = new String[6];
        double[][] sizes = {{x1 - x0, y1 - y0}, {x1 - x0, y1 - y0}, {z1 - z0, y1 - y0}, {z1 - z0, y1 - y0}, {x1 - x0, z1 - z0}, {x1 - x0, z1 - z0}};
        for (int i = 0; i < 6; i++) {
            int w = implant ? 4 : whole ? 8 : (int) Math.clamp(Math.round(sizes[i][0]), 1, 8);
            int h = implant ? 4 : whole ? 8 : (int) Math.clamp(Math.round(sizes[i][1]), 1, 8);
            if (whole && (sizes[i][0] < 1 || sizes[i][1] < 1)) { // an edge
                w = 1;
                h = 1;
            }
            faces[i] = uv("gear", u, v, w, h);
        }
        element(to, x0, y0, z0, x1, y1, z1, turn, light, faces[0], faces[1], faces[2], faces[3], faces[4], faces[5]);
    }

    private static void element(List<String> to, double x0, double y0, double z0, double x1, double y1, double z1, String turn, int light,
                                String north, String south, String east, String west, String up, String down) {
        to.add(String.format(Locale.ROOT, "    { \"from\": [%.2f, %.2f, %.2f], \"to\": [%.2f, %.2f, %.2f]%s%s, \"faces\": { \"north\": %s, \"south\": %s, \"east\": %s, \"west\": %s, \"up\": %s, \"down\": %s } }",
                x0, y0, z0, x1, y1, z1, turn, light > 0 ? ", \"light_emission\": " + light : "", north, south, east, west, up, down));
    }

    private static String uv(String texture, int u, int v, int w, int h) {
        double k = texture.equals("gear") ? 0.5 : 16.0 / CLOAK_SIZE;
        return String.format(Locale.ROOT, "{ \"uv\": [%s, %s, %s, %s], \"texture\": \"#%s\" }", u * k, v * k, (u + w) * k, (v + h) * k, texture);
    }

    // ── cloth ────────────────────────────────────────────────────

    private static double noise(int x, int y, int seed) {
        long bits = (x * 374761393L + y * 668265263L + seed * 2147483647L) * 1274126177L;
        bits = (bits ^ bits >>> 13) * 1103515245L;
        return ((bits ^ bits >>> 16) & 0xFFFF) / 65535.0;
    }

    /** Smooth between the points of a grid. */
    private static double waves(double x, double y, int seed) {
        int left = (int) Math.floor(x);
        int top = (int) Math.floor(y);
        double dx = x - left;
        double dy = y - top;
        double above = noise(left, top, seed) * (1 - dx) + noise(left + 1, top, seed) * dx;
        double below = noise(left, top + 1, seed) * (1 - dx) + noise(left + 1, top + 1, seed) * dx;
        return above * (1 - dy) + below * dy;
    }

    /**
     * @param hangs stripes from top to bottom, two pixels wide at most, darker at the lower end; otherwise across, as on a sleeve
     * @param light how light it is on the whole, from 0 to 1
     */
    private static void cloth(BufferedImage image, int u, int v, int w, int h, int[] colors, boolean hangs, double light, int seed) {
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                double fold = hangs ? noise((x + seed % 2) / 2, 0, seed) : waves(x / 3.0, y / 1.6, seed);
                double streak = hangs ? noise(x, (y + 3 * x) / 4, seed + 1) : noise((x + y) / 2, y, seed + 1);
                double much = light + (hangs ? 0.85 : 0.95) * (fold - 0.5) + 0.36 * (streak - 0.5) - (hangs && h > 5 ? 0.22 * y / h : 0);
                set(image, u + x, v + y, colors[(int) Math.clamp(Math.round(much * (colors.length - 1)), 0, colors.length - 1)]);
            }
        }
    }

    private static void set(BufferedImage image, int x, int y, int color) {
        image.setRGB(x, y, 0xFF000000 | color);
    }

    private static void clear(BufferedImage image, int x, int y, int w, int h) {
        for (int i = 0; i < w * h; i++) {
            image.setRGB(x + i % w, y + i / w, 0);
        }
    }

    // ── pictures ─────────────────────────────────────────────────

    private static BufferedImage skin() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        // The head: nothing but shade; something grey where the eyes are, lower and longer on one side.
        cloth(image, 8, 0, 16, 8, DARK, false, 0.1, 3);
        cloth(image, 0, 8, 32, 8, DARK, false, 0.12, 4);
        String[] face = {"00000000", "00000000", "00000000", "00000000", "00111000", "00012e10", "01a11g20", "00110210"};
        int[] shades = {0x0B0910, 0x15131C, 0x262A38};
        for (int i = 0; i < 64; i++) {
            char pixel = face[i / 8].charAt(i % 8);
            set(image, 8 + i % 8, 8 + i / 8, pixel == 'e' ? 0x8C9DB4 : pixel == 'g' ? 0x66748E : pixel == 'a' ? 0x7C8DA4 : shades[pixel - '0']);
        }
        // The hood, open before the lower half of the face.
        cloth(image, 40, 0, 8, 8, MAROON, true, 0.62, 11);
        cloth(image, 32, 8, 32, 8, MAROON, true, 0.55, 12);
        clear(image, 41, 12, 6, 4);
        // Body: dark leather, and a coat over it that is open in the middle.
        cloth(image, 16, 16, 24, 16, LEATHER, false, 0.2, 21);
        cloth(image, 20, 32, 8, 4, MAROON, false, 0.45, 22);
        cloth(image, 16, 36, 24, 12, MAROON, true, 0.4, 23);
        clear(image, 22, 42, 4, 6);
        limb(image, 40, 16, 40, 32, 31, true);
        limb(image, 32, 48, 48, 48, 41, false);
        leg(image, 0, 16, 0, 32, 51);
        leg(image, 16, 48, 0, 48, 61);
        return image;
    }

    /** A sleeve, leather below the elbow, a glove whose fingers are bandaged. @param steel on the right one */
    private static void limb(BufferedImage image, int u, int v, int u2, int v2, int seed, boolean steel) {
        cloth(image, u + 4, v, 8, 4, LEATHER, false, 0.3, seed);
        cloth(image, u, v + 4, 16, 12, LEATHER, false, 0.38, seed + 1);
        cloth(image, u + 8, v, 4, 4, LEATHER, false, 0.2, seed + 2);
        cloth(image, u2, v2 + 4, 16, 4, steel ? LEATHER : MAROON, false, 0.45, seed + 3);
        for (int x = 0; x < 16; x++) {
            for (int y = 8; y < 16; y++) {
                boolean band = (y + x / 5) % 3 != 0;
                if (!steel && y < 13 || y > 12) {
                    set(image, u2 + x, v2 + y, band ? WRAP[Math.clamp(1 + (int) (noise(x, y, seed) * 2.9), 0, 3)] : LEATHER[1]);
                }
            }
            if (steel) {
                set(image, u2 + x, v2 + 8, LEATHER[1 + (int) (noise(x, 1, seed) * 3)]);
                set(image, u2 + x, v2 + 12, STEEL[x % 4 == 0 ? 1 : 2]);
            }
        }
    }

    /** Leather trousers, cloth at the knee, and steel with a strap around it. */
    private static void leg(BufferedImage image, int u, int v, int u2, int v2, int seed) {
        cloth(image, u + 4, v, 4, 4, LEATHER, false, 0.3, seed);
        cloth(image, u, v + 4, 16, 12, LEATHER, false, 0.34, seed + 1);
        cloth(image, u + 8, v, 4, 4, LEATHER, false, 0.1, seed + 2);
        for (int x = 0; x < 16; x++) {
            boolean edge = x % 4 == 0;
            int shine = edge ? 2 : x % 4 == 1 ? 4 : 3;
            if (noise(x / 2, 8, seed) > 0.35) {
                set(image, u2 + x, v2 + 7, STEEL[shine - 1]);
            }
            set(image, u2 + x, v2 + 8, LEATHER[1 + (int) (noise(x, 4, seed) * 3)]);
            set(image, u2 + x, v2 + 9, WRAP[(int) (noise(x, 5, seed) * 3.9)]);
            set(image, u2 + x, v2 + 10, WRAP[noise(x, 6, seed) > 0.4 ? 1 : 0]);
            set(image, u2 + x, v2 + 11, STEEL[shine]);
            set(image, u2 + x, v2 + 12, LEATHER[1 + (int) (noise(x, 7, seed) * 2)]);
            set(image, u2 + x, v2 + 13, STEEL[Math.min(5, shine + 1)]);
            set(image, u2 + x, v2 + 14, STEEL[shine]);
            set(image, u2 + x, v2 + 15, STEEL[shine - 1]);
        }
    }

    /** 32x32: a patch of every material. */
    private static BufferedImage gear() {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(5);
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                int light = y == 0 || y == 4 ? 4 : y == 3 || y == 7 ? 2 : 3;
                set(image, x, y, STEEL[Math.clamp(light - (x % 4 == 3 ? 1 : 0) + (random.nextInt(7) == 0 ? 1 : 0), 0, 5)]);
                boolean rim = x == 0 || y == 7 || x == 7;
                int plate = y == 0 ? 4 : rim ? 1 : x + y < 6 ? 3 : 2;
                set(image, 8 + x, y, STEEL[(x == 1 || x == 6) && y == 1 ? 5 : x == 5 && y > 2 && y < 6 ? 1 : plate]);
                set(image, 16 + x, y, LEATHER[x == 0 ? 3 : random.nextInt(5) == 0 ? 3 : 1 + (y / 2 + x) % 2]);
                set(image, 24 + x, y, LEATHER[y == 0 || y == 3 ? 4 : x == 0 || x == 7 || y == 7 ? 1 : y == 4 ? 1 : 2]);
                set(image, x, 8 + y, WRAP[Math.clamp(2 - y % 2 + (x + y) % 3 / 2 + (random.nextInt(6) == 0 ? 1 : 0), 0, 3)]);
                set(image, 24 + x, 8 + y, STEEL[x == 0 ? 4 : x == 7 || x == 3 ? 2 : noise(x, y / 2, 77) > 0.55 ? 4 : 3]);
                set(image, x, 16 + y, new int[] {0x1E1C22, 0x2B2A30, 0x3A383D, 0x4A474A}[(int) Math.min(3, noise(x / 2, y, 78) * 3 + (y == 0 ? 1 : 0))]);
                set(image, 16 + x, 16 + y, BONE[Math.clamp((y == 0 ? 3 : 2) - (noise(x, y, 81) < 0.25 ? 1 : 0) - (y > 5 ? 1 : 0), 0, 3)]);
                set(image, 24 + x, 16 + y, FUR[Math.clamp((int) (noise(x, y / 3, 82) * 3.6 + (y < 2 ? 1 : 0)), 0, 4)]);
                set(image, x, 24 + y, LEATHER[Math.clamp((int) (noise(x / 3, y, 83) * 2.5 + (y == 0 ? 2 : 1)), 0, 4)]);
                set(image, 8 + x, 24 + y, 0x1B1414);
                set(image, 8 + x, 8 + y, GLOW[y == 0 ? 3 : Math.clamp(3 - (y + 1) / 2 - (x + y) % 2, 0, 3)]);
            }
        }
        // A dead implant: a round plate with a lens in which there is no light.
        String[] implant = {"2453", "4xx3", "5xx3", "2331"};
        for (int i = 0; i < 16; i++) {
            char pixel = implant[i / 4].charAt(i % 4);
            int rgb = pixel == 'x' ? 0 : STEEL[pixel - '0'];
            set(image, 16 + i % 4, 8 + i / 4, pixel == 'x' ? 0x2A2430 : rgb);
            set(image, 8 + i % 4, 16 + i / 4, pixel == 'x' ? i == 5 ? 0xB6FAFA : 0x4FD3E4 : rgb);
        }
        return image;
    }

    private static void save(String name, Npc.Cube inner, Npc.Cube outer, List<String> more) throws IOException {
        StringBuilder elements = new StringBuilder(inner + ",\n" + outer);
        more.forEach(each -> elements.append(",\n").append(each));
        model(name, elements.toString());
    }

    private static void model(String name, String elements) throws IOException {
        PackGenerator.write("assets/oculus/models/item/npc/broker/" + name + ".json", """
                {
                  "texture_size": [64, 64],
                  "textures": { "skin": "oculus:item/npc/%s", "gear": "oculus:item/npc/%s", "cloak": "oculus:item/npc/%s", "particle": "oculus:item/npc/%s" },
                  "elements": [
                %s
                  ]
                }
                """.formatted(SKIN, GEAR, CLOAK, CLOAK, elements));
        item(name);
    }

    private static void item(String name) throws IOException {
        PackGenerator.write("assets/oculus/items/npc/broker/" + name + ".json", """
                {
                  "model": { "type": "minecraft:model", "model": "oculus:item/npc/broker/%s" }
                }
                """.formatted(name));
    }
}
