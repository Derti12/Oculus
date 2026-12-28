package derti.oculus.config;

/**
 * Built-in delivery of the bundled resource pack ({@code resource-pack.host}).
 *
 * @param publicUrl address players' clients download from, without a trailing slash
 */
public record PackHostSettings(boolean enabled, String bind, int port, String publicUrl, boolean required, String prompt) {

    static PackHostSettings parse(ConfigReader reader) {
        String base = "resource-pack.host";
        String url = reader.string(base + ".public-url", "http://127.0.0.1:8163").trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return new PackHostSettings(
                reader.config().getBoolean(base + ".enabled", false),
                reader.string(base + ".bind", "0.0.0.0"),
                reader.intIn(base + ".port", 8163, 1, 65_535),
                url,
                reader.config().getBoolean(base + ".required", false),
                reader.string(base + ".prompt", ""));
    }
}
