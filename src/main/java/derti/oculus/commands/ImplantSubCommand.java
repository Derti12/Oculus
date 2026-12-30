package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import derti.oculus.Permissions;
import derti.oculus.applications.core.FirmwareManager;
import derti.oculus.applications.npc.DreamManager;
import derti.oculus.applications.virus.VirusManager;
import derti.oculus.config.ConfigManager;
import derti.oculus.config.Messages;
import derti.oculus.config.OculusSettings;
import derti.oculus.gui.GuiManager;
import derti.oculus.implant.ImplantActivation;
import derti.oculus.implant.ImplantManager;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.time.Instant;
import java.util.Optional;
import java.util.function.BiFunction;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;

/**
 * {@code /oculus implant give|remove|check|firmware|dream <player>}. Targets may be offline: the implant is
 * a stored status, and an offline player's activation sequence plays when they next join.
 */
public final class ImplantSubCommand implements SubCommand {

    private static final String TARGET = "player";

    private final ImplantManager implants;
    private final ImplantActivation activation;
    private final GuiManager gui;
    private final Messages messages;
    private final ConfigManager config;
    private final PlayerTargets targets;
    private final FirmwareManager firmware;
    private final VirusManager virus;
    private final DreamManager dreams;

    public ImplantSubCommand(ImplantManager implants, ImplantActivation activation, GuiManager gui,
                             Messages messages, ConfigManager config, PlayerTargets targets,
                             FirmwareManager firmware, VirusManager virus, DreamManager dreams) {
        this.dreams = dreams;
        this.virus = virus;
        this.firmware = firmware;
        this.implants = implants;
        this.activation = activation;
        this.gui = gui;
        this.messages = messages;
        this.config = config;
        this.targets = targets;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("implant")
                .requires(source -> source.getSender().hasPermission(Permissions.IMPLANT_ADMIN))
                .then(action("give", this::give))
                .then(action("remove", this::remove))
                .then(action("check", this::check))
                // At once and without a bed, to see it.
                .then(action("dream", this::dream))
                .then(Commands.literal("firmware").then(Commands.argument(TARGET, StringArgumentType.word())
                        .suggests(targets.suggestions())
                        .then(Commands.argument("level", IntegerArgumentType.integer(1))
                                .executes(context -> withTarget(context, (sender, target) -> setFirmware(sender, target,
                                        IntegerArgumentType.getInteger(context, "level")))))));
    }

    private int setFirmware(CommandSender sender, PlayerTargets.Target target, int level) {
        if (level > firmware.max()) {
            messages.send(sender, "firmware-out-of-range",
                    Placeholder.unparsed("max", Integer.toString(firmware.max())));
            return 0;
        }
        firmware.setLevel(target.uuid(), level);
        messages.send(sender, "firmware-set", Placeholder.unparsed("player", target.name()),
                Placeholder.unparsed("level", Integer.toString(level)));
        return Command.SINGLE_SUCCESS;
    }

    private LiteralArgumentBuilder<CommandSourceStack> action(
            String name, BiFunction<CommandSender, PlayerTargets.Target, Integer> handler) {
        return Commands.literal(name).then(Commands.argument(TARGET, StringArgumentType.word())
                .suggests(targets.suggestions())
                .executes(context -> withTarget(context, handler)));
    }

    private int withTarget(CommandContext<CommandSourceStack> context,
                           BiFunction<CommandSender, PlayerTargets.Target, Integer> handler) {
        CommandSender sender = context.getSource().getSender();
        String input = StringArgumentType.getString(context, TARGET);
        Optional<PlayerTargets.Target> target = targets.resolve(input);
        if (target.isEmpty()) {
            messages.send(sender, "player-not-found", Placeholder.unparsed("target", input));
            return 0;
        }
        return handler.apply(sender, target.get());
    }

    private int give(CommandSender sender, PlayerTargets.Target target) {
        TagResolver player = Placeholder.unparsed("player", target.name());
        if (!implants.install(target.uuid())) {
            messages.send(sender, implants.hasImplant(target.uuid()) ? "implant-already-installed" : "implant-rejected", player);
            return 0;
        }
        TagResolver serial = Placeholder.unparsed("serial", ImplantManager.serialOf(target.uuid()));
        if (target.online() != null) {
            activation.start(target.online(), 1L);
            messages.send(sender, "implant-given", player, serial);
        } else {
            messages.send(sender, "implant-given-offline", player, serial);
        }
        return Command.SINGLE_SUCCESS;
    }

    private int remove(CommandSender sender, PlayerTargets.Target target) {
        TagResolver player = Placeholder.unparsed("player", target.name());
        if (!implants.remove(target.uuid())) {
            messages.send(sender, "implant-not-installed", player);
            return 0;
        }
        virus.clear(target.uuid());
        if (target.online() != null) {
            activation.cancel(target.online());
            gui.close(target.online());
            messages.send(target.online(), "implant-revoked");
        }
        messages.send(sender, "implant-removed", player);
        return Command.SINGLE_SUCCESS;
    }

    private int dream(CommandSender sender, PlayerTargets.Target target) {
        boolean begun = target.online() != null && dreams.showNightmare(target.online());
        messages.send(sender, begun ? "implant-dream-shown" : "implant-dream-impossible", Placeholder.unparsed("player", target.name()));
        return begun ? Command.SINGLE_SUCCESS : 0;
    }

    private int check(CommandSender sender, PlayerTargets.Target target) {
        TagResolver player = Placeholder.unparsed("player", target.name());
        TagResolver uuid = Placeholder.unparsed("uuid", target.uuid().toString());
        Optional<ImplantManager.ImplantInfo> info = implants.implant(target.uuid());
        if (info.isEmpty()) {
            messages.send(sender, "implant-check-missing", player, uuid);
            return Command.SINGLE_SUCCESS;
        }
        OculusSettings.Gui guiSettings = config.settings().gui();
        String installedAt = info.get().installedAt() > 0
                ? guiSettings.dateFormat().format(Instant.ofEpochMilli(info.get().installedAt()).atZone(guiSettings.zone()))
                : "—";
        String state = messages.raw(info.get().activationPending() ? "implant-state-pending" : "implant-state-active");
        messages.send(sender, "implant-check-installed", player, uuid,
                Placeholder.unparsed("serial", info.get().serial()),
                Placeholder.unparsed("installed_at", installedAt),
                Placeholder.parsed("state", state));
        return Command.SINGLE_SUCCESS;
    }
}
