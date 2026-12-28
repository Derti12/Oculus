package derti.oculus.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import derti.oculus.applications.contracts.Contract;
import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContractStorageTest {

    private static final Logger LOGGER = Logger.getLogger("test");
    private static final Contract OPEN = new Contract(3, new UUID(1, 2), "123", "minecraft:iron_ingot", 64, "cmV3YXJk",
            "world", 1.5, -60, 7.25, 1_798_280_216_878L, null, null, 0L);

    @TempDir
    File folder;

    private ContractStorage.Loaded reload(List<Contract> contracts, Map<UUID, List<String>> mail) {
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            new ContractStorage(folder, writer, LOGGER).save(9, contracts, mail);
        }
        return load();
    }

    private ContractStorage.Loaded load() {
        try (AsyncFileWriter writer = new AsyncFileWriter(LOGGER)) {
            return new ContractStorage(folder, writer, LOGGER).load();
        }
    }

    @Test
    void contractsAndMailSurviveRestart() {
        Contract taken = new Contract(4, OPEN.owner(), "Derti_1", "minecraft:dirt", 1, "eA==", "world_nether",
                0, 0, 0, 5L, null, null, 0L).takenBy(new UUID(3, 4), "Taker", 77L);
        Map<UUID, List<String>> mail = Map.of(new UUID(5, 6), List.of("YQ==", "Yg=="));
        ContractStorage.Loaded loaded = reload(List.of(OPEN, taken), mail);
        assertEquals(List.of(OPEN, taken), loaded.contracts());
        assertEquals(mail, loaded.mail());
        assertEquals(9, loaded.nextId());
    }

    @Test
    void damagedEntryIsBackedUpBecauseItHoldsItems() throws Exception {
        reload(List.of(OPEN), Map.of());
        File file = new File(folder, "contracts.yml");
        Files.writeString(file.toPath(), Files.readString(file.toPath()).replace("reward:", "rewrad:"));
        assertTrue(load().contracts().isEmpty());
        String[] backups = folder.list((dir, name) -> name.startsWith("contracts.yml.broken-"));
        assertEquals(1, backups.length);
    }
}
