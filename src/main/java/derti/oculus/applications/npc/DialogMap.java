package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Place;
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

    static final int CARD = 122;
    static final int GAP = 24;
    static final int COLUMNS = 3;
    /** Fits into the narrowest usual window. */
    static final int WIDTH = COLUMNS * CARD + (COLUMNS - 1) * GAP;
    /** Lines of text; branches that would be lower are opened on their own. */
    static final int MAX_ROWS = 160;
    /** Lines of the dialogue that a card shows of one place, and what a line may take. */
    private static final int SPEECH = 5;
    private static final int LINE_ROWS = 2;

    private static final int TEXT_X = 6;
    private static final int ROOM = CARD - 2 * TEXT_X;
    private static final int ANSWER_X = 10;
    private static final int SIGN = 9;
    private static final int BUTTON = 57;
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
    private static final int WIRE = 0xE020;
    private static final int DOWN = 0xE028;
    private static final int ARROW_GLYPH = 0xE02C;

    enum Kind {
        /** Windows with what is there already. */
        TOPIC, ANSWER, LINE, AFTER,
        /** Something new. */
        NEW_LINE, NEW_ANSWER, ASK,
        /** Another part of the map. */
        SHOW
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
    }

    record Card(int column, int top, List<Row> rows) {
    }

    /** From an answer to a card in the next column. @param gap the one after this column */
    record Wire(int gap, int from, int to) {
    }

    private final NpcCard npc;
    private final Set<String> drawn = new HashSet<>();
    private final int[] free = new int[COLUMNS];
    final List<Card> cards = new ArrayList<>();
    final List<Wire> wires = new ArrayList<>();
    /** Whether something is only marked, because there was no place below. */
    boolean cut;

    /** @param root the topic on the left */
    DialogMap(NpcCard npc, String root) {
        this.npc = npc;
        drawn.add(root);
        topic(root, npc.parent(root), 0, 0);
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

    // ── cards ────────────────────────────────────────────────────

    /** @param want the row where it would like to begin @return where it does, or -1 when there is no place */
    private int put(int column, int want, List<Row> rows) {
        int top = Math.max(want, free[column]);
        if (top + rows.size() > MAX_ROWS && !cards.isEmpty()) {
            cut = true;
            return -1;
        }
        free[column] = top + rows.size() + 1;
        cards.add(new Card(column, top, rows));
        return top;
    }

    /** @param from the answer that led here; its reply is a part of the card */
    private int topic(String id, @Nullable Place from, int column, int want) {
        Topic topic = npc.topic(id);
        List<Row> rows = new ArrayList<>();
        Answer asked = from == null ? null : npc.topic(from.topic()).answers().get(from.answer());
        String title = asked == null ? NpcEditor.topicLabel(id) : words(asked.text());
        List<Zone> head = new ArrayList<>();
        Target open = asked == null ? new Target(Kind.TOPIC, id, -1, 0) : new Target(Kind.ANSWER, from.topic(), from.answer(), 0);
        if (column > 0) {
            head.add(new Zone(CARD - SIGN - 3, FOCUS, SIGN, "", Tone.ACCENT, new Target(Kind.SHOW, id, -1, 0), "Показать только эту ветку"));
        }
        head.addFirst(text(TEXT_X, title, ROOM - (column > 0 ? SIGN : 0), Tone.ACCENT));
        rows.add(new Row(HEAD, open, asked == null ? "Тема «" + title + "»: всё о ней" : "Ответ игрока: " + title + "\nНажми, чтобы изменить", head));
        if (from != null) {
            speech(rows, npc.lines(from), from);
        }
        speech(rows, topic.lines(), new Place(id, -1));
        // The words belong to the topic if it has some; otherwise to the answer, so they are not repeated when the player comes back.
        Place words = from == null || !topic.lines().isEmpty() ? new Place(id, -1) : from;
        if (rows.size() == 1) {
            rows.add(new Row(ROW, target(Kind.NEW_LINE, words), "Написать, что он скажет", List.of(text(TEXT_X, "Пока молчит", ROOM, Tone.GRAY))));
        }
        int first = rows.size();
        List<Answer> answers = topic.answers();
        boolean[] leads = new boolean[answers.size()];
        int children = 0;
        for (int i = 0; i < answers.size(); i++) {
            Answer answer = answers.get(i);
            leads[i] = column < COLUMNS - 1 && NpcCard.leads(answer) && drawn.add(answer.then());
            children += leads[i] || column < COLUMNS - 1 && !answer.reply().isEmpty() ? 1 : 0;
            rows.add(new Row(ANSWER, new Target(Kind.ANSWER, id, i, 0), "", List.of()));
        }
        rows.add(foot(new Zone(0, 0, 0, "+ Реплика", Tone.ACCENT, target(Kind.NEW_LINE, words), "Что ещё он скажет"),
                answers.size() < NpcCard.MAX_ANSWERS ? new Zone(0, 0, 0, "+ Ответ", Tone.ACCENT, new Target(Kind.NEW_ANSWER, id, -1, 0),
                        "Что ещё сможет сказать игрок") : null));
        int top = put(column, want, rows);
        if (top < 0) {
            return top;
        }
        for (int i = 0; i < answers.size(); i++) {
            Answer answer = answers.get(i);
            Place place = new Place(id, i);
            int port = top + first + i;
            int wish = children == 1 ? port : top;
            int child = -1;
            if (leads[i]) {
                child = topic(answer.then(), place, column + 1, wish);
                if (child < 0) {
                    drawn.remove(answer.then());
                }
            } else if (column < COLUMNS - 1 && !answer.reply().isEmpty()) {
                child = reply(place, answer, column + 1, wish);
            }
            if (child >= 0) {
                wires.add(new Wire(column, port, child));
            }
            rows.set(first + i, answer(place, answer, child >= 0));
        }
        return top;
    }

    /** What he says to an answer that has no questions of its own. */
    private int reply(Place place, Answer answer, int column, int want) {
        List<Row> rows = new ArrayList<>();
        String title = words(answer.text());
        rows.add(new Row(HEAD, target(Kind.ANSWER, place), "Ответ игрока: " + title + "\nНажми, чтобы изменить", List.of(text(TEXT_X, title, ROOM, Tone.ACCENT))));
        speech(rows, answer.reply(), place);
        rows.add(new Row(ROW, target(Kind.AFTER, place), "Потом: " + NpcEditor.then(npc, answer) + "\nНажми, чтобы выбрать другое", List.of(
                new Zone(TEXT_X - 1, sign(answer), SIGN, "", Tone.SOFT, null, ""), text(TEXT_X + SIGN + 1, after(answer), ROOM - SIGN - 1, Tone.SOFT))));
        boolean own = !NpcCard.leads(answer);
        rows.add(foot(new Zone(0, 0, 0, "+ Реплика", Tone.ACCENT, target(Kind.NEW_LINE, place), "Что ещё он скажет"),
                own ? new Zone(0, 0, 0, "+ Вопрос", Tone.ACCENT, target(Kind.ASK, place), "Пусть игрок расспросит об этом подробнее") : null));
        return put(column, want, rows);
    }

    private Row answer(Place place, Answer answer, boolean wired) {
        String all = words(answer.text());
        String tip = "Ответ игрока: " + all + (answer.action().isEmpty() ? "" : "\nДействие: " + NpcEditor.action(answer.action()))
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
     * Where every wire of a gap goes up or down, counted from the left. Answers and their cards have the same order, so
     * wires never cross: those that go down are the further to the right the higher they are, those that go up the
     * other way round.
     */
    static int[] lanes(List<Wire> wires) {
        int[] lanes = new int[wires.size()];
        for (int i = wires.size() - 1; i >= 0; i--) {
            for (int j = i + 1; j < wires.size() && down(wires.get(i)); j++) {
                if (down(wires.get(j)) && touch(wires.get(i), wires.get(j))) {
                    lanes[i] = Math.max(lanes[i], lanes[j] + 1);
                }
            }
        }
        for (int i = 0; i < wires.size(); i++) {
            for (int j = 0; j < i && !down(wires.get(i)); j++) {
                if (!down(wires.get(j)) && touch(wires.get(i), wires.get(j))) {
                    lanes[i] = Math.max(lanes[i], lanes[j] + 1);
                }
            }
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
        for (int gap = 0; gap < COLUMNS - 1; gap++) {
            int number = gap;
            List<Wire> here = wires.stream().filter(wire -> wire.gap() == number).sorted(java.util.Comparator.comparingInt(Wire::from)).toList();
            gaps.add(here);
            lanes.add(lanes(here));
        }
        TextComponent.Builder result = Component.text().shadowColor(ShadowColor.none());
        for (int row = 0; row < height; row++) {
            Pen pen = new Pen();
            for (int column = 0; column < COLUMNS; column++) {
                int left = column * (CARD + GAP);
                for (Card card : cards) {
                    if (card.column() == column && row >= card.top() && row < card.top() + card.rows().size()) {
                        row(pen, left, card.rows().get(row - card.top()), theme, known);
                    }
                }
                if (column < COLUMNS - 1) {
                    wires(pen, left + CARD, row, gaps.get(column), lanes.get(column), theme);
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

    private static void row(Pen pen, int left, Row row, ThemeSpec theme, Function<@Nullable Target, @Nullable ClickEvent> click) {
        pen.zone(click.apply(row.target()), row.tip(), () -> {
            pen.glyph(left, row.back(), CARD, theme.primary());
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

    private static void wires(Pen pen, int left, int row, List<Wire> wires, int[] lanes, ThemeSpec theme) {
        int most = java.util.Arrays.stream(lanes).max().orElse(0);
        int step = most < 5 ? 4 : most < 9 ? 2 : 1;
        for (int i = 0; i < wires.size(); i++) {
            Wire wire = wires.get(i);
            if (row < Math.min(wire.from(), wire.to()) || row > Math.max(wire.from(), wire.to())) {
                continue;
            }
            int lane = left + 2 + Math.min(GAP - ARROW - 4, lanes[i] * step);
            TextColor color = i % 2 == 0 ? theme.primary() : theme.secondary();
            if (row == wire.from()) {
                across(pen, left, row == wire.to() ? left + GAP - ARROW : lane + 1, color);
            }
            if (wire.from() != wire.to()) {
                boolean up = row > Math.min(wire.from(), wire.to());
                boolean down = row < Math.max(wire.from(), wire.to());
                pen.glyph(lane, DOWN + (up && down ? 0 : up ? 1 : 2), 1, color);
            }
            if (row == wire.to()) {
                if (wire.from() != wire.to()) {
                    across(pen, lane, left + GAP - ARROW, color);
                }
                pen.glyph(left + GAP - ARROW, ARROW_GLYPH, ARROW, color);
            }
        }
    }

    private static void across(Pen pen, int from, int to, TextColor color) {
        int at = from;
        for (int bit = 4; bit >= 0; bit--) {
            if ((to - from >> bit & 1) == 1) {
                pen.glyph(at, WIRE + bit, 1 << bit, color);
                at += 1 << bit;
            }
        }
    }
}
