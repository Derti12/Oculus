package derti.oculus.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.jspecify.annotations.Nullable;

/**
 * The mechanic who gives implants ({@code npc}).
 *
 * @param name         before his words
 * @param range        how far he is seen, in blocks
 * @param lookRange    how far he follows players with his eyes
 * @param idleAfter    seconds without a conversation before he begins to stretch, scratch his head or look around
 * @param idlePause    seconds between that
 * @param reactions    he nods, waves and starts at a blow
 * @param sleep        he dozes at night
 * @param cure         he removes the virus, for {@code curePrice} from the account
 * @param upgrade      he installs firmware for its usual price
 * @param levelsName   what levels of experience are called on the plate with the price
 * @param itemNames    names of materials for that plate
 * @param lettersPerSecond how fast he speaks
 * @param cameraMoves  the camera changes its place during the conversation; otherwise it shows both from the side
 * @param playerSpeaks the answer that was chosen is said by the player before he goes on
 * @param options      texts of the answers of the player by id
 * @param anger        how the merchant answers blows
 * @param speech       what he says by id; {@code harm-2}, {@code harm-3} and so on are for those who keep asking
 */
public record NpcSettings(boolean enabled, String name, int range, int lookRange,
                          boolean idle, int idleAfter, int idlePause, boolean reactions, boolean sleep,
                          boolean cure, int curePrice, boolean upgrade, String levelsName, Map<String, String> itemNames,
                          int lettersPerSecond, boolean cameraMoves, boolean playerSpeaks, String hint,
                          Map<String, String> options, Map<String, List<String>> speech, Map<String, Toast> toasts, int toastSeconds,
                          @Nullable SoundSpec voice, @Nullable SoundSpec select, @Nullable SoundSpec confirm,
                          @Nullable SoundSpec work, @Nullable SoundSpec installed, @Nullable SoundSpec plate, @Nullable SoundSpec paper,
                          @Nullable SoundSpec grim, Map<String, SoundSpec> merchant, Anger anger) {

    public static final List<String> OPTIONS = List.of("who", "harm", "harm-again", "install", "cure", "upgrade", "cure-yes",
            "upgrade-yes", "refuse", "bye");
    /** What must be there; an empty one is skipped. */
    public static final List<String> SPEECH = List.of("greeting", "greeting-undecided", "greeting-known", "greeting-back",
            "greeting-again", "greeting-long", "greeting-patient", "greeting-infected", "wake", "who", "harm", "install",
            "installed", "already", "overgrown", "cure-offer", "cure-work", "cured", "healthy", "poor", "fined", "no-bank", "upgrade-offer",
            "upgrade-work", "upgraded", "upgrade-poor", "declined", "bye");
    /** He says only one line of these. */
    public static final List<String> ONE_OF = List.of("greeting-again", "greeting-back", "wake");
    /** Sounds of the merchant: names of MerchantPose.Cue. */
    public static final List<String> MERCHANT = List.of("groan", "breath", "hoot", "ruffle", "knock", "step", "laugh", "mutter",
            "snap", "hiss", "swing", "blow", "toss", "fumble", "catch", "shine", "heart");
    public static final List<String> TOASTS = List.of("installed", "cured", "price", "upgraded");
    /** Letters of a line that fit between the edges of a small screen without a panel. */
    public static final int LINE = 54;

    /** The plate on the left. */
    public record Toast(String title, List<String> lines) {
    }

    /**
     * @param endures     blows he does not give back
     * @param calmSeconds without a blow until everything is as before
     * @param damage      of his blow, in half hearts; 0 only pushes
     * @param push        how hard it throws somebody away; 0 does not
     */
    public record Anger(boolean enabled, int endures, int calmSeconds, double damage, double push) {
    }

    static NpcSettings parse(ConfigReader reader) {
        String base = "npc";
        Map<String, String> options = new LinkedHashMap<>();
        OPTIONS.forEach(id -> options.put(id, reader.string(base + ".options." + id, id)));
        Map<String, List<String>> speech = new LinkedHashMap<>();
        for (String id : reader.keys(base + ".speech", true)) {
            speech.put(id, List.copyOf(reader.config().getStringList(base + ".speech." + id)));
        }
        Map<String, Toast> toasts = new LinkedHashMap<>();
        for (String id : TOASTS) {
            toasts.put(id, new Toast(reader.string(base + ".toasts." + id + ".title", ""),
                    List.copyOf(reader.config().getStringList(base + ".toasts." + id + ".lines"))));
        }
        Map<String, String> itemNames = new LinkedHashMap<>();
        ConfigurationSection names = reader.config().getConfigurationSection(base + ".upgrade.item-names");
        if (names != null) {
            names.getKeys(false).forEach(material -> itemNames.put(material.toUpperCase(Locale.ROOT), names.getString(material, material)));
        }
        Map<String, SoundSpec> merchant = new LinkedHashMap<>();
        for (String id : MERCHANT) {
            SoundSpec sound = reader.sound(base + ".sounds.merchant." + id);
            if (sound != null) {
                merchant.put(id, sound);
            }
        }
        return new NpcSettings(
                reader.config().getBoolean(base + ".enabled", true),
                reader.string(base + ".name", "Механик"),
                reader.intIn(base + ".range", 48, 8, 128),
                reader.intIn(base + ".look-range", 7, 0, 32),
                reader.config().getBoolean(base + ".idle.enabled", true),
                reader.intIn(base + ".idle.after-seconds", 15, 1, 3600),
                reader.intIn(base + ".idle.pause-seconds", 12, 1, 3600),
                reader.config().getBoolean(base + ".reactions", true),
                reader.config().getBoolean(base + ".sleep", true),
                reader.config().getBoolean(base + ".cure.enabled", true),
                reader.intIn(base + ".cure.price", 8, 0, 1_000_000),
                reader.config().getBoolean(base + ".upgrade.enabled", true),
                reader.string(base + ".upgrade.levels-name", "Уровни"),
                Map.copyOf(itemNames),
                reader.intIn(base + ".letters-per-second", 32, 5, 200),
                reader.config().getBoolean(base + ".camera-moves", true),
                reader.config().getBoolean(base + ".player-speaks", true),
                reader.string(base + ".hint", ""),
                Map.copyOf(options), Map.copyOf(speech),
                Map.copyOf(toasts),
                reader.intIn(base + ".toast-seconds", 9, 2, 60),
                reader.sound(base + ".sounds.voice"),
                reader.sound(base + ".sounds.select"),
                reader.sound(base + ".sounds.confirm"),
                reader.sound(base + ".sounds.work"),
                reader.sound(base + ".sounds.installed"),
                reader.sound(base + ".sounds.plate"),
                reader.sound(base + ".sounds.paper"),
                reader.sound(base + ".sounds.grim"), merchant,
                new Anger(reader.config().getBoolean(base + ".anger.enabled", true),
                        reader.intIn(base + ".anger.endures", 2, 0, 100),
                        reader.intIn(base + ".anger.calm-seconds", 30, 1, 3600),
                        reader.doubleIn(base + ".anger.damage", 5, 0, 1000),
                        reader.doubleIn(base + ".anger.push", 1.1, 0, 4)));
    }

    /**
     * What he says at once, in pieces that fit on the panel and are about equally long: no single word is left over.
     *
     * @param rows    lines of a piece
     * @param letters of a line
     */
    public static List<String> pieces(String text, int rows, int letters) {
        List<String> lines = Text.wrap(text, letters);
        int count = Math.ceilDiv(lines.size(), rows);
        for (int width = letters - 1; count > 1 && width > letters / 2; width--) {
            List<String> narrower = Text.wrap(text, width);
            if (Math.ceilDiv(narrower.size(), rows) > count) {
                break;
            }
            lines = narrower;
        }
        List<String> pieces = new ArrayList<>();
        for (int i = 0; i < lines.size(); i += rows) {
            pieces.add(String.join(" ", lines.subList(i, Math.min(lines.size(), i + rows))));
        }
        return List.copyOf(pieces);
    }
}
