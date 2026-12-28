package derti.oculus.config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.jspecify.annotations.Nullable;

/**
 * Validating accessors over config.yml shared by all settings parsers. Invalid values never
 * abort loading: they are logged as warnings and replaced with safe fallbacks.
 */
public final class ConfigReader {

    public static final int COLUMNS = 9;

    private final FileConfiguration config;
    private final Logger logger;
    private int warnings;

    ConfigReader(FileConfiguration config, Logger logger) {
        this.config = config;
        this.logger = logger;
    }

    public FileConfiguration config() {
        return config;
    }

    public int warnings() {
        return warnings;
    }

    public void warn(String path, String message) {
        warnings++;
        logger.warning("[config] " + path + ": " + message);
    }

    public String string(String path, String fallback) {
        String value = config.getString(path);
        return value != null ? value : fallback;
    }

    /**
     * Child keys of a section. Bukkit only applies bundled defaults to single values, not to key
     * lists, so a config.yml written before the section existed would look empty here.
     *
     * @param merge also list bundled keys the server's file lacks (for sections that grow with
     *              updates); otherwise bundled keys are used only when the file has none
     */
    public Set<String> keys(String path, boolean merge) {
        Set<String> keys = new LinkedHashSet<>();
        if (config.get(path, null) instanceof ConfigurationSection own) {
            keys.addAll(own.getKeys(false));
        }
        if ((merge || keys.isEmpty()) && config.getDefaults() != null) {
            ConfigurationSection bundled = config.getDefaults().getConfigurationSection(path);
            if (bundled != null) {
                keys.addAll(bundled.getKeys(false));
            }
        }
        return keys;
    }

    public double doubleIn(String path, double fallback, double min, double max) {
        double value = config.getDouble(path, fallback);
        if (!(value >= min && value <= max)) {
            warn(path, "must be " + min + ".." + max + ", using " + fallback);
            return fallback;
        }
        return value;
    }

    public TextColor color(String path, TextColor fallback) {
        String value = string(path, "");
        TextColor color = TextColor.fromHexString(value);
        if (color == null) {
            warn(path, "'" + value + "' is not a #RRGGBB color");
            return fallback;
        }
        return color;
    }

    public Material material(String path, Material fallback) {
        String name = string(path, fallback.name());
        Material material = Material.matchMaterial(name);
        if (material == null || !material.isItem() || material.isAir()) {
            warn(path, "'" + name + "' is not an item, using " + fallback);
            return fallback;
        }
        return material;
    }

    /** A {@code slot} + {@code icon} section. */
    public ButtonSpec button(String path, int fallbackSlot, int size) {
        return new ButtonSpec(slot(path + ".slot", fallbackSlot, size), requireIcon(path + ".icon", Material.PAPER));
    }

    public int intIn(String path, int fallback, int min, int max) {
        int value = config.getInt(path, fallback);
        if (value < min || value > max) {
            warn(path, "must be " + min + ".." + max + ", using " + fallback);
            return fallback;
        }
        return value;
    }

    public int slot(String path, int fallback, int size) {
        int slot = config.getInt(path, fallback);
        if (slot < 0 || slot >= size) {
            warn(path, "slot " + slot + " is outside the menu (0.." + (size - 1) + "), using " + fallback);
            return fallback;
        }
        return slot;
    }

    /** Slots given as numbers or ranges, e.g. {@code [10, "19-25"]}. */
    public List<Integer> slots(String path, int size) {
        List<Integer> result = new ArrayList<>();
        for (Object entry : config.getList(path, List.of())) {
            String text = String.valueOf(entry).trim();
            try {
                int dash = text.indexOf('-');
                int from = Integer.parseInt(dash < 0 ? text : text.substring(0, dash).trim());
                int to = dash < 0 ? from : Integer.parseInt(text.substring(dash + 1).trim());
                for (int slot = from; slot <= to; slot++) {
                    if (slot >= 0 && slot < size && !result.contains(slot)) {
                        result.add(slot);
                    }
                }
            } catch (NumberFormatException e) {
                warn(path, "'" + text + "' is not a slot or slot range");
            }
        }
        return result;
    }

    /** Decorative grid: one character per slot, 9 per row. */
    public List<String> pattern(String path, int rows) {
        List<String> pattern = config.getStringList(path);
        for (int i = 0; i < pattern.size(); i++) {
            if (pattern.get(i).length() != COLUMNS) {
                warn(path + "[" + i + "]", "row must have exactly 9 characters; extra cells are ignored, missing cells stay empty");
            }
        }
        if (pattern.size() > rows) {
            warn(path, "has more than " + rows + " rows; extra rows are ignored");
        }
        return pattern;
    }

    public Map<Character, IconSpec> decor(String path) {
        Map<Character, IconSpec> decor = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection(path);
        if (section == null) {
            return decor;
        }
        for (String key : section.getKeys(false)) {
            if (key.length() != 1) {
                warn(path + "." + key, "decor keys must be a single character");
                continue;
            }
            IconSpec spec = icon(section.getConfigurationSection(key), path + "." + key);
            if (spec != null) {
                decor.put(key.charAt(0), spec);
            }
        }
        return decor;
    }

    /** An icon that must exist; a visible placeholder is used if the section is missing. */
    public IconSpec requireIcon(String path, Material fallbackMaterial) {
        IconSpec spec = icon(config.getConfigurationSection(path), path);
        if (spec != null) {
            return spec;
        }
        return new IconSpec(fallbackMaterial, "<gray>" + path, List.of(), null, List.of(), false, false);
    }

    public @Nullable IconSpec icon(@Nullable ConfigurationSection section, String path) {
        if (section == null) {
            warn(path, "icon section is missing");
            return null;
        }
        String materialName = section.getString("material", "PAPER");
        Material material = Material.matchMaterial(materialName);
        if (material == null || !material.isItem() || material.isAir()) {
            warn(path + ".material", "'" + materialName + "' is not an item, using PAPER");
            material = Material.PAPER;
        }

        Key itemModel = null;
        String modelName = section.getString("item-model");
        if (modelName != null && !modelName.isBlank()) {
            itemModel = key(modelName, path + ".item-model");
        }

        return new IconSpec(
                material,
                section.getString("name", ""),
                section.getStringList("lore"),
                itemModel,
                section.getStringList("custom-model-data"),
                section.getBoolean("glint", false),
                section.getBoolean("hide-tooltip", false));
    }

    public @Nullable SoundSpec sound(String path) {
        // Read value by value: that is what falls back to the bundled defaults.
        Map<String, Object> values = new HashMap<>();
        for (String name : List.of("key", "source", "volume", "pitch")) {
            Object value = config.get(path + "." + name);
            if (value != null) {
                values.put(name, value);
            }
        }
        return sound(values, path);
    }

    /** Sound from a map, e.g. an inline entry of a YAML list. */
    public @Nullable SoundSpec sound(Map<?, ?> values, String path) {
        Object keyValue = values.get("key");
        String keyName = keyValue == null ? "" : String.valueOf(keyValue);
        if (keyName.isBlank()) {
            return null;
        }
        Key key = key(keyName, path + ".key");
        if (key == null) {
            return null;
        }
        Sound.Source source = Sound.Source.MASTER;
        Object sourceValue = values.get("source");
        if (sourceValue != null) {
            Sound.Source parsed = Sound.Source.NAMES.value(String.valueOf(sourceValue).toLowerCase(Locale.ROOT));
            if (parsed == null) {
                warn(path + ".source", "unknown sound source '" + sourceValue + "', using master");
            } else {
                source = parsed;
            }
        }
        float volume = values.get("volume") instanceof Number number ? number.floatValue() : 1.0f;
        float pitch = values.get("pitch") instanceof Number number ? number.floatValue() : 1.0f;
        return new SoundSpec(key, source, volume, Math.clamp(pitch, 0.5f, 2.0f));
    }

    public List<SoundSpec> soundList(String path) {
        List<SoundSpec> sounds = new ArrayList<>();
        List<Map<?, ?>> entries = config.getMapList(path);
        for (int i = 0; i < entries.size(); i++) {
            SoundSpec sound = sound(entries.get(i), path + "[" + i + "]");
            if (sound != null) {
                sounds.add(sound);
            }
        }
        return sounds;
    }

    public @Nullable Key key(String value, String path) {
        try {
            return Key.key(value);
        } catch (InvalidKeyException e) {
            warn(path, "'" + value + "' is not a valid resource key");
            return null;
        }
    }
}
