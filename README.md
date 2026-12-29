# Oculus

Плагин для Paper 26.3: нейроинтерфейс внутри игры. Игроку ставят имплант, и ему открываются приложения Oculus.

## Что внутри

- меню Oculus с приложениями, темами и прошивками;
- импланты, вирусы и лечение;
- механик — NPC с кинематографичным диалогом, жестами и камерой;
- свои NPC: диалоги, эмоции и маршруты в окнах или командами;
- банк, казна и штрафы;
- контракты и доски контрактов, досье игроков;
- радар и маршруты;
- охранники: наручники и дубинка;
- жара в Незере;
- свой ресурспак, он собирается вместе с плагином.

## Требования

- сервер Paper 26.3;
- JDK 25 для сборки.

## Сборка и запуск

На Windows — `gradlew.bat`, на Linux и macOS — `./gradlew`.

| Команда | Что делает |
|---|---|
| `gradlew build` | собирает Oculus и прогоняет тесты |
| `gradlew runServer` | запускает тестовый сервер в папке `run` |

Результат в `build/libs`:

- `Oculus-<версия>.jar` — плагин, его кладут в `plugins`;
- `Oculus-ResourcePack.zip` — ресурспак, он же лежит внутри jar;
- `oculus-api-2.jar` — API для других плагинов.

## Вместе со StormCorePlugin

[StormCorePlugin](https://github.com/Stormgrizli/StormCorePlugin) добавляет редактор диалогов, в том числе для механика.
Он необязателен. Чтобы разрабатывать оба плагина сразу, склонируйте его внутрь этой папки:

```
git clone https://github.com/Stormgrizli/StormCorePlugin
```

Gradle подключит его сам: `runServer` запустит оба плагина, появятся команды `gradlew :StormCorePlugin:build` и
`gradlew buildAll` (оба jar лежат в `build/plugins`). Git-репозитории остаются раздельными.

## Основные команды

| Команда | Что делает |
|---|---|
| `/oculus` | открыть интерфейс |
| `/oculus npc add`, `remove`, `list` | поставить, убрать, показать механиков |
| `/oculus reload` | перечитать настройки |
| `/oculus doctor` | проверить ресурспак |
| `/radar` | радар |
| `/bank`, `/kazna` | банк и казна |
| `/netherheat` | жара в Незере |

Права описаны в [plugin.yml](src/main/resources/plugin.yml), настройки — в комментариях
[config.yml](src/main/resources/config.yml).

## Документация

- [Свои NPC](docs/OWN_NPC.md)
- [Ресурспак](docs/RESOURCE_PACK.md)
- [API механика для плагинов диалогов](docs/NPC_API.md)
