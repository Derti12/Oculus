package derti.oculus.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/**
 * A player clicked an NPC of Oculus with the right button; once per click, not while they are talking.
 * Cancel it to keep the usual dialogue of Oculus from starting. {@link OculusNpcApi#open} may be called right here.
 */
public final class OculusNpcInteractEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String npcId;
    private boolean cancelled;

    public OculusNpcInteractEvent(Player player, String npcId) {
        super(player);
        this.npcId = npcId;
    }

    public String getNpcId() {
        return npcId;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
