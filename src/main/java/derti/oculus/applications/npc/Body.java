package derti.oculus.applications.npc;

import derti.oculus.api.NpcBody;
import derti.oculus.applications.npc.NpcPose.Gesture;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** A {@link NpcFigure} in the hands of another plugin. */
record Body(NpcManager manager, NpcFigure figure, Plugin owner) implements NpcBody {

    @Override
    public void listen(Player player) {
        if (isValid()) {
            figure.attend(player);
        }
    }

    @Override
    public void dismiss(Player player) {
        manager.dismiss(figure, player);
    }

    @Override
    public boolean perform(String gestureId) {
        Gesture gesture = gestureId.isBlank() ? Gesture.STAND : Catalog.GESTURES.get(gestureId);
        if (gesture == null) {
            return false;
        }
        if (isValid()) {
            figure.again(gesture);
        }
        return true;
    }

    @Override
    public boolean isValid() {
        return manager.wears(this);
    }

    @Override
    public void remove() {
        manager.undress(this);
    }
}
