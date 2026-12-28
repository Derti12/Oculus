package derti.oculus.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.bank.BankStorage;
import derti.oculus.applications.bank.BankStorage.Change;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BackupManagerTest {

    private static final LocalDateTime TIME = LocalDateTime.of(2026, 12, 27, 14, 5, 9);

    @TempDir
    Path data;

    /** The bank is copied while it is open and has writes that are not in the main file yet. */
    @Test
    void copyHasEverythingAndOpens() throws Exception {
        Files.writeString(data.resolve("players.yml"), "players: {}\n");
        Files.writeString(data.resolve("players.yml.broken-1"), "?");
        Files.createDirectories(data.resolve("scans"));
        Files.writeString(data.resolve("scans/a.yml"), "readers: {}\n");
        Path folder = data.resolve("backups");
        try (BankStorage bank = BankStorage.open(data.resolve("bank.db"))) {
            bank.apply(new Change("a", "Anna", 64, "deposit", ""));
            BackupManager.Backup made = BackupManager.make(data, folder, TIME);
            assertEquals("oculus-2026-12-27_14-05-09.zip", made.file().getFileName().toString());
            bank.apply(new Change("a", "Anna", 1, "deposit", "")); // still works
            assertEquals("ok", bank.check());

            Path restored = data.resolve("restored.db");
            try (ZipFile zip = new ZipFile(made.file().toFile())) {
                assertEquals(List.of("players.yml", "scans/a.yml", "bank.db"), zip.stream().map(Object::toString).toList());
                try (InputStream in = zip.getInputStream(zip.getEntry("bank.db"))) {
                    Files.copy(in, restored);
                }
                try (InputStream in = zip.getInputStream(zip.getEntry("players.yml"))) {
                    assertArrayEquals(Files.readAllBytes(data.resolve("players.yml")), in.readAllBytes());
                }
            }
            try (BankStorage copy = BankStorage.open(restored)) {
                assertEquals(64, copy.balance("a"));
                assertEquals(1, copy.accounts());
            }
        }
        try (Stream<Path> left = Files.list(folder)) {
            assertEquals(1, left.count()); // no temporary files
        }
    }

    @Test
    void onlyTheOldestCopiesAreDeleted() throws Exception {
        for (int i = 0; i < 5; i++) {
            BackupManager.make(data, data, TIME.plusDays(i));
        }
        Files.writeString(data.resolve("oculus-mine.zip"), "kept");
        BackupManager.prune(data, 2);
        try (Stream<Path> files = Files.list(data)) {
            assertEquals(List.of("oculus-2026-12-30_14-05-09.zip", "oculus-2026-12-31_14-05-09.zip", "oculus-mine.zip"),
                    files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".zip")).sorted().toList());
        }
        assertTrue(Files.exists(data.resolve("oculus-mine.zip")));
    }
}
