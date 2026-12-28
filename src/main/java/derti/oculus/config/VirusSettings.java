package derti.oculus.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.jspecify.annotations.Nullable;

/**
 * Implant virus ({@code virus}): how it is caught, what it does and how a mechanic repairs it.
 *
 * @param food             chance (0..1) to catch it from eating each item
 * @param fireSeconds      seconds in fire until the implant overheats and catches it
 * @param coolPerSecond    how many of those seconds are forgotten per second out of the fire
 * @param immunityMinutes  protection from food and fire after a repair
 * @param minInterval      seconds between symptoms when the implant is almost dead
 * @param maxInterval      seconds between symptoms right after catching it
 * @param worsenMinutes    minutes until the integrity drops from its start to the minimum
 * @param appErrorChance   chance that an application fails to start
 */
public record VirusSettings(
        boolean enabled,
        Map<Material, Double> food,
        int fireSeconds,
        double coolPerSecond,
        int immunityMinutes,
        int minInterval,
        int maxInterval,
        int worsenMinutes,
        double appErrorChance,
        List<String> errors,
        List<SoundSpec> errorSounds,
        int callCooldownSeconds,
        IconSpec tool,
        Repair repair
) {

    /**
     * The mechanic's task: remember the signature, then click its symbols in order.
     *
     * @param showSeconds how long the signature stays visible
     */
    public record Repair(double range, int length, int mistakes, int showSeconds, int timeLimitSeconds,
                         int cooldownSeconds, String title, IconSpec node, IconSpec hidden, IconSpec solved,
                         ButtonSpec scan, ButtonSpec status,
                         @Nullable SoundSpec right, @Nullable SoundSpec wrong, @Nullable SoundSpec done) {
    }

    static VirusSettings parse(ConfigReader reader) {
        String b = "virus";
        int size = FrameSettings.ROWS * ConfigReader.COLUMNS;
        Map<Material, Double> food = new LinkedHashMap<>();
        for (String name : reader.keys(b + ".infection.food", false)) {
            Material material = Material.matchMaterial(name);
            if (material == null || !material.isEdible()) {
                reader.warn(b + ".infection.food", "'" + name + "' is not food, ignored");
                continue;
            }
            food.put(material, reader.doubleIn(b + ".infection.food." + name, 0.0, 0.0, 1.0));
        }
        int min = reader.intIn(b + ".symptoms.min-interval-seconds", 15, 3, 3600);
        int max = reader.intIn(b + ".symptoms.max-interval-seconds", 60, 3, 3600);
        if (max < min) {
            reader.warn(b + ".symptoms.max-interval-seconds", "is smaller than min-interval-seconds, using " + min);
            max = min;
        }
        String r = b + ".repair";
        Repair repair = new Repair(
                reader.doubleIn(r + ".range", 5.0, 1.0, 64.0),
                reader.intIn(r + ".signature-length", 5, 1, 5),
                reader.intIn(r + ".mistakes", 3, 1, 20),
                reader.intIn(r + ".show-seconds", 4, 1, 60),
                reader.intIn(r + ".time-limit-seconds", 45, 5, 600),
                reader.intIn(r + ".cooldown-seconds", 15, 0, 3600),
                reader.string(r + ".gui.title", "Repair"),
                reader.requireIcon(r + ".gui.node", Material.PAPER),
                reader.requireIcon(r + ".gui.hidden", Material.GRAY_DYE),
                reader.requireIcon(r + ".gui.solved", Material.LIME_DYE),
                reader.button(r + ".gui.scan", 46, size),
                reader.button(r + ".gui.status", 52, size),
                reader.sound(r + ".sounds.right"),
                reader.sound(r + ".sounds.wrong"),
                reader.sound(r + ".sounds.done"));
        return new VirusSettings(
                reader.config().getBoolean(b + ".enabled", true),
                food,
                reader.intIn(b + ".infection.fire-seconds", 60, 1, 86_400),
                reader.doubleIn(b + ".infection.cool-per-second", 0.5, 0.0, 1000.0),
                reader.intIn(b + ".infection.immunity-minutes", 10, 0, 100_000),
                min, max,
                reader.intIn(b + ".symptoms.worsen-minutes", 30, 1, 100_000),
                reader.doubleIn(b + ".symptoms.app-error-chance", 0.3, 0.0, 1.0),
                reader.config().getStringList(b + ".symptoms.errors"),
                reader.soundList(b + ".symptoms.sounds"),
                reader.intIn(b + ".call-cooldown-seconds", 60, 0, 86_400),
                reader.requireIcon(b + ".tool", Material.DEBUG_STICK),
                repair);
    }
}
