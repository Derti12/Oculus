package derti.oculus.config;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;

/**
 * A configurable sound. Sounds are referenced by resource key, so resource-pack sounds
 * (for example {@code oculus:ui.beep}) work exactly like vanilla ones.
 */
public record SoundSpec(Key key, Sound.Source source, float volume, float pitch) {

    public void play(Player player) {
        player.playSound(Sound.sound(key, source, volume, pitch));
    }
}
