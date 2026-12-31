package derti.oculus.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PointerTest {

    @Test
    void followsTheMouseAndStaysOnTheWindow() {
        Pointer pointer = new Pointer(0, 0, 100, 100, 3);
        assertFalse(pointer.look(179, 10), "the first look only tells where the player looks");
        float x = pointer.x();
        float y = pointer.y();
        assertTrue(pointer.look(-179, 12)); // over the seam: two degrees to the right
        assertEquals(x + 6, pointer.x(), 0.01);
        assertEquals(y + 6, pointer.y(), 0.01);
        pointer.look(-100, 12);
        assertEquals(100, pointer.x(), 0.01);
        pointer.look(-101, 12); // it comes back at once from the edge
        assertEquals(97, pointer.x(), 0.01);
        assertEquals(0.94, pointer.across(), 0.01);
    }
}
