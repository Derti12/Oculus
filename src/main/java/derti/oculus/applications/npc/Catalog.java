package derti.oculus.applications.npc;

import derti.oculus.api.NpcOption;
import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.TalkCamera.Shot;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Names under which other plugins and texts know gestures, shots and actions. Ids are stored elsewhere: never change them. */
final class Catalog {

    static final Map<String, Gesture> GESTURES = new LinkedHashMap<>();
    static final Map<String, Shot> SHOTS = new LinkedHashMap<>();
    static final String IMPLANT = "implant";
    static final String CURE = "cure";
    static final String UPGRADE = "upgrade";
    static final String REMOVE = "remove";

    static final List<NpcOption> GESTURE_OPTIONS;
    static final List<NpcOption> SHOT_OPTIONS;
    static final List<NpcOption> ACTION_OPTIONS = List.of(new NpcOption(IMPLANT, "Поставить имплант"),
            new NpcOption(CURE, "Вылечить имплант"), new NpcOption(UPGRADE, "Обновить прошивку"),
            new NpcOption(REMOVE, "Снять имплант"));
    static final List<NpcOption> TAG_OPTIONS;
    /** What a plate is about. In the order of the pictures in tools/Npc.java. */
    static final List<NpcOption> SIGNS = List.of(new NpcOption("info", "Сообщение"), new NpcOption("task", "Задание"),
            new NpcOption("done", "Готово"), new NpcOption("alert", "Внимание"));

    static {
        List<NpcOption> gestures = new ArrayList<>();
        gesture(gestures, "talk", Gesture.TALK, "Говорит");
        gesture(gestures, "stand", Gesture.STAND, "Стоит спокойно");
        gesture(gestures, "open", Gesture.OPEN, "Разводит руки");
        gesture(gestures, "shrug", Gesture.SHRUG, "Пожимает плечами");
        gesture(gestures, "point", Gesture.POINT, "Показывает на игрока");
        gesture(gestures, "chest", Gesture.CHEST, "Рука на груди");
        gesture(gestures, "refuse", Gesture.REFUSE, "Отказывается");
        gesture(gestures, "crossed", Gesture.CROSSED, "Скрестил руки");
        gesture(gestures, "think", Gesture.THINK, "Задумался");
        gesture(gestures, "hush", Gesture.HUSH, "Палец к губам");
        gesture(gestures, "whisper", Gesture.CONFIDE, "Шепчет по секрету");
        gesture(gestures, "peer", Gesture.PEER, "Присматривается");
        gesture(gestures, "turn", Gesture.TURN, "Отворачивается");
        gesture(gestures, "laugh", Gesture.LAUGH, "Смеётся");
        gesture(gestures, "nervous", Gesture.NERVOUS, "Нервничает");
        gesture(gestures, "wave", Gesture.WAVE, "Машет рукой");
        gesture(gestures, "nod", Gesture.NOD, "Кивает");
        gesture(gestures, "start", Gesture.START, "Вздрагивает");
        gesture(gestures, "stretch", Gesture.STRETCH, "Потягивается");
        gesture(gestures, "scratch", Gesture.SCRATCH, "Чешет затылок");
        gesture(gestures, "look_around", Gesture.LOOK_AROUND, "Оглядывается");
        gesture(gestures, "hands", Gesture.HANDS, "Потирает руки");
        gesture(gestures, "ponder", Gesture.PONDER, "Ждёт, притопывает");
        gesture(gestures, "goodbye", Gesture.GOODBYE, "Коротко машет вслед");
        gesture(gestures, "sleep", Gesture.SLEEP, "Дремлет");
        gesture(gestures, "loom", Gesture.LOOM, "Нависает (торговец)");
        gesture(gestures, "bow", Gesture.BOW, "Кланяется с издёвкой (торговец)");
        gesture(gestures, "tilt", Gesture.TILT, "Склоняет голову набок (торговец)");
        gesture(gestures, "vial", Gesture.VIAL, "Разглядывает склянку (торговец)");
        gesture(gestures, "knock", Gesture.KNOCK, "Стучит посохом (торговец)");
        gesture(gestures, "wrap", Gesture.WRAP, "Кутается в крылья (торговец)");
        gesture(gestures, "unveil", Gesture.UNVEIL, "Распахивает крылья (торговец)");
        gesture(gestures, "ruffle", Gesture.RUFFLE, "Встряхивает перья (торговец)");
        gesture(gestures, "swivel", Gesture.SWIVEL, "Поворачивает голову назад и ухает (торговец)");
        gesture(gestures, "bob", Gesture.BOB, "Водит головой по кругу, как сова (торговец)");
        gesture(gestures, "groan", Gesture.GROAN, "Кряхтит, опираясь на посох (торговец)");
        gesture(gestures, "scorn", Gesture.SCORN, "Медленно переворачивает голову вверх ногами (торговец)");
        gesture(gestures, "threat", Gesture.THREAT, "Угрожает: крылья в стороны, шипит (торговец)");
        gesture(gestures, "strike", Gesture.STRIKE, "Бьёт посохом сверху, в диалоге без урона (торговец)");
        gesture(gestures, "soothe", Gesture.SOOTHE, "Успокаивается, отряхивается (торговец)");
        gesture(gestures, "toss", Gesture.TOSS, "Достаёт из-под крыла и бросает игроку (торговец)");
        gesture(gestures, "offer", Gesture.OFFER, "Достаёт из-за спины и протягивает игроку (торговец)");
        gesture(gestures, "withdraw", Gesture.WITHDRAW, "Щурится и прячет за спину (торговец)");
        gesture(gestures, "glad", Gesture.GLAD, "Сдержанно радуется (торговец)");
        gesture(gestures, "tune", Gesture.TUNE, "Крутит ручку колонки на плече (Амелия)");
        gesture(gestures, "mute", Gesture.MUTE, "Хлопает по колонке на плече (Амелия)");
        gesture(gestures, "flinch", Gesture.FLINCH, "Отшатывается и держится за бок");
        gesture(gestures, "scold", Gesture.SCOLD, "Потирает руку и грозит пальцем (механик)");
        gesture(gestures, "huff", Gesture.HUFF, "Поправляет очки и возмущается (Амелия)");
        gesture(gestures, "glare", Gesture.GLARE, "Отряхивает плечо и подаётся ближе (Брокер)");
        GESTURE_OPTIONS = List.copyOf(gestures);

        List<NpcOption> shots = new ArrayList<>();
        shot(shots, "wide", Shot.WIDE, "Общий план");
        shot(shots, "npc", Shot.NPC, "NPC по пояс");
        shot(shots, "close", Shot.CLOSE, "NPC крупно");
        shot(shots, "shoulder", Shot.SHOULDER, "Из-за плеча игрока");
        shot(shots, "player", Shot.FACE, "Лицо игрока");
        SHOT_OPTIONS = List.copyOf(shots);

        List<NpcOption> tags = new ArrayList<>(List.of(new NpcOption("pause:20", "Пауза, тики (20 = 1 секунда)"),
                new NpcOption("slow", "Говорит медленно"), new NpcOption("fast", "Говорит быстро"),
                new NpcOption("normal", "Обычная скорость")));
        tags.addAll(gestures);
        TAG_OPTIONS = List.copyOf(tags);
    }

    private Catalog() {
    }

    /** What an admin reads; an emotion of another version is shown as it is. */
    static String emotion(String id) {
        return GESTURE_OPTIONS.stream().filter(option -> option.id().equals(id)).map(NpcOption::name).findFirst().orElse(id);
    }

    /** @return number of the picture; the first one for an unknown id */
    static int sign(String id) {
        return Math.max(0, SIGNS.stream().map(NpcOption::id).toList().indexOf(id));
    }

    private static void gesture(List<NpcOption> options, String id, Gesture gesture, String name) {
        GESTURES.put(id, gesture);
        options.add(new NpcOption(id, name));
    }

    private static void shot(List<NpcOption> options, String id, Shot shot, String name) {
        SHOTS.put(id, shot);
        options.add(new NpcOption(id, name));
    }
}
