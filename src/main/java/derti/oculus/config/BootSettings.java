package derti.oculus.config;

import org.jspecify.annotations.Nullable;

/**
 * What happens at {@code /oculus}: the loading animation of the main menu ({@code gui.main-menu.boot}) and the scene in
 * which the player opens it ({@code gui.main-menu.plus}).
 */
public record BootSettings(boolean enabled, int intervalTicks, @Nullable SoundSpec tileSound, Plus plus) {

    /**
     * @param size   of the window in the picture, percent
     * @param cursor how fast the arrow follows the mouse, percent
     * @param bars   black bars above and below
     * @param touch  heard when the hand presses the temple
     */
    public record Plus(boolean enabled, int size, int cursor, boolean bars, @Nullable SoundSpec touch, @Nullable SoundSpec close) {
    }

    static BootSettings parse(ConfigReader reader) {
        String base = "gui.main-menu.boot";
        String plus = "gui.main-menu.plus";
        return new BootSettings(
                reader.config().getBoolean(base + ".enabled", true),
                reader.intIn(base + ".interval-ticks", 1, 1, 10),
                reader.sound(base + ".tile-sound"),
                new Plus(reader.config().getBoolean(plus + ".enabled", true),
                        reader.intIn(plus + ".size", 100, 50, 130),
                        reader.intIn(plus + ".cursor-speed", 100, 20, 400),
                        reader.config().getBoolean(plus + ".black-bars", true),
                        reader.sound(plus + ".touch-sound"),
                        reader.sound(plus + ".close-sound")));
    }
}
