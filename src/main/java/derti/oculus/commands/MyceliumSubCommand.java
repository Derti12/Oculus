package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import derti.oculus.Permissions;
import derti.oculus.applications.mycelium.Infection;
import derti.oculus.applications.mycelium.Infection.Stage;
import derti.oculus.applications.mycelium.MyceliumManager;
import derti.oculus.applications.npc.DreamManager;
import derti.oculus.applications.npc.ShadowManager;
import derti.oculus.config.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Map;
import java.util.function.Supplier;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * {@code /oculus mycelium give mushroom|tincture [amount]}, {@code infect|clear|check|unmark|dream <player>}, {@code shadow <player> [scene]} and
 * {@code stage <player> <stage>}. Players may be offline.
 */
public final class MyceliumSubCommand implements SubCommand {

    private static final Map<String, Stage> STAGES = Map.of("hidden", Stage.HIDDEN, "signs", Stage.SIGNS, "bloom", Stage.BLOOM, "deep", Stage.DEEP);

    private final MyceliumManager mycelium;
    private final Messages messages;
    private final PlayerTargets targets;
    private final DreamManager dreams;
    private final ShadowManager shadows;

    public MyceliumSubCommand(MyceliumManager mycelium, Messages messages, PlayerTargets targets, DreamManager dreams,
                              ShadowManager shadows) {
        this.shadows = shadows;
        this.dreams = dreams;
        this.mycelium = mycelium;
        this.messages = messages;
        this.targets = targets;
    }

    @Override
    public LiteralArgumentBuilder<CommandSourceStack> build() {
        LiteralArgumentBuilder<CommandSourceStack> stages = Commands.literal("stage");
        STAGES.forEach((name, stage) -> stages.then(VirusSubCommand.action(messages, targets, name, (sender, target) -> {
            mycelium.setStage(target.uuid(), stage);
            return check(sender, target);
        })));
        return Commands.literal("mycelium")
                .requires(source -> source.getSender().hasPermission(Permissions.MYCELIUM_ADMIN))
                .then(Commands.literal("give")
                        .then(give("mushroom", () -> mycelium.items().mushroom()))
                        .then(give("tincture", () -> mycelium.items().tincture())))
                .then(stages)
                // As if the player had eaten the mushroom: an implant fights.
                .then(VirusSubCommand.action(messages, targets, "infect", (sender, target) -> {
                    mycelium.expose(target.uuid());
                    return check(sender, target);
                }))
                .then(VirusSubCommand.action(messages, targets, "clear", (sender, target) ->
                        report(sender, target, mycelium.clear(target.uuid()) ? "mycelium-admin-cleared" : "mycelium-admin-none")))
                .then(VirusSubCommand.action(messages, targets, "unmark", (sender, target) -> {
                    messages.send(sender, "mycelium-admin-unmarked", Placeholder.unparsed("player", target.name()),
                            Placeholder.unparsed("count", Integer.toString(mycelium.removeMarksOf(target.uuid()))));
                    return Command.SINGLE_SUCCESS;
                }))
                // At once and without a bed, to see it.
                .then(VirusSubCommand.action(messages, targets, "dream", (sender, target) -> {
                    Player player = org.bukkit.Bukkit.getPlayer(target.uuid());
                    boolean begun = player != null && dreams.show(player);
                    messages.send(sender, begun ? "mycelium-admin-dream" : "mycelium-admin-no-dream", Placeholder.unparsed("player", target.name()));
                    return begun ? Command.SINGLE_SUCCESS : 0;
                }))
                .then(Commands.literal("shadow").then(Commands.argument("player", StringArgumentType.word()).suggests(targets.suggestions())
                        .executes(context -> shadow(context.getSource().getSender(), StringArgumentType.getString(context, "player"), null))
                        .then(Commands.argument("scene", StringArgumentType.word())
                                .suggests((context, builder) -> {
                                    shadows.scenes().stream().filter(id -> id.startsWith(builder.getRemainingLowerCase())).forEach(builder::suggest);
                                    return builder.buildFuture();
                                })
                                .executes(context -> shadow(context.getSource().getSender(), StringArgumentType.getString(context, "player"),
                                        StringArgumentType.getString(context, "scene"))))))
                .then(VirusSubCommand.action(messages, targets, "check", this::check));
    }

    private int shadow(CommandSender sender, String name, @Nullable String scene) {
        Player player = org.bukkit.Bukkit.getPlayerExact(name);
        boolean comes = player != null && shadows.show(player, scene);
        messages.send(sender, comes ? "mycelium-admin-shadow" : "mycelium-admin-no-shadow", Placeholder.unparsed("player", name));
        return comes ? Command.SINGLE_SUCCESS : 0;
    }

    private int check(CommandSender sender, PlayerTargets.Target target) {
        Infection infection = mycelium.infection(target.uuid());
        long now = System.currentTimeMillis();
        String message = infection.noticed() ? "mycelium-admin-fight" : infection.fighting() ? "mycelium-admin-unnoticed"
                : !infection.infected() ? "mycelium-admin-none" : infection.calm(now) ? "mycelium-admin-calm" : "mycelium-admin-infected";
        return report(sender, target, message);
    }

    private int report(CommandSender sender, PlayerTargets.Target target, String message) {
        Infection infection = mycelium.infection(target.uuid());
        long now = System.currentTimeMillis();
        long left = infection.noticed() ? infection.fightUntil() - now : infection.fighting() ? infection.fightFrom() - now : infection.calmUntil() - now;
        messages.send(sender, message, Placeholder.unparsed("player", target.name()),
                Placeholder.unparsed("stage", mycelium.stage(target.uuid()).name().toLowerCase(java.util.Locale.ROOT)),
                Placeholder.unparsed("percent", Integer.toString((int) (mycelium.progress(target.uuid()) * 100))),
                Placeholder.unparsed("whole", Integer.toString((int) mycelium.percent(target.uuid()))),
                Placeholder.unparsed("spread", Integer.toString(infection.spread())),
                Placeholder.unparsed("left", MyceliumManager.duration(Math.max(0, left))));
        return Command.SINGLE_SUCCESS;
    }

    private LiteralArgumentBuilder<CommandSourceStack> give(String name, Supplier<ItemStack> item) {
        return Commands.literal(name).executes(context -> give(context.getSource().getSender(), item.get(), 1))
                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 64))
                        .executes(context -> give(context.getSource().getSender(), item.get(), IntegerArgumentType.getInteger(context, "amount"))));
    }

    private int give(CommandSender sender, ItemStack item, int amount) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "players-only");
            return 0;
        }
        for (int left = amount; left > 0; left -= item.getMaxStackSize()) {
            player.getInventory().addItem(item.asQuantity(Math.min(left, item.getMaxStackSize()))).values()
                    .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
        }
        messages.send(sender, "mycelium-admin-given", Placeholder.component("item", item.effectiveName()),
                Placeholder.unparsed("count", Integer.toString(amount)));
        return Command.SINGLE_SUCCESS;
    }
}
