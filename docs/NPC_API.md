# API механика для плагина диалогов (версия 2)

Oculus управляет телом NPC, камерой, показом реплик и ответов, кликами и действиями. Плагин диалогов хранит
диалоги и решает, что будет дальше. Oculus от него не зависит. Подробности — в javadoc, он в `oculus-api-2-sources.jar`.

## Подключение

`gradlew build` кладёт в `build/libs` файлы `oculus-api-2.jar` и `oculus-api-2-sources.jar`.

```kotlin
compileOnly(files("libs/oculus-api-2.jar")) // только compileOnly: внутрь своего jar не вкладывать
```

- `plugin.yml`: `softdepend: [Oculus]`.
- `paper-plugin.yml`: `dependencies.server.Oculus` с `load: BEFORE`, `required: false`, `join-classpath: true`.
- Классы `derti.oculus.api` трогайте только из отдельного класса, который создаётся при включённом Oculus.

## Ответы на восемь вопросов

1. **Клик.** `OculusNpcInteractEvent(player, npcId)`: один раз на клик ПКМ, во время разговора не приходит. Отмените его,
   если ведёте диалог сами. Не отменён — начнётся собственный диалог Oculus. `open()` можно вызвать прямо в событии.
2. **`say` → `onEnd`.** Когда игрок прочитал: нажал «дальше» или подождал несколько секунд. Первый клик показывает
   реплику целиком, второй идёт дальше. Длинный текст делится на части сам, `onEnd` придёт после последней.
3. **`ask(prompt, options, onPick)`.** Индекс с 0, от 1 до 9 ответов, иначе `IllegalArgumentException`. `prompt` может быть
   `null`. На строку ответа помещается около 30 букв, остальное обрезается. Клавиши 1–5, дальше колесом или W/S.
4. **Результат действия.** `SUCCESS` — сделано и оплачено. `FAILED` — нельзя: нет денег, материалов, импланта, выключено.
   `CANCELLED` — делать нечего: имплант уже стоит, вируса нет, прошивка последняя. `check(id)` скажет то же заранее.
5. **`onClose(reason)`.** Ровно один раз и всегда, **в том числе после вашего `close()`**, когда игроку уже вернули
   камеру и слот. Причины: `FINISHED`, `LEFT` (Shift), `TIMEOUT` (минута без выбора или без следующей реплики),
   `INTERRUPTED`, `QUIT`. С начала закрытия `onEnd`, `onPick` и результат не приходят. Уже начатое действие тогда не
   выполняется и не оплачивается.
6. **Метки.** `tags()` отдаёт все, id вставляется в скобки как есть: `"[" + id + "]"`. Пауза в тиках, от 1 до 200.
   Скобка — `[[`. Чужой текст (ник, ввод игрока) пропускайте через `OculusNpcApi.escape()`. Неизвестная метка остаётся текстом.
7. **Формат.** Обычный текст без MiniMessage и цветов: цвета берутся из темы игрока. Плейсхолдеры подставляете вы.
8. **Общее.** `npcId` — строка, не меняется после рестарта. Только главный поток, иначе `IllegalStateException`.

## Правила

- Одно дело за раз: новые `say`, `ask`, `run` — после ответа на предыдущий, можно прямо из него. Иначе `IllegalStateException`.
- Ответ никогда не приходит изнутри самого вызова.
- `open()` вернёт пустое, если игрок уже говорит, не стоит на земле, мёртв, оглушён или дальше 6 блоков от NPC.
- Исключение в вашем обработчике закрывает разговор с `INTERRUPTED` и пишется в ваш лог.
- `preview(player, npcId, gestureId)` — для кнопки «Показать». `false`, если NPC занят или рядом никого нет.
- Если с NPC говорят сразу несколько игроков, жестами управляет разговор первого.
- Списки берите из API, а не из таблиц ниже: они будут расти.

## Версия 2: ходьба, реплики игрока и тела для чужих NPC

- **Ходьба.** `move(npcId, location)` ставит NPC в точку. Зовите каждый тик маленькими шагами: ноги, колени и руки пойдут
  сами, в темпе скорости. Шаг больше 1,5 блока считается телепортом. `false` — NPC сейчас с кем-то говорит, неизвестен или
  точка в другом мире. После рестарта он снова дома.
- **Дом.** `settle(npcId, location)` запоминает новое место навсегда. `NpcInfo.place()` — где он сейчас, `home()` — где дом.
- **`isTalking(npcId)`** — занят ли он разговором.
- **Реплика игрока.** `new NpcLine(текст, "player", "stand", имяИгрока)`: в кадре лицо игрока, подписано его именем.
- **Тело для своего NPC.** `dress(plugin, mannequin, skin)` рисует поверх манекена тело с локтями, коленями, жестами,
  анимациями бездействия и ходьбы. Манекен остаётся вашим: двигайте его, и тело пойдёт следом. Клик по телу приходит как
  обычный `PlayerInteractEntityEvent` с манекеном.
  - `NpcBody.listen(player)` — игрок заговорил с ним, `dismiss(player)` — закончил, `perform(жест)` — показать жест.
    Жест зовите после `listen`.
  - Скин с `texture` виден сразу, пак заново не грузится. Скин с `pack` (текстура чужого пака) виден, только когда
    ресурспак раздаёт сам Oculus (`resource-pack.host.enabled`), иначе остаётся обычный манекен.
  - Игроки без ресурспака видят обычный манекен.

## Пример

```java
package storm;

import derti.oculus.api.NpcLine;
import derti.oculus.api.NpcSession;
import derti.oculus.api.OculusNpcApi;
import derti.oculus.api.OculusNpcInteractEvent;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

/** Создавать, только если Bukkit.getPluginManager().isPluginEnabled("Oculus"). */
public final class OculusBridge implements Listener {

    private final Plugin plugin;
    private final OculusNpcApi oculus = Bukkit.getServicesManager().load(OculusNpcApi.class);

    public OculusBridge(Plugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(ignoreCancelled = true)
    public void onNpc(OculusNpcInteractEvent event) {
        // Здесь: если к event.getNpcId() не привязан ваш диалог — return, заговорит сам Oculus.
        event.setCancelled(true);
        oculus.open(plugin, event.getPlayer(), event.getNpcId()).ifPresent(this::talk);
    }

    private void talk(NpcSession session) {
        session.onClose(reason -> plugin.getLogger().info("Разговор окончен: " + reason));
        session.say(NpcLine.of("Была партия. [whisper]Её отозвали.[pause:20] [shrug]Не помню.").withShot("close"),
                () -> session.ask("Ставим?", List.of("Да", "Нет"), index -> {
                    if (index == 0) {
                        session.run("implant", result -> session.close());
                    } else {
                        session.close();
                    }
                }));
    }
}
```

## Жесты — `gestures()`

Те же id работают как метки: `[shrug]`.

| id | Что делает |
|---|---|
| `talk` | Говорит |
| `stand` | Стоит спокойно |
| `open` | Разводит руки |
| `shrug` | Пожимает плечами |
| `point` | Показывает на игрока |
| `chest` | Рука на груди |
| `refuse` | Отказывается |
| `crossed` | Скрестил руки |
| `think` | Задумался |
| `hush` | Палец к губам |
| `whisper` | Шепчет по секрету |
| `peer` | Присматривается |
| `turn` | Отворачивается |
| `laugh` | Смеётся |
| `nervous` | Нервничает |
| `wave` | Машет рукой |
| `nod` | Кивает |
| `start` | Вздрагивает |
| `stretch` | Потягивается |
| `scratch` | Чешет затылок |
| `look_around` | Оглядывается |
| `hands` | Потирает руки |
| `ponder` | Ждёт, притопывает |
| `goodbye` | Коротко машет вслед |
| `sleep` | Дремлет |
| `loom` | Нависает (торговец; другие – `peer`) |
| `bow` | Кланяется с издёвкой (торговец; другие – `chest`) |
| `tilt` | Склоняет голову набок (торговец; другие – `think`) |
| `vial` | Разглядывает склянку (торговец; другие – `think`) |
| `knock` | Стучит посохом (торговец; другие – `nod`) |
| `wrap` | Кутается в крылья (торговец; другие – `crossed`) |
| `unveil` | Распахивает крылья (торговец; другие – `open`) |
| `ruffle` | Встряхивает перья (торговец; другие – `scratch`) |
| `swivel` | Поворачивает голову назад и ухает (торговец; другие – `look_around`) |
| `bob` | Водит головой по кругу (торговец; другие – `peer`) |
| `groan` | Кряхтит, опираясь на посох (торговец; другие – `stretch`) |
| `scorn` | Медленно переворачивает голову вверх ногами (торговец; другие – `peer`) |
| `threat` | Расправляет крылья и шипит (торговец; другие – `refuse`) |
| `strike` | Бьёт посохом сверху, без урона (торговец; другие – `point`) |
| `toss` | Достаёт из-под крыла и бросает игроку (торговец; другие – `point`) |
| `offer` | Достаёт из-за спины и протягивает, ждёт (торговец; другие – `point`) |
| `withdraw` | Щурится и прячет за спину (торговец; другие – `refuse`) |
| `glad` | Немного радуется (торговец; другие – `laugh`) |
| `tune` | Крутит ручку колонки на плече (для Амелии) |
| `mute` | Хлопает по колонке на плече (для Амелии) |
| `soothe` | Успокаивается и отряхивается (торговец; другие – `crossed`) |

## Ракурсы — `shots()`

| id | Что видно |
|---|---|
| `wide` | Общий план |
| `npc` | NPC по пояс |
| `close` | NPC крупно |
| `shoulder` | Из-за плеча игрока |
| `player` | Лицо игрока |

## Действия — `actions()`

| id | Что делает |
|---|---|
| `implant` | Поставить имплант |
| `cure` | Вылечить имплант, платно |
| `upgrade` | Поставить следующую прошивку, за АР со счёта |
| `remove` | Снять имплант, платно (деньги) |

## Другие метки

`[pause:20]`, `[slow]`, `[fast]`, `[normal]`. Скорость держится до конца реплики.
