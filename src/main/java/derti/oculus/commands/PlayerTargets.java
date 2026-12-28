package derti.oculus.commands;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentSkipListSet;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Resolves a command argument (player name or UUID) to a player that may be offline, and
 * supplies name suggestions.
 * <p>
 * Suggestions read a thread-safe snapshot of online names maintained from join/quit events,
 * so tab completion never calls Bukkit API, even if the server computes it off the main thread.
 */
public final class PlayerTargets {

    /**
     * @param online the player if currently online
     */
    public record Target(UUID uuid, String name, @Nullable Player online) {
    }

    private final Server server;
    private final Set<String> onlineNames = new ConcurrentSkipListSet<>(String.CASE_INSENSITIVE_ORDER);

    public PlayerTargets(Server server) {
        this.server = server;
        server.getOnlinePlayers().forEach(player -> onlineNames.add(player.getName()));
    }

    public void joined(Player player) {
        onlineNames.add(player.getName());
    }

    public void left(Player player) {
        onlineNames.remove(player.getName());
    }

    public SuggestionProvider<CommandSourceStack> suggestions() {
        return (context, builder) -> {
            String prefix = builder.getRemainingLowerCase();
            for (String name : onlineNames) {
                if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    builder.suggest(name);
                }
            }
            return builder.buildFuture();
        };
    }

    /**
     * Main thread only. Accepts an online name, the name of a player who has joined before
     * (from the server's user cache, no web lookup), or a UUID.
     */
    public Optional<Target> resolve(String input) {
        Player online = server.getPlayerExact(input);
        if (online != null) {
            return Optional.of(new Target(online.getUniqueId(), online.getName(), online));
        }
        UUID uuid = parseUuid(input);
        if (uuid != null) {
            OfflinePlayer offline = server.getOfflinePlayer(uuid);
            String name = offline.getName() != null ? offline.getName() : uuid.toString();
            return Optional.of(new Target(uuid, name, offline.getPlayer()));
        }
        OfflinePlayer cached = server.getOfflinePlayerIfCached(input);
        if (cached == null) {
            return Optional.empty();
        }
        String name = cached.getName() != null ? cached.getName() : input;
        return Optional.of(new Target(cached.getUniqueId(), name, cached.getPlayer()));
    }

    private static @Nullable UUID parseUuid(String input) {
        if (input.length() != 36) {
            return null;
        }
        try {
            return UUID.fromString(input);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
