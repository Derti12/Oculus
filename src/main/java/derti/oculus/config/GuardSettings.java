package derti.oculus.config;

import org.jspecify.annotations.Nullable;

/**
 * Tools of the guards ({@code guards}). Which items they are is not configurable: the resource pack
 * draws a baton for the blaze rod and handcuffs for the lead.
 *
 * @param distance how far a detained player may be from the guard, in blocks
 */
public record GuardSettings(boolean enabled, boolean handcuffs, double distance, @Nullable SoundSpec putOn,
                            @Nullable SoundSpec takeOff, boolean baton, int stunSeconds, int cooldownSeconds,
                            @Nullable SoundSpec hit) {

    static GuardSettings parse(ConfigReader reader) {
        String base = "guards";
        return new GuardSettings(
                reader.config().getBoolean(base + ".enabled", true),
                reader.config().getBoolean(base + ".handcuffs.enabled", true),
                reader.doubleIn(base + ".handcuffs.distance", 3.0, 1.5, 32.0),
                reader.sound(base + ".handcuffs.sounds.put-on"),
                reader.sound(base + ".handcuffs.sounds.take-off"),
                reader.config().getBoolean(base + ".baton.enabled", true),
                reader.intIn(base + ".baton.stun-seconds", 5, 1, 300),
                reader.intIn(base + ".baton.cooldown-seconds", 2, 0, 300),
                reader.sound(base + ".baton.sound"));
    }
}
