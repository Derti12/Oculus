package derti.oculus.hud;

import com.sun.net.httpserver.HttpServer;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.PackHostSettings;
import derti.oculus.config.Text;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Delivers the resource pack bundled in the jar: serves that one file over HTTP and offers it to
 * joining players. Off by default, since it opens a port; {@code server.properties} works as well.
 * <p>
 * Bodies of NPCs with a texture of another pack are not in the jar: with {@link #extend} they are added to what is served.
 */
public final class PackHost implements Listener {

    private static final String RESOURCE = "/oculus-pack.zip";
    /** Always the same, so that a new pack takes the place of the old one. */
    private static final UUID ID = UUID.nameUUIDFromBytes("oculus:pack".getBytes(StandardCharsets.UTF_8));

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private @Nullable HttpServer server;
    private @Nullable ExecutorService executor;
    private volatile @Nullable Pack pack;
    /** Files and skins that are added to the bundled pack. */
    private Map<String, byte[]> extras = Map.of();
    private Set<String> skins = Set.of();
    /** What was sent and not answered yet, in that order, and what is loaded. Answers may come from other threads. */
    private final Map<UUID, Queue<Pack>> sent = new ConcurrentHashMap<>();
    private final Map<UUID, Pack> loading = new ConcurrentHashMap<>();
    private final Map<UUID, Pack> loaded = new ConcurrentHashMap<>();

    private record Pack(String path, byte[] file, Set<String> skins, ResourcePackRequest request) {
    }

    public PackHost(JavaPlugin plugin, ConfigManager config) {
        this.plugin = plugin;
        this.config = config;
    }

    /** The pack that belongs to this version of the plugin. @return null when the jar was built without it */
    public static byte @Nullable [] bundled() throws IOException {
        try (InputStream in = PackHost.class.getResourceAsStream(RESOURCE)) {
            return in == null ? null : in.readAllBytes();
        }
    }

    public static byte[] sha1(byte[] pack) {
        try {
            return MessageDigest.getInstance("SHA-1").digest(pack);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every Java has it
        }
    }

    public static String hex(byte[] contents) {
        return HexFormat.of().formatHex(sha1(contents));
    }

    /** Whether players get the pack from here. */
    public boolean running() {
        return pack != null;
    }

    /** Whether this player has a skin that is not in the bundled pack. */
    public boolean carries(Player player, String skin) {
        Pack theirs = loaded.get(player.getUniqueId());
        return theirs != null && theirs.skins().contains(skin);
    }

    /**
     * Adds files to the pack; players online get it again if that changes something.
     *
     * @param files path in the pack to contents
     * @param names what {@link #carries} is asked for
     */
    public void extend(Map<String, byte[]> files, Set<String> names) {
        extras = Map.copyOf(files);
        skins = Set.copyOf(names);
        Pack before = pack;
        if (before == null) {
            return;
        }
        try {
            Pack now = pack(config.settings().packHost());
            if (now != null && !now.path().equals(before.path())) {
                pack = now;
                plugin.getServer().getOnlinePlayers().forEach(player -> send(player, now));
                plugin.getLogger().info("Resource pack with " + names.size() + " more skins: " + now.path());
            }
        } catch (IOException | IllegalArgumentException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not add skins to the resource pack", e);
        }
    }

    private @Nullable Pack pack(PackHostSettings settings) throws IOException {
        byte[] file = bundled();
        if (file == null) {
            return null;
        }
        file = extras.isEmpty() ? file : merged(file, extras);
        String sha1 = hex(file);
        String path = "/oculus-" + sha1.substring(0, 8) + ".zip";
        return new Pack(path, file, skins, ResourcePackRequest.resourcePackRequest()
                .packs(ResourcePackInfo.resourcePackInfo(ID, URI.create(settings.publicUrl() + path), sha1))
                .required(settings.required())
                .prompt(settings.prompt().isEmpty() ? null : Text.parse(settings.prompt()))
                .build());
    }

    /** The same files always give the same bytes, so players do not download the pack again after a restart. */
    static byte[] merged(byte[] zip, Map<String, byte[]> extras) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(zip.length + 65536);
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip)); ZipOutputStream out = new ZipOutputStream(bytes)) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                if (!entry.isDirectory() && !extras.containsKey(entry.getName())) {
                    put(out, entry.getName(), in.readAllBytes());
                }
            }
            for (Map.Entry<String, byte[]> extra : new TreeMap<>(extras).entrySet()) {
                put(out, extra.getKey(), extra.getValue());
            }
        }
        return bytes.toByteArray();
    }

    private static void put(ZipOutputStream out, String name, byte[] contents) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTimeLocal(LocalDateTime.of(1980, 2, 1, 0, 0));
        out.putNextEntry(entry);
        out.write(contents);
        out.closeEntry();
    }

    private void send(Player player, Pack what) {
        sent.computeIfAbsent(player.getUniqueId(), id -> new ConcurrentLinkedQueue<>()).add(what);
        player.sendResourcePacks(what.request());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onStatus(PlayerResourcePackStatusEvent event) {
        if (!event.getID().equals(ID)) {
            return;
        }
        UUID player = event.getPlayer().getUniqueId();
        switch (event.getStatus()) {
            case ACCEPTED -> {
                Queue<Pack> waiting = sent.get(player);
                Pack next = waiting == null ? null : waiting.poll();
                if (next != null) {
                    loading.put(player, next);
                }
            }
            case SUCCESSFULLY_LOADED -> {
                Pack now = loading.remove(player);
                if (now != null) {
                    loaded.put(player, now);
                }
            }
            case DOWNLOADED -> { }
            default -> { // declined or failed
                Queue<Pack> waiting = sent.get(player);
                if (loading.remove(player) == null && waiting != null) {
                    waiting.poll();
                }
                loaded.remove(player);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        sent.remove(player);
        loading.remove(player);
        loaded.remove(player);
    }

    /** (Re)starts with the current settings; also used after a reload. */
    public void start() {
        stop();
        PackHostSettings settings = config.settings().packHost();
        if (!settings.enabled()) {
            return;
        }
        try {
            Pack first = pack(settings);
            if (first == null) {
                plugin.getLogger().severe("The resource pack is missing from the plugin jar");
                return;
            }

            HttpServer http = HttpServer.create(new InetSocketAddress(settings.bind(), settings.port()), 0);
            ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
            http.setExecutor(threads); // one slow download must not hold up the others
            http.createContext("/", exchange -> {
                try (exchange) {
                    Pack now = pack;
                    if (now == null || !exchange.getRequestURI().getPath().equals(now.path())) {
                        exchange.sendResponseHeaders(404, -1);
                        return;
                    }
                    exchange.getResponseHeaders().set("Content-Type", "application/zip");
                    exchange.sendResponseHeaders(200, now.file().length);
                    exchange.getResponseBody().write(now.file());
                }
            });
            pack = first;
            http.start();
            server = http;
            executor = threads;
            plugin.getLogger().info("Resource pack: " + settings.publicUrl() + first.path());
        } catch (IOException | IllegalArgumentException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not start the resource pack server on "
                    + settings.bind() + ":" + settings.port(), e);
            stop();
        }
    }

    public void stop() {
        pack = null;
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Pack now = pack;
        if (now != null) {
            send(player, now);
        }
    }
}
