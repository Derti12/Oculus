package derti.oculus.config;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * A configurable sound. Sounds are referenced by resource key, so resource-pack sounds
 * (for example {@code oculus:ui.beep}) work exactly like vanilla ones.
 */
public record SoundSpec(Key key, Sound.Source source, float volume, float pitch) {

    /** From a place in the world. */
    public void play(Player player, Location from, float otherPitch) {
        player.playSound(Sound.sound(key, source, volume, Math.clamp(otherPitch, 0.5f, 2f)), from.getX(), from.getY(), from.getZ());
    }

    public void play(Player player) {
        play(player, 1);
    }

    /** @param higher how many times */
    public void play(Player player, float higher) {
        player.playSound(Sound.sound(key, source, volume, Math.clamp(pitch * higher, 0.5f, 2f)));
    }
}
