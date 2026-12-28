package derti.oculus.config;

import derti.oculus.hud.ActionBar;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;

/**
 * Chat messages from the {@code messages} section of config.yml.
 * Every template may use {@code <prefix>}; an empty template disables the message.
 */
public final class Messages {

    private final ConfigManager config;
    private final ActionBar actionBar;

    public Messages(ConfigManager config, ActionBar actionBar) {
        this.config = config;
        this.actionBar = actionBar;
    }

    /** The raw MiniMessage template, for use as a placeholder value inside another message. */
    public String raw(String key) {
        return config.settings().messages().getOrDefault(key, key);
    }

    /** Renders a template without sending it, e.g. a chat button label. */
    public Component component(String key, TagResolver... resolvers) {
        return Text.parse(template(key), resolver(resolvers));
    }

    public void send(Audience audience, String key, TagResolver... resolvers) {
        String template = template(key);
        if (template.isEmpty()) {
            return;
        }
        audience.sendMessage(Text.parse(template, resolver(resolvers)));
    }

    /** Shows a template above the hotbar. */
    public void actionBar(Player player, String key, TagResolver... resolvers) {
        String template = template(key);
        if (!template.isEmpty()) {
            actionBar.send(player, Text.parse(template, resolver(resolvers)));
        }
    }

    private String template(String key) {
        String template = config.settings().messages().get(key);
        return template != null ? template : "<red>[Oculus] missing message: " + key + "</red>";
    }

    private TagResolver resolver(TagResolver... resolvers) {
        return TagResolver.resolver(
                Placeholder.parsed("prefix", config.settings().messagePrefix()),
                TagResolver.resolver(resolvers));
    }
}
