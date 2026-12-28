package derti.oculus.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AsyncFileWriterTest {

    @TempDir
    Path folder;

    /**
     * On Windows a file someone is reading (antivirus, hosting panel, editor) cannot be replaced.
     * Such a write used to be dropped, so a cured player was infected again after a restart.
     */
    @Test
    void writeSurvivesAFileThatIsBusyForAMoment() throws Exception {
        Path file = folder.resolve("players.yml");
        Files.writeString(file, "infected");
        try (AsyncFileWriter writer = new AsyncFileWriter(Logger.getLogger("test"))) {
            try (FileInputStream busy = new FileInputStream(file.toFile())) {
                writer.write(file, "cured");
                Thread.sleep(400);
            }
        }
        assertEquals("cured", Files.readString(file));
    }

    /** The write on shutdown must not be overtaken by an older one that is still queued. */
    @Test
    void lastWriteWins() throws Exception {
        Path file = folder.resolve("players.yml");
        try (AsyncFileWriter writer = new AsyncFileWriter(Logger.getLogger("test"))) {
            for (int i = 0; i < 200; i++) {
                writer.write(file, "old " + i);
            }
            writer.writeNow(file, "new");
        }
        assertEquals("new", Files.readString(file));
    }
}
