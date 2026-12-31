package derti.oculus.storage;

import derti.oculus.applications.mycelium.Infection;
import derti.oculus.config.ThemeSpec;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.bukkit.configuration.ConfigurationSection;
import org.jspecify.annotations.Nullable;

/**
 * A player's firmware, interface choices and reading progress. Main thread only; change it
 * through {@link PlayerStorage#updateProfile} so the change gets saved.
 */
public final class PlayerProfile {

    private int firmware = 1;
    private @Nullable String theme;
    /** Ids of the themes that were bought. */
    private final Set<String> designs = new TreeSet<>();
    private boolean bootOff;
    private boolean lumyOff;
    private boolean glitchesOff;
    private long lastSeen;
    private final Set<Integer> readNotes = new TreeSet<>();
    private long infectedAt;
    private long immuneUntil;
    private boolean mechanic;
    private boolean toolOwed;
    private @Nullable String motto;
    private final Set<String> hiddenRows = new TreeSet<>();
    private long npcSeenAt;
    private final Map<String, Integer> npcCounts = new TreeMap<>();
    private final Map<String, Long> npcMemory = new TreeMap<>();
    private Infection mycelium = Infection.NONE;

    public int firmware() {
        return firmware;
    }

    public void firmware(int level) {
        firmware = Math.max(1, level);
    }

    public @Nullable String theme() {
        return theme;
    }

    public void theme(@Nullable String id) {
        theme = id;
    }

    public Set<String> designs() {
        return designs;
    }

    /** Whether the player may use this theme: it is free, or they have paid for it. */
    public boolean owns(ThemeSpec design) {
        return design.price() == 0 || designs.contains(design.id());
    }

    public boolean bootOff() {
        return bootOff;
    }

    public void bootOff(boolean off) {
        bootOff = off;
    }

    public boolean lumyOff() {
        return lumyOff;
    }

    public void lumyOff(boolean off) {
        lumyOff = off;
    }

    public boolean glitchesOff() {
        return glitchesOff;
    }

    public void glitchesOff(boolean off) {
        glitchesOff = off;
    }

    /** Epoch milliseconds of the last join or quit, 0 when never seen. */
    public long lastSeen() {
        return lastSeen;
    }

    public void lastSeen(long time) {
        lastSeen = time;
    }

    public Set<Integer> readNotes() {
        return readNotes;
    }

    /** Epoch milliseconds when the implant caught the virus, 0 while healthy. */
    public long infectedAt() {
        return infectedAt;
    }

    public void infectedAt(long time) {
        infectedAt = time;
    }

    /** Epoch milliseconds until which food and fire cannot infect the implant again. */
    public long immuneUntil() {
        return immuneUntil;
    }

    public void immuneUntil(long time) {
        immuneUntil = time;
    }

    /** Whether an admin made this player a mechanic. */
    public boolean mechanic() {
        return mechanic;
    }

    public void mechanic(boolean value) {
        mechanic = value;
    }

    /** Whether the mechanic still has to get a tool: they were offline or had no room for it. */
    public boolean toolOwed() {
        return toolOwed;
    }

    public void toolOwed(boolean value) {
        toolOwed = value;
    }

    /** The player's own words in their dossier. */
    public @Nullable String motto() {
        return motto;
    }

    public void motto(@Nullable String text) {
        motto = text;
    }

    /** Rows of the dossier the player hides from others. */
    public Set<String> hiddenRows() {
        return hiddenRows;
    }

    /** When the player last talked to a mechanic of {@code /oculus npc}; 0 is never. */
    public long npcSeenAt() {
        return npcSeenAt;
    }

    public void npcSeenAt(long time) {
        npcSeenAt = time;
    }

    /** What he remembers: how many visits, cures and so on. */
    public int npcCount(String what) {
        return npcCounts.getOrDefault(what, 0);
    }

    public void npcCount(String what, int count) {
        npcCounts.put(what, count);
    }

    /** What NPCs with a dialogue of an admin know about the player, and since when. */
    public Map<String, Long> npcMemory() {
        return npcMemory;
    }

    /** What the blue mushroom has done to the player. */
    public Infection mycelium() {
        return mycelium;
    }

    public void mycelium(Infection infection) {
        mycelium = infection;
    }

    static PlayerProfile read(@Nullable ConfigurationSection section) {
        PlayerProfile profile = new PlayerProfile();
        if (section == null) {
            return profile;
        }
        profile.firmware(section.getInt("firmware", 1));
        profile.theme = section.getString("theme");
        profile.designs.addAll(section.getStringList("designs"));
        profile.bootOff = section.getBoolean("boot-off", false);
        profile.lumyOff = section.getBoolean("lumy-off", false);
        profile.glitchesOff = section.getBoolean("glitches-off", false);
        profile.lastSeen = section.getLong("last-seen", 0L);
        profile.readNotes.addAll(section.getIntegerList("read-notes"));
        profile.infectedAt = section.getLong("infected-at", 0L);
        profile.immuneUntil = section.getLong("immune-until", 0L);
        profile.mechanic = section.getBoolean("mechanic", false);
        profile.toolOwed = section.getBoolean("tool-owed", false);
        profile.motto = section.getString("motto");
        profile.hiddenRows.addAll(section.getStringList("hidden-rows"));
        profile.mycelium = Infection.read(section.getConfigurationSection("mycelium"));
        profile.npcSeenAt = section.getLong("npc.seen-at", 0L);
        ConfigurationSection counts = section.getConfigurationSection("npc.counts");
        if (counts != null) {
            counts.getKeys(false).forEach(what -> profile.npcCounts.put(what, counts.getInt(what)));
        }
        for (String known : section.getStringList("npc.memory")) { // a list: there may be dots in what they know
            int space = known.indexOf(' ');
            if (space > 0 && known.substring(0, space).chars().allMatch(Character::isDigit)) {
                profile.npcMemory.put(known.substring(space + 1), Long.parseLong(known.substring(0, space)));
            }
        }
        return profile;
    }

    /** Writes only what differs from a new profile. */
    void write(ConfigurationSection root, String path) {
        root.set(path + ".firmware", firmware == 1 ? null : firmware);
        root.set(path + ".theme", theme);
        root.set(path + ".designs", designs.isEmpty() ? null : List.copyOf(designs));
        root.set(path + ".boot-off", bootOff ? true : null);
        root.set(path + ".lumy-off", lumyOff ? true : null);
        root.set(path + ".glitches-off", glitchesOff ? true : null);
        root.set(path + ".last-seen", lastSeen == 0L ? null : lastSeen);
        root.set(path + ".read-notes", readNotes.isEmpty() ? null : List.copyOf(readNotes));
        root.set(path + ".infected-at", infectedAt == 0L ? null : infectedAt);
        root.set(path + ".immune-until", immuneUntil > System.currentTimeMillis() ? immuneUntil : null);
        root.set(path + ".mechanic", mechanic ? true : null);
        root.set(path + ".tool-owed", toolOwed ? true : null);
        root.set(path + ".motto", motto);
        root.set(path + ".hidden-rows", hiddenRows.isEmpty() ? null : List.copyOf(hiddenRows));
        mycelium.write(root, path + ".mycelium");
        root.set(path + ".npc.seen-at", npcSeenAt == 0L ? null : npcSeenAt);
        root.set(path + ".npc.memory", npcMemory.isEmpty() ? null
                : npcMemory.entrySet().stream().map(known -> known.getValue() + " " + known.getKey()).toList());
        npcCounts.forEach((what, count) -> root.set(path + ".npc.counts." + what, count));
    }
}
