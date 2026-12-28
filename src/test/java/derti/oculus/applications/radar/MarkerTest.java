package derti.oculus.applications.radar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class MarkerTest {

    private static final UUID ID = new UUID(1L, 2L);

    private static Marker at(double x, double z, boolean chunkSent) {
        return Marker.player(ID, x, 64, z, -x, 0, -z, chunkSent, null); // viewer at 0, 64, 0
    }

    @Test
    void precisionFollowsVanillaRules() {
        assertEquals(Marker.Kind.BLOCK, at(100, 0, true).kind());
        assertEquals(Marker.Kind.CHUNK, at(100, 0, false).kind());
        assertEquals(Marker.Kind.DIRECTION, at(400, 0, true).kind());
    }

    @Test
    void negativeCoordinatesRoundDown() {
        Marker block = at(-0.5, -17.2, true);
        assertEquals(-1, block.x());
        assertEquals(-18, block.z());
        Marker chunk = at(-0.5, -17.2, false);
        assertEquals(-1, chunk.x());
        assertEquals(-2, chunk.z());
    }

    /** A far player's coordinates must not leak: only the direction may be sent. */
    @Test
    void farMarkerCarriesNoPosition() {
        Marker marker = at(500, 700, true);
        assertEquals(0, marker.x());
        assertEquals(0, marker.y());
        assertEquals(0, marker.z());
        assertEquals(marker, at(1000, 1400, true), "same direction, different distance");
        assertNotEquals(marker, at(700, 500, true));
    }

    @Test
    void movementInsideABlockIsNotResent() {
        assertEquals(at(10.1, 5.1, true), at(10.9, 5.8, true));
        assertNotEquals(at(10.1, 5.1, true), at(11.1, 5.1, true));
    }
}