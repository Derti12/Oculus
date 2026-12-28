package derti.oculus.config;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Heat of the Nether ({@code nether-heat}).
 * <p>
 * Everything is computed from one number, the exposure: seconds spent in the heat, minus what has
 * cooled off since.
 *
 * @param graceSeconds  exposure without any heat
 * @param stepSeconds   exposure between two steps
 * @param firstPercent  heat right after the grace period
 * @param stepPercent   heat added by every further step
 * @param coolPerSecond exposure forgotten per second out of the heat
 */
public record HeatSettings(
        int graceSeconds,
        int stepSeconds,
        int firstPercent,
        int stepPercent,
        double coolPerSecond,
        Burn burn,
        Gauge gauge,
        Sweat sweat,
        Thoughts thoughts,
        @Nullable SoundSpec warningSound,
        @Nullable SoundSpec stepSound,
        @Nullable SoundSpec alarmSound
) {

    /**
     * @param fromPercent heat from which the player catches fire
     * @param constantPercent heat from which the flames never go out
     * @param damage      extra damage at {@code fromPercent}; grows to {@code maxDamage} at 100%
     */
    public record Burn(int fromPercent, int constantPercent, int everySeconds, int fireSeconds, double damage,
                       double maxDamage) {

        public double damageAt(int percent) {
            double part = fromPercent >= 100 ? 1 : Math.clamp((percent - fromPercent) / (100.0 - fromPercent), 0.0, 1.0);
            return damage + (maxDamage - damage) * part;
        }
    }

    /**
     * @param offset pixels of the interface from the middle of the screen
     * @param plain  template for players without the pack
     */
    public record Gauge(boolean enabled, int offset, String plain) {
    }

    /** @param pauseSeconds between two runs of sweat when it only begins; none at 100% */
    public record Sweat(boolean enabled, int pauseSeconds) {

        public long pauseMillis(int percent) {
            return pauseSeconds * 10L * (100 - Math.clamp(percent, 0, 100));
        }
    }

    /** What players without an implant think. */
    public record Thoughts(int everySeconds, List<String> warm, List<String> burning, List<String> cooled) {
    }

    public int percent(double exposure) {
        return exposure < graceSeconds ? 0
                : Math.min(100, firstPercent + stepPercent * (int) ((exposure - graceSeconds) / stepSeconds));
    }

    /** Exposure at which the heat reaches 100%; more is not counted. */
    public double maxExposure() {
        return graceSeconds + (double) stepSeconds * Math.ceilDiv(100 - firstPercent, stepPercent);
    }

    /** Seconds in the heat until the next step; 0 when it cannot get hotter. */
    public int untilNextStep(double exposure) {
        if (exposure >= maxExposure()) {
            return 0;
        }
        return (int) Math.ceil(exposure < graceSeconds ? graceSeconds - exposure
                : stepSeconds - (exposure - graceSeconds) % stepSeconds);
    }

    /** @param seconds spent out of the heat */
    public double cooled(double exposure, double seconds) {
        return Math.max(0, exposure - seconds * coolPerSecond);
    }

    static HeatSettings parse(ConfigReader reader) {
        String b = "nether-heat";
        double damage = reader.doubleIn(b + ".burn.damage", 1.0, 0.0, 1000.0);
        double maxDamage = reader.doubleIn(b + ".burn.max-damage", 3.0, 0.0, 1000.0);
        if (maxDamage < damage) {
            reader.warn(b + ".burn.max-damage", "is smaller than damage, using " + damage);
            maxDamage = damage;
        }
        return new HeatSettings(
                reader.intIn(b + ".grace-seconds", 60, 0, 86_400),
                reader.intIn(b + ".step-seconds", 20, 1, 86_400),
                reader.intIn(b + ".first-percent", 20, 1, 100),
                reader.intIn(b + ".step-percent", 10, 1, 100),
                reader.doubleIn(b + ".cool-per-second", 2.0, 0.01, 86_400.0),
                new Burn(reader.intIn(b + ".burn.from-percent", 50, 1, 100),
                        reader.intIn(b + ".burn.constant-from-percent", 100, 1, 101),
                        reader.intIn(b + ".burn.every-seconds", 10, 1, 3600),
                        reader.intIn(b + ".burn.fire-seconds", 3, 0, 60),
                        damage, maxDamage),
                new Gauge(reader.config().getBoolean(b + ".gauge.enabled", true),
                        reader.intIn(b + ".gauge.offset", 98, -400, 400),
                        reader.string(b + ".gauge.plain", "")),
                new Sweat(reader.config().getBoolean(b + ".sweat.enabled", true),
                        reader.intIn(b + ".sweat.pause-seconds", 8, 0, 3600)),
                new Thoughts(reader.intIn(b + ".thoughts.every-seconds", 12, 3, 3600),
                        reader.config().getStringList(b + ".thoughts.warm"),
                        reader.config().getStringList(b + ".thoughts.burning"),
                        reader.config().getStringList(b + ".thoughts.cooled")),
                reader.sound(b + ".sounds.warning"),
                reader.sound(b + ".sounds.step"),
                reader.sound(b + ".sounds.alarm"));
    }
}
