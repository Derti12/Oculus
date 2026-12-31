package derti.oculus.config;

import org.jspecify.annotations.Nullable;

/**
 * What happens at {@code /oculus}: the loading animation of the main menu ({@code gui.main-menu.boot}) and the scene in
 * which the player opens it ({@code gui.main-menu.plus}).
 */
public record BootSettings(boolean enabled, int intervalTicks, @Nullable SoundSpec tileSound, Plus plus) {

    /**
     * @param bars   black bars above and below
     * @param others see the player with a hand at the temple
     * @param touch  heard when the hand presses the temple
     */
    public record Plus(boolean enabled, boolean bars, boolean others, @Nullable SoundSpec touch, @Nullable SoundSpec close) {
    }

    static BootSettings parse(ConfigReader reader) {
        String base = "gui.main-menu.boot";
        String plus = "gui.main-menu.plus";
        return new BootSettings(
                reader.config().getBoolean(base + ".enabled", true),
                reader.intIn(base + ".interval-ticks", 1, 1, 10),
                reader.sound(base + ".tile-sound"),
                new Plus(reader.config().getBoolean(plus + ".enabled", true),
                        reader.config().getBoolean(plus + ".black-bars", true),
                        reader.config().getBoolean(plus + ".others-see-pose", true),
                        reader.sound(plus + ".touch-sound"),
                        reader.sound(plus + ".close-sound")));
    }
}
