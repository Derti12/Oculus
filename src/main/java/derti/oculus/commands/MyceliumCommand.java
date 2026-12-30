package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import derti.oculus.applications.mycelium.MyceliumManager;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /mycelium}: only those who carry it know that there is such a command. */
public final class MyceliumCommand {

    private final MyceliumManager mycelium;

    public MyceliumCommand(MyceliumManager mycelium) {
        this.mycelium = mycelium;
    }

    public void register(JavaPlugin plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(build("mycelium").build(), "What grows in you", List.of());
            event.registrar().register(build("грибница").build(), "What grows in you", List.of());
        });
    }

    private LiteralArgumentBuilder<CommandSourceStack> build(String name) {
        return Commands.literal(name)
                .requires(source -> source.getSender() instanceof Player player && mycelium.hasInterface(player))
                .executes(context -> {
                    if (context.getSource().getSender() instanceof Player player) {
                        mycelium.open(player);
                    }
                    return Command.SINGLE_SUCCESS;
                });
    }
}
