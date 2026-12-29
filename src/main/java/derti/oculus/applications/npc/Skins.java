package derti.oculus.applications.npc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Looks up the skin of a player by their nick. Mojang is asked directly: a server that lets in players without a
 * licence knows no skins itself.
 */
public final class Skins {

    /** Typed instead of a nick. */
    public static final String MECHANIC = "механик";
    public static final String USUAL = "алекс";

    private static final String IDS = "https://api.mojang.com/users/profiles/minecraft/";
    private static final String PROFILES = "https://sessionserver.mojang.com/session/minecraft/profile/";

    /** @param look only when {@code problem} is {@code null}; {@code null}: the mechanic's */
    public record Found(NpcCard.@Nullable Look look, @Nullable String problem) {
    }

    private final JavaPlugin plugin;
    private @Nullable HttpClient http;

    public Skins(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** What stands in the field for the nick. */
    public static String label(NpcCard.@Nullable Look look) {
        return look == null ? MECHANIC : look.label();
    }

    /** @param then on the main thread */
    public void find(String typed, Consumer<Found> then) {
        String nick = typed.strip();
        String known = nick.toLowerCase(Locale.ROOT);
        if (nick.isEmpty() || known.equals(MECHANIC)) {
            then.accept(new Found(null, null));
        } else if (known.equals(USUAL)) {
            then.accept(new Found(new NpcCard.Look(USUAL, null, null, true), null));
        } else if (!nick.matches("[A-Za-z0-9_]{1,16}")) {
            then.accept(new Found(null, "Такого ника не бывает: " + nick));
        } else {
            if (http == null) {
                http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
            }
            HttpClient client = http;
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
                Found found = ask(client, nick);
                if (plugin.isEnabled()) {
                    plugin.getServer().getScheduler().runTask(plugin, () -> then.accept(found));
                }
            });
        }
    }

    private Found ask(HttpClient client, String nick) {
        try {
            JsonObject player = json(client, IDS + nick);
            JsonObject profile = player == null ? null : json(client, PROFILES + player.get("id").getAsString() + "?unsigned=false");
            if (profile != null) {
                for (JsonElement each : profile.getAsJsonArray("properties")) {
                    JsonObject property = each.getAsJsonObject();
                    if (property.get("name").getAsString().equals("textures")) {
                        String texture = property.get("value").getAsString();
                        if (SkinLibrary.hash(texture) != null) {
                            return new Found(new NpcCard.Look(nick, texture, property.get("signature").getAsString(), slim(texture)), null);
                        }
                    }
                }
            }
            return new Found(null, "Не нашёл скин игрока " + nick + ".");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException e) { // also an answer that is not what it should be
            plugin.getLogger().log(Level.WARNING, "Could not look up the skin of " + nick, e);
        }
        return new Found(null, "Серверы Mojang не ответили, попробуй позже.");
    }

    static boolean slim(String texture) {
        return new String(Base64.getDecoder().decode(texture), StandardCharsets.UTF_8).replaceAll("\\s", "").contains("\"model\":\"slim\"");
    }

    /** @return {@code null} when there is no such player */
    private static @Nullable JsonObject json(HttpClient client, String address) throws IOException, InterruptedException {
        HttpResponse<String> answer = client.send(HttpRequest.newBuilder(URI.create(address)).timeout(Duration.ofSeconds(15)).build(),
                HttpResponse.BodyHandlers.ofString());
        if (answer.statusCode() == 404 || answer.statusCode() == 204) {
            return null;
        }
        if (answer.statusCode() != 200) {
            throw new IOException("answer " + answer.statusCode());
        }
        return JsonParser.parseString(answer.body()).getAsJsonObject();
    }
}
