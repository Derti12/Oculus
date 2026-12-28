package derti.oculus.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.contracts.Board;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScanStorageTest {

    private static final Logger LOGGER = Logger.getLogger("test");
    private static final UUID TARGET = new UUID(0, 1);

    @TempDir
    Path folder;

    @Test
    void readersAreCountedAndTheOldestForgotten() {
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            ScanStorage scans = new ScanStorage(folder, writer, LOGGER);
            assertEquals(List.of(), scans.scans(TARGET));
            for (int i = 1; i <= 4; i++) {
                scans.add(TARGET, new UUID(1, i), "R" + i, i * 100L, 3);
            }
            scans.add(TARGET, new UUID(1, 2), "Renamed", 900L, 3);
        }
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            List<ScanStorage.Scan> read = new ScanStorage(folder, writer, LOGGER).scans(TARGET);
            assertEquals(List.of("Renamed", "R4", "R3"), read.stream().map(ScanStorage.Scan::name).toList());
            assertEquals(new ScanStorage.Scan(new UUID(1, 2), "Renamed", 900L, 2), read.getFirst());
        }
    }

    @Test
    void unreadableFileIsKept() throws Exception {
        LOGGER.setLevel(Level.OFF);
        Path file = folder.resolve("scans").resolve(TARGET + ".yml");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "readers: [broken");
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            assertEquals(List.of(), new ScanStorage(folder, writer, LOGGER).scans(TARGET));
        }
        try (var files = Files.list(file.getParent())) {
            assertTrue(files.anyMatch(copy -> copy.getFileName().toString().contains(".broken-")));
        }
    }

    @Test
    void boardsSurviveARestart() {
        List<Board> boards = List.of(new Board("world", 1, 64, -5), new Board("world_nether", -30, 100, 7));
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            BoardStorage storage = new BoardStorage(folder, writer, LOGGER);
            assertEquals(List.of(), storage.load());
            storage.save(boards);
        }
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            assertEquals(boards, new BoardStorage(folder, writer, LOGGER).load());
        }
    }
}
