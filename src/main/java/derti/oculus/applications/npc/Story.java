package derti.oculus.applications.npc;

import java.util.Locale;
import java.util.function.Supplier;

/** Somebody from the story of the server with a body and a dialogue of their own: {@code /onpc story <name>}. */
public enum Story {
    MECHANIC("Механик", "механику", () -> NpcCard.MECHANIC),
    MERCHANT("Торговец", "торговцу", NpcCard::merchant),
    GERBI("Герби", "Герби", NpcCard::gerbi),
    AMELIE("Амелия Роше", "Амелии", Amelie::card),
    BROKER("Брокер", "Брокеру", Broker::card);

    private final String label;
    private final String whom;
    private final Supplier<NpcCard> card;

    Story(String label, String whom, Supplier<NpcCard> card) {
        this.label = label;
        this.whom = whom;
        this.card = card;
    }

    /** As it is typed. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public NpcCard card() {
        return card.get();
    }

    /** What the admin is told. */
    public String placed() {
        return label + ": на месте, NPC выбран. Поговорить – ПКМ, настроить – присесть и ПКМ по " + whom + ".";
    }
}
