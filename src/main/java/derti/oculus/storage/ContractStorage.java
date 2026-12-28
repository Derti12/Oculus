package derti.oculus.storage;

import derti.oculus.applications.contracts.Contract;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * contracts.yml: contracts and the mailboxes with items waiting for their owners. It holds real
 * items, so it is written after every change.
 */
public final class ContractStorage {

    private static final String FILE_NAME = "contracts.yml";
    private static final int FORMAT_VERSION = 1;

    /** @param mail serialized item stacks (Base64) by owner */
    public record Loaded(int nextId, List<Contract> contracts, Map<UUID, List<String>> mail) {
    }

    private final File file;
    private final AsyncFileWriter writer;
    private final Logger logger;

    public ContractStorage(File dataFolder, AsyncFileWriter writer, Logger logger) {
        this.file = new File(dataFolder, FILE_NAME);
        this.writer = writer;
        this.logger = logger;
    }

    public Loaded load() {
        List<Contract> contracts = new ArrayList<>();
        Map<UUID, List<String>> mail = new HashMap<>();
        if (!file.exists()) {
            return new Loaded(1, contracts, mail);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException e) {
            backup(e);
            return new Loaded(1, contracts, mail);
        }
        int maxId = 0;
        boolean skipped = false;
        ConfigurationSection section = yaml.getConfigurationSection("contracts");
        for (String key : section == null ? List.<String>of() : section.getKeys(false)) {
            try {
                Contract contract = read(Integer.parseInt(key), section.getConfigurationSection(key));
                contracts.add(contract);
                maxId = Math.max(maxId, contract.id());
            } catch (IllegalArgumentException | NullPointerException e) {
                logger.warning(FILE_NAME + ": skipping invalid contract '" + key + "'");
                skipped = true;
            }
        }
        ConfigurationSection mailSection = yaml.getConfigurationSection("mail");
        for (String key : mailSection == null ? List.<String>of() : mailSection.getKeys(false)) {
            try {
                mail.put(UUID.fromString(key), new ArrayList<>(mailSection.getStringList(key)));
            } catch (IllegalArgumentException e) {
                logger.warning(FILE_NAME + ": skipping mailbox with invalid UUID '" + key + "'");
                skipped = true;
            }
        }
        if (skipped) {
            backup(null); // the next save drops skipped entries, and they may hold items
        }
        return new Loaded(Math.max(yaml.getInt("next-id", 1), maxId + 1), contracts, mail);
    }

    private static Contract read(int id, ConfigurationSection entry) {
        String taker = entry.getString("taker.uuid");
        return new Contract(id,
                UUID.fromString(entry.getString("owner.uuid", "")),
                entry.getString("owner.name", "?"),
                required(entry, "item"),
                Math.max(1, entry.getInt("amount", 1)),
                required(entry, "reward"),
                required(entry, "place.world"),
                entry.getDouble("place.x"), entry.getDouble("place.y"), entry.getDouble("place.z"),
                entry.getLong("created-at", 0L),
                taker == null ? null : UUID.fromString(taker),
                taker == null ? null : entry.getString("taker.name", "?"),
                taker == null ? 0L : entry.getLong("taker.at", 0L));
    }

    private static String required(ConfigurationSection entry, String path) {
        String value = entry.getString(path);
        if (value == null) {
            throw new IllegalArgumentException("missing " + path);
        }
        return value;
    }

    /** Serializes now (main thread) and writes in the background. */
    public void save(int nextId, Collection<Contract> contracts, Map<UUID, List<String>> mail) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("format-version", FORMAT_VERSION);
        yaml.set("next-id", nextId);
        for (Contract contract : contracts) {
            String path = "contracts." + contract.id();
            yaml.set(path + ".owner.uuid", contract.owner().toString());
            yaml.set(path + ".owner.name", contract.ownerName());
            yaml.set(path + ".item", contract.item());
            yaml.set(path + ".amount", contract.amount());
            yaml.set(path + ".reward", contract.reward());
            yaml.set(path + ".place.world", contract.world());
            yaml.set(path + ".place.x", contract.x());
            yaml.set(path + ".place.y", contract.y());
            yaml.set(path + ".place.z", contract.z());
            yaml.set(path + ".created-at", contract.createdAt());
            if (contract.taker() != null) {
                yaml.set(path + ".taker.uuid", contract.taker().toString());
                yaml.set(path + ".taker.name", contract.takerName());
                yaml.set(path + ".taker.at", contract.takenAt());
            }
        }
        mail.forEach((owner, items) -> {
            if (!items.isEmpty()) {
                yaml.set("mail." + owner, items);
            }
        });
        writer.write(file.toPath(), yaml.saveToString());
    }

    private void backup(Exception cause) {
        File backup = new File(file.getParentFile(), FILE_NAME + ".broken-" + System.currentTimeMillis());
        try {
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            logger.log(Level.SEVERE, FILE_NAME + " could not be read completely; a copy was saved as "
                    + backup.getName() + ".", cause);
        } catch (IOException e) {
            logger.log(Level.SEVERE, FILE_NAME + " is damaged and could not be backed up", e);
        }
    }
}
