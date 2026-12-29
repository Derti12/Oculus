package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import javax.imageio.ImageIO;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** How NPCs walk, and the skins of those that belong to other plugins. */
class WalkTest {

    /** The middle of a sole and the lower one of its edges, in blocks. */
    private static Vector3f[] foot(NpcPose pose, Part shin) {
        NpcPose.Placed placed = pose.place(shin, 0);
        Vector3f[] sole = new Vector3f[3];
        for (int i = 0; i < 3; i++) {
            sole[i] = placed.turn().transform(new Vector3f(0, -6, (i - 1) * 2).mul(NpcPose.SCALE / 16)).add(placed.at());
        }
        return new Vector3f[] {sole[1], sole[0].y < sole[2].y ? sole[0] : sole[2]};
    }

    @Test
    void feetDoNotSlideOrSink() {
        for (double speed : new double[] {0.5, 1.5, 2.2, 3, 5, 10}) {
            double cycle = NpcPose.cycle(speed);
            Double stands = null;
            for (int i = 0; i < 100; i++) {
                double phase = i / 100.0;
                String when = " at " + speed + ", " + phase;
                NpcPose pose = NpcPose.of(Gesture.STAND, 0, 0, 0, 0).walking(phase, 1, speed, true);
                Vector3f[] right = foot(pose, Part.RIGHT_SHIN);
                Vector3f[] left = foot(pose, Part.LEFT_SHIN);
                assertTrue(right[1].y > -0.03 && left[1].y > -0.03, "in the ground" + when + ": " + right[1].y + " " + left[1].y);
                if (i < 28) { // at any speed it is on the ground then
                    assertTrue(right[1].y < 0.05, "in the air" + when + ": " + right[1].y);
                    double place = right[0].z + phase * cycle;
                    stands = stands == null ? place : stands;
                    assertEquals(stands, place, 0.04, "slides" + when);
                }
                assertEquals(0, Math.abs(pose.of(Part.RIGHT_SHIN)[0]) + Math.abs(pose.of(Part.LEFT_SHIN)[0]), 1e-9, "straight legs" + when);
            }
        }
    }

    @Test
    void walkingBeginsWhereStandingEnds() {
        NpcPose stands = NpcPose.of(Gesture.STAND, 0, 0, 0, 0);
        NpcPose walks = stands.walking(0.3, 0, 2, true);
        for (Part part : Part.values()) {
            assertTrue(stands.place(part, 30).at().distance(walks.place(part, 30).at()) < 1e-4, part.name());
        }
        assertEquals(6 * NpcPose.SCALE / 16, stands.place(Part.LEFT_SHIN, 0).at().y, 1e-4, "the knee");
    }

    private static String profile(String json) {
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    /** Only pictures of Mojang are downloaded. */
    @Test
    void skinIsFoundInAProfile() {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/0123456789ABCDEF0123\"}}}";
        assertEquals("0123456789abcdef0123", SkinLibrary.hash(profile(json)));
        assertNull(SkinLibrary.hash(profile(json.replace("textures.minecraft.net", "example.org"))));
        assertNull(SkinLibrary.hash(profile(json.replace("0123456789ABCDEF0123", "0123/x"))));
        assertNull(SkinLibrary.hash(profile(json.replace("SKIN", "CAPE"))));
        assertNull(SkinLibrary.hash("no base64!"));
    }

    @Test
    void oldSkinsAreCompleted() throws Exception {
        BufferedImage old = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        old.setRGB(4, 20, 0xFF112233); // front of the right leg, its outer edge
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(old, "png", bytes);
        BufferedImage full = ImageIO.read(new ByteArrayInputStream(SkinLibrary.prepare(bytes.toByteArray())));
        assertEquals(64, full.getHeight());
        assertEquals(0xFF112233, full.getRGB(4, 20));
        assertEquals(0xFF112233, full.getRGB(23, 52), "the left leg is its mirror");
        assertEquals(0xFF000000, full.getRGB(20, 25), "no holes in the lower layer");
        assertEquals(0, full.getRGB(40, 10), "the hat is empty");
        for (int[] corner : List.of(new int[] {0, 40}, new int[] {50, 60})) {
            assertEquals(0, full.getRGB(corner[0], corner[1]), "the upper layer stays as it is");
        }
    }
}
