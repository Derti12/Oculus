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
import java.util.function.Supplier;
import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * Finds a skin by the nick of a player or by a link to a picture. Mojang is asked directly: a server that lets in
 * players without a licence knows no skins itself.
 */
public final class Skins {

    /** Typed instead of a nick. */
    public static final String MECHANIC = "механик";
    public static final String USUAL = "алекс";
    public static final String MERCHANT = "торговец";
    public static final String STUMP = "пенёк";
    public static final String AMELIE = "амелия";
    public static final String BROKER = "брокер";

    private static final String IDS = "https://api.mojang.com/users/profiles/minecraft/";
    private static final String PROFILES = "https://sessionserver.mojang.com/session/minecraft/profile/";

    /** @param look only when {@code problem} is {@code null}; {@code null}: the mechanic's */
    public record Found(NpcCard.@Nullable Look look, @Nullable String problem) {
    }

    private final JavaPlugin plugin;
    private final SkinLibrary library;

    public Skins(JavaPlugin plugin, SkinLibrary library) {
        this.plugin = plugin;
        this.library = library;
    }

    /** What stands in the field for the nick or the link. */
    public static String label(NpcCard.@Nullable Look look) {
        return look == null ? MECHANIC : look.label();
    }

    /** @param then on the main thread */
    public void find(String typed, Consumer<Found> then) {
        String nick = typed.strip();
        String known = nick.toLowerCase(Locale.ROOT).replace("пенек", STUMP);
        if (nick.isEmpty() || known.equals(MECHANIC)) {
            then.accept(new Found(null, null));
        } else if (known.equals(USUAL) || known.equals(MERCHANT) || known.equals(STUMP) || known.equals(AMELIE) || known.equals(BROKER)) {
            then.accept(new Found(new NpcCard.Look(known, null, null, known.equals(USUAL) || known.equals(AMELIE)), null));
        } else if (SkinLink.is(nick.split("\\s+")[0])) {
            String[] words = nick.split("\\s+");
            Boolean arms = words.length == 2 ? SkinLink.arms(words[1]) : null;
            if (words.length > 2 || words.length == 2 && arms == null) {
                then.accept(new Found(null, "После ссылки можно написать только slim (тонкие руки) или wide (широкие)."));
                return;
            }
            later(() -> download(words[0], arms), then);
        } else if (!nick.matches("[A-Za-z0-9_]{1,16}")) {
            then.accept(new Found(null, "Такого ника не бывает: " + nick));
        } else {
            later(() -> ask(library.client(), nick), then);
        }
    }

    private void later(Supplier<Found> search, Consumer<Found> then) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            Found found = search.get();
            if (plugin.isEnabled()) {
                plugin.getServer().getScheduler().runTask(plugin, () -> then.accept(found));
            }
        });
    }

    private Found download(String link, @Nullable Boolean arms) {
        try {
            byte[] picture = SkinLink.download(library.client(), link);
            byte[] ready;
            try {
                ready = SkinLibrary.prepare(picture);
            } catch (IOException e) {
                return new Found(null, "По ссылке не скин: нужна прямая ссылка на картинку PNG 64×64 или 64×32.");
            }
            String name = library.keep(ready);
            plugin.getServer().getScheduler().runTask(plugin, () -> library.add(name, ready)); // before the NPC puts it on
            return new Found(new NpcCard.Look(link, null, null, arms != null ? arms : SkinLink.slim(picture), name), null);
        } catch (SkinLink.Problem e) {
            return new Found(null, e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Could not download the skin " + link, e);
        }
        return new Found(null, "Не получилось скачать картинку по этой ссылке.");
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
