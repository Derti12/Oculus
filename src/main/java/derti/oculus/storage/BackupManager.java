package derti.oculus.storage;

import derti.oculus.applications.bank.BankStorage;
import derti.oculus.config.BackupSettings;
import derti.oculus.config.ConfigManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Copies of everything Oculus keeps: the bank, players, notes, routes, contracts, the config. Each
 * copy is one zip in {@code backups/}; the newest ones stay. The work is done on its own thread, the
 * game does not wait for it.
 */
public final class BackupManager {

    /** @param createdAt epoch milliseconds */
    public record Backup(Path file, long createdAt, long bytes) {
    }

    private static final Pattern NAME = Pattern.compile("oculus-\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}\\.zip");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final long FIRST_CHECK_TICKS = 20L * 60;
    private static final long CHECK_TICKS = 20L * 600;
    /** After a failure. */
    private static final long RETRY_MILLIS = 3_600_000L;
    private static final long WAIT_SECONDS = 15L;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final PlayerStorage players;
    private final AsyncFileWriter writer;
    private final Path data;
    private final Path folder;
    private final ExecutorService executor;
    private final AtomicBoolean running = new AtomicBoolean();
    private long nextTry;

    public BackupManager(JavaPlugin plugin, ConfigManager config, PlayerStorage players, AsyncFileWriter writer) {
        this.plugin = plugin;
        this.config = config;
        this.players = players;
        this.writer = writer;
        this.data = plugin.getDataPath();
        this.folder = data.resolve("backups");
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "Oculus-Backup");
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Plugin shutdown cancels the task. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::check, FIRST_CHECK_TICKS, CHECK_TICKS);
    }

    private void check() {
        long now = System.currentTimeMillis();
        Backup latest = latest();
        if (settings().enabled() && now >= nextTry
                && (latest == null || now - latest.createdAt() >= settings().everyHours() * 3_600_000L)) {
            nextTry = now + RETRY_MILLIS;
            run(done -> { });
        }
    }

    /**
     * Makes a copy in the background.
     *
     * @param done gets the copy on the main thread, or null when it failed (the reason is in the log)
     * @return false when another one is being made
     */
    public boolean run(Consumer<@Nullable Backup> done) {
        if (!running.compareAndSet(false, true)) {
            return false;
        }
        players.saveIfDirty();
        int keep = settings().keep();
        executor.execute(() -> {
            Backup made = null;
            try {
                writer.flushAll();
                made = make(data, folder, LocalDateTime.now());
                prune(folder, keep);
                plugin.getLogger().info("Backup: " + made.file().getFileName() + ", " + made.bytes() / 1024 + " KB");
            } catch (IOException | SQLException | RuntimeException e) {
                plugin.getLogger().log(Level.SEVERE, "Could not make a backup", e);
            } finally {
                running.set(false);
            }
            Backup result = made;
            if (plugin.isEnabled()) {
                plugin.getServer().getScheduler().runTask(plugin, () -> done.accept(result));
            }
        });
        return true;
    }

    /** Package-private for tests. */
    static Backup make(Path data, Path folder, LocalDateTime time) throws IOException, SQLException {
        Files.createDirectories(folder);
        Path target = folder.resolve("oculus-" + TIME.format(time) + ".zip");
        Path temp = folder.resolve("unfinished.zip.tmp");
        Path bank = folder.resolve("bank.db.tmp");
        try {
            Files.deleteIfExists(bank);
            if (Files.exists(data.resolve("bank.db"))) {
                BankStorage.copy(data.resolve("bank.db"), bank);
            }
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temp))) {
                for (Path file : files(data)) {
                    add(zip, data.relativize(file).toString().replace('\\', '/'), file);
                }
                if (Files.exists(bank)) {
                    add(zip, "bank.db", bank);
                }
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
            Files.deleteIfExists(bank);
        }
        return new Backup(target, System.currentTimeMillis(), Files.size(target));
    }

    private static List<Path> files(Path data) throws IOException {
        List<Path> files = new ArrayList<>();
        for (Path folder : List.of(data, data.resolve("scans"))) {
            if (Files.isDirectory(folder)) {
                try (Stream<Path> found = Files.list(folder)) {
                    found.filter(file -> file.getFileName().toString().endsWith(".yml") && Files.isRegularFile(file))
                            .sorted().forEach(files::add);
                }
            }
        }
        return files;
    }

    private static void add(ZipOutputStream zip, String name, Path file) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        Files.copy(file, zip);
        zip.closeEntry();
    }

    /** Deletes the oldest copies; other files in the folder are left alone. */
    static void prune(Path folder, int keep) throws IOException {
        List<Path> copies = copies(folder);
        for (Path file : copies.subList(0, Math.max(0, copies.size() - keep))) {
            Files.deleteIfExists(file);
        }
    }

    /** The oldest first. */
    private static List<Path> copies(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> NAME.matcher(file.getFileName().toString()).matches())
                    .sorted(Comparator.comparing(file -> file.getFileName().toString())).toList();
        }
    }

    public @Nullable Backup latest() {
        try {
            List<Path> copies = copies(folder);
            return copies.isEmpty() ? null : new Backup(copies.getLast(),
                    Files.getLastModifiedTime(copies.getLast()).toMillis(), Files.size(copies.getLast()));
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not look into " + folder, e);
            return null;
        }
    }

    /** Waits for the copy that is being made. */
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(WAIT_SECONDS, TimeUnit.SECONDS)) {
                plugin.getLogger().warning("The backup was not finished before the shutdown");
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private BackupSettings settings() {
        return config.settings().backups();
    }
}
