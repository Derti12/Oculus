package derti.oculus.config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.Material;
import org.jspecify.annotations.Nullable;

/**
 * The hologram with a player's dossier ({@code dossier}).
 *
 * @param requireImplant only a player with a working implant can read others
 * @param closeDistance  the hologram closes when the two players are further apart, in blocks
 * @param size           multiplies the size of the hologram
 * @param title          first line for players without the pack; with it the title is drawn
 * @param rows           lines of the dossier, at most {@link #MAX_ROWS}
 * @param transfer       whether the hologram has a button that sends money
 * @param transferLabel  the button for players without the pack; with it the button is drawn
 * @param inventory      whether guards have a button that shows the inventory of the target
 * @param inventoryLabel the button for players without the pack
 * @param lumi           what Lumi says about somebody, by occasion; empty when she is silent
 * @param journalSize    how many readers a player's journal remembers, 0 when there is no journal
 */
public record DossierSettings(boolean enabled, boolean requireImplant, double closeDistance, double size,
                              @Nullable SoundSpec open, @Nullable SoundSpec row, @Nullable SoundSpec close,
                              String title, List<Row> rows, States states, Roles roles, Age age,
                              Privacy privacy, Motto motto, boolean transfer, String transferLabel,
                              boolean inventory, String inventoryLabel, String inventoryTitle, String inventoryHint,
                              Map<String, List<String>> lumi, int journalSize, Gui gui) {

    /** The drawn panel has room for this many. */
    public static final int MAX_ROWS = 6;
    /** Letters of a label that fit before the value. */
    public static final int LABEL_LENGTH = 8;
    /** Letters in one of the two lines on Lumi's plate. */
    public static final int LUMI_LINE = 24;
    /** The occasions Lumi has phrases for. */
    public static final List<String> LUMI_OCCASIONS = List.of("common", "infected", "starting", "mechanic", "pioneer",
            "veteran", "fresh", "secret", "self");

    /** Placeholders of the rows; the first of them that a value has names the row. */
    private static final List<String> TAGS = List.of("state", "serial", "age", "date", "firmware", "level", "place",
            "total", "role", "player");

    /** @param id under which a player's choice to hide the row is remembered */
    public record Row(String id, String label, String value) {

        Row(String label, String value) {
            this(TAGS.stream().filter(tag -> value.contains("<" + tag + ">")).findFirst()
                    .orElse(label.toLowerCase(Locale.ROOT)), label, value);
        }

        /** Whether the row is called so or has this placeholder. */
        private boolean has(String name) {
            return id.equals(name) || value.contains("<" + name + ">");
        }
    }

    public record States(String active, String starting, String infected) {
    }

    public record Roles(String mechanic, String user) {
    }

    /**
     * What players may hide from others.
     *
     * @param hidden      shown instead of a hidden value
     * @param alwaysShown rows that cannot be hidden, by id or by any of their placeholders
     */
    public record Privacy(boolean enabled, String hidden, Set<String> alwaysShown) {

        public boolean canHide(Row row) {
            return enabled && alwaysShown.stream().noneMatch(row::has);
        }
    }

    /** The player's own words above the dossier. */
    public record Motto(boolean enabled, int length, List<String> blocked) {

        /** @return whether the text contains something from {@code blocked} */
        public boolean refuses(String text) {
            String lower = text.toLowerCase(Locale.ROOT);
            return blocked.stream().anyMatch(word -> !word.isBlank() && lower.contains(word.toLowerCase(Locale.ROOT)));
        }
    }

    /** The two screens a player opens from CORE. */
    public record Gui(String title, List<Integer> rowSlots, IconSpec shown, IconSpec hidden, IconSpec locked,
                      ButtonSpec motto, String mottoNone, ButtonSpec preview,
                      String journalTitle, List<Integer> journalSlots, IconSpec reader, ButtonSpec empty) {
    }

    /** Words for the time since the implant was installed. */
    public record Age(String days, String hours, String minutes, String now, String unknown) {

        /** The two largest units, e.g. "3 дн 4 ч". */
        public String format(long installedAt, long time) {
            if (installedAt <= 0) {
                return unknown;
            }
            long minute = Math.max(0, time - installedAt) / 60_000L;
            if (minute < 1) {
                return now;
            }
            long hour = minute / 60;
            long day = hour / 24;
            if (day > 0) {
                return day + " " + days + (day < 100 && hour % 24 > 0 ? " " + hour % 24 + " " + hours : "");
            }
            return hour > 0 ? hour + " " + hours + (minute % 60 > 0 ? " " + minute % 60 + " " + minutes : "")
                    : minute + " " + minutes;
        }
    }

    /** Rows that others do not see, out of those the player wants to hide. */
    public Set<String> hidden(Set<String> chosen) {
        return rows.stream().filter(row -> chosen.contains(row.id()) && privacy.canHide(row))
                .map(Row::id).collect(Collectors.toSet());
    }

    /** Whether this placeholder is in a hidden row; then nothing else may give it away. */
    public boolean hides(Set<String> hidden, String tag) {
        return rows.stream().anyMatch(row -> hidden.contains(row.id()) && row.has(tag));
    }

    static DossierSettings parse(ConfigReader reader) {
        String base = "dossier";
        List<Row> rows = new ArrayList<>();
        for (Map<?, ?> row : reader.config().getMapList(base + ".rows")) {
            if (!(row.get("label") instanceof String label) || !(row.get("value") instanceof String value)) {
                reader.warn(base + ".rows", "every line needs a label and a value, line " + (rows.size() + 1) + " skipped");
            } else if (rows.size() == MAX_ROWS) {
                reader.warn(base + ".rows", "only " + MAX_ROWS + " lines fit, '" + label + "' skipped");
            } else {
                rows.add(new Row(label, value));
            }
        }
        Map<String, List<String>> lumi = new HashMap<>();
        if (reader.config().getBoolean(base + ".lumi.enabled", true)) {
            for (String occasion : LUMI_OCCASIONS) {
                lumi.put(occasion, List.copyOf(reader.config().getStringList(base + ".lumi.phrases." + occasion)));
            }
        }
        return new DossierSettings(
                reader.config().getBoolean(base + ".enabled", true),
                reader.config().getBoolean(base + ".require-implant", true),
                reader.doubleIn(base + ".close-distance", 7.0, 4.0, 32.0),
                reader.doubleIn(base + ".size", 1.0, 0.5, 2.0),
                reader.sound(base + ".sounds.open"),
                reader.sound(base + ".sounds.row"),
                reader.sound(base + ".sounds.close"),
                reader.string(base + ".title", ""),
                List.copyOf(rows),
                new States(reader.string(base + ".states.active", ""), reader.string(base + ".states.starting", ""),
                        reader.string(base + ".states.infected", "")),
                new Roles(reader.string(base + ".roles.mechanic", ""), reader.string(base + ".roles.user", "")),
                new Age(reader.string(base + ".age.days", "d"), reader.string(base + ".age.hours", "h"),
                        reader.string(base + ".age.minutes", "min"), reader.string(base + ".age.now", "0"),
                        reader.string(base + ".age.unknown", "?")),
                new Privacy(reader.config().getBoolean(base + ".privacy.enabled", true),
                        reader.string(base + ".privacy.hidden", "?"),
                        Set.copyOf(reader.config().getStringList(base + ".privacy.always-shown"))),
                new Motto(reader.config().getBoolean(base + ".motto.enabled", true),
                        reader.intIn(base + ".motto.max-length", 32, 1, 48),
                        List.copyOf(reader.config().getStringList(base + ".motto.blocked-words"))),
                reader.config().getBoolean(base + ".transfer.enabled", true),
                reader.string(base + ".transfer.label", ""),
                reader.config().getBoolean(base + ".inventory.enabled", true),
                reader.string(base + ".inventory.label", ""),
                reader.string(base + ".inventory.title", ""),
                reader.string(base + ".inventory.hint", ""),
                Map.copyOf(lumi),
                reader.config().getBoolean(base + ".journal.enabled", true)
                        ? reader.intIn(base + ".journal.size", 42, 1, 210) : 0,
                parseGui(reader, base + ".gui"));
    }

    private static Gui parseGui(ConfigReader reader, String base) {
        int size = FrameSettings.ROWS * ConfigReader.COLUMNS;
        return new Gui(
                reader.string(base + ".title", "DOSSIER"),
                reader.slots(base + ".row-slots", size),
                reader.requireIcon(base + ".shown", Material.LIME_DYE),
                reader.requireIcon(base + ".hidden", Material.GRAY_DYE),
                reader.requireIcon(base + ".locked", Material.LIME_DYE),
                reader.button(base + ".motto", 3, size),
                reader.string(base + ".motto-none", ""),
                reader.button(base + ".preview", 5, size),
                reader.string(base + ".journal.title", "JOURNAL"),
                reader.slots(base + ".journal.entry-slots", size),
                reader.requireIcon(base + ".journal.reader", Material.PLAYER_HEAD),
                reader.button(base + ".journal.empty", 31, size));
    }
}
