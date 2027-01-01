package derti.oculus.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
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
 * @param upgrade      he sells firmware and themes from his catalogue
 * @param purge        he removes the mycelium while it is young
 * @param catalog      texts of the catalogue
 * @param lettersPerSecond how fast he speaks
 * @param cameraMoves  the camera changes its place during the conversation; otherwise it shows both from the side
 * @param playerSpeaks the answer that was chosen is said by the player before he goes on
 * @param options      texts of the answers of the player by id
 * @param usual        sounds of a conversation on paper and the like; {@code oculus}: on the hologram
 * @param anger        how the merchant answers blows
 * @param radio        the box on the shoulder of Amélie, and what she says while nobody talks to her
 * @param speech       what he says by id; {@code harm-2}, {@code harm-3} and so on are for those who keep asking
 */
public record NpcSettings(boolean enabled, String name, int range, int lookRange,
                          boolean idle, int idleAfter, int idlePause, boolean reactions, boolean sleep,
                          boolean cure, int curePrice, boolean upgrade, Purge purge, Brochure catalog,
                          int lettersPerSecond, boolean cameraMoves, boolean playerSpeaks, String hint,
                          Map<String, String> options, Map<String, List<String>> speech, Map<String, Toast> toasts, int toastSeconds,
                          Clicks usual, Clicks oculus,
                          @Nullable SoundSpec work, @Nullable SoundSpec installed, @Nullable SoundSpec plate, @Nullable SoundSpec paper,
                          @Nullable SoundSpec grim, @Nullable SoundSpec cloak, Map<String, SoundSpec> merchant, Map<String, SoundSpec> stump, Anger anger,
                          List<List<String>> thoughts, Tincture tincture, Radio radio, Removal removal) {

    public static final List<String> OPTIONS = List.of("who", "harm", "harm-again", "install", "cure", "upgrade", "cure-yes",
            "cut", "dose", "leave-it", "gerbi", "merchant", "amelie", "amelie-news", "refuse", "bye", "take", "leave", "diagnose", "silent-ask",
            "removal-pay", "removal-give", "removal-finds", "removal-refuse", "talk", "people", "back", "more");
    /** Whoever is full of mycelium hears another line instead of the one with this id, if there is one. */
    public static final String SCORN = "-scorn";
    /** What must be there; an empty one is skipped. */
    public static final List<String> SPEECH = List.of("greeting", "greeting-undecided", "greeting-known", "greeting-back",
            "greeting-again", "greeting-long", "greeting-patient", "greeting-infected", "wake", "who", "harm", "install",
            "installed", "scarred", "install-angry", "installed-angry", "already", "overgrown", "cure-offer", "cure-work", "cured", "healthy", "poor", "fined", "no-bank", "upgrade-offer",
            "upgrade-work", "upgraded", "designed", "upgrade-poor", "purge-work", "purged", "declined", "bye",
            "greeting-scorn", "who-scorn", "harm-scorn", "declined-scorn", "bye-scorn",
            "diagnose", "diagnose-look", "diagnose-clean", "diagnose-implant", "diagnose-virus", "found-fight", "found-early",
            "diagnose-late", "diagnose-calm", "tincture-offer", "tincture-sold", "offer-both", "offer-cut", "left-alone", "greeting-glitch", "about-gerbi", "about-merchant",
            "about-amelie", "about-amelie-after", "amelie-news", "silent", "silent-why", "silent-bye",
            "greeting-removed", "removal-offer", "removal-finds", "removal-look", "removal-work", "removed", "removal-none", "removal-poor", "removal-closed", "removal-declined");
    /** He says only one line of these. */
    public static final List<String> ONE_OF = List.of("greeting-again", "greeting-back", "wake", "diagnose-look", "silent-bye", "greeting-removed");
    /** Sounds of the merchant: names of MerchantPose.Cue. */
    public static final List<String> MERCHANT = List.of("groan", "breath", "hoot", "ruffle", "knock", "step", "laugh", "mutter",
            "snap", "hiss", "swing", "blow", "toss", "catch", "shine", "heart", "warning", "thought");
    /** Sounds of Gerbi: what he says and names of Perch.Cue. */
    public static final List<String> STUMP = List.of("mutter", "step", "jump", "land");
    /** Sounds of the box of Amélie: it begins, goes on, is over; letters of a strange voice; a note that flies out of it. */
    public static final List<String> RADIO = List.of("static", "crackle", "beep", "voice", "note");
    /** Sounds while an implant is taken out: he cuts, the tongs close, a pull, it is out, its light dies, he puts it away. */
    public static final List<String> REMOVAL = List.of("grip", "tug", "tear", "fade", "hang");
    /** What is said in one message at most. */
    public static final int MESSAGE = 8;
    /** Thoughts that are before the eyes at the same time. */
    public static final int THOUGHTS = 3;
    public static final List<String> TOASTS = List.of("installed", "cured", "upgraded", "designed", "purged", "mutation", "tincture", "removed");
    /** The one of {@link #TOASTS} that hangs before the eyes when the merchant holds out his mushroom. */
    public static final String MUTATION = "mutation";
    /** What he says when the player does not want it after all; one of its lines. */
    public static final String REFUSED = "deal-refused";
    /** Letters of a line that fit between the edges of a small screen without a panel. */
    public static final int LINE = 54;

    /** The plate on the left. */
    public record Toast(String title, List<String> lines) {
    }

    /**
     * @param until   percent of the body up to which he can still do it
     * @param disdain percent from which on he despises the player
     */
    public record Purge(boolean enabled, int price, int until, int disdain) {
    }

    /**
     * @param chance        percent, after every answer in a conversation with her; 0: never
     * @param pauseMinutes  between two messages for the same player
     * @param murmurSeconds between two things she says to herself, about; 0: she is silent
     * @param musicSeconds  until the box begins to play by itself, about; 0: it does not
     * @param messages      every one is a list of {@code Who | what}; without {@code |} she says it herself
     * @param lingering     to somebody who stands beside her for long
     */
    public record Radio(int chance, int pauseMinutes, int murmurSeconds, int musicSeconds, List<List<String>> messages, List<String> murmurs, List<String> lingering,
                        Map<String, SoundSpec> sounds) {
    }

    /**
     * An implant is taken out.
     *
     * @param price in the money of the bank
     * @param finds  what he takes instead of it
     * @param notice percent: how often the mechanic sees the cut when he has to put in a new one
     */
    public record Removal(boolean enabled, int price, List<Find> finds, int notice, Map<String, SoundSpec> sounds) {
    }

    /** @param name as he calls it */
    public record Find(Material item, int amount, String name) {

        /** With the amount, if it is more than one. */
        public String label() {
            return amount == 1 ? name : name + " – " + amount;
        }
    }

    /** What the mechanic sells to those whom he cannot help any more. */
    public record Tincture(boolean enabled, int price) {
    }

    /** Sounds of a conversation: letters appear, another answer is chosen, it is taken. */
    public record Clicks(@Nullable SoundSpec voice, @Nullable SoundSpec select, @Nullable SoundSpec confirm) {

        private static Clicks read(ConfigReader reader, String path) {
            return new Clicks(reader.sound(path + ".voice"), reader.sound(path + ".select"), reader.sound(path + ".confirm"));
        }
    }

    /** Texts of the catalogue. Placeholders: {@code <price>} in the balance, {@code <level>} in {@code later}. */
    public record Brochure(String title, String firmware, String designs, String balance, String buy, String wear, String owned,
                           String worn, String installed, String later, String hint) {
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
        String catalog = base + ".catalog";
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
                new Purge(reader.config().getBoolean(base + ".purge.enabled", true),
                        reader.intIn(base + ".purge.price", 8, 0, 1_000_000),
                        reader.intIn(base + ".purge.until-percent", 30, 0, 100),
                        reader.intIn(base + ".purge.disdain-from-percent", 40, 0, 101)),
                new Brochure(reader.string(catalog + ".title", ""), reader.string(catalog + ".firmware", ""),
                        reader.string(catalog + ".designs", ""), reader.string(catalog + ".balance", ""),
                        reader.string(catalog + ".buy", ""), reader.string(catalog + ".wear", ""),
                        reader.string(catalog + ".owned", ""), reader.string(catalog + ".worn", ""),
                        reader.string(catalog + ".installed", ""), reader.string(catalog + ".later", ""),
                        reader.string(catalog + ".hint", "")),
                reader.intIn(base + ".letters-per-second", 32, 5, 200),
                reader.config().getBoolean(base + ".camera-moves", true),
                reader.config().getBoolean(base + ".player-speaks", false),
                reader.string(base + ".hint", ""),
                Map.copyOf(options), Map.copyOf(speech),
                Map.copyOf(toasts),
                reader.intIn(base + ".toast-seconds", 9, 2, 60),
                Clicks.read(reader, base + ".sounds"), Clicks.read(reader, base + ".sounds.oculus"),
                reader.sound(base + ".sounds.work"),
                reader.sound(base + ".sounds.installed"),
                reader.sound(base + ".sounds.plate"),
                reader.sound(base + ".sounds.paper"),
                reader.sound(base + ".sounds.grim"), reader.sound(base + ".sounds.cloak"), sounds(reader, base + ".sounds.merchant.", MERCHANT), sounds(reader, base + ".sounds.stump.", STUMP),
                new Anger(reader.config().getBoolean(base + ".anger.enabled", true),
                        reader.intIn(base + ".anger.endures", 2, 0, 100),
                        reader.intIn(base + ".anger.calm-seconds", 30, 1, 3600),
                        reader.doubleIn(base + ".anger.damage", 5, 0, 1000),
                        reader.doubleIn(base + ".anger.push", 1.1, 0, 4)),
                lists(reader.config().getList(base + ".thoughts"), THOUGHTS),
                new Tincture(reader.config().getBoolean(base + ".tincture.enabled", true), reader.intIn(base + ".tincture.price", 12, 0, 1_000_000)),
                new Radio(reader.intIn(base + ".amelie.radio-chance", 10, 0, 100), reader.intIn(base + ".amelie.radio-pause-minutes", 4, 0, 1440),
                        reader.intIn(base + ".amelie.murmur-seconds", 70, 0, 3600), reader.intIn(base + ".amelie.music-seconds", 50, 0, 3600),
                        lists(reader.config().getList(base + ".amelie.messages"), MESSAGE),
                        List.copyOf(reader.config().getStringList(base + ".amelie.murmurs")),
                        List.copyOf(reader.config().getStringList(base + ".amelie.lingering")),
                        sounds(reader, base + ".sounds.radio.", RADIO)),
                new Removal(reader.config().getBoolean(base + ".removal.enabled", true), reader.intIn(base + ".removal.price", 24, 0, 1_000_000),
                        finds(reader.config().getMapList(base + ".removal.finds")),
                        reader.intIn(base + ".removal.notice-percent", 75, 0, 100), sounds(reader, base + ".sounds.removal.", REMOVAL)));
    }

    /** What is no item is left out. */
    private static List<Find> finds(List<Map<?, ?>> written) {
        List<Find> finds = new ArrayList<>();
        for (Map<?, ?> each : written) {
            Material item = Material.matchMaterial(String.valueOf(each.get("item")));
            if (item != null && !item.isAir()) {
                int amount = each.get("amount") instanceof Number number ? Math.clamp(number.intValue(), 1, 64) : 1;
                finds.add(new Find(item, amount, each.get("name") == null ? item.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ') : String.valueOf(each.get("name"))));
            }
        }
        return List.copyOf(finds);
    }

    private static Map<String, SoundSpec> sounds(ConfigReader reader, String path, List<String> ids) {
        Map<String, SoundSpec> sounds = new LinkedHashMap<>();
        for (String id : ids) {
            SoundSpec sound = reader.sound(path + id);
            if (sound != null) {
                sounds.put(id, sound);
            }
        }
        return sounds;
    }

    /** Lists of texts that belong together; a single text is a list of one. */
    private static List<List<String>> lists(@Nullable List<?> written, int most) {
        List<List<String>> all = new ArrayList<>();
        for (Object each : written == null ? List.of() : written) {
            List<String> some = (each instanceof List<?> list ? list : List.of(String.valueOf(each))).stream()
                    .map(String::valueOf).filter(text -> !text.isBlank()).limit(most).toList();
            if (!some.isEmpty()) {
                all.add(some);
            }
        }
        return List.copyOf(all);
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
