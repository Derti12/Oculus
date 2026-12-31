package derti.oculus.config;

import derti.oculus.applications.mycelium.Infection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.jspecify.annotations.Nullable;

/**
 * The blue mushroom ({@code mycelium}): how it grows, what the infected can do and what it costs them.
 *
 * @param implantMinutes about how long an implant needs to notice it
 * @param alarm          how the implant asks for help before that
 * @param fightHours     from then on until the implant loses
 * @param calmHours      how long one tincture holds it
 * @param recipe         what a tincture is made of; empty: it cannot be crafted
 * @param sunFactor      everything costs this many times as much in the sun
 * @param sun            how often they cough and sneeze there
 * @param dark           what caves and nights give them
 */
public record MyceliumSettings(
        boolean enabled,
        Infection.Growth growth,
        int implantMinutes,
        Alarm alarm,
        int fightHours,
        int calmHours,
        IconSpec mushroom,
        int mushroomPrice,
        IconSpec tincture,
        List<Material> recipe,
        int sunFactor,
        int symptomMin,
        int symptomMax,
        List<String> whispers,
        Sense sense,
        Whisper whisper,
        Marks marks,
        Cough cough,
        int memorySize,
        Dream dream,
        Shadow shadow,
        Symbiosis symbiosis,
        Soil soil,
        Sun sun,
        Dark dark,
        @Nullable Key postEffect,
        Gui gui,
        Map<String, SoundSpec> sounds
) {

    /** @param food points of hunger it costs */
    public record Sense(int food, int range, int seconds, int cooldownSeconds) {
    }

    public record Whisper(int food, int length, int cooldownSeconds) {
    }

    /** Words that were left in the world before 1.25.0; new ones cannot be made now. @param days how long they live */
    public record Marks(int days, int range) {
    }

    /** Everybody near sees and hears it. @param afterSeconds in the sun, for the first time @param sneezes of a hundred */
    public record Sun(boolean enabled, int afterSeconds, int minSeconds, int maxSeconds, int sneezes) {
    }

    /** @param speed percent faster @param hunger percent slower */
    public record Dark(boolean enabled, int speed, int hunger) {
    }

    public record Cough(int food, int cooldownSeconds) {
    }

    /**
     * With an implant in the same head.
     *
     * @param senseFactor   how many times further the threads reach
     * @param shade         the implant cools: the sun does not make things dearer
     * @param glitchFactor  how many times more often the implant has glitches
     * @param coveredChance percent: how often a mushroom sits on one of the applications
     */
    public record Symbiosis(double senseFactor, boolean shade, double glitchFactor, int coveredChance) {
    }

    /** @param seconds for one point of hunger @param upTo it does not feed those who have so many */
    public record Soil(Set<Material> blocks, int seconds, int upTo) {
    }

    /**
     * The mycelium awake: a shape only one player sees.
     *
     * @param minMinutes between two of its visits
     */
    public record Shadow(boolean enabled, int minMinutes, int maxMinutes, List<Scene> scenes) {
    }

    /** @param when all of these must hold, see {@link #CONDITIONS}; one with ! before it must not */
    public record Scene(String id, List<String> when, boolean once, List<String> lines) {
    }

    /** The first three are stages: this one or a later one. */
    public static final List<String> CONDITIONS = List.of("signs", "bloom", "deep", "implant", "night", "rain", "sun", "cave", "forest",
            "nether", "hurt", "death", "dream", "alone", "others");
    /** Begins a line that Lumi says. */
    public static final String LUMI = "lumi:";

    /**
     * What the infected dream of.
     *
     * @param rareChance percent of the nights with a dream, as long as the infection is not more than {@code rareUntil} percent
     * @param talks      in the order in which one player dreams them
     * @param thoughts   of the player who has just woken up, one of them
     */
    public record Dream(boolean enabled, int rareChance, int rareUntil, String name, List<Talk> talks, List<String> thoughts) {

        /** In percent: rare at first, then more and more, always at the end. */
        public double chance(double infection) {
            if (infection >= 100) {
                return 100;
            }
            return rareChance + (100.0 - rareChance) * Math.clamp((infection - rareUntil) / Math.max(1.0, 100 - rareUntil), 0, 1);
        }
    }

    public record Talk(List<String> greeting, List<Question> questions, List<String> farewell) {
    }

    public record Question(String ask, List<String> reply) {
    }

    /** The answers have a number key each. */
    private static final int QUESTIONS = 5;

    /** @param icons by what they stand for, see {@link #ICONS}; their slots are drawn on the background */
    public record Gui(String title, Map<String, IconSpec> icons, TextColor primary, TextColor secondary, TextColor muted) {

        public IconSpec icon(String id) {
            return icons.get(id);
        }
    }

    public static final List<String> ICONS = List.of("cough", "whisper", "sense", "close", "tile", "covered");
    public static final List<String> SOUNDS = List.of("open", "click", "deny", "symptom", "bloom", "sense", "whisper", "cough", "sneeze", "calm",
            "dream-fall", "dream-light", "dream-fly", "dream-arrive", "dream-voice", "dream-select", "dream-choose", "dream-rush", "dream-push", "dream-heart",
            "pull", "pick", "feed", "shadow-come", "shadow-voice", "shadow-leave");

    public @Nullable SoundSpec sound(String id) {
        return sounds.get(id);
    }

    /**
     * @param afterSeconds after the first bite, about
     * @param everySeconds from then on
     */
    public record Alarm(boolean enabled, int afterSeconds, int everySeconds) {
    }

    static MyceliumSettings parse(ConfigReader reader) {
        String b = "mycelium";
        long minute = 60_000L;
        int signs = reader.intIn(b + ".stages.signs-minutes", 60, 0, 1_000_000);
        int bloom = reader.intIn(b + ".stages.bloom-minutes", 360, 0, 1_000_000);
        int deep = reader.intIn(b + ".stages.deep-minutes", 4320, 0, 1_000_000);
        if (bloom < signs || deep < bloom) {
            reader.warn(b + ".stages", "every stage must begin after the one before it");
            bloom = Math.max(signs, bloom);
            deep = Math.max(bloom, deep);
        }
        List<Material> recipe = new ArrayList<>();
        for (String name : reader.config().getStringList(b + ".tincture.recipe")) {
            Material material = Material.matchMaterial(name);
            if (material == null || !material.isItem() || material.isAir() || recipe.size() == 9) {
                reader.warn(b + ".tincture.recipe", "'" + name + "' is not an item or the tenth one, ignored");
                continue;
            }
            recipe.add(material);
        }
        int min = reader.intIn(b + ".symptoms.min-interval-seconds", 240, 10, 86_400);
        int max = reader.intIn(b + ".symptoms.max-interval-seconds", 900, 10, 86_400);
        if (max < min) {
            reader.warn(b + ".symptoms.max-interval-seconds", "is smaller than min-interval-seconds, using " + min);
            max = min;
        }
        int sunMin = reader.intIn(b + ".symptoms.sun.min-interval-seconds", 35, 5, 86_400);
        int often = reader.intIn(b + ".shadow.min-minutes", 25, 1, 100_000);
        Map<String, IconSpec> icons = new LinkedHashMap<>();
        ICONS.forEach(id -> icons.put(id, reader.requireIcon(b + ".gui.icons." + id, Material.PAPER)));
        Map<String, SoundSpec> sounds = new LinkedHashMap<>();
        for (String id : SOUNDS) {
            SoundSpec sound = reader.sound(b + ".sounds." + id);
            if (sound != null) {
                sounds.put(id, sound);
            }
        }
        String effect = reader.string(b + ".post-effect", "");
        return new MyceliumSettings(
                reader.config().getBoolean(b + ".enabled", true),
                new Infection.Growth(signs * minute, bloom * minute, deep * minute),
                reader.intIn(b + ".implant.notices-after-minutes", 10, 0, 100_000),
                new Alarm(reader.config().getBoolean(b + ".implant.warnings.enabled", true),
                        reader.intIn(b + ".implant.warnings.after-seconds", 40, 0, 100_000),
                        reader.intIn(b + ".implant.warnings.every-seconds", 180, 10, 100_000)),
                reader.intIn(b + ".implant.fight-hours", 24, 1, 10_000),
                reader.intIn(b + ".tincture.hours", 12, 1, 10_000),
                reader.requireIcon(b + ".mushroom.icon", Material.COOKIE),
                reader.intIn(b + ".mushroom.price", 16, 0, 1_000_000),
                reader.requireIcon(b + ".tincture.icon", Material.COOKIE),
                List.copyOf(recipe),
                reader.intIn(b + ".sun-factor", 2, 1, 10),
                min, max,
                List.copyOf(reader.config().getStringList(b + ".symptoms.whispers")),
                new Sense(food(reader, "sense", 3), reader.intIn(b + ".sense.range", 300, 8, 10_000),
                        reader.intIn(b + ".sense.seconds", 12, 1, 600), reader.intIn(b + ".sense.cooldown-seconds", 45, 0, 86_400)),
                new Whisper(food(reader, "whisper", 1), reader.intIn(b + ".whisper.length", 100, 10, 250),
                        reader.intIn(b + ".whisper.cooldown-seconds", 10, 0, 86_400)),
                new Marks(reader.intIn(b + ".marks.days", 7, 1, 3650), reader.intIn(b + ".marks.range", 32, 4, 128)),
                new Cough(food(reader, "cough", 4), reader.intIn(b + ".cough.cooldown-seconds", 600, 0, 1_000_000)),
                reader.intIn(b + ".memory-size", 100, 1, 1000),
                new Dream(reader.config().getBoolean(b + ".dream.enabled", true), reader.intIn(b + ".dream.rare-chance", 10, 0, 100),
                        reader.intIn(b + ".dream.rare-until", 50, 0, 99), reader.string(b + ".dream.name", "???"), talks(reader, b + ".dream.talks"),
                        List.copyOf(reader.config().getStringList(b + ".dream.thoughts"))),
                new Shadow(reader.config().getBoolean(b + ".shadow.enabled", true), often,
                        Math.max(often, reader.intIn(b + ".shadow.max-minutes", 60, 1, 100_000)), scenes(reader, b + ".shadow.scenes")),
                new Symbiosis(reader.doubleIn(b + ".symbiosis.sense-factor", 1.5, 1, 10), reader.config().getBoolean(b + ".symbiosis.implant-shade", true),
                        reader.doubleIn(b + ".symbiosis.glitch-factor", 1.5, 0, 20), reader.intIn(b + ".symbiosis.covered-chance", 25, 0, 100)),
                new Soil(materials(reader, b + ".soil.blocks"), reader.intIn(b + ".soil.seconds", 20, 1, 3600), reader.intIn(b + ".soil.up-to", 14, 0, 20)),
                new Sun(reader.config().getBoolean(b + ".symptoms.sun-cough", true), reader.intIn(b + ".symptoms.sun.after-seconds", 12, 1, 3600),
                        sunMin, Math.max(sunMin, reader.intIn(b + ".symptoms.sun.max-interval-seconds", 90, 5, 86_400)),
                        reader.intIn(b + ".symptoms.sun.sneeze-chance", 40, 0, 100)),
                new Dark(reader.config().getBoolean(b + ".dark.enabled", true), reader.intIn(b + ".dark.speed-percent", 6, 0, 50),
                        reader.intIn(b + ".dark.hunger-percent", 25, 0, 100)),
                effect.isBlank() ? null : reader.key(effect, b + ".post-effect"),
                new Gui(reader.string(b + ".gui.title", "ГРИБНИЦА"), icons, reader.color(b + ".gui.colors.primary", TextColor.color(0x9FE0FF)),
                        reader.color(b + ".gui.colors.secondary", TextColor.color(0x7F9FD0)),
                        reader.color(b + ".gui.colors.muted", TextColor.color(0x50629A))),
                sounds);
    }

    static List<Talk> talks(ConfigReader reader, String path) {
        List<Talk> talks = new ArrayList<>();
        for (Map<?, ?> each : reader.config().getMapList(path)) {
            List<Question> questions = new ArrayList<>();
            if (each.get("questions") instanceof List<?> written) {
                for (Object question : written) {
                    if (question instanceof Map<?, ?> map && map.get("ask") != null && !texts(map.get("reply")).isEmpty()) {
                        questions.add(new Question(map.get("ask").toString(), texts(map.get("reply"))));
                    } else {
                        reader.warn(path, "a question needs 'ask' and 'reply', ignored: " + question);
                    }
                }
            }
            if (questions.isEmpty()) {
                reader.warn(path, "a dream without questions, ignored");
                continue;
            }
            if (questions.size() > QUESTIONS) {
                reader.warn(path, "a dream has more than " + QUESTIONS + " questions, the rest is ignored");
                questions = questions.subList(0, QUESTIONS);
            }
            talks.add(new Talk(texts(each.get("greeting")), List.copyOf(questions), texts(each.get("farewell"))));
        }
        return List.copyOf(talks);
    }

    private static List<Scene> scenes(ConfigReader reader, String path) {
        Map<String, Scene> scenes = new LinkedHashMap<>();
        for (Map<?, ?> each : reader.config().getMapList(path)) {
            String id = String.valueOf(each.get("id")).strip().toLowerCase(Locale.ROOT);
            List<String> lines = texts(each.get("lines"));
            if (!id.matches("[a-z0-9_-]+") || lines.isEmpty() || scenes.containsKey(id)) {
                reader.warn(path, "a scene needs an 'id' of its own (a-z, 0-9, - and _) and 'lines', ignored: " + each.get("id"));
                continue;
            }
            List<String> when = texts(each.get("when")).stream().map(word -> word.strip().toLowerCase(Locale.ROOT)).toList();
            List<String> unknown = when.stream().filter(word -> !CONDITIONS.contains(word.replaceFirst("^!", ""))).toList();
            if (!unknown.isEmpty()) {
                reader.warn(path, "scene '" + id + "': unknown conditions " + unknown + ", ignored; there are " + CONDITIONS);
                continue;
            }
            scenes.put(id, new Scene(id, when, Boolean.TRUE.equals(each.get("once")), lines));
        }
        return List.copyOf(scenes.values());
    }

    private static Set<Material> materials(ConfigReader reader, String path) {
        Set<Material> materials = new HashSet<>();
        for (String name : reader.config().getStringList(path)) {
            Material material = Material.matchMaterial(name);
            if (material == null || !material.isBlock()) {
                reader.warn(path, "'" + name + "' is not a block, ignored");
            } else {
                materials.add(material);
            }
        }
        return Set.copyOf(materials);
    }

    /** One text or several ones. */
    private static List<String> texts(@Nullable Object written) {
        if (written == null) {
            return List.of();
        }
        return written instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of(written.toString());
    }

    private static int food(ConfigReader reader, String what, int usual) {
        return reader.intIn("mycelium." + what + ".food", usual, 0, 20);
    }
}
