package derti.oculus.config;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import org.bukkit.potion.PotionEffectType;
import org.jspecify.annotations.Nullable;

/**
 * Immutable snapshot of config.yml. A reload produces a new snapshot; consumers always read
 * the current one through {@link ConfigManager#settings()} instead of caching values.
 */
public record OculusSettings(
        boolean resourcePackEnabled,
        Set<UUID> resourcePackIds,
        int autosaveIntervalSeconds,
        Gui gui,
        Map<Character, IconSpec> decor,
        MainMenu mainMenu,
        FrameSettings frame,
        Map<String, App> apps,
        Implant implant,
        BankSettings bank,
        LumySettings lumy,
        NotesSettings notes,
        RoutesSettings routes,
        LocatorBarSettings locatorBar,
        CoreSettings core,
        ContractsSettings contracts,
        UnreadSettings unread,
        BootSettings boot,
        PackHostSettings packHost,
        VirusSettings virus,
        MyceliumSettings mycelium,
        NightmareSettings nightmare,
        DossierSettings dossier,
        NoticeSettings notices,
        HeatSettings heat,
        GuardSettings guards,
        NpcSettings npc,
        BackupSettings backups,
        Map<String, ButtonSpec> sideButtons,
        String messagePrefix,
        Map<String, String> messages
) {

    public OculusSettings {
        resourcePackIds = Set.copyOf(resourcePackIds);
        decor = Map.copyOf(decor);
        apps = Map.copyOf(apps);
        sideButtons = Map.copyOf(sideButtons);
        messages = Map.copyOf(messages);
    }

    public record Gui(
            long clickCooldownMs,
            DateTimeFormatter dateFormat,
            ZoneId zone,
            @Nullable SoundSpec openSound,
            @Nullable SoundSpec clickSound,
            @Nullable SoundSpec denySound
    ) {
    }

    public record MainMenu(
            int rows,
            String title,
            String titleResourcePack,
            List<String> pattern,
            int statusSlot,
            IconSpec statusIcon,
            int closeSlot,
            IconSpec closeIcon,
            String statusOnline,
            String statusOffline,
            String statusDisabled,
            String badge
    ) {

        public MainMenu {
            pattern = List.copyOf(pattern);
        }
    }

    /** When vanilla potion effects stand in for the post effect. */
    public enum FallbackMode {
        /** Only for players without the loaded Oculus pack, i.e. when the shader cannot be shown. */
        AUTO,
        ALWAYS,
        NEVER
    }

    /** A vanilla potion effect used as a visual stand-in during activation. */
    public record EffectSpec(PotionEffectType type, int amplifier) {
    }

    /** A title shown during activation. Durations are in ticks. */
    public record TitleSpec(String title, String subtitle, int fadeIn, int stay, int fadeOut) {
    }

    /**
     * Implant activation sequence.
     *
     * @param durationTicks     total length; the post effect is removed and the player notified at the end
     * @param beepDelayTicks    when the electronic beep starts, counted from the start
     * @param postEffect        resource-pack post effect id, or {@code null} when disabled
     */
    public record Implant(
            int durationTicks,
            int beepDelayTicks,
            int beepRepeat,
            int beepIntervalTicks,
            int joinDelayTicks,
            @Nullable Key postEffect,
            FallbackMode fallbackMode,
            List<EffectSpec> fallbackEffects,
            @Nullable TitleSpec title,
            @Nullable SoundSpec startSound,
            @Nullable SoundSpec beepSound,
            @Nullable SoundSpec completeSound
    ) {

        public Implant {
            fallbackEffects = List.copyOf(fallbackEffects);
        }
    }

    /**
     * Layout entry of one application tile.
     *
     * @param order position in config.yml, used to keep the configured order
     */
    public record App(String id, int order, boolean enabled, int slot, IconSpec icon) {
    }
}
