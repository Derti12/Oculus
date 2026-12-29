package derti.oculus.applications.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import derti.oculus.applications.npc.DialogMap.Card;
import derti.oculus.applications.npc.DialogMap.Kind;
import derti.oculus.applications.npc.DialogMap.Target;
import derti.oculus.applications.npc.DialogMap.Wire;
import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Place;
import derti.oculus.config.ThemeSpec;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

/** The dialogue as cards with lines between them. */
class DialogMapTest {

    private static final Path ASSETS = Path.of("resourcepack/assets/oculus");
    private static final ThemeSpec THEME = new ThemeSpec("t", "t", Material.STONE, NamedTextColor.AQUA, NamedTextColor.BLUE, NamedTextColor.GRAY,
            Material.STONE, Material.STONE, 0, 1);

    private static NpcCard talk() {
        return NpcCard.named("Вика").editLines(new Place(NpcCard.START, -1), lines -> lines.add(Line.of("Привет! Ты новенький в городе, верно?")))
                .withAnswer(NpcCard.START, "Расскажи о городе", "Тут был завод.\nПотом его закрыли.", "", true)
                .withAnswer(NpcCard.START, "Кто ты?", "Вика.", NpcCard.AGAIN, false)
                .withAnswer(NpcCard.START, "Пока", "", NpcCard.END, false)
                .withAnswer("Расскажи о городе", "Какой завод?", "Большой.", NpcCard.AGAIN, false);
    }

    private static Set<Target> targets(DialogMap map) {
        Set<Target> targets = new HashSet<>();
        map.cards.forEach(card -> card.rows().forEach(row -> {
            targets.add(row.target());
            row.zones().forEach(zone -> targets.add(zone.target()));
        }));
        return targets;
    }

    @Test
    void anAnswerIsMadeAtOnce() {
        NpcCard card = talk();
        Answer first = card.topic(NpcCard.START).answers().getFirst();
        assertEquals(2, first.reply().size());
        assertEquals("Расскажи о городе", first.then());
        List<Answer> more = card.topic(first.then()).answers();
        assertEquals(List.of("Какой завод?", "Спросить о другом"), more.stream().map(Answer::text).toList());
        assertEquals(NpcCard.BACK, more.getLast().then());
    }

    @Test
    void branchesAreCards() {
        DialogMap map = new DialogMap(talk(), NpcCard.START);
        assertEquals(List.of(0, 1, 2, 1), map.cards.stream().map(Card::column).toList());
        assertEquals(3, map.wires.size());
        Set<Target> targets = targets(map);
        for (Target target : List.of(new Target(Kind.LINE, NpcCard.START, -1, 0), new Target(Kind.LINE, NpcCard.START, 0, 1),
                new Target(Kind.ANSWER, "Расскажи о городе", 0, 0), new Target(Kind.NEW_ANSWER, "Расскажи о городе", -1, 0),
                new Target(Kind.NEW_LINE, NpcCard.START, 2, 0), new Target(Kind.AFTER, NpcCard.START, 2, 0),
                new Target(Kind.ASK, NpcCard.START, 1, 0), new Target(Kind.SHOW, "Расскажи о городе", -1, 0))) {
            assertTrue(targets.contains(target), target.toString());
        }
        assertEquals("Тут был завод.", new DialogMap(talk(), "Расскажи о городе").cards.getFirst().rows().get(1).zones().getFirst().text());
        assertEquals(List.of(), DialogMap.lost(talk()));
        assertEquals(List.of("Склад"), DialogMap.lost(talk().withTopic("Склад", NpcCard.Topic.EMPTY)));
        assertEquals(1, new DialogMap(NpcCard.named("Никто"), NpcCard.START).cards.size());
    }

    /** Whatever somebody writes: cards do not overlap, wires do not cross, and every line of text is equally wide. */
    @Test
    void anyDialogueCanBeDrawn() throws Exception {
        Map<Integer, Integer> widths = widths();
        Random random = new Random(7);
        boolean cut = false;
        for (int round = 0; round < 60; round++) {
            NpcCard card = NpcCard.named("Кто-то");
            List<String> topics = new ArrayList<>(List.of(NpcCard.START, "Щит", "Жук", "Йод", "нет такой"));
            for (int i = 0; i < 4 + round; i++) {
                String topic = topics.get(random.nextInt(topics.size()));
                if (card.topic(topic).answers().size() < NpcCard.MAX_ANSWERS) {
                    boolean more = random.nextInt(3) == 0;
                    String then = List.of(NpcCard.AGAIN, NpcCard.BACK, NpcCard.END, "Щит", "Жук", "Йод", "нет такой").get(random.nextInt(7));
                    card = card.withAnswer(topic, "Ответ № " + i + " щ".repeat(random.nextInt(12)), "Слова и ещё слова\n".repeat(random.nextInt(8)), then, more);
                    if (more) {
                        topics.add(card.topicNames().getLast());
                    }
                }
            }
            DialogMap map = new DialogMap(card, NpcCard.START);
            cut |= map.cut;
            for (int gap = 0; gap < DialogMap.COLUMNS - 1; gap++) {
                int number = gap;
                List<Wire> wires = map.wires.stream().filter(wire -> wire.column() == number).sorted(java.util.Comparator.comparingInt(Wire::from)).toList();
                int[] lanes = DialogMap.lanes(wires);
                for (int i = 0; i < wires.size(); i++) {
                    for (int j = i + 1; j < wires.size(); j++) {
                        assertTrue(wires.get(i).to() < wires.get(j).to(), "the same order");
                        assertFalse(crosses(wires.get(i), lanes[i], wires.get(j), lanes[j]) || crosses(wires.get(j), lanes[j], wires.get(i), lanes[i]),
                                "wires cross: " + wires.get(i) + " " + wires.get(j));
                    }
                }
            }
            for (int column = 0; column < DialogMap.COLUMNS; column++) {
                int number = column;
                int end = -1;
                for (Card each : map.cards.stream().filter(one -> one.column() == number).sorted(java.util.Comparator.comparingInt(Card::top)).toList()) {
                    assertTrue(each.top() > end, "cards overlap");
                    end = each.top() + each.rows().size();
                }
                assertTrue(end <= DialogMap.MAX_ROWS);
            }
            int[] row = {0};
            measure(map.draw(THEME, target -> ClickEvent.runCommand("x")), widths, row);
            assertEquals(DialogMap.WIDTH, row[0]);
        }
        assertTrue(cut, "one of them was too long");
    }

    private static Card card(DialogMap map, String topic, int answer) {
        return map.cards.stream().filter(card -> card.from().equals(new Place(topic, answer))).findFirst().orElseThrow();
    }

    /** A card goes where it is put, and nothing else moves unless it is in the way. */
    @Test
    void cardsCanBeMoved() {
        String town = "Расскажи о городе";
        NpcCard talk = talk();
        DialogMap before = new DialogMap(talk, NpcCard.START);
        assertFalse(talk.arranged(NpcCard.START));
        assertEquals(Map.of(), before.moved(new Place("нет", 0), 0, 0));

        NpcCard far = talk.withSpots(NpcCard.START, before.moved(new Place(NpcCard.START, 0), 0, 20));
        DialogMap after = new DialogMap(far, NpcCard.START);
        assertTrue(far.arranged(NpcCard.START) && !far.arranged(town));
        assertEquals(List.of(0, 20), List.of(card(after, NpcCard.START, 0).column(), card(after, NpcCard.START, 0).top()));
        for (Card each : before.cards) {
            if (!each.from().equals(new Place(NpcCard.START, 0))) {
                Card now = card(after, each.from().topic(), each.from().answer());
                assertEquals(List.of(each.column(), each.top()), List.of(now.column(), now.top()));
            }
        }
        // On another one: that one goes below.
        Card other = card(after, NpcCard.START, 1);
        DialogMap pushed = new DialogMap(far.withSpots(NpcCard.START, after.moved(new Place(NpcCard.START, 0), 1, other.top() + 2)), NpcCard.START);
        Card first = card(pushed, NpcCard.START, 0);
        assertEquals(other.top(), first.top());
        assertEquals(first.top() + first.rows().size() + 1, card(pushed, NpcCard.START, 1).top());

        // What is new finds a place, also after a card in the last column that was put to the left.
        far = far.withSpots(NpcCard.START, after.moved(new Place(town, 0), 1, 30));
        NpcCard more = far.withQuestion(town, 0, "И что?").withAnswer("Какой завод?", "Правда?", "Да.", NpcCard.END, false);
        assertEquals(before.cards.size() + 1, new DialogMap(more, NpcCard.START).cards.size());
        NpcCard read = NpcCard.read(written(more));
        assertEquals(more.topics(), read.topics());
        assertFalse(more.withSpots(NpcCard.START, Map.of()).arranged(NpcCard.START));
        assertEquals("x", NpcCard.read(Map.of("dialogue", Map.of(NpcCard.START, Map.of("map", List.of(1), "answers", List.of(Map.of("text", "x", "map", "y"))))))
                .topic(NpcCard.START).answers().getFirst().text());
    }

    private static Map<String, Object> written(NpcCard card) {
        Map<String, Object> entry = new HashMap<>();
        card.write(entry);
        return entry;
    }

    /** However they are put, they never lie on each other, and lines of the text are equally wide. */
    @Test
    void anyPlaceIsAllowed() throws Exception {
        Map<Integer, Integer> widths = widths();
        Random random = new Random(3);
        NpcCard card = talk();
        for (int i = 0; i < 3; i++) {
            card = card.withQuestion(NpcCard.START, 1, "Вопрос " + i).withAnswer("Какой завод?", "Ответ " + i, "Слова", NpcCard.AGAIN, i == 1);
        }
        for (int i = 0; i < 300; i++) {
            DialogMap map = new DialogMap(card, NpcCard.START);
            Card any = map.cards.get(random.nextInt(map.cards.size()));
            int column = random.nextInt(DialogMap.COLUMNS);
            int row = random.nextInt(i % 2 == 0 ? 30 : DialogMap.MAX_ROWS);
            card = card.withSpots(NpcCard.START, map.moved(any.from(), column, row));
            DialogMap now = new DialogMap(card, NpcCard.START);
            assertEquals(map.cards.size(), now.cards.size(), "none is lost");
            Card moved = card(now, any.from().topic(), any.from().answer());
            assertEquals(column, moved.column());
            for (Card one : now.cards) {
                for (Card two : now.cards) {
                    assertTrue(one == two || one.column() != two.column() || one.top() > two.top() + two.rows().size() || two.top() > one.top() + one.rows().size());
                }
            }
            for (int each = 0; each < DialogMap.COLUMNS; each++) {
                int number = each;
                List<Wire> wires = now.wires.stream().filter(wire -> wire.column() == number).sorted(java.util.Comparator.comparingInt(Wire::from)).toList();
                int[] lanes = DialogMap.lanes(wires);
                for (int a = 0; a < lanes.length; a++) {
                    for (int b = 0; b < a; b++) {
                        assertTrue(lanes[a] != lanes[b] || Math.max(wires.get(a).from(), wires.get(a).to()) < Math.min(wires.get(b).from(), wires.get(b).to())
                                || Math.max(wires.get(b).from(), wires.get(b).to()) < Math.min(wires.get(a).from(), wires.get(a).to()), "wires lie on each other");
                    }
                }
            }
            int[] width = {0};
            measure(new DialogMap(card, NpcCard.START, any.from()).draw(THEME, target -> ClickEvent.runCommand("x")), widths, width);
            assertEquals(DialogMap.WIDTH, width[0]);
        }
    }

    /** Whether a horizontal part of {@code a} meets the vertical one of {@code b}. */
    private static boolean crosses(Wire a, int lane, Wire b, int other) {
        int top = Math.min(b.from(), b.to());
        int bottom = Math.max(b.from(), b.to());
        return a.from() >= top && a.from() <= bottom && other <= lane || a.to() >= top && a.to() <= bottom && other >= lane;
    }

    private static Map<Integer, Integer> widths() throws Exception {
        Map<Integer, Integer> widths = new HashMap<>();
        for (JsonElement element : JsonParser.parseString(Files.readString(ASSETS.resolve("font/map.json"))).getAsJsonObject().getAsJsonArray("providers")) {
            JsonObject provider = element.getAsJsonObject();
            if (provider.has("advances")) {
                provider.getAsJsonObject("advances").entrySet().forEach(each -> widths.put(each.getKey().codePointAt(0), each.getValue().getAsInt()));
            } else {
                widths.put(provider.getAsJsonArray("chars").get(0).getAsString().codePointAt(0),
                        ImageIO.read(ASSETS.resolve("textures/" + provider.get("file").getAsString().substring(7)).toFile()).getWidth() + 1);
            }
        }
        return widths;
    }

    /** @param row width of the line so far */
    private static void measure(Component text, Map<Integer, Integer> widths, int[] row) {
        String content = ((TextComponent) text).content();
        if (content.equals("\n")) {
            assertEquals(DialogMap.WIDTH, row[0]);
            row[0] = 0;
        } else if (text.font() == null) {
            row[0] += TalkText.width(content);
        } else {
            for (int code : content.codePoints().toArray()) {
                assertNotNull(widths.get(code), "no glyph " + Integer.toHexString(code));
                row[0] += widths.get(code);
                assertTrue(row[0] <= DialogMap.WIDTH + 1, "the game would divide the line"); // the window has room for 2 more
            }
        }
        text.children().forEach(child -> measure(child, widths, row));
    }
}
