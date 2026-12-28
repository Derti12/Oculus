package derti.oculus.hud;

import com.sun.net.httpserver.HttpServer;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.PackHostSettings;
import derti.oculus.config.Text;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Delivers the resource pack bundled in the jar: serves that one file over HTTP and offers it to
 * joining players. Off by default, since it opens a port; {@code server.properties} works as well.
 */
public final class PackHost implements Listener {

    private static final String RESOURCE = "/oculus-pack.zip";

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private @Nullable HttpServer server;
    private @Nullable ExecutorService executor;
    private @Nullable ResourcePackRequest request;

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

    /** Whether players get the pack from here. */
    public boolean running() {
        return request != null;
    }

    /** (Re)starts with the current settings; also used after a reload. */
    public void start() {
        stop();
        PackHostSettings settings = config.settings().packHost();
        if (!settings.enabled()) {
            return;
        }
        try {
            byte[] pack = bundled();
            if (pack == null) {
                plugin.getLogger().severe("The resource pack is missing from the plugin jar");
                return;
            }
            byte[] hash = sha1(pack);
            String sha1 = HexFormat.of().formatHex(hash);
            String path = "/oculus-" + sha1.substring(0, 8) + ".zip";

            HttpServer http = HttpServer.create(new InetSocketAddress(settings.bind(), settings.port()), 0);
            ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
            http.setExecutor(threads); // one slow download must not hold up the others
            http.createContext("/", exchange -> {
                try (exchange) {
                    if (!exchange.getRequestURI().getPath().equals(path)) {
                        exchange.sendResponseHeaders(404, -1);
                        return;
                    }
                    exchange.getResponseHeaders().set("Content-Type", "application/zip");
                    exchange.sendResponseHeaders(200, pack.length);
                    exchange.getResponseBody().write(pack);
                }
            });
            http.start();
            server = http;
            executor = threads;
            request = ResourcePackRequest.resourcePackRequest()
                    .packs(ResourcePackInfo.resourcePackInfo(UUID.nameUUIDFromBytes(hash),
                            URI.create(settings.publicUrl() + path), sha1))
                    .required(settings.required())
                    .prompt(settings.prompt().isEmpty() ? null : Text.parse(settings.prompt()))
                    .build();
            plugin.getLogger().info("Resource pack: " + settings.publicUrl() + path);
        } catch (IOException | IllegalArgumentException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not start the resource pack server on "
                    + settings.bind() + ":" + settings.port(), e);
            stop();
        }
    }

    public void stop() {
        request = null;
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
        if (request != null) {
            player.sendResourcePacks(request);
        }
    }
}
