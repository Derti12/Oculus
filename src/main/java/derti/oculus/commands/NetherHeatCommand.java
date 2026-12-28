package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import derti.oculus.Permissions;
import derti.oculus.applications.heat.HeatManager;
import derti.oculus.config.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /netherheat help|status|on|off}: the heat of the Nether. */
public final class NetherHeatCommand {

    private final HeatManager heat;
    private final Messages messages;

    public NetherHeatCommand(HeatManager heat, Messages messages) {
        this.heat = heat;
        this.messages = messages;
    }

    public void register(JavaPlugin plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(build().build(), "Heat of the Nether", List.of()));
    }

    private LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("netherheat")
                .requires(source -> source.getSender().hasPermission(Permissions.HEAT)
                        || source.getSender().hasPermission(Permissions.HEAT_ADMIN))
                .executes(context -> help(context.getSource().getSender()))
                .then(Commands.literal("help").executes(context -> help(context.getSource().getSender())))
                .then(Commands.literal("status").executes(context -> status(context.getSource().getSender())))
                .then(toggle("on", true))
                .then(toggle("off", false));
    }

    private LiteralArgumentBuilder<CommandSourceStack> toggle(String name, boolean on) {
        return Commands.literal(name)
                .requires(source -> source.getSender().hasPermission(Permissions.HEAT_ADMIN))
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    if (!heat.enable(on)) {
                        messages.send(sender, on ? "netherheat-already-on" : "netherheat-already-off");
                        return 0;
                    }
                    messages.send(sender, on ? "netherheat-on" : "netherheat-off");
                    return Command.SINGLE_SUCCESS;
                });
    }

    private int help(CommandSender sender) {
        messages.send(sender, "netherheat-help");
        if (sender.hasPermission(Permissions.HEAT_ADMIN)) {
            messages.send(sender, "netherheat-help-admin");
        }
        return Command.SINGLE_SUCCESS;
    }

    private int status(CommandSender sender) {
        messages.send(sender, heat.enabled() ? "netherheat-status-on" : "netherheat-status-off");
        if (!heat.enabled() || !(sender instanceof Player player)) {
            return Command.SINGLE_SUCCESS;
        }
        int percent = heat.percent(player.getUniqueId());
        int left = heat.untilNextStep(player.getUniqueId());
        String key;
        if (heat.heats(player)) {
            key = left > 0 ? "netherheat-status-heating" : "netherheat-status-max";
        } else if (HeatManager.inNether(player) && HeatManager.resists(player)) {
            key = "netherheat-status-protected";
        } else {
            key = percent > 0 ? "netherheat-status-cooling" : "netherheat-status-cold";
        }
        messages.send(sender, key, Placeholder.unparsed("heat", Integer.toString(percent)),
                Placeholder.unparsed("left", Integer.toString(left)));
        return Command.SINGLE_SUCCESS;
    }
}
