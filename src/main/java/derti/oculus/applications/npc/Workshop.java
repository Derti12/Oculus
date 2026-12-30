package derti.oculus.applications.npc;

import derti.oculus.api.ActionResult;
import derti.oculus.applications.bank.BankManager;
import derti.oculus.applications.core.FirmwareManager;
import derti.oculus.applications.virus.VirusManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.CoreSettings;
import derti.oculus.config.NpcSettings;
import derti.oculus.config.Text;
import derti.oculus.config.ThemeSpec;
import derti.oculus.implant.ImplantManager;
import derti.oculus.storage.PlayerProfile;
import derti.oculus.storage.PlayerStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;

/** What a mechanic can do with an implant and what he remembers of a player. All mechanics share one memory. */
public final class Workshop {

    /** Coming back sooner than this is still the same visit. */
    private static final long SAME_VISIT = 10 * 60_000L;
    private static final long DAY = 24 * 60 * 60_000L;
    private static final int LONG_AGO_DAYS = 7;

    private static final String VISITS = "visits";
    private static final String CURES = "cures";
    private static final String DOUBTS = "doubts";

    private final ConfigManager config;
    private final PlayerStorage storage;
    private final ImplantManager implants;
    private final VirusManager virus;
    private final FirmwareManager firmware;
    private final BankManager bank;
    /** Who carries it. */
    private final Predicate<UUID> mycelium;
    private final Memory memory;

    public Workshop(ConfigManager config, PlayerStorage storage, ImplantManager implants, VirusManager virus,
                    FirmwareManager firmware, BankManager bank, Predicate<UUID> mycelium) {
        this.config = config;
        this.storage = storage;
        this.implants = implants;
        this.virus = virus;
        this.firmware = firmware;
        this.bank = bank;
        this.mycelium = mycelium;
        memory = new Memory(storage, implants, bank);
    }

    /** That of the NPCs with a dialogue of an admin. */
    Memory memory() {
        return memory;
    }

    // ── what he offers ───────────────────────────────────────────

    /** Answers that make sense for this player now; at most five, the last one ends the conversation. */
    List<String> options(Player player) {
        UUID id = player.getUniqueId();
        List<String> options = new ArrayList<>(List.of("who", "harm"));
        if (!implants.hasImplant(id)) {
            options.add("install");
        } else if (!implants.isActivationPending(id)) {
            if (sick(id)) {
                if (settings().cure()) {
                    options.add("cure");
                }
            } else if (settings().upgrade() && config.settings().core().selfUpgrade() && firmware.level(id) < firmware.max()) {
                options.add("upgrade");
            }
        }
        options.add("bye");
        return options;
    }

    private boolean sick(UUID id) {
        return config.settings().virus().enabled() && virus.infected(id);
    }

    /** The colors the player has chosen for everything of Oculus. */
    ThemeSpec theme(Player player) {
        return config.settings().core().theme(storage.profile(player.getUniqueId()).theme());
    }

    boolean hasImplant(Player player) {
        return implants.hasImplant(player.getUniqueId());
    }

    /** Whether something in this body would kill an implant. */
    boolean overgrown(Player player) {
        return mycelium.test(player.getUniqueId());
    }

    boolean install(Player player) {
        return implants.install(player.getUniqueId());
    }

    /** Whether something that another plugin asks for can be done now; {@code SUCCESS} if so. */
    ActionResult check(Player player, String action) {
        UUID id = player.getUniqueId();
        boolean works = implants.hasImplant(id) && !implants.isActivationPending(id);
        return switch (action) {
            case Catalog.IMPLANT -> implants.hasImplant(id) ? ActionResult.CANCELLED : ActionResult.SUCCESS;
            case Catalog.CURE -> !settings().cure() ? ActionResult.FAILED
                    : !works || !sick(id) ? ActionResult.CANCELLED
                    : afford(player) == BankManager.Payment.OK ? ActionResult.SUCCESS : ActionResult.FAILED;
            case Catalog.UPGRADE -> !settings().upgrade() || !config.settings().core().selfUpgrade() || !works ? ActionResult.FAILED
                    : firmware.level(id) >= firmware.max() ? ActionResult.CANCELLED
                    : canUpgrade(player) ? ActionResult.SUCCESS : ActionResult.FAILED;
            default -> ActionResult.FAILED;
        };
    }

    /** Whether the player could pay for the cure now. */
    BankManager.Payment afford(Player player) {
        return bank.afford(player, settings().curePrice());
    }

    /** @return id of what he says about it; {@code cured} when the virus is gone and paid for */
    String cure(Player player) {
        if (!virus.infected(player.getUniqueId())) {
            return "healthy";
        }
        BankManager.Payment payment = bank.pay(player, settings().curePrice(), "mechanic", settings().name());
        if (payment != BankManager.Payment.OK) {
            return refusal(payment);
        }
        virus.cure(player.getUniqueId());
        count(player, CURES);
        return "cured";
    }

    static String refusal(BankManager.Payment payment) {
        return switch (payment) {
            case POOR -> "poor";
            case FINED -> "fined";
            default -> "no-bank";
        };
    }

    boolean canUpgrade(Player player) {
        return firmware.check(player) == FirmwareManager.Result.OK;
    }

    boolean upgrade(Player player) {
        return firmware.upgrade(player) == FirmwareManager.Result.OK;
    }

    /** Lines of the plate: what the next firmware costs and how much of it the player has. */
    List<String> price(Player player) {
        CoreSettings.Firmware next = next(player);
        List<String> lines = new ArrayList<>();
        if (next.xpLevels() > 0) {
            lines.add(settings().levelsName() + ": " + player.getLevel() + "/" + next.xpLevels());
        }
        next.items().forEach((material, amount) -> lines.add(settings().itemNames().getOrDefault(material.name(),
                material.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ')) + ": "
                + FirmwareManager.PlainItems.count(player, material) + "/" + amount));
        return lines;
    }

    private CoreSettings.Firmware next(Player player) {
        return config.settings().core().level(firmware.level(player.getUniqueId()) + 1);
    }

    String nextFirmware(Player player) {
        return plain(next(player).name());
    }

    String firmware(Player player) {
        return plain(config.settings().core().level(firmware.level(player.getUniqueId())).name());
    }

    private static String plain(String miniMessage) {
        return PlainTextComponentSerializer.plainText().serialize(Text.parse(miniMessage));
    }

    // ── memory ───────────────────────────────────────────────────

    /** @param id   of his first words
     * @param days since the last visit
     */
    record Greeting(String id, long days) {
    }

    /** Remembers the visit. */
    Greeting greet(Player player) {
        PlayerProfile profile = storage.profile(player.getUniqueId());
        long now = System.currentTimeMillis();
        long away = now - profile.npcSeenAt();
        int visits = profile.npcCount(VISITS);
        boolean same = visits > 0 && away < SAME_VISIT;
        storage.updateProfile(player.getUniqueId(), changed -> {
            changed.npcSeenAt(now);
            if (!same) {
                changed.npcCount(VISITS, visits + 1);
            }
        });
        UUID id = player.getUniqueId();
        long days = visits == 0 ? 0 : away / DAY;
        return new Greeting(greeting(implants.hasImplant(id), !implants.isActivationPending(id) && sick(id), same, visits, days,
                profile.npcCount(CURES) > 0 && ThreadLocalRandom.current().nextInt(3) == 0), days);
    }

    /** @param visits before this one */
    static String greeting(boolean implant, boolean sick, boolean same, int visits, long days, boolean patient) {
        if (implant && sick) {
            return "greeting-infected";
        }
        if (same) {
            return "greeting-back";
        }
        if (!implant) {
            return visits == 0 ? "greeting" : "greeting-undecided";
        }
        if (visits == 0) {
            return "greeting-known";
        }
        return days >= LONG_AGO_DAYS ? "greeting-long" : patient ? "greeting-patient" : "greeting-again";
    }

    /** How often the player has asked whether implants are harmful. */
    int doubts(Player player) {
        return storage.profile(player.getUniqueId()).npcCount(DOUBTS);
    }

    /** One more time. @return id of the answer: the longer they ask, the more he says */
    String doubt(Player player) {
        return harm(count(player, DOUBTS), settings());
    }

    static String harm(int asked, NpcSettings settings) {
        int stage = 1;
        while (stage < asked && settings.speech().containsKey("harm-" + (stage + 1))) {
            stage++;
        }
        return stage == 1 ? "harm" : "harm-" + stage;
    }

    private int count(Player player, String what) {
        int count = storage.profile(player.getUniqueId()).npcCount(what) + 1;
        storage.updateProfile(player.getUniqueId(), profile -> profile.npcCount(what, count));
        return count;
    }

    /** Puts what he knows into his words. @param firmware the one he talks about */
    String fill(String text, Player player, long days, String firmware) {
        PlayerProfile profile = storage.profile(player.getUniqueId());
        return text.replace("<player>", player.getName())
                .replace("<visits>", Integer.toString(profile.npcCount(VISITS)))
                .replace("<cures>", Integer.toString(profile.npcCount(CURES)))
                .replace("<days>", Long.toString(Math.max(1, days)))
                .replace("<integrity>", Integer.toString(virus.integrity(player.getUniqueId())))
                .replace("<price>", BankManager.format(settings().curePrice()))
                .replace("<firmware>", firmware);
    }

    private NpcSettings settings() {
        return config.settings().npc();
    }
}
