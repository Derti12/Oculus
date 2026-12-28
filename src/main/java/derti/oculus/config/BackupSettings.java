package derti.oculus.config;

/**
 * Copies of the plugin's data ({@code backups}).
 *
 * @param keep how many of the newest copies stay
 */
public record BackupSettings(boolean enabled, int everyHours, int keep) {

    static BackupSettings parse(ConfigReader reader) {
        return new BackupSettings(
                reader.config().getBoolean("backups.enabled", true),
                reader.intIn("backups.every-hours", 24, 1, 24 * 30),
                reader.intIn("backups.keep", 7, 1, 1000));
    }
}
