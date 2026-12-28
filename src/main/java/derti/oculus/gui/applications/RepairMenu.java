package derti.oculus.gui.applications;

import derti.oculus.applications.virus.MechanicManager;
import derti.oculus.config.IconSpec;
import derti.oculus.config.Text;
import derti.oculus.config.VirusSettings;
import derti.oculus.gui.FramedMenu;
import derti.oculus.gui.GuiManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * The mechanic's task. The virus signature is shown for a few seconds and then hides; its symbols
 * must be clicked in order on a field that is shuffled after every step. A repeated scan shows the
 * signature again but counts as a mistake.
 */
public final class RepairMenu extends FramedMenu {

    /** Symbols by model number; without the pack they are dyes of the same color. */
    private static final List<Material> SYMBOLS = List.of(Material.RED_DYE, Material.BLUE_DYE, Material.LIME_DYE,
            Material.YELLOW_DYE, Material.PURPLE_DYE, Material.PINK_DYE);
    private static final int SIGNATURE_SLOT = 2;
    private static final int[] FIELD_ROWS = {19, 28, 37};

    private final UUID patient;
    private final String patientName;
    private final MechanicManager mechanics;
    private final List<Integer> signature = new ArrayList<>();
    private final long endsAt;
    private List<Integer> field;
    private long shownUntil;
    private boolean shown = true;
    private int step;
    private int mistakes;

    public RepairMenu(GuiManager gui, Player mechanic, Player patient, MechanicManager mechanics) {
        super(gui, mechanic);
        this.patient = patient.getUniqueId();
        this.patientName = patient.getName();
        this.mechanics = mechanics;
        for (int i = 0; i < layout().length(); i++) {
            signature.add(ThreadLocalRandom.current().nextInt(SYMBOLS.size()));
        }
        field = shuffled();
        long now = System.currentTimeMillis();
        shownUntil = now + layout().showSeconds() * 1000L;
        endsAt = now + layout().timeLimitSeconds() * 1000L;
    }

    public UUID patient() {
        return patient;
    }

    public boolean expired() {
        return System.currentTimeMillis() >= endsAt;
    }

    /** Hides the signature when its time is up and keeps the clock running. */
    public void tick(Player mechanic) {
        if (shown && System.currentTimeMillis() >= shownUntil) {
            shown = false;
            render(mechanic);
        } else {
            drawStatus();
        }
    }

    /** Repairing is a mechanic's job, with or without an implant of their own. */
    @Override
    protected boolean requiresAccess() {
        return false;
    }

    @Override
    protected boolean hasSideButtons() {
        return false;
    }

    @Override
    protected Component title(Player viewer) {
        return Text.parse(layout().title(), Placeholder.unparsed("player", patientName));
    }

    @Override
    protected void draw(Player viewer) {
        drawFrame();
        for (int i = 0; i < signature.size(); i++) {
            IconSpec icon = i < step ? layout().solved() : shown ? symbol(signature.get(i)) : layout().hidden();
            set(SIGNATURE_SLOT + i, gui.items().build(icon, number(i + 1)));
        }
        for (int i = 0; i < field.size(); i++) {
            int symbol = field.get(i);
            set(FIELD_ROWS[i / 7] + i % 7, gui.items().build(symbol(symbol)), click -> pick(click.player(), symbol));
        }
        set(layout().scan().slot(), gui.items().build(layout().scan().icon()), click -> {
            if (!shown && !mistake(click.player())) {
                shown = true;
                shownUntil = System.currentTimeMillis() + layout().showSeconds() * 1000L;
                render(click.player());
            }
        });
        drawStatus();
        drawBack(() -> gui.close(viewer));
    }

    private void drawStatus() {
        set(layout().status().slot(), gui.items().build(layout().status().icon(),
                Placeholder.unparsed("left", Long.toString(Math.max(0L, (endsAt - System.currentTimeMillis() + 999L) / 1000L))),
                Placeholder.unparsed("mistakes", Integer.toString(mistakes)),
                Placeholder.unparsed("max", Integer.toString(layout().mistakes()))));
    }

    private void pick(Player mechanic, int symbol) {
        if (step >= signature.size() || expired()) {
            return;
        }
        if (symbol != signature.get(step)) {
            if (!mistake(mechanic)) {
                field = shuffled();
                render(mechanic);
            }
            return;
        }
        step++;
        gui.play(mechanic, layout().right());
        mechanics.progressed(this, step, signature.size());
        if (step == signature.size()) {
            mechanics.solved(mechanic, this);
            return;
        }
        field = shuffled();
        render(mechanic);
    }

    /** @return true when that was one mistake too many and the repair is over */
    private boolean mistake(Player mechanic) {
        mistakes++;
        if (mistakes >= layout().mistakes()) {
            step = signature.size(); // clicks before the window closes no longer count
            mechanics.failed(mechanic, this);
            return true;
        }
        gui.play(mechanic, layout().wrong());
        return false;
    }

    /** Every symbol appears at least three times, so the right one is always there. */
    private static List<Integer> shuffled() {
        List<Integer> symbols = new ArrayList<>();
        for (int i = 0; i < FIELD_ROWS.length * 7; i++) {
            symbols.add(i % SYMBOLS.size());
        }
        Collections.shuffle(symbols, ThreadLocalRandom.current());
        return symbols;
    }

    private IconSpec symbol(int number) {
        IconSpec node = layout().node();
        return new IconSpec(SYMBOLS.get(number), node.name(), node.lore(), Key.key("oculus", "repair/node_" + number),
                node.customModelData(), false, false);
    }

    private static TagResolver number(int value) {
        return Placeholder.unparsed("number", Integer.toString(value));
    }

    private VirusSettings.Repair layout() {
        return gui.settings().virus().repair();
    }
}
