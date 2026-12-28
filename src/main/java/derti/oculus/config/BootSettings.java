package derti.oculus.config;

import org.jspecify.annotations.Nullable;

/** Main menu loading animation ({@code gui.main-menu.boot}). */
public record BootSettings(boolean enabled, int intervalTicks, @Nullable SoundSpec tileSound) {

    static BootSettings parse(ConfigReader reader) {
        String base = "gui.main-menu.boot";
        return new BootSettings(
                reader.config().getBoolean(base + ".enabled", true),
                reader.intIn(base + ".interval-ticks", 1, 1, 10),
                reader.sound(base + ".tile-sound"));
    }
}
