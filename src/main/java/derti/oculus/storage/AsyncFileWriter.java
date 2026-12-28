package derti.oculus.storage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Writes already-serialized file contents on a single background thread.
 * <p>
 * Callers serialize data on the main thread (so no Bukkit object is touched asynchronously)
 * and hand over a plain string. One thread keeps writes to the same file ordered, and every
 * write goes through a temporary file and a move, so a crash never leaves a half-written file.
 * <p>
 * The newest content of a file stays pending until it is really on disk. A file that cannot be
 * replaced right now (on Windows: anything that is reading it) is tried again, not forgotten.
 */
public final class AsyncFileWriter implements AutoCloseable {

    private static final int ATTEMPTS = 8;
    private static final long RETRY_MILLIS = 150L;
    private static final long WAIT_SECONDS = 10L;

    private final Logger logger;
    private final ExecutorService executor;
    /** Newest content of every file that is not on disk yet. */
    private final Map<Path, String> pending = new ConcurrentHashMap<>();

    public AsyncFileWriter(Logger logger) {
        this.logger = logger;
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "Oculus-IO");
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Queues a write; falls back to writing on the calling thread if the writer is closed. */
    public void write(Path path, String content) {
        pending.put(path, content);
        try {
            executor.execute(() -> drain(path));
        } catch (RejectedExecutionException e) {
            drain(path);
        }
    }

    /** Like {@link #write}, but returns only when the content is on disk (or cannot be written). */
    public void writeNow(Path path, String content) {
        write(path, content);
        flush(path);
    }

    /**
     * Waits until everything queued for this file has been written.
     *
     * @return false when the file on disk is still older than what was handed over
     */
    public boolean flush(Path path) {
        if (!pending.containsKey(path)) {
            return true;
        }
        try {
            executor.submit(() -> drain(path)).get(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (RejectedExecutionException e) {
            drain(path);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException e) {
            logger.log(Level.WARNING, "Could not finish writing " + path.getFileName(), e);
        }
        return !pending.containsKey(path);
    }

    /** Waits for every file; from any thread but this writer's own. */
    public void flushAll() {
        List.copyOf(pending.keySet()).forEach(this::flush);
    }

    /** Files whose newest content is not on disk yet. */
    public int waiting() {
        return pending.size();
    }

    /** Writes the newest content of the file, unless an earlier task already did. */
    private void drain(Path path) {
        for (int attempt = 1; ; attempt++) {
            String content = pending.get(path);
            if (content == null) {
                return;
            }
            try {
                writeAtomically(path, content);
                pending.remove(path, content); // stays when something newer arrived meanwhile
                return;
            } catch (IOException e) {
                if (attempt >= ATTEMPTS) {
                    logger.log(Level.SEVERE, "Could not write " + path.getFileName()
                            + "; it stays in memory and will be tried again with the next save", e);
                    return;
                }
            }
            try {
                Thread.sleep(RETRY_MILLIS * attempt);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /** Files whose newest content is still only in memory; tried again by the periodic save. */
    public void retryPending() {
        for (Path path : pending.keySet()) {
            try {
                executor.execute(() -> drain(path));
            } catch (RejectedExecutionException e) {
                return; // closing: close() does the last attempt
            }
        }
    }

    private static void writeAtomically(Path path, String content) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(temp, content, StandardCharsets.UTF_8);
        try {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Finishes queued writes (waiting up to 10 seconds) and stops the thread. */
    @Override
    public void close() {
        retryPending();
        executor.shutdown();
        try {
            if (!executor.awaitTermination(WAIT_SECONDS, TimeUnit.SECONDS)) {
                logger.warning("Timed out waiting for pending file writes");
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
