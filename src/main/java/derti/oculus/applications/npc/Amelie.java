package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Topic;
import derti.oculus.applications.npc.Terms.Condition;
import derti.oculus.applications.npc.Terms.Kind;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Amélie Rocher, 29, communications department of Spark Industries, from the French part of Belgium. She is friendly, a
 * little ironic and absent-minded, dislikes silence and has a life besides her work. She is no villain and keeps no
 * secrets: what comes out of her box ({@link Radio}) surprises her too.
 *
 * <p>She and the mechanic like each other and would never say so. The player carries words between them, see the marks.
 * As everybody at the company she wants nothing to do with the creatures of the forest, and least of all with the mycelium.
 */
final class Amelie {

    /** She has asked the player to tell the mechanic something; he has answered; she knows that. */
    static final String ASKS = "амелия просит зайти";
    static final String COMES = "механик обещал зайти";
    static final String GLAD = "амелия ждёт механика";

    private static final String WORK = "отдел связи";
    private static final String BOX = "колонка";
    private static final String HERSELF = "о себе";
    private static final String MECHANIC = "механик";
    private static final String FOREST = "лес";

    private Amelie() {
    }

    static NpcCard card() {
        Condition met = new Condition(Kind.MET, false, "", 0);
        Condition stranger = new Condition(Kind.MET, true, "", 0);
        Condition grown = new Condition(Kind.MYCELIUM, false, "", 0);
        Condition clean = new Condition(Kind.MYCELIUM, true, "", 0);
        Map<String, Topic> topics = new LinkedHashMap<>();
        topics.put(NpcCard.START, new Topic(List.of(
                said("Bonjour! Добро пожаловать. Амелия Роше, коммуникационный отдел.", "wave", stranger, clean),
                said("Вы из новых путников, верно? [pause:12]У вас на лице написано: «И где это я?»", "peer", stranger, clean),
                said("Не волнуйтесь, у меня в первый день было такое же. [pause:8]Спрашивайте.", "open", stranger, clean),
                said("О, это снова вы! [pause:8]Bonjour. А я как раз устала молчать.", "wave", met, clean, unmarked(GLAD)),
                said("Если что-то случилось, я вас слушаю. Если нет, тем более.", "open", met, clean, unmarked(GLAD)),
                said("Ах, это вы... [pause:12]Нет-нет, я рада! Просто думала, что это кое-кто другой.", "start", met, clean, marked(GLAD)),
                said("Bonjour... [pause:14]Mon Dieu. Стойте, пожалуйста, там, где стоите.", "nervous", grown),
                said("Амелия Роше, коммуникационный отдел. Руку, с вашего позволения, не подам.", "crossed", grown, stranger),
                said("Не обижайтесь. [pause:8]Просто у вас что-то светится под кожей.", "peer", grown)), List.of(
                new Answer("Чем вы занимаетесь?", List.of(), WORK, ""),
                new Answer("Что это у вас на плече?", List.of(), BOX, ""),
                new Answer("Расскажите о себе", List.of(), HERSELF, ""),
                new Answer("Вы знаете механика?", List.of(), MECHANIC, ""),
                new Answer("Механик сказал, что зайдёт", List.of(
                        said("Правда? [pause:12]Когда? То есть... разумеется. Из-за колонки.", "start"),
                        said("Погодите, она ведь работает. [tune]Вот. [pause:16]Теперь этот винт не держится.", "think"),
                        said("Merci! [pause:10]И ни слова ему про винт.", "hush")), NpcCard.AGAIN, "")
                        .withTerms(when(marked(ASKS), marked(COMES), unmarked(GLAD)).withMemory(0, GLAD, "")),
                new Answer("Как вам лесные жители?", List.of(), FOREST, ""),
                new Answer("До свидания", List.of(
                        said("Уже? Ну что ж, не держу. [pause:8]Хотя очень хотелось.", "shrug", clean),
                        said("Заходите ещё. И осторожнее там, снаружи. Au revoir!", "wave", clean),
                        said("Au revoir. И покажитесь механику. [pause:10]Пожалуйста. Я серьёзно.", "nervous", grown)), NpcCard.END, ""))));
        topics.put(WORK, new Topic(List.of(
                said("Слежу, чтобы все друг друга слышали. Этажи, вышки, дальние посты.", "open"),
                said("Звучит важно, правда? А на деле полдня прошу людей говорить в микрофон, а не рядом с ним.", "laugh")), List.of(
                new Answer("Что за «Спарк Индастрис»?", List.of(
                        said("Импланты, связь, свет в окнах. Если здесь что-то гудит, скорее всего, это наше.", "chest"),
                        said("Подробности были в буклете. [pause:12]Буклеты, правда, отозвали. [shrug]Опечатка, наверное.", "think")), NpcCard.AGAIN, ""),
                new Answer("Трудная работа?", List.of(
                        said("Бывает. Однажды дальний пост молчал двое суток. Я сидела и вызывала их каждый час.", "talk"),
                        said("Оказалось, кто-то повесил куртку на антенну. [pause:12]Я так на них кричала. [laugh]И так обрадовалась.", "hands")),
                        NpcCard.AGAIN, ""),
                new Answer("Вы всех здесь знаете?", List.of(
                        said("По голосам почти всех. В лицо – человек шесть.", "hands"),
                        said("Ваш голос я уже запомнила. [pause:8]Так что в эфире не хулиганьте.", "point")), NpcCard.AGAIN, ""),
                back())));
        topics.put(BOX, new Topic(List.of(
                said("А, это? Мой маленький помощник. Передатчик, приёмник, динамик...", "tune"),
                said("Умеет всё, кроме кофе. [pause:8]Тяжёлая, но без неё плечу как-то пусто.", "shrug")), List.of(
                new Answer("Она сама разговаривает?", List.of(
                        said("Иногда. Старые частоты, чужие разговоры, прогноз погоды на прошлый вторник.", "talk"),
                        said("Я давно не прислушиваюсь. [pause:14]Почти.", "turn")), NpcCard.AGAIN, ""),
                new Answer("Кто её собрал?", List.of(
                        said("Отдел выдал. А чинил местный механик. Дважды.", "point"),
                        said("Во второй раз она, кажется, и не была сломана.", "laugh")), NpcCard.AGAIN, ""),
                new Answer("А выключить её можно?", List.of(
                        said("Конечно! [mute]Вот. [pause:24]...Видите, лампочка всё ещё горит.", "nod"),
                        said("Я спрашивала в отделе. Мне ответили: «Так и должно быть». [pause:12]И быстро ушли.", "shrug")), NpcCard.AGAIN, ""),
                back())));
        topics.put(HERSELF, new Topic(List.of(
                said("Я из Бельгии, из французской части. Маленький город, одна площадь и три пекарни.", "chest"),
                said("Здесь третий год. [pause:10][think]Или четвёртый? Надо бы проверить.", "talk"),
                said("А вы? Скучаете по дому?", "peer")), List.of(
                new Answer("Скучаю", List.of(
                        said("Понимаю. Я вот скучаю по дождю. Там он вежливый: моросит и никому не мешает.", "think"),
                        said("Если станет совсем грустно, приходите. Помолчать не дам, зато поболтаем.", "chest")), NpcCard.AGAIN, ""),
                new Answer("Мой дом теперь здесь", List.of(
                        said("Вот как... [pause:10]Хорошо сказано. Мне понадобилось года два, чтобы так подумать.", "nod"),
                        said("А вслух я этого, кажется, ещё не говорила.", "think")), NpcCard.AGAIN, ""),
                new Answer("Чем заняты после смены?", List.of(
                        said("Слушаю пластинки. Настоящие, с треском. [pause:8]Этот треск хотя бы честный.", "open"),
                        said("Ещё кроссворды. Одиннадцать букв, «не умеет молчать»... [pause:12][laugh]Связистка? Нет, девять.", "think")),
                        NpcCard.AGAIN, ""),
                new Answer("Вы не любите тишину?", List.of(
                        said("Не люблю. В ней всегда кажется, что кто-то сейчас заговорит.", "nervous"),
                        said("Поэтому я говорю первой. Видите, как удобно?", "open")), NpcCard.AGAIN, ""),
                back())));
        topics.put(MECHANIC, new Topic(List.of(
                said("Механика? Конечно. [pause:10]Кто же его не знает.", "hands", unmarked(GLAD)),
                said("Ворчит так, словно ему платят за каждое слово. Но руки золотые.", "laugh", unmarked(GLAD)),
                said("Он сегодня зайдёт. [pause:10]Я не жду. Я просто смотрю на дверь.", "nervous", marked(GLAD)),
                said("Как у меня волосы? [pause:10]Нет, не отвечайте. Это был рабочий вопрос.", "turn", marked(GLAD))), List.of(
                new Answer("Он вам нравится?", List.of(
                        said("Что? Нет! [pause:14]То есть как специалист – безусловно.", "start"),
                        said("У него очень... [pause:14]аккуратная пайка. [turn]Давайте сменим тему.", "nervous")), NpcCard.AGAIN, ""),
                new Answer("О чём вы с ним говорите?", List.of(
                        said("О контактах, о предохранителях. [pause:10]Однажды он целый час молчал рядом со мной.", "talk"),
                        said("И знаете, мне не захотелось ничего говорить. [pause:14]Странно, правда?", "think")), NpcCard.AGAIN, ""),
                new Answer("Как его зовут?", List.of(
                        said("Джошуа. Джошуа Бирт. [pause:10]Он просил не произносить этого при колонке.", "whisper"),
                        said("Один раз я забылась. Он обернулся. [pause:14]Не ко мне. К ней.", "nervous")), NpcCard.AGAIN, ""),
                new Answer("Передать ему что-нибудь?", List.of(
                        said("О... [pause:10]Передайте, что колонка опять шипит. Пусть зайдёт, когда сможет.", "tune"),
                        said("Она не шипит. [pause:12]Но вы этого не говорите.", "hush")), NpcCard.AGAIN, "")
                        // What he promised before she forgot the player does not count any more.
                        .withTerms(when(unmarked(ASKS)).withMemory(0, ASKS, COMES)),
                back())));
        topics.put(FOREST, new Topic(List.of(
                said("По инструкции их следует избегать. Обычно я с инструкциями спорю. [pause:10]С этой – нет.", "crossed")), List.of(
                new Answer("Вы видели Торговца?", List.of(
                        said("Издали. Он поклонился. [pause:12]Голова при этом смотрела в другую сторону.", "nervous"),
                        said("Я вежливо кивнула и ушла. Очень быстро. [pause:8]Почти бегом.", "refuse")), NpcCard.AGAIN, ""),
                new Answer("А пенька Герби?", List.of(
                        said("Он назвал меня «болтливой коробкой». [pause:12]Я так и не поняла, меня или колонку.", "crossed"),
                        said("Мне не по себе, когда мебель ходит. И когда она грубит.", "shrug")), NpcCard.AGAIN, ""),
                new Answer("Чем плох мицелий?", List.of(
                        said("Люди с ним в голове замолкают посреди фразы и слушают. [pause:14]Не вас.", "nervous"),
                        said("Я всю жизнь работаю со связью. [pause:10]Такой связи я не пожелаю никому.", "refuse")), NpcCard.AGAIN, ""),
                back())));
        return new NpcCard(false, "Амелия Роше", new NpcCard.Look(Skins.AMELIE, null, null, true), NpcCard.ZOOM_USUAL, NpcCard.Route.NONE, topics,
                TalkStyle.OCULUS);
    }

    private static Answer back() {
        return new Answer("Понятно", List.of(), NpcCard.BACK, "");
    }

    private static Line said(String text, String emotion, Condition... when) {
        return new Line(text, emotion, NpcCard.ZOOM_USUAL, false).withWhen(List.of(when));
    }

    private static Terms when(Condition... all) {
        return Terms.NONE.withWhen(List.of(all));
    }

    private static Condition marked(String mark) {
        return new Condition(Kind.MARK, false, mark, 0);
    }

    private static Condition unmarked(String mark) {
        return new Condition(Kind.MARK, true, mark, 0);
    }
}
