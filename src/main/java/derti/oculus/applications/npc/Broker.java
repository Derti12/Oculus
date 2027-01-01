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
 * The Broker takes implants out, and that is all he does. He belongs neither to the company nor to the forest, trusts
 * neither of them, recruits nobody and does not try to be liked. He is no villain: who talks to him calmly gets calm
 * answers.
 *
 * <p>What he was before he says in small pieces, one in a visit at most, and never all of it: once he carried words and
 * boxes between two who did not want to see each other. Who and what it was the player may guess, see the marks.
 */
final class Broker {

    /** He has taken out an implant of the player. */
    static final String FREED = "брокер снял имплант";
    /** The trace on the temple is still to be seen: until somebody puts in a new one. */
    static final String SCAR = "след от импланта";
    /** The player has asked about his past; knows why he is called so; knows about the box. */
    static final String ASKED = "брокера спросили о прошлом";
    static final String NAMED = "брокер был посредником";
    static final String BOX = "брокер донёс коробку";

    private static final String HIMSELF = "он сам";
    private static final String WORK = "работа";
    private static final String SPARK = "спарк";
    private static final String FOREST = "лес";

    private Broker() {
    }

    static NpcCard card() {
        Condition met = new Condition(Kind.MET, false, "", 0);
        Condition implant = new Condition(Kind.IMPLANT, false, "", 0);
        Condition none = new Condition(Kind.IMPLANT, true, "", 0);
        Map<String, Topic> topics = new LinkedHashMap<>();
        topics.put(NpcCard.START, new Topic(List.of(
                said("Ещё один путник... [pause:14]Прекрасно.", "crossed", new Condition(Kind.MET, true, "", 0), unmarked(FREED)),
                said("Надеюсь, вы пришли не рассказывать мне о своих великих открытиях.", "stand", new Condition(Kind.MET, true, "", 0), unmarked(FREED)),
                said("А, снова вы. [pause:12]Голова на месте. Уже неплохо.", "nod", met, unmarked(FREED)),
                said("Вы. [pause:12]И без железки. Вам идёт.", "nod", marked(FREED), none),
                said("Так. [pause:16]Одну я из вас уже вытащил. Вы, выходит, соскучились.", "peer", marked(FREED), implant)), List.of(
                new Answer("Кто вы?", List.of(), HIMSELF, ""),
                new Answer("Снимите мой имплант", List.of(
                        said("Наконец-то разумный разговор. [pause:10]Покажите, что там у вас установлено.", "peer"),
                        said("И сразу предупреждаю: обратно я его вставлять не собираюсь.", "point")), NpcCard.AGAIN, Catalog.REMOVE)
                        .withTerms(when(implant)),
                new Answer("Чем вы занимаетесь?", List.of(), WORK, ""),
                NpcCard.others(),
                new Answer("До свидания", List.of(
                        said("Идите. Только постарайтесь не потерять голову раньше, чем решите избавиться от железки внутри неё.", "nod", implant),
                        said("Идите. [pause:10]И берегите голову. Она теперь целиком ваша.", "nod", none, marked(FREED)),
                        said("Идите. [pause:10]И не давайте ничего в себя вставлять. Сэкономите.", "nod", none, unmarked(FREED))), NpcCard.END, ""))));
        topics.put(NpcCard.OTHERS, new Topic(List.of(), List.of(
                new Answer("Что думаете о «Спарк»?", List.of(), SPARK, ""),
                new Answer("А о лесных жителях?", List.of(), FOREST, ""),
                new Answer("На чьей вы стороне?", List.of(
                        said("На своей. [pause:14]И советую вам однажды попробовать то же самое.", "crossed")), NpcCard.AGAIN, ""),
                NpcCard.returns())));
        topics.put(HIMSELF, new Topic(List.of(
                said("Кто я? Никто особенный. Хожу, где ходится, сплю, где не дует.", "shrug"),
                said("Снимать импланты я умею. За это кормят. [pause:10]Остальное неинтересно.", "stand")), List.of(
                new Answer("Вы живёте один?", List.of(
                        said("Один. Никто не храпит и не уговаривает.", "stand"),
                        said("Бывает голодно, бывает холодно. [pause:12]Зато никому не должен.", "shrug")), NpcCard.AGAIN, ""),
                new Answer("Почему вы помогаете людям?", List.of(
                        said("Помогаю? Не обольщайтесь. [pause:10]Вы платите – я работаю. Всё довольно просто.", "shrug")), NpcCard.AGAIN, ""),
                new Answer("Откуда у вас эта шаль?", List.of(
                        said("Старая. Ночью одеяло, днём дверь. [pause:10]Стены я с собой не ношу.", "chest"),
                        said("Греет без подписки. И обновлений не просит.", "stand")), NpcCard.AGAIN, ""),
                // One of these at a time, and the next one not before the next visit.
                new Answer("Кем вы были раньше?", List.of(
                        said("Вы пришли сюда снимать имплант или собирать чужие биографии?", "peer")), NpcCard.AGAIN, "")
                        .withTerms(when(unmarked(ASKED)).withMemory(0, ASKED, "")),
                new Answer("Почему вас зовут Брокер?", List.of(
                        said("Настойчивый вы человек. [pause:12]Ладно.", "turn"),
                        said("Брокер – это посредник. Двое не хотят друг друга видеть, но очень хотят договориться.", "stand"),
                        said("Я носил им слова. И коробки. [pause:16]На сегодня хватит.", "crossed")), NpcCard.AGAIN, "")
                        .withTerms(when(met, marked(ASKED), unmarked(NAMED)).withMemory(0, NAMED, "")),
                new Answer("Кому вы носили коробки?", List.of(
                        said("Одни пахли проводкой, другие сыростью. Платили одинаково аккуратно.", "turn"),
                        said("Однажды в коробке кто-то дышал. [pause:24]Я донёс. Я тогда всегда доносил.", "stand"),
                        said("С тех пор я смотрю, что внутри. [pause:12]И достаю.", "crossed")), NpcCard.AGAIN, "")
                        // Only to somebody who has left one of the two.
                        .withTerms(when(met, marked(NAMED), marked(FREED), unmarked(BOX)).withMemory(0, BOX, "")),
                new Answer("Что стало с тем, в коробке?", List.of(
                        said("Спросите у них. Обе стороны скажут, что он счастлив.", "stand"),
                        said("И обе скажут это одними и теми же словами. [pause:16]Разговор окончен.", "turn")), NpcCard.AGAIN, "")
                        .withTerms(when(marked(BOX))),
                back())));
        topics.put(WORK, new Topic(List.of(
                said("Снимаю импланты. Не ставлю, не чиню, не улучшаю. [pause:10]Снимаю.", "stand")), List.of(
                new Answer("Чем вам платить?", List.of(
                        said("Деньгами. Или находкой, какой нет на каждом прилавке.", "open"),
                        said("Рассказы о дружбе не принимаю. [pause:10]Уже пробовали.", "refuse")), NpcCard.AGAIN, ""),
                new Answer("Это больно?", List.of(
                        said("Да. [pause:20]Непривычно, когда отвечают честно, правда?", "peer"),
                        said("Там провода. Берусь и тяну. [pause:10]Держатся они крепче, чем обещания «Спарк».", "stand")), NpcCard.AGAIN, ""),
                new Answer("Куда вы их деваете?", List.of(
                        said("Под шаль. Молчат, ничего не советуют. [pause:10]Лучшая компания за неделю.", "chest"),
                        said("Нет, не продаю. Хозяева заплатили, чтобы их больше никто не носил.", "refuse")), NpcCard.AGAIN, ""),
                new Answer("Может, поработаем вместе?", List.of(
                        said("Сотрудничество? Звучит как начало очередной проблемы. [pause:10]Нет, благодарю.", "refuse")), NpcCard.AGAIN, ""),
                back())));
        topics.put(SPARK, new Topic(List.of(
                said("«Спарк»? Ха. [pause:12]Они сначала вставляют вам в голову железку...", "laugh"),
                said("...а потом рассказывают, насколько она необходима для вашей безопасности. Удобно устроились.", "crossed")), List.of(
                new Answer("Но импланты помогают", List.of(
                        said("Костыль тоже помогает. [pause:12]Но костыль не решает, куда вам идти.", "point")), NpcCard.AGAIN, ""),
                new Answer("Вы знаете кого-то оттуда?", List.of(
                        said("Знал. Вежливые люди. Вежливо улыбаются, вежливо закрывают дверь. [pause:14]Снаружи.", "turn")), NpcCard.AGAIN, ""),
                new Answer("Они вас не ищут?", List.of(
                        said("Прислали как-то письмо. Предлагали скидку. [pause:16]На имплант.", "shrug")), NpcCard.AGAIN, ""),
                back())));
        topics.put(FOREST, new Topic(List.of(
                said("А эти ничем не лучше. Только вместо проводов у них корни.", "refuse"),
                said("Не вижу большой разницы.", "crossed")), List.of(
                new Answer("Кто такая Мать Мицелий?", List.of(
                        said("Та, что никогда не просит. [pause:12]Она ждёт, пока вы сочтёте её мысль своей.", "stand"),
                        said("«Спарк» хотя бы берёт подпись. [pause:10]Хватит о ней.", "turn")), NpcCard.AGAIN, ""),
                new Answer("А мицелий вы убираете?", List.of(
                        said("Я достаю железо, а не пропалываю грядки. [pause:10]Это не ко мне.", "refuse")), NpcCard.AGAIN, ""),
                new Answer("Грибы хотя бы живые", List.of(
                        said("Плесень тоже живая. В гости вы её не зовёте.", "shrug")), NpcCard.AGAIN, ""),
                new Answer("Вы видели Торговца?", List.of(
                        said("Пересекались. Кланяется он красиво. [pause:12]После таких поклонов я проверяю карманы.", "crossed")), NpcCard.AGAIN, ""),
                back())));
        return new NpcCard(false, "Брокер", new NpcCard.Look(Skins.BROKER, null, null, false), NpcCard.ZOOM_USUAL, NpcCard.Route.NONE, topics,
                TalkStyle.CLOAK);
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
