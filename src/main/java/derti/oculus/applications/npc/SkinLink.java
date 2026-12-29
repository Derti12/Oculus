package derti.oculus.applications.npc;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.jspecify.annotations.Nullable;

/** A picture of a skin somewhere in the internet. */
final class SkinLink {

    private static final Pattern LINK = Pattern.compile("(?i)https?://\\S+");
    /** The page of a skin; its picture is at another address. */
    private static final Pattern NAMEMC = Pattern.compile("(?i)https?://(?:[a-z-]+\\.)?namemc\\.com/skin/([0-9a-f]{16})/?");
    private static final int MOST_BYTES = 128 * 1024;
    private static final int REDIRECTS = 4;

    /** Told to the admin as it is. */
    static final class Problem extends Exception {
        Problem(String message) {
            super(message);
        }
    }

    private SkinLink() {
    }

    static boolean is(String typed) {
        return LINK.matcher(typed).matches();
    }

    /** Where the picture itself is. */
    static String direct(String link) {
        Matcher page = NAMEMC.matcher(link);
        return page.matches() ? "https://s.namemc.com/i/" + page.group(1).toLowerCase(Locale.ROOT) + ".png" : link;
    }

    /** Not on the main thread. */
    static byte[] download(HttpClient client, String link) throws Problem, IOException, InterruptedException {
        URI address = address(direct(link));
        for (int i = 0; i <= REDIRECTS; i++) {
            allow(address);
            HttpResponse<java.io.InputStream> answer = client.send(HttpRequest.newBuilder(address).timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "Minecraft-Plugin").header("Accept", "image/png,*/*;q=0.5").build(), HttpResponse.BodyHandlers.ofInputStream());
            try (var body = answer.body()) {
                int status = answer.statusCode();
                String next = status >= 300 && status < 400 ? answer.headers().firstValue("Location").orElse(null) : null;
                if (next != null) {
                    address = address(address.resolve(next.replace(" ", "%20")).toString());
                    continue;
                }
                if (status != 200) {
                    throw new Problem("Сайт не отдал картинку (ответ " + status + ").");
                }
                byte[] picture = body.readNBytes(MOST_BYTES + 1);
                if (picture.length > MOST_BYTES) {
                    throw new Problem("Файл слишком большой для скина.");
                }
                return picture;
            }
        }
        throw new Problem("Ссылка всё время ведёт на другую.");
    }

    private static URI address(String link) throws Problem {
        try {
            URI address = URI.create(link);
            String scheme = address.getScheme() == null ? "" : address.getScheme().toLowerCase(Locale.ROOT);
            if (address.getHost() != null && address.getUserInfo() == null && (scheme.equals("https") || scheme.equals("http"))) {
                return address;
            }
        } catch (IllegalArgumentException e) {
            // told below
        }
        throw new Problem("Это не похоже на ссылку: нужна http(s)://…");
    }

    /** Only the internet: whoever may dress NPCs may not look around in the network of the server. */
    private static void allow(URI address) throws Problem, IOException {
        try {
            for (InetAddress each : InetAddress.getAllByName(address.getHost())) {
                if (!open(each)) {
                    throw new Problem("Эта ссылка ведёт во внутреннюю сеть, а не в интернет.");
                }
            }
        } catch (java.net.UnknownHostException e) {
            throw new Problem("Нет такого сайта: " + address.getHost());
        }
    }

    static boolean open(InetAddress address) {
        byte[] raw = address.getAddress();
        boolean unique = raw.length == 16 && (raw[0] & 0xFE) == 0xFC; // private in IPv6
        boolean shared = raw.length == 4 && raw[0] == 100 && (raw[1] & 0xC0) == 64; // of a provider
        return !address.isAnyLocalAddress() && !address.isLoopbackAddress() && !address.isLinkLocalAddress()
                && !address.isSiteLocalAddress() && !address.isMulticastAddress() && !unique && !shared;
    }

    /** Thin arms leave the last columns of the arm empty. @return {@code false} also for old skins of 64x32 */
    static boolean slim(byte[] png) throws IOException {
        var skin = ImageIO.read(new ByteArrayInputStream(png));
        return skin != null && skin.getWidth() == 64 && skin.getHeight() == 64 && skin.getRGB(54, 20) >>> 24 == 0 && skin.getRGB(55, 31) >>> 24 == 0;
    }

    /** What an admin adds after a link when the arms are not recognised. */
    static @Nullable Boolean arms(String word) {
        return switch (word.toLowerCase(Locale.ROOT)) {
            case "slim", "тонкие" -> true;
            case "wide", "широкие" -> false;
            default -> null;
        };
    }
}
