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
 * @param style    what the interface of a conversation looks like
 * @param manner   how he spends his time while nobody talks to him
 */
public record NpcCard(boolean mechanic, String name, @Nullable Look look, int zoom, Route route, Map<String, Topic> topics,
                      TalkStyle style, Stance.Manner manner) {

    public static final String START = "start";
    /** Where an answer leads, besides to a topic. */
    public static final String AGAIN = "again";
    public static final String END = "end";
    /** The questions of the topic that led here, without its lines. */
    public static final String BACK = "back";

    public static final int ZOOM_MIN = 50;
    public static final int ZOOM_MAX = 200;
    public static final int ZOOM_USUAL = 100;
    /** The first five have a number key, the others only the wheel. */
    public static final int MAX_ANSWERS = 9;
    public static final int MAX_LINES = 40;
    public static final int TEXT_LENGTH = 600;
    public static final int NAME_LENGTH = 32;
    /** Letters of an answer that fit next to the player's face. */
    public static final int ANSWER_LENGTH = 30;
    static final NpcCard MECHANIC = new NpcCard(true, "", null, ZOOM_USUAL, Route.NONE, Map.of(), TalkStyle.OCULUS);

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

        /** Whether it is the body of the merchant, who is no human. */
        boolean merchant() {
            return texture == null && picture == null && label.equals(Skins.MERCHANT);
        }

        /** Whether it is the body of Gerbi, a stump. */
        boolean stump() {
            return texture == null && picture == null && label.equals(Skins.STUMP);
        }

        /** Whether it is the body of Amélie with the box on her shoulder. */
        boolean amelie() {
            return texture == null && picture == null && label.equals(Skins.AMELIE);
        }

        /** Whether it is the body of the Broker in his cloak. */
        boolean broker() {
            return texture == null && picture == null && label.equals(Skins.BROKER);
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
     * Something he does instead of saying a line.
     *
     * @param to      he goes there, and the conversation goes on when he has arrived; {@code null}: he only waits
     * @param speed   blocks in a second
     * @param seconds of waiting
     */
    public record Step(@Nullable Point to, double speed, int seconds) {

        public static final int SECONDS_MAX = 30;

        public Step {
            speed = Math.clamp(speed, Route.SPEED_MIN, Route.SPEED_MAX);
            seconds = to != null ? 0 : Math.clamp(seconds, 1, SECONDS_MAX);
        }

        public static Step walk(Point to, double speed) {
            return new Step(to, speed, 0);
        }

        public static Step pause(int seconds) {
            return new Step(null, Route.SPEED, seconds);
        }
    }

    /**
     * @param emotion id of a gesture; empty: he just stands
     * @param zoom    percent, on top of the one of the NPC
     * @param player  the player says it
     * @param plate   {@code null}: none. With it there may be no text
     * @param step    {@code null}: he speaks. Otherwise only the emotion matters
     * @param when    without all of this it is left out
     */
    public record Line(String text, String emotion, int zoom, boolean player, @Nullable Plate plate, @Nullable Step step,
                       List<Terms.Condition> when) {

        public Line {
            when = List.copyOf(when);
            zoom = Math.clamp(zoom, ZOOM_MIN, ZOOM_MAX);
            plate = plate == null || plate.blank() ? null : plate;
        }

        public Line(String text, String emotion, int zoom, boolean player) {
            this(text, emotion, zoom, player, null, null, List.of());
        }

        public static Line of(Step step) {
            return new Line("", "", ZOOM_USUAL, false, null, step, List.of());
        }

        public boolean walks() {
            return step != null && step.to() != null;
        }

        /** Whether nothing would happen. */
        boolean empty() {
            return text.isBlank() && plate == null && step == null;
        }

        public static Line of(String text) {
            return new Line(text, "", ZOOM_USUAL, false);
        }

        public Line withText(String other) {
            return new Line(other, emotion, zoom, player, plate, step, when);
        }

        public Line withEmotion(String other) {
            return new Line(text, other, zoom, player, plate, step, when);
        }

        public Line withZoom(int other) {
            return new Line(text, emotion, other, player, plate, step, when);
        }

        public Line withPlayer(boolean other) {
            return new Line(text, emotion, zoom, other, plate, step, when);
        }

        public Line withPlate(@Nullable Plate other) {
            return new Line(text, emotion, zoom, player, other, step, when);
        }

        public Line withStep(Step other) {
            return new Line(text, emotion, zoom, player, plate, other, when);
        }

        public Line withWhen(List<Terms.Condition> other) {
            return new Line(text, emotion, zoom, player, plate, step, other);
        }
    }

    /**
     * @param reply  what is said when it was chosen
     * @param then   after that: {@link #AGAIN}, {@link #BACK}, {@link #END} or a topic
     * @param action id of what the NPC does between; empty: nothing
     * @param spots  where an admin has put the card after it on the map; by the topic the map begins with
     * @param terms  when it is there, what is exchanged and remembered
     */
    public record Answer(String text, List<Line> reply, String then, String action, Map<String, Spot> spots, Terms terms) {

        public Answer {
            reply = List.copyOf(reply);
            spots = Map.copyOf(spots);
        }

        public Answer(String text, List<Line> reply, String then, String action) {
            this(text, reply, then, action, Map.of(), Terms.NONE);
        }

        public static Answer of(String text) {
            return new Answer(text, List.of(), AGAIN, "");
        }

        public Answer withText(String other) {
            return new Answer(other, reply, then, action, spots, terms);
        }

        public Answer withThen(String other) {
            return new Answer(text, reply, other, action, spots, terms);
        }

        public Answer withAction(String other) {
            return new Answer(text, reply, then, other, spots, terms);
        }

        public Answer withTerms(Terms other) {
            return new Answer(text, reply, then, action, spots, other);
        }

        Answer withReply(List<Line> other) {
            return new Answer(text, other, then, action, spots, terms);
        }

        /** @param spot {@code null}: wherever there is room */
        Answer withSpot(String root, @Nullable Spot spot) {
            Map<String, Spot> changed = new LinkedHashMap<>(spots);
            if (spot == null) {
                changed.remove(root);
            } else {
                changed.put(root, spot);
            }
            return new Answer(text, reply, then, action, changed, terms);
        }
    }

    /** A place on the map of the dialogue. @param row counted in lines of text */
    public record Spot(int column, int row) {

        public Spot {
            column = Math.clamp(column, 0, DialogMap.COLUMNS - 1);
            row = Math.clamp(row, 0, DialogMap.MAX_ROWS - 1);
        }
    }

    /** @param spot where its card is on the map that begins with it; {@code null}: at the beginning */
    public record Topic(List<Line> lines, List<Answer> answers, @Nullable Spot spot) {

        static final Topic EMPTY = new Topic(List.of(), List.of());

        public Topic {
            lines = List.copyOf(lines);
            answers = List.copyOf(answers);
        }

        public Topic(List<Line> lines, List<Answer> answers) {
            this(lines, answers, null);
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

    public NpcCard(boolean mechanic, String name, @Nullable Look look, int zoom, Route route, Map<String, Topic> topics, TalkStyle style) {
        this(mechanic, name, look, zoom, route, topics, style, Stance.Manner.USUAL);
    }

    public NpcCard {
        zoom = Math.clamp(zoom, ZOOM_MIN, ZOOM_MAX);
        topics = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(topics));
    }

    public static NpcCard named(String name) {
        return new NpcCard(false, name, null, ZOOM_USUAL, Route.NONE, Map.of(), TalkStyle.OCULUS);
    }

    /** The creature for the event with what it has to say; it has no goods yet. */
    public static NpcCard merchant() {
        Map<String, Topic> topics = new LinkedHashMap<>();
        topics.put(START, new Topic(List.of(Line.of(Step.pause(2)).withEmotion("tilt")), List.of(
                new Answer("Кто ты?", List.of(said("Ах, любопытство... [pause:14]Осторожнее: оно обойдётся вам дороже моего товара.", "loom"),
                        said("Не бледнейте, вам это не к лицу. [pause:10]Я всего лишь торговец.", "bow")), AGAIN, ""),
                new Answer("Что ты продаёшь?", List.of(said("Товар мой редкий. [pause:10]Не чета тому хламу, что звенит у вас в карманах.", "unveil"),
                        said("Увы, пока я его лишён. Но скоро вы увидите образцы... [pause:14]если умеете ждать.", "vial")), AGAIN, ""),
                new Answer("Ты опасен?", List.of(said("Пока что нет... [pause:16]Цените это «пока».", "laugh"),
                        said("Не вижу повода... [pause:16]совершать глупости. И вам не советую.", "tilt")), AGAIN, ""),
                others(),
                new Answer("Уйти", List.of(), END, ""))));
        topics.put(OTHERS, new Topic(List.of(), List.of(
                new Answer(ABOUT_GERBI, List.of(said("Ах, мой маленький поставщик. [pause:12]Скрипит, как старая дверь.", "bow"),
                        said("Жалуется двести лет подряд. [pause:14]И опоздал всего однажды.", "tilt"),
                        said("Не говорите ему, что я доволен. [pause:10]Испортится.", "loom")), AGAIN, ""),
                new Answer(ABOUT_MECHANIC, List.of(said("Зла я на него не держу. [pause:12]У него своё ремесло, у меня своё.", "bow"),
                        said("Но железо в голове... [pause:14]Оно глушит всё, что стоило бы услышать.", "tilt"),
                        said("Мне это не по душе. [pause:12]Такие умелые руки, и на что он их тратит.", "wrap")), AGAIN, ""),
                new Answer(ABOUT_AMELIE, List.of(said("Дама с говорящим ящиком на плече? [pause:14]Прошла мимо, не дыша.", "tilt"),
                        said("Ящик её болтает за тех, кого там нет. [pause:12]Невоспитанно.", "wrap"),
                        said("Пусть носит его на плече. [pause:12]Лишь бы не в голове.", "bow")), AGAIN, ""),
                returns())));
        return new NpcCard(false, "Торговец", new Look(Skins.MERCHANT, null, null, false), ZOOM_USUAL, Route.NONE, topics, TalkStyle.GRIM);
    }

    /** All the questions about somebody else are behind this one, so there are not too many at once. */
    static Answer others() {
        return new Answer(ABOUT_OTHERS, List.of(), OTHERS, "");
    }

    static Answer returns() {
        return new Answer("Назад", List.of(), BACK, "");
    }

    /** The stump that brings the merchant his mushrooms, is tired of it and lets everybody feel that. */
    public static NpcCard gerbi() {
        Terms.Condition met = new Terms.Condition(Terms.Kind.MET, false, "", 0);
        Terms.Condition stranger = new Terms.Condition(Terms.Kind.MET, true, "", 0);
        Topic start = new Topic(List.of(
                said("Фу. [pause:10]Ну и плечо. Костлявое. Ладно, сойдёт.", "peer").withWhen(List.of(stranger)),
                said("Я Герби. [pause:8]Лист не трогать, глупостей не спрашивать.", "refuse").withWhen(List.of(stranger)),
                said("А, опять ты. [pause:10]Стой ровно, меня укачивает.", "crossed").withWhen(List.of(met))), List.of(
                new Answer("Кто ты такой?", List.of(said("Пенёк. [pause:12]Глаза есть? Вот и смотри.", "shrug"),
                        said("Таскаю Торговцу грибы. Он кланяется, а ноги стираю я.", "point")), AGAIN, ""),
                new Answer("Ты устал?", List.of(), "усталость", ""),
                new Answer("Что за грибы?", List.of(), "грибы", ""),
                others(),
                new Answer("Мне пора", List.of(said("Ну наконец-то. [pause:10]Иди, иди. И плечо помой.", "refuse")), END, "")));
        Topic others = new Topic(List.of(), List.of(
                new Answer(AFRAID, List.of(said("Я? Этой совы-переростка? [pause:14]Тише ты. Он всё слышит.", "nervous"),
                        said("Однажды я опоздал. Он ничего не сказал. [pause:12]Только голову перевернул.", "whisper")), AGAIN, ""),
                new Answer(ABOUT_MECHANIC, List.of(said("Этот, с паяльником? [pause:10]Мне с ним делить нечего.", "shrug"),
                        said("Но железки в головы совать... [pause:12]Голова вам что, дупло?", "crossed"),
                        said("Не нравится мне это. [pause:10]А так пусть живёт, мне-то что.", "refuse")), AGAIN, ""),
                new Answer(ABOUT_AMELIE, List.of(said("Ходячая болтовня с антенной? [pause:10]Мне она ничего не сделала.", "shrug"),
                        said("Но ящик её орёт на весь лес. [pause:12]Мох вянет.", "crossed"),
                        said("И я ей не мебель. [pause:10]Так и передай. Хотя нет, лень.", "refuse")), AGAIN, ""),
                returns()));
        Topic tired = new Topic(List.of(
                said("Устал? [pause:12]Нет, я просто так ненавижу всех подряд.", "peer"),
                said("Двести лет стоял, никого не трогал. И вот: мох, овраг, корзина.", "talk"),
                said("Лапы отваливаются. Лист сохнет. А тут ещё ты с вопросами.", "stretch")), List.of(
                new Answer("Так отдохни", List.of(said("Гениально. [pause:12]А я-то, пень, не додумался.", "laugh"),
                        said("Лесные жители ждут товар. [pause:10]Не приду я, и им станет худо.", "refuse")), AGAIN, ""),
                new Answer("Что за лесные жители?", List.of(said("Нытики. Живут под мхом, в дуплах, между корней.", "crossed"),
                        said("Без грибов не слышат друг друга. [pause:12]Сидят в темноте и зовут.", "whisper"),
                        said("Тьфу. Жалко их. [pause:10]Скажешь кому, укушу.", "point")), AGAIN, ""),
                new Answer("Пусть носит кто-то ещё", List.of(said("Кто? Ёж? [pause:12]Он жрёт товар и ещё чавкает.", "peer")), AGAIN, ""),
                new Answer("Чем тебе помочь?", List.of(said("Стой и молчи. [pause:14]Вот. Уже полезнее всех остальных.", "stand")), AGAIN, ""),
                new Answer("Понятно", List.of(), BACK, "")));
        Topic mushrooms = new Topic(List.of(
                said("Синие. Скользкие. Растут под корнями и воняют.", "talk"),
                said("Рвать надо нежно, иначе ноют всю дорогу. [pause:10]Прямо как ты.", "point")), List.of(
                new Answer("О чём они ноют?", List.of(said("О тех, кто их съел. [pause:14]Поимённо.", "nervous")), AGAIN, ""),
                new Answer("Сам ты их ешь?", List.of(said("Я на помойку похож? [pause:10]Не отвечай.", "refuse"),
                        said("Они на мне сами растут, если долго сидеть. Чешется жутко.", "scratch")), AGAIN, ""),
                new Answer("Зачем они Торговцу?", List.of(said("Спросил один раз. [pause:12]Больше не спрашиваю.", "crossed")), AGAIN, ""),
                new Answer("Понятно", List.of(), BACK, "")));
        Map<String, Topic> topics = new LinkedHashMap<>();
        topics.put(START, start);
        topics.put("усталость", tired);
        topics.put("грибы", mushrooms);
        topics.put(OTHERS, others);
        return new NpcCard(false, "Герби", new Look(Skins.STUMP, null, null, false), ZOOM_USUAL, Route.NONE, topics, TalkStyle.PAPER);
    }

    /** A topic that only collects questions: nothing is said in it. */
    static final String OTHERS = "другие";
    static final String ABOUT_OTHERS = "О других…";
    static final String AFRAID = "Ты боишься Торговца?";
    static final String ABOUT_GERBI = "Кто такой Герби?";
    static final String ABOUT_MECHANIC = "Что скажешь о механике?";
    static final String ABOUT_AMELIE = "Что скажешь об Амелии?";

    /** Whether it is that creature. */
    public boolean isMerchant() {
        return look != null && look.merchant();
    }

    private static Line said(String text, String emotion) {
        return new Line(text, emotion, ZOOM_USUAL, false);
    }

    public NpcCard withName(String other) {
        return new NpcCard(mechanic, other, look, zoom, route, topics, style, manner);
    }

    public NpcCard withLook(@Nullable Look other) {
        return new NpcCard(mechanic, name, other, zoom, route, topics, style, manner);
    }

    public NpcCard withZoom(int other) {
        return new NpcCard(mechanic, name, look, other, route, topics, style, manner);
    }

    public NpcCard withRoute(Route other) {
        return new NpcCard(mechanic, name, look, zoom, other, topics, style, manner);
    }

    private NpcCard withTopics(Map<String, Topic> other) {
        return new NpcCard(mechanic, name, look, zoom, route, other, style, manner);
    }

    public NpcCard withStyle(TalkStyle other) {
        return new NpcCard(mechanic, name, look, zoom, route, topics, other, manner);
    }

    public NpcCard withManner(Stance.Manner other) {
        return new NpcCard(mechanic, name, look, zoom, route, topics, style, other);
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
                        .map(answer -> answer.then().equals(id) ? answer.withThen(END) : answer).map(answer -> answer.withSpot(id, null)).toList(), topic.spot()));
            }
        });
        return withTopics(left);
    }

    /** What a topic may be called. @return {@code null} when it may not */
    public static @Nullable String topicName(String typed) {
        String name = typed.strip().replaceAll("\\s+", " ");
        return name.isEmpty() || name.length() > NAME_LENGTH || name.equals(AGAIN) || name.equals(END) || name.equals(BACK) ? null : name;
    }

    /** Whether an answer leads to a topic, also to one that is not there. */
    public static boolean leads(Answer answer) {
        return !answer.then().equals(AGAIN) && !answer.then().equals(END) && !answer.then().equals(BACK);
    }

    /** The answer that leads to a topic from another one; {@code null} for the start and for a topic nothing leads to. */
    public @Nullable Place parent(String id) {
        if (id.equals(START)) {
            return null;
        }
        for (String name : topicNames()) {
            List<Answer> answers = topic(name).answers();
            for (int i = 0; i < answers.size() && !name.equals(id); i++) {
                if (answers.get(i).then().equals(id)) {
                    return new Place(name, i);
                }
            }
        }
        return null;
    }

    /**
     * Lets an answer lead to questions of its own, if it does not yet: a new topic, called like the answer, in which
     * the player can go back.
     */
    public NpcCard withQuestions(String id, int index) {
        List<Answer> answers = topic(id).answers();
        if (index < 0 || index >= answers.size() || leads(answers.get(index)) && topics.containsKey(answers.get(index).then())) {
            return this;
        }
        String text = topicName(answers.get(index).text());
        String base = text == null ? "Вопросы" : text.length() <= NAME_LENGTH - 4 ? text : text.substring(0, NAME_LENGTH - 4).strip();
        String name = base;
        for (int number = 2; name.equals(START) || topics.containsKey(name); number++) {
            name = base + " " + number;
        }
        String made = name;
        return editAnswer(id, index, answer -> answer.withThen(made))
                .withTopic(made, new Topic(List.of(), List.of(Answer.of("Спросить о другом").withThen(BACK))));
    }

    /** One more question about the reply to an answer, before the one that goes back. */
    public NpcCard withQuestion(String id, int index, String text) {
        NpcCard card = withQuestions(id, index);
        if (index < 0 || index >= card.topic(id).answers().size()) {
            return this;
        }
        return card.withAnswer(card.topic(id).answers().get(index).then(), Answer.of(text));
    }

    /** One more answer in a topic, before the one that goes back. */
    public NpcCard withAnswer(String id, Answer answer) {
        return editAnswers(id, all -> all.add(place(all), answer));
    }

    private static int place(List<Answer> all) {
        return !all.isEmpty() && all.getLast().then().equals(BACK) ? all.size() - 1 : all.size();
    }

    /**
     * A new answer with everything it needs at once.
     *
     * @param reply every line of it is said separately
     * @param more  it leads to questions of its own; {@code then} does not matter
     */
    public NpcCard withAnswer(String id, String text, String reply, String then, boolean more) {
        List<Line> lines = reply.lines().map(line -> line.strip().replaceAll("\\s+", " ")).filter(line -> !line.isEmpty()).limit(MAX_LINES)
                .map(line -> Line.of(line.length() > TEXT_LENGTH ? line.substring(0, TEXT_LENGTH) : line)).toList();
        int index = place(topic(id).answers());
        NpcCard card = withAnswer(id, new Answer(text, lines, more ? AGAIN : then, ""));
        return more ? card.withQuestions(id, index) : card;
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
                    answers.set(place.answer(), answer.withReply(lines));
                }
            });
        }
        Topic topic = topic(place.topic());
        List<Line> lines = new ArrayList<>(topic.lines());
        edit.accept(lines);
        return withTopic(place.topic(), new Topic(lines, topic.answers(), topic.spot()));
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
        return withTopic(id, new Topic(topic.lines(), answers, topic.spot()));
    }

    /**
     * Where the cards are on one map.
     *
     * @param root  the topic it begins with
     * @param spots by the answer a card belongs to; the first card by the topic itself. Others find a place on their own
     */
    public NpcCard withSpots(String root, Map<Place, Spot> spots) {
        Map<String, Topic> changed = new LinkedHashMap<>();
        topics.forEach((name, topic) -> {
            List<Answer> answers = new ArrayList<>();
            for (int i = 0; i < topic.answers().size(); i++) {
                answers.add(topic.answers().get(i).withSpot(root, spots.get(new Place(name, i))));
            }
            changed.put(name, new Topic(topic.lines(), answers, name.equals(root) ? spots.get(new Place(name, -1)) : topic.spot()));
        });
        return withTopics(changed);
    }

    /** Whether somebody has arranged the map that begins with this topic. */
    public boolean arranged(String root) {
        return topic(root).spot() != null || topics.values().stream().anyMatch(topic -> topic.answers().stream()
                .anyMatch(answer -> answer.spots().containsKey(root)));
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
        if (style != TalkStyle.OCULUS) {
            entry.put("style", style.id());
        }
        if (!manner.equals(Stance.Manner.USUAL)) {
            Map<String, Object> pose = new LinkedHashMap<>();
            pose.put("stance", manner.stance().id());
            pose.put("temper", manner.temper().id());
            pose.put("forward", manner.forward());
            pose.put("up", manner.up());
            if (manner.held().kind() != Held.Kind.NONE) {
                pose.put("held", manner.held().kind().id());
            }
            put(pose, "item", manner.held().item().isEmpty() ? null : manner.held().item());
            entry.put("pose", pose);
        }
        if (!route.equals(Route.NONE)) {
            Map<String, Object> way = new LinkedHashMap<>();
            way.put("walks", route.on());
            way.put("circle", route.circle());
            way.put("speed", route.speed());
            way.put("points", route.points().stream().map(NpcCard::write).toList());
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
                    answer.terms().write(one);
                    if (!answer.spots().isEmpty()) {
                        Map<String, Object> spots = new LinkedHashMap<>();
                        new java.util.TreeMap<>(answer.spots()).forEach((root, spot) -> spots.put(root, List.of(spot.column(), spot.row())));
                        one.put("map", spots);
                    }
                    return one;
                }).toList();
                if (!answers.isEmpty()) {
                    each.put("answers", answers);
                }
                if (topic.spot() != null) {
                    each.put("map", List.of(topic.spot().column(), topic.spot().row()));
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

    private static Map<String, Object> write(Point point) {
        Map<String, Object> each = new LinkedHashMap<>();
        each.put("x", point.x());
        each.put("y", point.y());
        each.put("z", point.z());
        each.put("yaw", (double) point.yaw());
        if (point.stay() > 0) {
            each.put("wait", point.stay());
        }
        return each;
    }

    private static Point readPoint(Map<?, ?> point) {
        return new Point(number(point, "x", 0), number(point, "y", 0), number(point, "z", 0), (float) number(point, "yaw", 0), 0)
                .withStay((int) number(point, "wait", 0));
    }

    private static @Nullable Step readStep(Map<?, ?> line) {
        return line.get("walk") instanceof Map<?, ?> walk ? Step.walk(readPoint(walk), number(walk, "speed", Route.SPEED))
                : line.get("wait") instanceof Number seconds ? Step.pause(seconds.intValue()) : null;
    }

    private static Map<String, Object> write(Line line) {
        Map<String, Object> one = new LinkedHashMap<>();
        if (line.step() == null) {
            one.put("text", line.text());
        } else if (line.step().to() == null) {
            one.put("wait", line.step().seconds());
        } else {
            Map<String, Object> walk = write(line.step().to());
            walk.put("speed", line.step().speed());
            one.put("walk", walk);
        }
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
        Terms.write(one, line.when());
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
            List<Point> points = maps(way, "points").stream().map(NpcCard::readPoint).toList();
            route = new Route(points, flag(way, "walks", false) && !points.isEmpty(), flag(way, "circle", false), number(way, "speed", Route.SPEED));
        }
        Map<String, Topic> topics = new LinkedHashMap<>();
        if (entry.get("dialogue") instanceof Map<?, ?> dialogue) {
            dialogue.forEach((id, value) -> {
                if (value instanceof Map<?, ?> topic) {
                    topics.put(String.valueOf(id), new Topic(readLines(topic, "lines"), maps(topic, "answers").stream()
                            .limit(MAX_ANSWERS).map(answer -> {
                                String then = text(answer, "then");
                                return new Answer(text(answer, "text"), readLines(answer, "reply"), then.isEmpty() ? AGAIN : then, text(answer, "action"), readSpots(answer), Terms.read(answer));
                            }).toList(), readSpot(topic.get("map"))));
                }
            });
        }
        return new NpcCard(flag(entry, "mechanic", true), text(entry, "name"), look, (int) number(entry, "zoom", ZOOM_USUAL), route, topics,
                TalkStyle.of(text(entry, "style")), entry.get("pose") instanceof Map<?, ?> pose ? new Stance.Manner(Stance.of(text(pose, "stance")),
                Stance.Temper.of(text(pose, "temper")), (int) number(pose, "forward", 0), (int) number(pose, "up", 0),
                new Held(Held.Kind.of(text(pose, "held")), text(pose, "item"))) : Stance.Manner.USUAL);
    }

    private static @Nullable Spot readSpot(@Nullable Object value) {
        return value instanceof List<?> spot && spot.size() == 2 && spot.get(0) instanceof Number column && spot.get(1) instanceof Number row
                ? new Spot(column.intValue(), row.intValue()) : null;
    }

    private static Map<String, Spot> readSpots(Map<?, ?> answer) {
        Map<String, Spot> spots = new LinkedHashMap<>();
        if (answer.get("map") instanceof Map<?, ?> all) {
            all.forEach((root, value) -> {
                Spot spot = readSpot(value);
                if (spot != null) {
                    spots.put(String.valueOf(root), spot);
                }
            });
        }
        return spots;
    }

    private static List<Line> readLines(Map<?, ?> from, String key) {
        List<Line> lines = new ArrayList<>();
        if (from.get(key) instanceof List<?> list) {
            for (Object each : list) {
                lines.add(each instanceof Map<?, ?> line
                        ? new Line(text(line, "text"), text(line, "emotion"), (int) number(line, "zoom", ZOOM_USUAL), flag(line, "player", false),
                                line.get("plate") instanceof Map<?, ?> plate ? readPlate(plate) : null, readStep(line), Terms.readWhen(line))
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
