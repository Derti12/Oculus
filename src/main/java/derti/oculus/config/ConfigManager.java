package derti.oculus.config;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Owns config.yml. Values missing from the server's copy are taken from the config bundled in
 * the jar, so updates that add new keys keep working without the admin editing the file. The
 * file itself is never changed.
 */
public final class ConfigManager {

    /** Lists the admin composes: when the file has its own, bundled entries are not mixed in. */
    private static final List<String> COLLECTIONS = List.of("gui.decor", "lumy.reactions", "notes.categories",
            "locator-bar.colors", "themes.list", "core.firmware.levels");

    /** Tiles of config-version 1 and where the wires of the current main screen lead. */
    private static final Map<String, List<Integer>> MOVED_TILES = Map.of(
            "bank", List.of(20, 20), "notes", List.of(22, 22), "map", List.of(32, 24),
            "contracts", List.of(28, 38), "radar", List.of(30, 40), "core", List.of(34, 42));

    /**
     * A bundled value that is different now. A file from before {@code version} that still has the old
     * one gets the new one; whatever the admin changed stays.
     */
    private record Replaced(int version, String path, Object old) {
    }

    private static final List<Replaced> REPLACED = List.of(
            new Replaced(4, "bank.gui.icons.fine-player.item-model", "oculus:bank/fine"),
            new Replaced(4, "bank.gui.icons.empty.item-model", "oculus:gui/empty"),
            // Notes are called by their titles, not by numbers.
            new Replaced(5, "notes.gui.view-title",
                    "<dark_gray>▍</dark_gray><gray>ECHO</gray> <dark_gray>⁄⁄ запись #<id></dark_gray>"),
            new Replaced(5, "messages.notes-not-found",
                    "<prefix><gray>Запись</gray> <white>#<id></white> <gray>не найдена.</gray>"),
            new Replaced(5, "messages.notes-list-entry", "<dark_gray> #<id></dark_gray> <category> <white><title></white>"
                    + " <dark_gray><date></dark_gray><scheduled> <show> <edit> <delete>"),
            new Replaced(5, "messages.notes-delete-confirm", "<prefix><gray>Удалить запись</gray> <white>#<id> «<title>»</white>"
                    + "<gray>? Это необратимо.</gray> <confirm>"),
            new Replaced(5, "messages.notes-deleted",
                    "<prefix><gray>Запись</gray> <white>#<id> «<title>»</white> <gray>удалена.</gray>"),
            new Replaced(5, "messages.notes-draft-existing", "редактирование #<id>"),
            new Replaced(5, "core.firmware.levels.v2.features",
                    List.of("<gray>• тема «Индиго» в синем корпусе</gray>", "<gray>• помех меньше</gray>")),
            new Replaced(5, "core.firmware.levels.v3.features",
                    List.of("<gray>• тема «Закат» в медном корпусе</gray>", "<gray>• помех ещё меньше</gray>")),
            new Replaced(5, "core.firmware.levels.v4.features",
                    List.of("<gray>• тема «Сингулярность» в лиловом корпусе</gray>", "<gray>• помех почти нет</gray>")),
            new Replaced(5, "messages.notes-saved", "<prefix><white>Запись #<id> «<title>» сохранена.</white>"),
            // Firmware is sold for ares, from a catalogue.
            new Replaced(6, "core.gui.upgrade.action", "<gray>Shift + клик — установить</gray>"),
            new Replaced(6, "npc.options.upgrade", "Обнови прошивку"),
            new Replaced(6, "npc.speech.upgrade-offer",
                    List.of("Есть прошивка посвежее: <firmware>.", "Материалы твои, работа моя. Список сейчас покажу.")),
            new Replaced(6, "npc.speech.upgrade-poor", List.of("Не всё собрано. Приходи, когда будет полный набор.")),
            // An implant is torn out with its wires, not cut out.
            new Replaced(7, "npc.sounds.removal.grip.key", "minecraft:block.iron_trapdoor.close"),
            new Replaced(7, "npc.sounds.removal.tug.key", "minecraft:block.copper.break"),
            new Replaced(7, "npc.sounds.removal.tear.key", "minecraft:item.trident.return"),
            new Replaced(7, "npc.sounds.removal.tear.pitch", 1.5),
            // The mechanic has a name, and is angrier about what the Broker does.
            new Replaced(7, "npc.speech.who", List.of("Я помощник из компании «Спарк Индастрис».",
                    "Звучит громко, а на деле я просто механик.")),
            new Replaced(7, "npc.speech.harm", List.of("Вредны? Да кто тебе такое сказал? Чистые выдумки!",
                    "Никакого вреда, одни плюсы: больше видишь, больше знаешь.",
                    "Ещё никто не жаловался. Честное слово механика.")),
            new Replaced(7, "npc.speech.harm-3", List.of("Тише ты! Тут даже у стен есть уши. И импланты.",
                    "Была первая партия. Маленькая. Её отозвали, и всё.",
                    "Почему отозвали? Я… не помню. Давай о другом.")),
            new Replaced(7, "npc.speech.harm-4", List.of("Ладно. Только между нами, <player>.",
                    "Те, из первой партии, слышали голос. Все один и тот же.",
                    "В «Спарк Индастрис» сказали: помехи. И закрыли этаж.",
                    "А я тот этаж чинил. Там не было ничего, что могло говорить.")),
            new Replaced(7, "npc.speech.harm-5", List.of("Я ничего не говорил, а ты ничего не слышал. Ясно?",
                    "Импланты полностью безопасны. Так написано в инструкции.")),
            new Replaced(7, "npc.speech.who-scorn", List.of("Механик. Я работаю с людьми. С грибами не работаю.",
                    "Для тебя делаю исключение. Пока платишь.")),
            new Replaced(7, "npc.speech.greeting-removed", List.of("<player>... [pause:12]А имплант где? Так. Знаю я одного такого, в капюшоне.",
                    "Вижу, снял. [pause:10]Голова твоя. Передумаешь – инструмент у меня.")),
            new Replaced(7, "npc.speech.scarred", List.of("[peer]Стой. [pause:16]А это что за шов?",
                    "[crossed]Резали. Тянули щипцами. [pause:12]Я над этой работой полночи сидел!",
                    "[refuse]Знаю я, чьи это руки. [pause:10]Он только вынимать и умеет.")),
            new Replaced(7, "npc.speech.install-angry", List.of("Стой смирно. [pause:10]И не ной. К нему же ты ходил без нытья.",
                    "По живому шву ставлю. [pause:10]Позорище…")),
            new Replaced(7, "npc.speech.installed-angry", List.of("[point]Готово. [pause:12]Увижу там ещё один надрез – будешь ходить с отвёрткой в голове.")),
            // He scolds instead of giving a lecture; and the window of the Broker is made of wool.
            new Replaced(8, "npc.sounds.cloak.key", "minecraft:item.armor.equip_leather"),
            new Replaced(8, "npc.speech.greeting-removed", List.of("<player>... [pause:12]Где имплант? Только не говори, что его вырвал этот, в капюшоне.",
                    "Вырвали, значит. [pause:10]И ты на ногах. Это везение, а не его мастерство.")),
            new Replaced(8, "npc.speech.scarred", List.of("[peer]Стой. [pause:16]Это что у тебя на виске?",
                    "[crossed]Его вырвали. Рукой. С проводами! [pause:12]Ты понимаешь, чем это кончается?",
                    "[point]Они идут к глазам и глубже. Чуть левее – и ты не видишь. Чуть глубже – не просыпаешься.",
                    "[refuse]Я отключаю их по одному, целый час. А он дёргает, как гвоздь из доски!")),
            new Replaced(8, "npc.speech.install-angry", List.of("Стой и молчи. [pause:10]Мне за ним ещё рваные концы искать.",
                    "Больно? [pause:10]Это его работа болит, не моя.")),
            new Replaced(8, "npc.speech.installed-angry", List.of("[point]Стоит. [pause:12]Второй раз это место может не зажить. Я не пугаю, я считаю.",
                    "[crossed]И к нему больше ни ногой. [pause:10]В другой раз тебя оттуда принесут.")),
            // An answer that was chosen stays to be seen for a moment and is not repeated with a line of its own.
            new Replaced(9, "npc.player-speaks", true));

    /** Themes that a file from before config-version 6 cannot know: the mechanic sells them. */
    private static final List<String> DESIGNS = List.of("plush", "mimimi", "stationery");

    /** For a short time all windows had big tiles; the slots of those files fit no picture any more. */
    private static final int BIG_TILES = 3;

    /** Everything that says where a button is. */
    private static final Pattern PLACES = Pattern.compile(".*(\\.slot|\\.tab-slot|-slots|\\.pattern)");

    private final JavaPlugin plugin;
    private volatile OculusSettings settings;
    private int version;
    private int warnings;

    public ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * (Re)loads config.yml from disk.
     *
     * @return number of warnings produced while validating the file
     */
    public int load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        version = plugin.getConfig().getInt("config-version", 1);
        fillMissing(plugin.getConfig());
        if (upgrade(plugin.getConfig())) {
            plugin.getLogger().info("config.yml was written for the windows with big tiles, which are gone: slots and patterns of"
                    + " the menus are taken from the current layout. To arrange them yourself, set config-version: 4");
        }
        SettingsParser parser = new SettingsParser(plugin.getConfig(), plugin.getLogger());
        settings = parser.parse();
        warnings = parser.warnings();
        return warnings;
    }

    /** {@code config-version} of the file on the server; an older one is brought up to date in memory. */
    public int version() {
        return version;
    }

    /** Warnings of the last {@link #load}. */
    public int warnings() {
        return warnings;
    }

    /**
     * Copies missing values from the bundled defaults, in memory only. Bukkit's own fallback is
     * not enough: it is skipped by every getter that is given an explicit fallback value.
     */
    static void fillMissing(FileConfiguration config) {
        Configuration bundled = config.getDefaults();
        if (bundled == null) {
            return;
        }
        List<String> own = COLLECTIONS.stream()
                .filter(path -> config.get(path, null) instanceof ConfigurationSection section
                        && !section.getKeys(false).isEmpty())
                .map(path -> path + ".")
                .toList();
        for (String path : bundled.getKeys(true)) {
            if (!bundled.isConfigurationSection(path) && !config.contains(path, true)
                    && own.stream().noneMatch(path::startsWith)) {
                config.set(path, bundled.get(path));
            }
        }
    }

    /**
     * Brings an older file to the current layout, in memory only. The slots of the menus must match
     * the pictures of the pack, so a file written for the big tiles gets them from the bundled config.
     *
     * @return whether slots were replaced
     */
    static boolean upgrade(FileConfiguration config) {
        int version = config.getInt("config-version", 1);
        if (version < 2 && MOVED_TILES.entrySet().stream()
                .allMatch(tile -> config.getInt("apps." + tile.getKey() + ".slot") == tile.getValue().getFirst()
                        || config.getInt("apps." + tile.getKey() + ".slot") == tile.getValue().getLast())) {
            MOVED_TILES.forEach((id, slots) -> config.set("apps." + id + ".slot", slots.getLast()));
        }
        Configuration bundled = config.getDefaults();
        if (bundled == null) {
            return false;
        }
        for (Replaced value : REPLACED) {
            if (version < value.version() && value.old().equals(config.get(value.path()))) {
                config.set(value.path(), bundled.get(value.path()));
            }
        }
        for (String id : version < 6 ? DESIGNS : List.<String>of()) {
            ConfigurationSection design = bundled.getConfigurationSection("themes.list." + id);
            if (design != null && !config.contains("themes.list." + id, true)) {
                design.getKeys(false).forEach(key -> config.set("themes.list." + id + "." + key, design.get(key)));
            }
        }
        if (version != BIG_TILES) {
            return false;
        }
        boolean changed = false;
        for (String path : bundled.getKeys(true)) {
            if (PLACES.matcher(path).matches() && !path.startsWith("apps.") && config.contains(path, true)
                    && !Objects.equals(config.get(path), bundled.get(path))) {
                config.set(path, bundled.get(path));
                changed = true;
            }
        }
        return changed;
    }

    public OculusSettings settings() {
        return settings;
    }
}
