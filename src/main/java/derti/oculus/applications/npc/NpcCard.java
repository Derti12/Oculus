package derti.oculus.applications.npc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * Everything an admin sets up for an NPC, except the place. It never changes; an edit makes a new one, so a
 * conversation that goes on meanwhile is not disturbed.
 *
 * @param mechanic without a dialogue of his own he gives implants, as the config says
 * @param name     empty: the one in the config
 * @param look     {@code null}: the mechanic's
 * @param zoom     percent, for the whole conversation
 * @param topics   parts of the dialogue by their names; it begins with {@link #START}
 */
public record NpcCard(boolean mechanic, String name, @Nullable Look look, int zoom, Route route, Map<String, Topic> topics) {

    public static final String START = "start";
    /** Where an answer leads, besides to a topic. */
    public static final String AGAIN = "again";
    public static final String END = "end";

    public static final int ZOOM_MIN = 50;
    public static final int ZOOM_MAX = 200;
    public static final int ZOOM_USUAL = 100;
    /** Number keys the player can choose with. */
    public static final int MAX_ANSWERS = 5;
    public static final int MAX_LINES = 40;
    public static final int TEXT_LENGTH = 600;
    public static final int NAME_LENGTH = 32;
    /** Letters of an answer that fit next to the player's face. */
    public static final int ANSWER_LENGTH = 30;
    static final NpcCard MECHANIC = new NpcCard(true, "", null, ZOOM_USUAL, Route.NONE, Map.of());

    /**
     * A skin. Without a texture and a picture it is the usual one of the game.
     *
     * @param label   the nick or the link it was taken from
     * @param texture of a player, as Mojang gives it
     * @param picture name in the {@link SkinLibrary} of one that was found by a link
     */
    public record Look(String label, @Nullable String texture, @Nullable String signature, boolean slim, @Nullable String picture) {

        public Look(String label, @Nullable String texture, @Nullable String signature, boolean slim) {
            this(label, texture, signature, slim, null);
        }

        /** Whether it is not in the bundled pack. */
        public boolean foreign() {
            return texture != null || picture != null;
        }
    }

    /**
     * What appears on the left during a line.
     *
     * @param text    line breaks are kept
     * @param sign    id of the picture beside the title, see {@link Catalog#SIGNS}
     */
    public record Plate(String title, String text, int seconds, String sign) {

        public static final int SECONDS_MIN = 2;
        public static final int SECONDS_MAX = 60;
        public static final int SECONDS_USUAL = 9;
        /** About 17 usual letters fit, the rest is cut. */
        public static final int TITLE_LENGTH = 24;
        public static final int TEXT_LENGTH = 160;
        public static final Plate EMPTY = new Plate("", "", SECONDS_USUAL, "info");

        public Plate {
            seconds = Math.clamp(seconds, SECONDS_MIN, SECONDS_MAX);
        }

        boolean blank() {
            return title.isBlank() && text.isBlank();
        }

        public Plate withTitle(String other) {
            return new Plate(other, text, seconds, sign);
        }

        public Plate withText(String other) {
            return new Plate(title, other, seconds, sign);
        }

        public Plate withSeconds(int other) {
            return new Plate(title, text, other, sign);
        }

        public Plate withSign(String other) {
            return new Plate(title, text, seconds, other);
        }
    }

    /**
     * @param emotion id of a gesture; empty: he just stands
     * @param zoom    percent, on top of the one of the NPC
     * @param player  the player says it
     * @param plate   {@code null}: none. With it there may be no text
     */
    public record Line(String text, String emotion, int zoom, boolean player, @Nullable Plate plate) {

        public Line {
            zoom = Math.clamp(zoom, ZOOM_MIN, ZOOM_MAX);
            plate = plate == null || plate.blank() ? null : plate;
        }

        public Line(String text, String emotion, int zoom, boolean player) {
            this(text, emotion, zoom, player, null);
        }

        /** Whether nothing would happen. */
        boolean empty() {
            return text.isBlank() && plate == null;
        }

        public static Line of(String text) {
            return new Line(text, "", ZOOM_USUAL, false);
        }

        public Line withText(String other) {
            return new Line(other, emotion, zoom, player, plate);
        }

        public Line withEmotion(String other) {
            return new Line(text, other, zoom, player, plate);
        }

        public Line withZoom(int other) {
            return new Line(text, emotion, other, player, plate);
        }

        public Line withPlayer(boolean other) {
            return new Line(text, emotion, zoom, other, plate);
        }

        public Line withPlate(@Nullable Plate other) {
            return new Line(text, emotion, zoom, player, other);
        }
    }

    /**
     * @param reply  what is said when it was chosen
     * @param then   after that: {@link #AGAIN}, {@link #END} or a topic
     * @param action id of what the NPC does between; empty: nothing
     */
    public record Answer(String text, List<Line> reply, String then, String action) {

        public Answer {
            reply = List.copyOf(reply);
        }

        public static Answer of(String text) {
            return new Answer(text, List.of(), AGAIN, "");
        }

        public Answer withText(String other) {
            return new Answer(other, reply, then, action);
        }

        public Answer withThen(String other) {
            return new Answer(text, reply, other, action);
        }

        public Answer withAction(String other) {
            return new Answer(text, reply, then, other);
        }
    }

    public record Topic(List<Line> lines, List<Answer> answers) {

        static final Topic EMPTY = new Topic(List.of(), List.of());

        public Topic {
            lines = List.copyOf(lines);
            answers = List.copyOf(answers);
        }

        boolean empty() {
            return lines.isEmpty() && answers.isEmpty();
        }
    }

    /** @param stay seconds he stays there, looking to {@code yaw} */
    public record Point(double x, double y, double z, float yaw, int stay) {

        public Point withStay(int seconds) {
            return new Point(x, y, z, yaw, Math.clamp(seconds, 0, 3600));
        }
    }

    /** @param circle from the last point to the first; otherwise he goes back the same way */
    public record Route(List<Point> points, boolean on, boolean circle, double speed) {

        public static final double SPEED = 2.2;
        public static final double SPEED_MIN = 0.5;
        public static final double SPEED_MAX = 6;
        static final Route NONE = new Route(List.of(), false, false, SPEED);

        public Route {
            points = List.copyOf(points);
            speed = Math.clamp(speed, SPEED_MIN, SPEED_MAX);
        }

        public Route withPoints(List<Point> other) {
            return new Route(other, on && !other.isEmpty(), circle, speed);
        }

        public Route withOn(boolean other) {
            return new Route(points, other && !points.isEmpty(), circle, speed);
        }

        public Route withCircle(boolean other) {
            return new Route(points, on, other, speed);
        }

        public Route withSpeed(double other) {
            return new Route(points, on, circle, other);
        }
    }

    public NpcCard {
        zoom = Math.clamp(zoom, ZOOM_MIN, ZOOM_MAX);
        topics = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(topics));
    }

    static NpcCard named(String name) {
        return new NpcCard(false, name, null, ZOOM_USUAL, Route.NONE, Map.of());
    }

    public NpcCard withName(String other) {
        return new NpcCard(mechanic, other, look, zoom, route, topics);
    }

    public NpcCard withLook(@Nullable Look other) {
        return new NpcCard(mechanic, name, other, zoom, route, topics);
    }

    public NpcCard withZoom(int other) {
        return new NpcCard(mechanic, name, look, other, route, topics);
    }

    public NpcCard withRoute(Route other) {
        return new NpcCard(mechanic, name, look, zoom, other, topics);
    }

    private NpcCard withTopics(Map<String, Topic> other) {
        return new NpcCard(mechanic, name, look, zoom, route, other);
    }

    // ── dialogue ─────────────────────────────────────────────────

    /** Whether there is anything to say or to ask. */
    public boolean speaks() {
        return !topic(START).empty();
    }

    /** An empty one if it is not there. */
    public Topic topic(String id) {
        return topics.getOrDefault(id, Topic.EMPTY);
    }

    /** The start first, also when nobody has written anything yet. */
    public List<String> topicNames() {
        List<String> names = new ArrayList<>(topics.keySet());
        names.remove(START);
        names.addFirst(START);
        return names;
    }

    public NpcCard withTopic(String id, Topic topic) {
        Map<String, Topic> changed = new LinkedHashMap<>(topics);
        changed.put(id, topic);
        return withTopics(changed);
    }

    /** Answers that led there end the conversation. */
    public NpcCard withoutTopic(String id) {
        Map<String, Topic> left = new LinkedHashMap<>();
        topics.forEach((name, topic) -> {
            if (!name.equals(id)) {
                left.put(name, new Topic(topic.lines(), topic.answers().stream()
                        .map(answer -> answer.then().equals(id) ? answer.withThen(END) : answer).toList()));
            }
        });
        return withTopics(left);
    }

    /** What a topic may be called. @return {@code null} when it may not */
    public static @Nullable String topicName(String typed) {
        String name = typed.strip().replaceAll("\\s+", " ");
        return name.isEmpty() || name.length() > NAME_LENGTH || name.equals(AGAIN) || name.equals(END) ? null : name;
    }

    /** Where lines are: what the NPC says in a topic, or his reply to an answer. @param answer -1: of the topic itself */
    public record Place(String topic, int answer) {
    }

    /** @return empty also when the place is not there any more */
    public List<Line> lines(Place place) {
        Topic topic = topic(place.topic());
        return place.answer() < 0 ? topic.lines() : place.answer() < topic.answers().size() ? topic.answers().get(place.answer()).reply() : List.of();
    }

    public NpcCard editLines(Place place, Consumer<List<Line>> edit) {
        if (place.answer() >= 0) {
            return editAnswers(place.topic(), answers -> {
                if (place.answer() < answers.size()) {
                    Answer answer = answers.get(place.answer());
                    List<Line> lines = new ArrayList<>(answer.reply());
                    edit.accept(lines);
                    answers.set(place.answer(), new Answer(answer.text(), lines, answer.then(), answer.action()));
                }
            });
        }
        Topic topic = topic(place.topic());
        List<Line> lines = new ArrayList<>(topic.lines());
        edit.accept(lines);
        return withTopic(place.topic(), new Topic(lines, topic.answers()));
    }

    public NpcCard editLine(Place place, int index, UnaryOperator<Line> edit) {
        return editLines(place, lines -> {
            if (index >= 0 && index < lines.size()) {
                lines.set(index, edit.apply(lines.get(index)));
            }
        });
    }

    public NpcCard editAnswers(String id, Consumer<List<Answer>> edit) {
        Topic topic = topic(id);
        List<Answer> answers = new ArrayList<>(topic.answers());
        edit.accept(answers);
        return withTopic(id, new Topic(topic.lines(), answers));
    }

    public NpcCard editAnswer(String id, int index, UnaryOperator<Answer> edit) {
        return editAnswers(id, answers -> {
            if (index >= 0 && index < answers.size()) {
                answers.set(index, edit.apply(answers.get(index)));
            }
        });
    }

    /** Up (-1) or down (1); at the end of the list nothing happens. */
    public static <T> void shift(List<T> list, int index, int by) {
        if (index >= 0 && index < list.size() && index + by >= 0 && index + by < list.size()) {
            java.util.Collections.swap(list, index, index + by);
        }
    }

    // ── file ─────────────────────────────────────────────────────

    /** Only what differs from the usual, so the file stays readable. */
    public void write(Map<String, Object> entry) {
        if (!mechanic) {
            entry.put("mechanic", false);
        }
        put(entry, "name", name);
        if (look != null) {
            Map<String, Object> skin = new LinkedHashMap<>();
            skin.put("name", look.label());
            put(skin, "texture", look.texture());
            put(skin, "signature", look.signature());
            put(skin, "picture", look.picture());
            if (look.slim()) {
                skin.put("slim", true);
            }
            entry.put("skin", skin);
        }
        zoom(entry, zoom);
        if (!route.equals(Route.NONE)) {
            Map<String, Object> way = new LinkedHashMap<>();
            way.put("walks", route.on());
            way.put("circle", route.circle());
            way.put("speed", route.speed());
            way.put("points", route.points().stream().map(point -> {
                Map<String, Object> each = new LinkedHashMap<>();
                each.put("x", point.x());
                each.put("y", point.y());
                each.put("z", point.z());
                each.put("yaw", (double) point.yaw());
                if (point.stay() > 0) {
                    each.put("wait", point.stay());
                }
                return each;
            }).toList());
            entry.put("route", way);
        }
        if (!topics.isEmpty()) {
            Map<String, Object> dialogue = new LinkedHashMap<>();
            topics.forEach((id, topic) -> {
                Map<String, Object> each = new LinkedHashMap<>();
                putLines(each, "lines", topic.lines());
                List<Map<String, Object>> answers = topic.answers().stream().map(answer -> {
                    Map<String, Object> one = new LinkedHashMap<>();
                    one.put("text", answer.text());
                    putLines(one, "reply", answer.reply());
                    put(one, "action", answer.action());
                    one.put("then", answer.then());
                    return one;
                }).toList();
                if (!answers.isEmpty()) {
                    each.put("answers", answers);
                }
                dialogue.put(id, each);
            });
            entry.put("dialogue", dialogue);
        }
    }

    private static void putLines(Map<String, Object> to, String key, List<Line> lines) {
        if (!lines.isEmpty()) {
            to.put(key, lines.stream().map(NpcCard::write).toList());
        }
    }

    private static Map<String, Object> write(Line line) {
        Map<String, Object> one = new LinkedHashMap<>();
        one.put("text", line.text());
        put(one, "emotion", line.emotion());
        zoom(one, line.zoom());
        if (line.player()) {
            one.put("player", true);
        }
        if (line.plate() != null) {
            Plate plate = line.plate();
            Map<String, Object> side = new LinkedHashMap<>();
            put(side, "title", plate.title());
            put(side, "text", plate.text());
            side.put("seconds", plate.seconds());
            side.put("sign", plate.sign());
            one.put("plate", side);
        }
        return one;
    }

    private static void put(Map<String, Object> to, String key, @Nullable String value) {
        if (value != null && !value.isEmpty()) {
            to.put(key, value);
        }
    }

    private static void zoom(Map<String, Object> to, int zoom) {
        if (zoom != ZOOM_USUAL) {
            to.put("zoom", zoom);
        }
    }

    /** Whatever is missing or makes no sense is as usual: the file may be written by hand. */
    public static NpcCard read(Map<?, ?> entry) {
        Look look = null;
        if (entry.get("skin") instanceof Map<?, ?> skin) {
            String texture = text(skin, "texture");
            String signature = text(skin, "signature");
            String picture = text(skin, "picture");
            look = new Look(text(skin, "name"), texture.isEmpty() ? null : texture, signature.isEmpty() ? null : signature, flag(skin, "slim", false),
                    picture.isEmpty() ? null : picture);
        }
        Route route = Route.NONE;
        if (entry.get("route") instanceof Map<?, ?> way) {
            List<Point> points = maps(way, "points").stream().map(point -> new Point(number(point, "x", 0), number(point, "y", 0),
                    number(point, "z", 0), (float) number(point, "yaw", 0), 0).withStay((int) number(point, "wait", 0))).toList();
            route = new Route(points, flag(way, "walks", false) && !points.isEmpty(), flag(way, "circle", false), number(way, "speed", Route.SPEED));
        }
        Map<String, Topic> topics = new LinkedHashMap<>();
        if (entry.get("dialogue") instanceof Map<?, ?> dialogue) {
            dialogue.forEach((id, value) -> {
                if (value instanceof Map<?, ?> topic) {
                    topics.put(String.valueOf(id), new Topic(readLines(topic, "lines"), maps(topic, "answers").stream()
                            .limit(MAX_ANSWERS).map(answer -> {
                                String then = text(answer, "then");
                                return new Answer(text(answer, "text"), readLines(answer, "reply"), then.isEmpty() ? AGAIN : then, text(answer, "action"));
                            }).toList()));
                }
            });
        }
        return new NpcCard(flag(entry, "mechanic", true), text(entry, "name"), look, (int) number(entry, "zoom", ZOOM_USUAL), route, topics);
    }

    private static List<Line> readLines(Map<?, ?> from, String key) {
        List<Line> lines = new ArrayList<>();
        if (from.get(key) instanceof List<?> list) {
            for (Object each : list) {
                lines.add(each instanceof Map<?, ?> line
                        ? new Line(text(line, "text"), text(line, "emotion"), (int) number(line, "zoom", ZOOM_USUAL), flag(line, "player", false),
                                line.get("plate") instanceof Map<?, ?> plate ? readPlate(plate) : null)
                        : Line.of(String.valueOf(each)));
            }
        }
        return lines;
    }

    private static Plate readPlate(Map<?, ?> plate) {
        return new Plate(text(plate, "title"), text(plate, "text"), (int) number(plate, "seconds", Plate.SECONDS_USUAL), text(plate, "sign"));
    }

    private static List<Map<?, ?>> maps(Map<?, ?> from, String key) {
        List<Map<?, ?>> maps = new ArrayList<>();
        if (from.get(key) instanceof List<?> list) {
            for (Object each : list) {
                if (each instanceof Map<?, ?> map) {
                    maps.add(map);
                }
            }
        }
        return maps;
    }

    private static String text(Map<?, ?> from, String key) {
        Object value = from.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private static double number(Map<?, ?> from, String key, double usual) {
        return from.get(key) instanceof Number number ? number.doubleValue() : usual;
    }

    private static boolean flag(Map<?, ?> from, String key, boolean usual) {
        return from.get(key) instanceof Boolean value ? value : usual;
    }
}
