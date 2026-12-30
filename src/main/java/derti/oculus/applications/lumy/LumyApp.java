package derti.oculus.applications.lumy;

import derti.oculus.app.AppContext;
import derti.oculus.app.OculusApp;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.LumySettings;
import derti.oculus.config.SoundSpec;
import derti.oculus.config.Text;
import derti.oculus.hud.ActionBar;
import derti.oculus.hud.HudPlates;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.implant.AccessGuard;
import derti.oculus.storage.PlayerStorage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jspecify.annotations.Nullable;

/**
 * LUMI: a small decorative assistant. Every click draws one reaction by weight from config
 * (motivating phrase, laugh sound, funny line, or anything an admin adds) and performs it:
 * a random phrase from the reaction, a random sound from it, or both.
 * <p>
 * The main menu stays open so the player can click again; a per-player cooldown keeps chat
 * from being flooded. Cooldown entries are removed when the player quits.
 */
public final class LumyApp implements OculusApp, Listener {

    public static final String ID = "lumy";

    private final ConfigManager config;
    private final Map<UUID, Long> lastReaction = new HashMap<>();

    private final Map<String, Long> lastEvent = new HashMap<>();
    private final ResourcePackTracker packs;
    private final AccessGuard access;
    private final PlayerStorage storage;
    private final ActionBar actionBar;

    public LumyApp(ConfigManager config, AccessGuard access, PlayerStorage storage, ResourcePackTracker packs,
                   ActionBar actionBar) {
        this.actionBar = actionBar;
        this.packs = packs;
        this.config = config;
        this.access = access;
        this.storage = storage;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void launch(AppContext context) {
        Player player = context.player();
        LumySettings settings = config.settings().lumy();
        long now = System.currentTimeMillis();
        Long last = lastReaction.get(player.getUniqueId());
        if (last != null && now - last < settings.cooldownMs()) {
            return;
        }
        LumySettings.Reaction reaction = pick(settings.reactions());
        if (reaction == null) {
            return;
        }
        lastReaction.put(player.getUniqueId(), now);
        perform(player, settings, reaction, HudPlates.Face.CALM);
    }

    /**
     * Lets Lumi comment on something that happened ({@code lumy.events.<event>}). Silent without a
     * working implant, when the player muted her, or while the event is cooling down.
     */
    public void react(Player player, String event, TagResolver... tags) {
        LumySettings settings = config.settings().lumy();
        LumySettings.Event spec = settings.events().get(event);
        UUID id = player.getUniqueId();
        if (spec == null || access.check(player) != null || storage.profile(id).lumyOff()) {
            return;
        }
        String key = id + ":" + event;
        long now = System.currentTimeMillis();
        if (now - lastEvent.getOrDefault(key, 0L) < spec.cooldownMs()
                || ThreadLocalRandom.current().nextDouble() >= spec.chance()) {
            return;
        }
        lastEvent.put(key, now);
        perform(player, settings, spec.reaction(), face(event), tags);
    }

    /** Words of a scene. @return false when she cannot be heard: no working implant, or she was muted */
    public boolean say(Player player, String words) {
        if (access.check(player) != null || storage.profile(player.getUniqueId()).lumyOff()) {
            return false;
        }
        perform(player, config.settings().lumy(), new LumySettings.Reaction("scene", 1, List.of(words), List.of()), HudPlates.Face.SCARED);
        return true;
    }

    private void perform(Player player, LumySettings settings, LumySettings.Reaction reaction, HudPlates.Face face,
                         TagResolver... tags) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (!reaction.phrases().isEmpty()) {
            String phrase = reaction.phrases().get(random.nextInt(reaction.phrases().size()));
            Component message = Text.parse(settings.format(), Placeholder.component("text", Text.parse(phrase,
                    TagResolver.resolver(tags), Placeholder.unparsed("player", player.getName()))));
            if (packs.hasOculusPack(player)) {
                message = HudPlates.face(face).append(message);
            }
            switch (settings.display()) {
                case CHAT -> player.sendMessage(message);
                case ACTION_BAR -> actionBar.send(player, message);
            }
        }
        if (!reaction.sounds().isEmpty()) {
            SoundSpec sound = reaction.sounds().get(random.nextInt(reaction.sounds().size()));
            sound.play(player);
        }
    }

    private static HudPlates.Face face(String event) {
        return switch (event) {
            case "glitch", "virus" -> HudPlates.Face.GLITCH;
            case "death", "storm", "infected", "night", "mycelium" -> HudPlates.Face.SCARED;
            case "join", "return", "find", "upgrade", "contract", "cured" -> HudPlates.Face.HAPPY;
            default -> HudPlates.Face.CALM;
        };
    }

    /** Weighted random choice; weights are validated to be positive at load time. */
    private static LumySettings.@Nullable Reaction pick(List<LumySettings.Reaction> reactions) {
        int total = 0;
        for (LumySettings.Reaction reaction : reactions) {
            total += reaction.weight();
        }
        if (total <= 0) {
            return null;
        }
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (LumySettings.Reaction reaction : reactions) {
            roll -= reaction.weight();
            if (roll < 0) {
                return reaction;
            }
        }
        return reactions.getLast();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastReaction.remove(event.getPlayer().getUniqueId());
        long now = System.currentTimeMillis();
        lastEvent.values().removeIf(time -> now - time > 86_400_000L); // cooldowns outlive a rejoin
    }
}
