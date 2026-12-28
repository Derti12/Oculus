package derti.oculus.config;

import java.util.List;
import org.bukkit.Material;

/** Player contracts ({@code contracts}). */
public record ContractsSettings(
        int maxOwn,
        int maxTaken,
        int maxAmount,
        double deliverRadius,
        long expireMillis,
        long deadlineMillis,
        String title,
        List<Integer> entrySlots,
        String entryName,
        List<String> entryLore,
        String actionAccept,
        String actionTaken,
        String actionOwnOpen,
        String actionOwnTaken,
        ButtonSpec tabOpen,
        ButtonSpec tabMine,
        ButtonSpec mail,
        ButtonSpec create,
        ButtonSpec empty,
        Board board
) {

    /**
     * Holograms of the contract board.
     *
     * @param range       how near a player must be to see it, in blocks
     * @param size        multiplies the size of the card
     * @param gap         between the block and the card, in blocks
     * @param theme       whose colors the card has
     * @param title       first line for players without the pack, like {@code plainReward}
     */
    public record Board(boolean enabled, int rotateSeconds, int range, double size, double gap, String theme,
                        String need, String reward, String footer, String empty, String title, String plainReward) {

        private static Board parse(ConfigReader reader, String base) {
            return new Board(
                    reader.config().getBoolean(base + ".enabled", true),
                    reader.intIn(base + ".rotate-seconds", 6, 1, 600),
                    reader.intIn(base + ".range", 24, 4, 64),
                    reader.doubleIn(base + ".size", 1.0, 0.5, 4.0),
                    reader.doubleIn(base + ".gap", 0.3, 0.0, 10.0),
                    reader.string(base + ".theme", ""),
                    reader.string(base + ".need", "<item>"),
                    reader.string(base + ".reward", "<reward>"),
                    reader.string(base + ".footer", ""),
                    reader.string(base + ".empty", ""),
                    reader.string(base + ".title", ""),
                    reader.string(base + ".plain-reward", "<reward>"));
        }
    }

    public ContractsSettings {
        entrySlots = List.copyOf(entrySlots);
        entryLore = List.copyOf(entryLore);
    }

    static ContractsSettings parse(ConfigReader reader) {
        String base = "contracts";
        String g = base + ".gui";
        int size = FrameSettings.ROWS * ConfigReader.COLUMNS;
        List<Integer> slots = reader.slots(g + ".entry-slots", size);
        if (slots.isEmpty()) {
            reader.warn(g + ".entry-slots", "no valid slots, using 19-25");
            slots = List.of(19, 20, 21, 22, 23, 24, 25);
        }
        return new ContractsSettings(
                reader.intIn(base + ".max-own", 3, 1, 50),
                reader.intIn(base + ".max-taken", 2, 1, 50),
                reader.intIn(base + ".max-amount", 1728, 1, 100_000),
                reader.doubleIn(base + ".deliver-radius", 6.0, 1.0, 64.0),
                reader.intIn(base + ".expire-days", 7, 1, 365) * 86_400_000L,
                reader.intIn(base + ".deadline-hours", 24, 1, 8760) * 3_600_000L,
                reader.string(g + ".title", "Contracts"),
                slots,
                reader.string(g + ".entry.name", "<item> x<amount>"),
                reader.config().getStringList(g + ".entry.lore"),
                reader.string(g + ".action.accept", ""),
                reader.string(g + ".action.taken", ""),
                reader.string(g + ".action.own-open", ""),
                reader.string(g + ".action.own-taken", ""),
                reader.button(g + ".tab-open", 3, size),
                reader.button(g + ".tab-mine", 5, size),
                reader.button(g + ".mail", 46, size),
                reader.button(g + ".create", 52, size),
                new ButtonSpec(reader.slot(g + ".empty.slot", 31, size),
                        reader.requireIcon(g + ".empty.icon", Material.GRAY_DYE)),
                Board.parse(reader, base + ".board"));
    }
}
