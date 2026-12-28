package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import derti.oculus.Permissions;
import derti.oculus.applications.bank.BankManager;
import derti.oculus.applications.bank.BankStorage;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.OculusSettings;
import derti.oculus.hud.PackHost;
import derti.oculus.hud.ResourcePackTracker;
import derti.oculus.storage.AsyncFileWriter;
import derti.oculus.storage.BackupManager;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.packs.ResourcePack;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /oculus doctor}: looks for the usual causes of trouble. It reads only and changes nothing. */
public final class DoctorSubCommand implements SubCommand {

    private enum Verdict { OK, WARN, FAIL }

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final ResourcePackTracker packs;
    private final PackHost host;
    private final BankManager bank;
    private final AsyncFileWriter writer;
    private final BackupManager backups;

    public DoctorSubCommand(JavaPlugin plugin, ConfigManager config, Messages messages, ResourcePackTracker packs,
                            PackHost host, BankManager bank, AsyncFileWriter writer, BackupManager backups) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.packs = packs;
        this.host = host;
        this.bank = bank;
        this.writer = writer;
        this.backups = backups;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("doctor")
                .requires(source -> source.getSender().hasPermission(Permissions.ADMIN))
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    messages.send(sender, "doctor-header", tag("version", plugin.getPluginMeta().getVersion()));
                    checkPack(sender);
                    checkConfig(sender);
                    checkBank(sender);
                    checkFiles(sender);
                    checkBackups(sender);
                    return Command.SINGLE_SUCCESS;
                });
    }

    // ── resource pack ────────────────────────────────────────────

    private void checkPack(CommandSender sender) {
        OculusSettings settings = config.settings();
        String bundled = bundledHash();
        if (bundled.isEmpty()) {
            tell(sender, Verdict.FAIL, "pack-missing");
        }
        ResourcePack sent = plugin.getServer().getServerResourcePack();
        if (!settings.resourcePackEnabled()) {
            tell(sender, Verdict.FAIL, "pack-off");
        } else if (host.running()) {
            tell(sender, Verdict.OK, "pack-host", tag("hash", bundled));
        } else if (settings.packHost().enabled()) {
            tell(sender, Verdict.FAIL, "pack-host-failed", tag("port", Integer.toString(settings.packHost().port())));
        } else if (sent == null) {
            tell(sender, Verdict.WARN, "pack-nobody", tag("hash", bundled));
        } else if (sent.getHash() == null || sent.getHash().isBlank()) {
            tell(sender, Verdict.WARN, "pack-no-hash", tag("hash", bundled));
        } else if (sent.getHash().equalsIgnoreCase(bundled)) {
            tell(sender, Verdict.OK, "pack-same", tag("hash", bundled));
        } else {
            tell(sender, Verdict.FAIL, "pack-other", tag("hash", bundled), tag("sent", sent.getHash()));
        }
        int online = plugin.getServer().getOnlinePlayers().size();
        long loaded = plugin.getServer().getOnlinePlayers().stream().filter(packs::hasOculusPack).count();
        if (online > 0) {
            tell(sender, loaded == online ? Verdict.OK : Verdict.WARN, "pack-players",
                    tag("loaded", Long.toString(loaded)), tag("online", Integer.toString(online)));
        }
    }

    private String bundledHash() {
        try {
            byte[] pack = PackHost.bundled();
            return pack == null ? "" : HexFormat.of().formatHex(PackHost.sha1(pack));
        } catch (IOException e) {
            return "";
        }
    }

    // ── config ───────────────────────────────────────────────────

    private void checkConfig(CommandSender sender) {
        try {
            // The server only logs a broken file and goes on with the bundled values.
            new YamlConfiguration().load(plugin.getDataPath().resolve("config.yml").toFile());
        } catch (IOException | InvalidConfigurationException e) {
            tell(sender, Verdict.FAIL, "config-broken", tag("error", firstLine(e)));
            return;
        }
        int bundled = plugin.getConfig().getDefaults() == null ? config.version()
                : plugin.getConfig().getDefaults().getInt("config-version");
        TagResolver version = TagResolver.resolver(tag("version", Integer.toString(config.version())),
                tag("current", Integer.toString(bundled)), tag("warnings", Integer.toString(config.warnings())));
        if (config.warnings() > 0) {
            tell(sender, Verdict.WARN, "config-warnings", version);
        }
        tell(sender, Verdict.OK, config.version() < bundled ? "config-older" : "config-ok", version);
    }

    // ── bank ─────────────────────────────────────────────────────

    private void checkBank(CommandSender sender) {
        if (!bank.isOpen()) {
            tell(sender, Verdict.FAIL, "bank-closed");
            return;
        }
        try {
            BankStorage storage = bank.storage();
            String verdict = storage.check();
            if (!verdict.equals("ok")) {
                tell(sender, Verdict.FAIL, "bank-damaged", tag("error", verdict));
                return;
            }
            tell(sender, Verdict.OK, "bank-ok", tag("accounts", Integer.toString(storage.accounts())),
                    tag("total", Long.toString(storage.total())),
                    tag("treasury", Long.toString(storage.balance(BankStorage.TREASURY))));
        } catch (BankStorage.BankException e) {
            tell(sender, Verdict.FAIL, "bank-damaged", tag("error", firstLine(e)));
        }
    }

    // ── files ────────────────────────────────────────────────────

    private void checkFiles(CommandSender sender) {
        List<Path> files;
        try (Stream<Path> found = Files.list(plugin.getDataPath())) {
            files = found.filter(Files::isRegularFile).sorted().toList();
        } catch (IOException e) {
            tell(sender, Verdict.FAIL, "files-unreadable", tag("file", plugin.getDataPath().toString()), tag("error", firstLine(e)));
            return;
        }
        int read = 0;
        for (Path file : files) {
            String name = file.getFileName().toString();
            if (name.contains(".broken-")) {
                tell(sender, Verdict.WARN, "files-broken", tag("file", name));
            } else if (name.endsWith(".yml") && !name.equals("config.yml")) {
                try {
                    new YamlConfiguration().load(file.toFile());
                    read++;
                } catch (IOException | InvalidConfigurationException e) {
                    tell(sender, Verdict.FAIL, "files-unreadable", tag("file", name), tag("error", firstLine(e)));
                }
            }
        }
        tell(sender, Verdict.OK, "files-ok", tag("count", Integer.toString(read)));
        if (writer.waiting() > 0) {
            tell(sender, Verdict.WARN, "files-waiting", tag("count", Integer.toString(writer.waiting())));
        }
    }

    private void checkBackups(CommandSender sender) {
        BackupManager.Backup latest = backups.latest();
        boolean enabled = config.settings().backups().enabled();
        if (latest == null) {
            tell(sender, Verdict.WARN, enabled ? "backup-none" : "backup-off");
            return;
        }
        long hours = Math.max(0, System.currentTimeMillis() - latest.createdAt()) / 3_600_000L;
        boolean late = enabled && hours > config.settings().backups().everyHours() + 2L;
        tell(sender, !enabled || late ? Verdict.WARN : Verdict.OK, enabled ? "backup-latest" : "backup-off",
                tag("file", latest.file().getFileName().toString()), tag("hours", Long.toString(hours)));
    }

    // ── output ───────────────────────────────────────────────────

    private void tell(CommandSender sender, Verdict verdict, String key, TagResolver... tags) {
        messages.send(sender, "doctor-" + verdict.name().toLowerCase(Locale.ROOT),
                Placeholder.component("text", messages.component("doctor-" + key, tags)));
    }

    private static TagResolver tag(String name, String value) {
        return Placeholder.unparsed(name, value);
    }

    private static String firstLine(Exception e) {
        return String.valueOf(e.getMessage()).lines().findFirst().orElse(e.getClass().getSimpleName());
    }
}
