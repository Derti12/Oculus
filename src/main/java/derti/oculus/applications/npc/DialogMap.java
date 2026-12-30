package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Place;
import derti.oculus.applications.npc.NpcCard.Spot;
import derti.oculus.applications.npc.NpcCard.Topic;
import derti.oculus.config.ThemeSpec;
import derti.oculus.hud.HudPlates;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import org.jspecify.annotations.Nullable;

/**
 * The dialogue of an NPC as cards: what he says, below it the answers, and from every answer a line to the card with what
 * comes after it. It is one long text for a window of the game, in which everything can be clicked; the pictures are in
 * the {@code oculus:map} font, drawn by {@code tools/Flow.java}.
 */
final class DialogMap {

    static final int CARD = 120;
    static final int GAP = 22;
    static final int COLUMNS = 3;
    /** To the right of the last column, for wires that go back. */
    private static final int MARGIN = 10;
    /** Fits into the narrowest usual window. */
    static final int WIDTH = COLUMNS * CARD + (COLUMNS - 1) * GAP + MARGIN;
    /** Lines of text; branches that would be lower are opened on their own. */
    static final int MAX_ROWS = 160;
    /** Empty lines below, while a card is moved. */
    private static final int SPARE = 15;
    /** Lines of the dialogue that a card shows of one place, and what a line may take. */
    private static final int SPEECH = 5;
    private static final int LINE_ROWS = 2;

    private static final int TEXT_X = 6;
    private static final int ROOM = CARD - 2 * TEXT_X;
    private static final int ANSWER_X = 10;
    private static final int SIGN = 9;
    private static final int BUTTON = 56;
    private static final int ARROW = 4;

    private static final Key FONT = Key.key("oculus", "map");
    private static final int HEAD = 0xE000;
    private static final int ROW = 0xE001;
    private static final int ANSWER = 0xE002;
    private static final int FOOT = 0xE003;
    private static final int BUTTON_GLYPH = 0xE004;
    private static final int AGAIN = 0xE010;
    private static final int BACK = 0xE011;
    private static final int END = 0xE012;
    private static final int ELSEWHERE = 0xE013;
    private static final int DEEPER = 0xE014;
    private static final int MORE = 0xE015;
    private static final int FOCUS = 0xE016;
    private static final int WALK = 0xE017;
    private static final int WAIT = 0xE018;
    private static final int PLATE = 0xE019;
    private static final int GRIP = 0xE01A;
    private static final int SLOT = 0xE005;
    private static final int WIRE = 0xE020;
    private static final int DOWN = 0xE028;
    private static final int ARROW_GLYPH = 0xE02C;
    private static final int ARROW_BACK = 0xE02D;

    enum Kind {
        /** Windows with what is there already. */
        TOPIC, ANSWER, LINE, AFTER,
        /** Something new. */
        NEW_LINE, NEW_ANSWER, ASK,
        /** Another part of the map. */
        SHOW,
        /** A card is taken, and put somewhere: {@code line} is the row, and the column times {@link #MAX_ROWS} more. */
        GRAB, DROP
    }

    /** What a click means. @param answer -1: the topic itself */
    record Target(Kind kind, String topic, int answer, int line) {

        Place place() {
            return new Place(topic, answer);
        }
    }

    private enum Tone { WHITE, GRAY, ACCENT, SOFT }

    /** A part of a row with a meaning of its own. @param glyph 0: only text */
    record Zone(int x, int glyph, int width, String text, Tone tone, @Nullable Target target, String tip) {
    }

    record Row(int back, @Nullable Target target, String tip, List<Zone> zones) {

        /** The same, but wherever it is clicked, it means one thing. */
        private Row only(Target other, String why) {
            return new Row(back, other, why, zones.stream().map(zone ->
                    new Zone(zone.x(), zone.glyph(), zone.width(), zone.text(), zone.tone(), null, "")).toList());
        }
    }

    /** @param from the answer it belongs to; for the first one the topic itself */
    record Card(Place from, int column, int top, List<Row> rows) {
    }

    /** From an answer to its card, wherever that is. */
    record Wire(int column, int from, int target, int to) {
    }

    /** A card while its place is looked for. */
    private static final class Node {

        private final Place from;
        private final int column;
        private final @Nullable Spot spot;
        private final List<Row> rows = new ArrayList<>();
        /** The topic with the answers; {@code null}: only a reply. */
        private @Nullable String topic;
        /** Row of the first answer. */
        private int first;
        /** The card after every answer, if there is one. */
        private @Nullable Node[] next = {};
        private int top = -1;

        private Node(Place from, int column, @Nullable Spot spot) {
            this.from = from;
            this.column = spot == null ? column : spot.column();
            this.spot = spot;
        }

        private boolean over(int row, int size) {
            return row <= top + rows.size() && top <= row + size;
        }
    }

    private final NpcCard npc;
    private final String root;
    private final @Nullable Place moving;
    private final Set<String> drawn = new HashSet<>();
    /** Below the last card of a column that has found its place on its own. */
    private final int[] free = new int[COLUMNS];
    private final List<Node> placed = new ArrayList<>();
    final List<Card> cards = new ArrayList<>();
    final List<Wire> wires = new ArrayList<>();
    /** Whether something is only marked, because there was no place below. */
    boolean cut;

    DialogMap(NpcCard npc, String root) {
        this(npc, root, null);
    }

    /** @param root the topic on the left @param moving the card that is taken: every click puts it somewhere */
    DialogMap(NpcCard npc, String root, @Nullable Place moving) {
        this.npc = npc;
        this.root = root;
        this.moving = moving;
        drawn.add(root);
        Node first = new Node(new Place(root, -1), 0, npc.topic(root).spot());
        topic(first, root, npc.parent(root));
        List<Node> put = new ArrayList<>();
        collect(first, put);
        // First what somebody has put somewhere, from above: a card that has become longer pushes the ones below it.
        put.stream().filter(node -> node.spot != null).sorted(java.util.Comparator.comparingInt(node -> node.spot.row())).forEach(node ->
                put(node, node.spot.row()));
        place(first, 0);
        drawn.clear();
        finish(first);
    }

    /** Topics that cannot be reached from the beginning. */
    static List<String> lost(NpcCard npc) {
        Set<String> found = new HashSet<>(Set.of(NpcCard.START));
        List<String> open = new ArrayList<>(found);
        while (!open.isEmpty()) {
            for (Answer answer : npc.topic(open.removeLast()).answers()) {
                if (NpcCard.leads(answer) && found.add(answer.then())) {
                    open.add(answer.then());
                }
            }
        }
        return npc.topicNames().stream().filter(name -> !found.contains(name)).toList();
    }

    // ── places ───────────────────────────────────────────────────

    private static void collect(Node node, List<Node> to) {
        to.add(node);
        for (Node next : node.next) {
            if (next != null) {
                collect(next, to);
            }
        }
    }

    /** The first room in its column from a row on. */
    private void put(Node node, int from) {
        int top = from;
        for (int i = 0; i < placed.size(); i++) {
            Node other = placed.get(i);
            if (other.column == node.column && other.over(top, node.rows.size())) {
                top = other.top + other.rows.size() + 1;
                i = -1;
            }
        }
        if (top + node.rows.size() <= MAX_ROWS || placed.isEmpty()) {
            node.top = top;
            placed.add(node);
        } else if (from > 0 && node.spot != null) {
            put(node, 0);
        }
    }

    /** Everything that has no place yet; a card first, then what comes after it. */
    private void place(Node node, int want) {
        if (node.top < 0 && node.spot == null) {
            put(node, Math.max(want, free[node.column]));
            free[node.column] = Math.max(free[node.column], node.top + node.rows.size() + 1);
        }
        if (node.top < 0) {
            cut = true;
            return;
        }
        long children = java.util.Arrays.stream(node.next).filter(java.util.Objects::nonNull).count();
        for (int i = 0; i < node.next.length; i++) {
            if (node.next[i] != null) {
                place(node.next[i], children == 1 ? node.top + node.first + i : node.top);
            }
        }
    }

    private void finish(Node node) {
        cards.add(new Card(node.from, node.column, node.top, node.rows));
        List<Node> next = new ArrayList<>();
        for (Node each : node.next) {
            if (each != null && each.top >= 0) {
                next.add(each);
            }
        }
        if (node.topic != null) {
            drawn.add(node.topic);
        }
        for (Node each : next) {
            finish(each);
        }
        if (node.from.answer() < 0) { // the last one: everything that is drawn is known
            List<Node> all = new ArrayList<>();
            collect(node, all);
            all.stream().filter(each -> each.topic != null && each.top >= 0 && drawn.contains(each.topic)).forEach(this::answers);
        }
    }

    private void answers(Node node) {
        List<Answer> answers = npc.topic(node.topic).answers();
        for (int i = 0; i < answers.size(); i++) {
            Node next = node.next[i];
            boolean wired = next != null && next.top >= 0;
            if (wired) {
                wires.add(new Wire(node.column, node.top + node.first + i, next.column, next.top));
            }
            node.rows.set(node.first + i, answer(new Place(node.topic, i), answers.get(i), wired));
        }
    }

    /**
     * Where all cards are when one of them is put somewhere. The others stay where they are; only those that are in the way go
     * further down.
     */
    Map<Place, Spot> moved(Place which, int column, int row) {
        Map<Place, Spot> spots = new HashMap<>();
        Card card = cards.stream().filter(each -> each.from().equals(which)).findFirst().orElse(null);
        if (card == null) {
            return spots;
        }
        int top = Math.min(row, MAX_ROWS - card.rows().size());
        List<Card> others = cards.stream().filter(each -> each != card && each.column() == column)
                .sorted(java.util.Comparator.comparingInt(Card::top)).toList();
        for (Card other : others) { // on another card: instead of it; right below one: with a line between them
            int end = other.top() + other.rows().size();
            top = top >= other.top() && top < end ? other.top() : top == end ? end + 1 : top;
        }
        cards.forEach(each -> spots.put(each.from(), new Spot(each.column(), each.top())));
        spots.put(which, new Spot(column, top));
        int end = top + card.rows().size() + 1;
        for (Card other : others) {
            if (other.top() + other.rows().size() >= top && other.top() < end) {
                spots.put(other.from(), new Spot(column, end));
                end += other.rows().size() + 1;
            }
        }
        return spots;
    }

    // ── cards ────────────────────────────────────────────────────

    /** @param from the answer that led here; its reply is a part of the card */
    private void topic(Node node, String id, @Nullable Place from) {
        node.topic = id;
        Topic topic = npc.topic(id);
        List<Row> rows = node.rows;
        boolean start = node.from.answer() < 0;
        Answer asked = from == null ? null : npc.topic(from.topic()).answers().get(from.answer());
        String title = asked == null ? NpcEditor.topicLabel(id) : words(asked.text());
        Target open = asked == null ? new Target(Kind.TOPIC, id, -1, 0) : new Target(Kind.ANSWER, from.topic(), from.answer(), 0);
        rows.add(new Row(HEAD, open, asked == null ? "Тема «" + title + "»: всё о ней" : "Ответ игрока: " + title + "\nНажми, чтобы изменить",
                head(node, title, start ? null : new Zone(0, FOCUS, SIGN, "", Tone.ACCENT, new Target(Kind.SHOW, id, -1, 0), "Показать только эту ветку"))));
        if (from != null) {
            speech(rows, npc.lines(from), from);
        }
        speech(rows, topic.lines(), new Place(id, -1));
        // The words belong to the topic if it has some; otherwise to the answer, so they are not repeated when the player comes back.
        Place words = from == null || !topic.lines().isEmpty() ? new Place(id, -1) : from;
        if (rows.size() == 1) {
            rows.add(new Row(ROW, target(Kind.NEW_LINE, words), "Написать, что он скажет", List.of(text(TEXT_X, "Пока молчит", ROOM, Tone.GRAY))));
        }
        node.first = rows.size();
        List<Answer> answers = topic.answers();
        node.next = new Node[answers.size()];
        for (int i = 0; i < answers.size(); i++) {
            Answer answer = answers.get(i);
            Spot spot = answer.spots().get(root);
            if (spot != null || node.column < COLUMNS - 1) { // to the right, or wherever it was put
                boolean leads = NpcCard.leads(answer) && drawn.add(answer.then());
                if (leads || !answer.reply().isEmpty()) {
                    node.next[i] = new Node(new Place(id, i), node.column + 1, spot);
                    node.next[i].topic = leads ? answer.then() : null;
                }
            }
            rows.add(new Row(ANSWER, new Target(Kind.ANSWER, id, i, 0), "", List.of()));
        }
        rows.add(foot(new Zone(0, 0, 0, "+ Реплика", Tone.ACCENT, target(Kind.NEW_LINE, words), "Что ещё он скажет"),
                answers.size() < NpcCard.MAX_ANSWERS ? new Zone(0, 0, 0, "+ Ответ", Tone.ACCENT, new Target(Kind.NEW_ANSWER, id, -1, 0),
                        "Что ещё сможет сказать игрок") : null));
        for (Node next : node.next) {
            if (next != null && next.topic != null) {
                topic(next, next.topic, next.from);
            } else if (next != null) {
                reply(next);
            }
        }
    }

    /** The title and what can be done with the card itself. */
    private static List<Zone> head(Node node, String title, @Nullable Zone more) {
        int end = CARD - 3 - SIGN;
        List<Zone> zones = new ArrayList<>();
        zones.add(new Zone(end, GRIP, SIGN, "", Tone.ACCENT, target(Kind.GRAB, node.from), "Передвинуть: нажми сюда, потом на новое место"));
        if (more != null) {
            zones.add(new Zone(end -= SIGN + 2, more.glyph(), more.width(), "", more.tone(), more.target(), more.tip()));
        }
        zones.addFirst(text(TEXT_X, title, end - TEXT_X - 2, Tone.ACCENT));
        return zones;
    }

    /** What he says to an answer that has no questions of its own. */
    private void reply(Node node) {
        Place place = node.from;
        Answer answer = npc.topic(place.topic()).answers().get(place.answer());
        List<Row> rows = node.rows;
        String title = words(answer.text());
        rows.add(new Row(HEAD, target(Kind.ANSWER, place), "Ответ игрока: " + title + "\nНажми, чтобы изменить", head(node, title, null)));
        speech(rows, answer.reply(), place);
        rows.add(new Row(ROW, target(Kind.AFTER, place), "Потом: " + NpcEditor.then(npc, answer) + "\nНажми, чтобы выбрать другое", List.of(
                new Zone(TEXT_X - 1, sign(answer), SIGN, "", Tone.SOFT, null, ""), text(TEXT_X + SIGN + 1, after(answer), ROOM - SIGN - 1, Tone.SOFT))));
        boolean own = !NpcCard.leads(answer);
        rows.add(foot(new Zone(0, 0, 0, "+ Реплика", Tone.ACCENT, target(Kind.NEW_LINE, place), "Что ещё он скажет"),
                own ? new Zone(0, 0, 0, "+ Вопрос", Tone.ACCENT, target(Kind.ASK, place), "Пусть игрок расспросит об этом подробнее") : null));
    }

    private Row answer(Place place, Answer answer, boolean wired) {
        String all = words(answer.text());
        String tip = "Ответ игрока: " + all + (answer.action().isEmpty() ? "" : "\nДействие: " + NpcEditor.action(answer.action())) + NpcEditor.terms(answer)
                + "\nПотом: " + NpcEditor.then(npc, answer);
        List<Zone> zones = new ArrayList<>();
        int end = CARD - 4;
        if (!wired) {
            boolean leads = NpcCard.leads(answer);
            boolean deeper = leads && !drawn.contains(answer.then());
            zones.add(new Zone(end -= SIGN, deeper ? DEEPER : sign(answer), SIGN, "", Tone.ACCENT,
                    leads ? new Target(Kind.SHOW, answer.then(), -1, 0) : target(Kind.AFTER, place),
                    leads ? (deeper ? "Дальше есть ещё карточки. Нажми, чтобы показать" : "Ведёт сюда: " + NpcEditor.then(npc, answer))
                            : "Потом: " + NpcEditor.then(npc, answer) + "\nНажми, чтобы выбрать другое"));
            if (answer.reply().isEmpty()) {
                zones.add(new Zone(end -= SIGN, MORE, SIGN, "", Tone.ACCENT, target(Kind.NEW_LINE, place), "Написать, что NPC на это скажет"));
            } else {
                zones.add(new Zone(end -= SIGN, PLATE, SIGN, "", Tone.ACCENT, target(Kind.ANSWER, place), said(answer.reply())));
            }
        }
        zones.addFirst(text(ANSWER_X, all, end - ANSWER_X - 1, Tone.WHITE));
        return new Row(ANSWER, target(Kind.ANSWER, place), tip, zones);
    }

    private static Row foot(Zone left, @Nullable Zone right) {
        List<Zone> zones = new ArrayList<>();
        int x = 3;
        for (Zone zone : right == null ? List.of(left) : List.of(left, right)) {
            zones.add(new Zone(x, BUTTON_GLYPH, BUTTON, "", Tone.SOFT, zone.target(), zone.tip()));
            zones.add(new Zone(x + (BUTTON - TalkText.width(zone.text())) / 2 + 1, 0, 0, zone.text(), zone.tone(), zone.target(), zone.tip()));
            x += BUTTON + 2;
        }
        return new Row(FOOT, null, "", zones);
    }

    private static void speech(List<Row> rows, List<Line> lines, Place place) {
        int shown = lines.size() > SPEECH ? SPEECH - 1 : lines.size();
        for (int i = 0; i < shown; i++) {
            Line line = lines.get(i);
            Target target = new Target(Kind.LINE, place.topic(), place.answer(), i);
            String tip = NpcEditor.tip(line);
            int sign = line.walks() ? WALK : line.step() != null ? WAIT : line.plate() != null ? PLATE : 0;
            int x = sign == 0 ? TEXT_X : TEXT_X + SIGN + 1;
            String said = line.step() != null ? NpcEditor.step(line.step())
                    : (line.player() ? "Игрок: " : "") + (line.text().isBlank() ? line.plate() == null ? "(пусто)" : NpcEditor.plate(line.plate()) : line.text());
            Tone tone = line.step() != null ? Tone.SOFT : line.player() ? Tone.GRAY : Tone.WHITE;
            for (String part : wrap(said, CARD - TEXT_X - x)) {
                List<Zone> zones = new ArrayList<>();
                if (sign != 0) {
                    zones.add(new Zone(TEXT_X - 1, sign, SIGN, "", Tone.ACCENT, target, tip));
                    sign = 0;
                }
                zones.add(text(x, part, CARD - TEXT_X - x, tone));
                rows.add(new Row(ROW, target, tip, zones));
            }
        }
        if (shown < lines.size()) {
            rows.add(new Row(ROW, target(place.answer() < 0 ? Kind.TOPIC : Kind.ANSWER, place), said(lines.subList(shown, lines.size())),
                    List.of(text(TEXT_X, "… ещё " + (lines.size() - shown), ROOM, Tone.GRAY))));
        }
    }

    private static Target target(Kind kind, Place place) {
        return new Target(kind, place.topic(), place.answer(), 0);
    }

    private static String said(List<Line> lines) {
        return String.join("\n", lines.stream().map(line -> line.step() != null ? "* " + NpcEditor.step(line.step()) : line.text()).toList());
    }

    private static String words(String text) {
        return text.isBlank() ? "(пусто)" : text;
    }

    private int sign(Answer answer) {
        return switch (answer.then()) {
            case NpcCard.AGAIN -> AGAIN;
            case NpcCard.BACK -> BACK;
            case NpcCard.END -> END;
            default -> ELSEWHERE;
        };
    }

    private String after(Answer answer) {
        return switch (answer.then()) {
            case NpcCard.AGAIN -> "снова вопросы";
            case NpcCard.BACK -> "назад";
            case NpcCard.END -> "конец";
            default -> NpcEditor.topicLabel(answer.then());
        };
    }

    private static Zone text(int x, String text, int room, Tone tone) {
        return new Zone(x, 0, 0, TalkText.cut(text, room), tone, null, "");
    }

    /** At most {@link #LINE_ROWS} rows, divided between words if it can be. */
    static List<String> wrap(String text, int room) {
        List<String> rows = new ArrayList<>();
        String left = text.strip().replaceAll("\\s+", " ");
        while (rows.size() < LINE_ROWS - 1 && TalkText.width(left) > room) {
            int end = left.length();
            while (TalkText.width(left.substring(0, end)) > room) {
                end--;
            }
            int space = left.lastIndexOf(' ', end);
            end = space > 0 ? space : end;
            rows.add(left.substring(0, end));
            left = left.substring(end).strip();
        }
        rows.add(TalkText.cut(left, room));
        return rows;
    }

    // ── wires ────────────────────────────────────────────────────

    /**
     * Where every wire of a gap goes up or down, counted from the left. As long as answers and their cards have the same
     * order, wires never cross: those that go down are the further to the right the higher they are, those that go up the other
     * way round. Wires never lie on each other, wherever the cards are.
     */
    static int[] lanes(List<Wire> wires) {
        int[] lanes = new int[wires.size()];
        List<Integer> order = new ArrayList<>();
        for (int i = wires.size() - 1; i >= 0; i--) {
            if (down(wires.get(i))) {
                order.add(i);
            }
        }
        for (int i = 0; i < wires.size(); i++) {
            if (!down(wires.get(i))) {
                order.add(i);
            }
        }
        for (int at = 0; at < order.size(); at++) {
            Wire wire = wires.get(order.get(at));
            Set<Integer> taken = new HashSet<>();
            int lane = 0;
            for (int other : order.subList(0, at)) {
                if (touch(wire, wires.get(other))) {
                    taken.add(lanes[other]);
                    lane = down(wire) == down(wires.get(other)) ? Math.max(lane, lanes[other] + 1) : lane;
                }
            }
            while (taken.contains(lane)) {
                lane++;
            }
            lanes[order.get(at)] = lane;
        }
        return lanes;
    }

    private static boolean down(Wire wire) {
        return wire.to() > wire.from();
    }

    private static boolean touch(Wire a, Wire b) {
        return Math.min(a.from(), a.to()) <= Math.max(b.from(), b.to()) && Math.min(b.from(), b.to()) <= Math.max(a.from(), a.to());
    }

    // ── text ─────────────────────────────────────────────────────

    /** One line of the text; it always ends at {@link #WIDTH}, because the game centers every line. */
    private static final class Pen {

        private final TextComponent.Builder line = Component.text();
        private TextComponent.Builder part = line;
        private int x;

        private void glyph(int at, int code, int width, TextColor color) {
            part.append(Component.text(HudPlates.shift(at - x) + Character.toString(code), color).font(FONT));
            x = at + width + 1;
        }

        private void text(int at, String text, TextColor color) {
            move(at);
            part.append(Component.text(text, color));
            x = at + TalkText.width(text);
        }

        private void move(int at) {
            if (at != x) {
                part.append(Component.text(HudPlates.shift(at - x)).font(FONT));
                x = at;
            }
        }

        /** Everything {@code draw} adds can be clicked and explains itself. */
        private void zone(@Nullable ClickEvent click, String tip, Runnable draw) {
            TextComponent.Builder outer = part;
            part = Component.text();
            draw.run();
            part.clickEvent(click);
            part.hoverEvent(tip.isEmpty() ? null : HoverEvent.showText(Component.text(tip, NamedTextColor.GRAY)));
            outer.append(part.build());
            part = outer;
        }
    }

    /** @param click what the client sends for a target; asked once for each */
    Component draw(ThemeSpec theme, Function<Target, ClickEvent> click) {
        Map<Target, ClickEvent> clicks = new HashMap<>();
        Function<@Nullable Target, @Nullable ClickEvent> known = target -> target == null ? null : clicks.computeIfAbsent(target, click);
        int height = cards.stream().mapToInt(card -> card.top() + card.rows().size()).max().orElse(0);
        List<int[]> lanes = new ArrayList<>();
        List<List<Wire>> gaps = new ArrayList<>();
        height = moving == null ? height : Math.min(MAX_ROWS, height + SPARE);
        for (int gap = 0; gap < COLUMNS; gap++) {
            int number = gap;
            List<Wire> here = wires.stream().filter(wire -> wire.column() == number).sorted(java.util.Comparator.comparingInt(Wire::from)).toList();
            gaps.add(here);
            lanes.add(lanes(here));
        }
        TextComponent.Builder result = Component.text().shadowColor(ShadowColor.none());
        for (int row = 0; row < height; row++) {
            Pen pen = new Pen();
            for (int column = 0; column < COLUMNS; column++) { // below the cards, where they pass them
                wires(pen, row, gaps.get(column), lanes.get(column), theme);
            }
            for (int column = 0; column < COLUMNS; column++) {
                int left = left(column);
                Target drop = moving == null ? null : new Target(Kind.DROP, moving.topic(), moving.answer(), column * MAX_ROWS + row);
                boolean empty = true;
                for (Card card : cards) {
                    if (card.column() == column && row >= card.top() && row < card.top() + card.rows().size()) {
                        empty = false;
                        Row each = card.rows().get(row - card.top());
                        boolean taken = card.from().equals(moving);
                        row(pen, left, drop == null ? each : each.only(drop, taken ? "Эту карточку ты двигаешь" : "Поставить вместо этой, а её ниже"),
                                taken ? NamedTextColor.GOLD : theme.primary(), theme, known);
                    }
                }
                if (empty && drop != null) {
                    row(pen, left, new Row(SLOT, drop, "Поставить сюда", List.of()), theme.secondary(), theme, known);
                }
            }
            pen.move(WIDTH);
            result.append(pen.line.build());
            if (row < height - 1) {
                result.append(Component.newline());
            }
        }
        return result.build();
    }

    private static int left(int column) {
        return column * (CARD + GAP);
    }

    private static void row(Pen pen, int left, Row row, TextColor back, ThemeSpec theme, Function<@Nullable Target, @Nullable ClickEvent> click) {
        pen.zone(click.apply(row.target()), row.tip(), () -> {
            pen.glyph(left, row.back(), CARD, back);
            row.zones().stream().filter(zone -> zone.target() == null).forEach(zone -> zone(pen, left, zone, theme));
        });
        for (Zone zone : row.zones()) {
            if (zone.target() != null) {
                pen.zone(click.apply(zone.target()), zone.tip(), () -> zone(pen, left, zone, theme));
            }
        }
    }

    private static void zone(Pen pen, int left, Zone zone, ThemeSpec theme) {
        TextColor color = switch (zone.tone()) {
            case WHITE -> NamedTextColor.WHITE;
            case GRAY -> NamedTextColor.GRAY;
            case ACCENT -> theme.primary();
            case SOFT -> theme.secondary();
        };
        if (zone.glyph() != 0) {
            pen.glyph(left + zone.x(), zone.glyph(), zone.width(), color);
        }
        if (!zone.text().isEmpty()) {
            pen.text(left + zone.x(), zone.text(), color);
        }
    }

    /** One line of the wires that begin in the same column: to a lane, along it, and at the row of the card straight to it. */
    private static void wires(Pen pen, int row, List<Wire> wires, int[] lanes, ThemeSpec theme) {
        int most = java.util.Arrays.stream(lanes).max().orElse(0);
        boolean turns = wires.stream().anyMatch(wire -> wire.target() <= wire.column());
        for (int i = 0; i < wires.size(); i++) {
            Wire wire = wires.get(i);
            if (row < Math.min(wire.from(), wire.to()) || row > Math.max(wire.from(), wire.to())) {
                continue;
            }
            boolean last = wire.column() == COLUMNS - 1;
            int step = last ? 2 : most < 4 ? 4 : most < 8 ? 2 : 1;
            int port = left(wire.column()) + CARD;
            boolean back = wire.target() <= wire.column();
            int lane = port + (turns ? ARROW + 1 : 2) + Math.min(last ? MARGIN - ARROW - 2 : GAP - 2 * ARROW - 3, lanes[i] * step);
            int end = back ? left(wire.target()) + CARD + ARROW : left(wire.target()) - ARROW;
            TextColor color = i % 2 == 0 ? theme.primary() : theme.secondary();
            if (row == wire.from()) {
                across(pen, port, lane + 1, color);
            }
            if (wire.from() != wire.to()) {
                boolean up = row > Math.min(wire.from(), wire.to());
                boolean down = row < Math.max(wire.from(), wire.to());
                pen.glyph(lane, DOWN + (up && down ? 0 : up ? 1 : 2), 1, color);
            }
            if (row == wire.to()) {
                across(pen, Math.min(lane, end), Math.max(lane, end), color);
                pen.glyph(back ? end - ARROW : end, back ? ARROW_BACK : ARROW_GLYPH, ARROW, color);
            }
        }
    }

    private static void across(Pen pen, int from, int to, TextColor color) {
        int at = from;
        while (at < to) {
            int bit = Math.min(4, 31 - Integer.numberOfLeadingZeros(to - at));
            pen.glyph(at, WIRE + bit, 1 << bit, color);
            at += 1 << bit;
        }
    }
}
