package derti.oculus.config;

import derti.oculus.applications.bank.OldBankReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.jspecify.annotations.Nullable;

/**
 * The bank ({@code bank}).
 *
 * @param requireImplant whether {@code /bank} needs an implant like the rest of the interface
 * @param amounts        what the amount menus offer, up to seven
 * @param maxAmount      limit of an amount typed by hand
 * @param maxInvoices    open invoices one player may have sent
 * @param importFile     database of the previous bank, relative to the plugins folder; empty to skip
 */
public record BankSettings(
        boolean requireImplant,
        List<Integer> amounts,
        int maxAmount,
        int maxFine,
        int maxInvoices,
        int promptSeconds,
        String importFile,
        OldBankReader.Queries importQueries,
        @Nullable SoundSpec doneSound,
        @Nullable SoundSpec fineSound,
        Gui gui
) {

    /** Offered next to "another amount". */
    private static final int MAX_AMOUNTS = 7;

    /**
     * @param title    window title without the pack; {@code <caption>} is one of {@code captions}
     * @param office   the look of the bank for players without an implant
     * @param captions name of each screen, also written on the tab of the panel
     * @param icons    buttons and list entries by id
     * @param actions  what a click on an amount does, by the kind of operation
     * @param kinds    names of the operations in the history
     */
    public record Gui(String title, Map<String, String> captions, Map<String, IconSpec> icons,
                      Map<String, String> actions, Map<String, String> kinds, Palette account, Palette treasury,
                      Office office, String locked, String close) {

        public Gui {
            captions = Map.copyOf(captions);
            icons = Map.copyOf(icons);
            actions = Map.copyOf(actions);
            kinds = Map.copyOf(kinds);
        }

        public IconSpec icon(String id) {
            return Objects.requireNonNull(icons.get(id), () -> "bank.gui.icons." + id);
        }
    }

    /** An ordinary bank office instead of the terminal: no implant, no Oculus. */
    public record Office(String title, Palette account, Palette treasury) {
    }

    /** Text colors of the bank, instead of the player's theme. */
    public record Palette(TextColor primary, TextColor secondary, TextColor muted) {

        static Palette parse(ConfigReader reader, String path) {
            return new Palette(reader.color(path + ".primary", TextColor.color(0xF2C691)),
                    reader.color(path + ".secondary", TextColor.color(0xCFA078)),
                    reader.color(path + ".muted", TextColor.color(0x9A6B4C)));
        }
    }

    public BankSettings {
        amounts = List.copyOf(amounts);
    }

    static BankSettings parse(ConfigReader reader) {
        ConfigurationSection config = reader.config();
        List<Integer> amounts = config.getIntegerList("bank.amounts").stream()
                .filter(amount -> amount > 0).distinct().limit(MAX_AMOUNTS).toList();
        if (amounts.isEmpty()) {
            reader.warn("bank.amounts", "no usable amounts, using 1..64");
            amounts = List.of(1, 2, 4, 8, 16, 32, 64);
        }
        Map<String, IconSpec> icons = new HashMap<>();
        for (String id : reader.keys("bank.gui.icons", true)) {
            icons.put(id, reader.requireIcon("bank.gui.icons." + id, Material.PAPER));
        }
        return new BankSettings(
                config.getBoolean("bank.require-implant", false),
                amounts,
                reader.intIn("bank.max-amount", 100_000, 1, 100_000_000),
                reader.intIn("bank.max-fine", 10_000, 1, 100_000_000),
                reader.intIn("bank.max-invoices", 5, 0, 100),
                reader.intIn("bank.answer-seconds", 30, 5, 600),
                reader.string("bank.import.file", "").trim(),
                new OldBankReader.Queries(reader.string("bank.import.accounts-query", "").trim(),
                        reader.string("bank.import.fines-query", "").trim(),
                        reader.string("bank.import.treasury-query", "").trim()),
                reader.sound("bank.sounds.done"),
                reader.sound("bank.sounds.fine"),
                new Gui(reader.string("bank.gui.title", "<caption>"),
                        texts(reader, "bank.gui.captions"), icons,
                        texts(reader, "bank.gui.actions"), texts(reader, "bank.gui.history"),
                        Palette.parse(reader, "bank.gui.colors.account"), Palette.parse(reader, "bank.gui.colors.treasury"),
                        new Office(reader.string("bank.gui.office.title", "<caption>"),
                                Palette.parse(reader, "bank.gui.office.colors.account"),
                                Palette.parse(reader, "bank.gui.office.colors.treasury")),
                        reader.string("bank.gui.locked", ""), reader.string("bank.gui.close", "")));
    }

    private static Map<String, String> texts(ConfigReader reader, String path) {
        Map<String, String> texts = new HashMap<>();
        for (String key : reader.keys(path, true)) {
            texts.put(key, reader.string(path + "." + key, key));
        }
        return texts;
    }
}
