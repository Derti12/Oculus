package derti.oculus.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.npc.Npc;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NpcStorageTest {

    @TempDir
    Path folder;

    private List<Npc> load() {
        try (AsyncFileWriter writer = new AsyncFileWriter(Logger.getAnonymousLogger())) {
            return new NpcStorage(folder, writer, Logger.getAnonymousLogger()).load();
        }
    }

    /** Files from before there were ids. */
    @Test
    void everyoneGetsAnIdThatStays() throws Exception {
        Files.writeString(folder.resolve("npcs.yml"), """
                npcs:
                - world: world
                  x: -90.46
                  y: 66.0
                  z: 2.31
                  yaw: 53.0
                - id: smith
                  world: world
                  x: 1.0
                  y: 2.0
                  z: 3.0
                  yaw: 0.0
                - id: smith
                  world: world
                  x: 4.0
                  y: 5.0
                  z: 6.0
                  yaw: 0.0
                """);
        List<Npc> first = load();
        assertEquals(3, first.size());
        assertEquals(new Npc(first.getFirst().id(), "world", -90.46, 66, 2.31, 53), first.getFirst());
        assertTrue(first.getFirst().id().startsWith("mechanic-"));
        assertEquals("smith", first.get(1).id());
        assertNotEquals("smith", first.get(2).id());
        assertEquals(first, load());
    }
}
