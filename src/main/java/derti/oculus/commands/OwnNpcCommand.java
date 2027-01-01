package derti.oculus.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import derti.oculus.Permissions;
import derti.oculus.api.NpcOption;
import derti.oculus.applications.mycelium.MyceliumManager;
import derti.oculus.applications.npc.Goods;
import derti.oculus.applications.npc.Held;
import derti.oculus.applications.npc.Npc;
import derti.oculus.applications.npc.NpcApi;
import derti.oculus.applications.npc.NpcCard;
import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Place;
import derti.oculus.applications.npc.NpcCard.Plate;
import derti.oculus.applications.npc.NpcCard.Route;
import derti.oculus.applications.npc.NpcCard.Step;
import derti.oculus.applications.npc.NpcEditor;
import derti.oculus.applications.npc.NpcManager;
import derti.oculus.applications.npc.Skins;
import derti.oculus.applications.npc.Stance;
import derti.oculus.applications.npc.Story;
import derti.oculus.applications.npc.TalkStyle;
import derti.oculus.config.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * {@code /onpc}: everything the windows of {@link NpcEditor} can do, typed; {@code /npcroute} is its part for routes.
 * It is about the NPC that was selected, or the nearest one. Numbers of lines and answers begin with 1.
 */
public final class OwnNpcCommand {

    private static final int REACH = 16;
    private static final String NONE = "none";

    /** What a player is working on. */
    private static final class Work {
        private @Nullable String npc;
        private String topic = NpcCard.START;
    }

    /** @param npc id */
    private record Job(Player player, String npc, String topic) {
    }

    private interface Deed {
        /** @return what to tell the player; {@code null}: nothing */
        @Nullable String run(CommandContext<CommandSourceStack> context, Job job);
    }

    private final NpcManager npcs;
    private final NpcEditor editor;
    private final Skins skins;
    private final Messages messages;
    private final MyceliumManager mycelium;
    private final Map<UUID, Work> work = new HashMap<>();

    public OwnNpcCommand(NpcManager npcs, NpcEditor editor, Skins skins, Messages messages, MyceliumManager mycelium) {
        this.mycelium = mycelium;
        this.npcs = npcs;
        this.editor = editor;
        this.skins = skins;
        this.messages = messages;
    }

    public void register(JavaPlugin plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(build().build(), "NPCs with your own dialogues", List.of());
            event.registrar().register(route("npcroute").requires(OwnNpcCommand::allowed).build(), "Routes of NPCs", List.of());
        });
    }

    private NpcCard withMushroom(NpcCard card) {
        String copy = NpcManager.copy(mycelium.items().mushroom());
        return copy == null ? card : Goods.mushroom(card, copy, mycelium.settings().mushroomPrice());
    }

    /** Never to anybody else, whoever is selected: it would take the place of what a mechanic can do. */
    private String goods(Player player) {
        String selected = work(player).npc;
        Npc merchant = selected != null && npcs.find(selected) != null && npcs.card(selected).isMerchant()
                ? npcs.find(selected) : npcs.nearest(player.getLocation(), REACH, NpcCard::isMerchant);
        if (merchant == null) {
            return "Рядом (до " + REACH + " блоков) нет торговца. Поставить нового, сразу с товаром: /onpc story merchant.";
        }
        select(player, merchant);
        NpcCard before = npcs.card(merchant.id());
        if (withMushroom(before) == before) {
            return "Не добавил: у торговца «" + npcs.name(merchant) + "» тема «товар» уже есть или для вопроса нет места.";
        }
        npcs.update(merchant.id(), this::withMushroom);
        return "Торговец «" + npcs.name(merchant) + "» теперь продаёт синий гриб. Цена и слова – в его диалоге, тема «товар».";
    }

    private static boolean allowed(CommandSourceStack source) {
        return source.getSender().hasPermission(Permissions.NPC_ADMIN);
    }

    // ── tree ─────────────────────────────────────────────────────

    private LiteralArgumentBuilder<CommandSourceStack> story() {
        LiteralArgumentBuilder<CommandSourceStack> story = Commands.literal("story");
        for (Story who : Story.values()) {
            story.then(Commands.literal(who.id()).executes(context -> withPlayer(context, player -> place(player, who))));
        }
        return story;
    }

    private String place(Player player, Story who) {
        NpcCard card = who.card();
        select(player, npcs.create(player.getLocation(), who == Story.MERCHANT && mycelium.settings().enabled() ? withMushroom(card) : card));
        return who.placed();
    }

    private LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("onpc").requires(OwnNpcCommand::allowed)
                .executes(context -> withPlayer(context, player -> {
                    editor.list(player);
                    return null;
                }))
                .then(Commands.literal("help").executes(context -> withPlayer(context, player -> {
                    messages.send(player, "onpc-help");
                    return null;
                })))
                .then(Commands.literal("create").then(words("name").executes(context -> withPlayer(context, player -> create(context, player)))))
                .then(story())
                // As it was before there was a command for everybody of the story.
                .then(Commands.literal("merchant").executes(context -> withPlayer(context, player -> {
                    return place(player, Story.MERCHANT);
                }))
                        .then(Commands.literal("goods").executes(context -> withPlayer(context, this::goods))))
                .then(Commands.literal("gerbi").executes(context -> withPlayer(context, player -> {
                    return place(player, Story.GERBI);
                })))
                .then(Commands.literal("list").executes(context -> withPlayer(context, this::list)))
                .then(Commands.literal("select")
                        .executes(context -> withPlayer(context, player -> select(player, npcs.nearest(player.getLocation(), REACH))))
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(suggest(context -> npcs.npcs().stream().map(Npc::id)))
                                .executes(context -> withPlayer(context, player -> select(player, npcs.find(string(context, "id")))))))
                .then(step("edit", (context, job) -> {
                    editor.open(job.player(), job.npc());
                    return null;
                }))
                .then(step("delete", (context, job) -> {
                    Npc npc = npcs.find(job.npc());
                    String name = npc == null ? job.npc() : npcs.name(npc);
                    if (npc != null) {
                        npcs.remove(npc);
                    }
                    return "Удалён: " + name + ".";
                }))
                .then(Commands.literal("name").then(words("name").executes(run((context, job) -> {
                    String name = string(context, "name").strip();
                    if (name.isEmpty() || name.length() > NpcCard.NAME_LENGTH) {
                        return "Имя – от 1 до " + NpcCard.NAME_LENGTH + " букв.";
                    }
                    npcs.update(job.npc(), card -> card.withName(name));
                    return "Теперь его зовут " + name + ".";
                }))))
                .then(Commands.literal("skin").then(words("nick").suggests(suggest(context -> Stream.of(Skins.MECHANIC, Skins.USUAL, Skins.MERCHANT, Skins.STUMP, Skins.AMELIE, Skins.BROKER)))
                        .executes(run(this::skin))))
                .then(Commands.literal("zoom").then(Commands.argument("percent", IntegerArgumentType.integer(NpcCard.ZOOM_MIN, NpcCard.ZOOM_MAX))
                        .executes(run((context, job) -> {
                            int zoom = number(context, "percent");
                            npcs.update(job.npc(), card -> card.withZoom(zoom));
                            return "Зум камеры в разговоре с ним: " + zoom + "%.";
                        }))))
                .then(Commands.literal("style").then(Commands.argument("style", StringArgumentType.word())
                        .suggests(suggest(context -> TalkStyle.OPTIONS.stream().map(NpcOption::id))).executes(run((context, job) -> {
                            String wanted = string(context, "style");
                            if (TalkStyle.OPTIONS.stream().noneMatch(option -> option.id().equals(wanted))) {
                                return "Такого вида нет. Есть: " + String.join(", ", TalkStyle.OPTIONS.stream().map(NpcOption::id).toList()) + ".";
                            }
                            npcs.update(job.npc(), card -> card.withStyle(TalkStyle.of(wanted)));
                            return "Плашки диалога: " + TalkStyle.of(wanted).label() + ".";
                        }))))
                .then(Commands.literal("pose").then(Commands.argument("pose", StringArgumentType.word())
                        .suggests(suggest(context -> Stance.OPTIONS.stream().map(NpcOption::id))).executes(run((context, job) -> {
                            String wanted = string(context, "pose");
                            if (Stance.OPTIONS.stream().noneMatch(option -> option.id().equals(wanted))) {
                                return "Такой позы нет. Есть: " + String.join(", ", Stance.OPTIONS.stream().map(NpcOption::id).toList()) + ".";
                            }
                            npcs.update(job.npc(), card -> card.withManner(card.manner().withStance(Stance.of(wanted))));
                            return "Поза: " + Stance.of(wanted).label() + ".";
                        }))))
                .then(Commands.literal("temper").then(Commands.argument("temper", StringArgumentType.word())
                        .suggests(suggest(context -> Stance.Temper.OPTIONS.stream().map(NpcOption::id))).executes(run((context, job) -> {
                            String wanted = string(context, "temper");
                            if (Stance.Temper.OPTIONS.stream().noneMatch(option -> option.id().equals(wanted))) {
                                return "Такого характера нет. Есть: calm, usual, nervous.";
                            }
                            npcs.update(job.npc(), card -> card.withManner(card.manner().withTemper(Stance.Temper.of(wanted))));
                            return "Характер движений: " + Stance.Temper.of(wanted).label() + ".";
                        }))))
                .then(Commands.literal("hold").then(Commands.argument("thing", StringArgumentType.word())
                        .suggests(suggest(context -> java.util.stream.Stream.concat(Held.Kind.OPTIONS.stream().map(NpcOption::id), java.util.stream.Stream.of("mine"))))
                        .executes(run((context, job) -> {
                            String wanted = string(context, "thing");
                            if (wanted.equals("mine")) {
                                String problem = npcs.give(job.npc(), job.player());
                                return problem != null ? problem : "Теперь у него в руках такой же предмет, как у тебя.";
                            }
                            if (Held.Kind.OPTIONS.stream().noneMatch(option -> option.id().equals(wanted))) {
                                return "Такого предмета нет. Есть: " + String.join(", ", Held.Kind.OPTIONS.stream().map(NpcOption::id).toList()) + " и mine – из твоей руки.";
                            }
                            if (wanted.equals(Held.Kind.OWN.id()) && npcs.card(job.npc()).manner().held().item().isEmpty()) {
                                return "Своего предмета у него ещё нет: возьми предмет в руку и введи /onpc hold mine.";
                            }
                            npcs.update(job.npc(), card -> card.withManner(card.manner().withHeld(card.manner().held().with(Held.Kind.of(wanted)))));
                            return "В руках: " + Held.Kind.of(wanted).label() + ".";
                        }))))
                .then(Commands.literal("shift").then(Commands.argument("forward", IntegerArgumentType.integer(-Stance.Manner.SHIFT_MAX, Stance.Manner.SHIFT_MAX))
                        .then(Commands.argument("up", IntegerArgumentType.integer(-Stance.Manner.SHIFT_MAX, Stance.Manner.SHIFT_MAX)).executes(run((context, job) -> {
                            int forward = number(context, "forward");
                            int up = number(context, "up");
                            npcs.update(job.npc(), card -> card.withManner(card.manner().withShift(forward, up)));
                            return "Сдвиг позы: вперёд " + forward + " см, вверх " + up + " см.";
                        })))))
                .then(step("here", (context, job) -> npcs.settle(job.npc(), job.player().getLocation()) ? "Теперь его место здесь."
                        : "Сейчас не получится: он с кем-то говорит."))
                .then(step("play", (context, job) -> npcs.rehearse(job.player(), job.npc(), null, () -> { }) ? null
                        : "Не получилось. Подойди к нему ближе 6 блоков, встань на землю и проверь, что диалог не пустой."))
                .then(step("forget", (context, job) -> {
                    npcs.forget(job.player(), job.npc());
                    return "Он тебя забыл: разговор начнётся как в первый раз.";
                }))
                .then(step("map", (context, job) -> {
                    editor.map(job.player(), job.npc(), NpcCard.START);
                    return null;
                }))
                .then(step("dialog", this::print))
                .then(topic())
                .then(lines("line", false))
                .then(answers())
                .then(lines("reply", true))
                .then(emotions())
                .then(route("route"));
    }

    private LiteralArgumentBuilder<CommandSourceStack> topic() {
        return Commands.literal("topic")
                .executes(run((context, job) -> "Темы: " + String.join(", ", npcs.card(job.npc()).topicNames()) + ". Сейчас: " + job.topic() + "."))
                .then(Commands.literal("open").then(words("topic").suggests(topics(false)).executes(run((context, job) -> {
                    String name = NpcCard.topicName(string(context, "topic"));
                    if (name == null) {
                        return "Так тему назвать нельзя.";
                    }
                    npcs.update(job.npc(), card -> card.topics().containsKey(name) ? card : card.withTopic(name, card.topic(name)));
                    work(job.player()).topic = name;
                    return "Работаем с темой " + name + ".";
                }))))
                .then(Commands.literal("delete").then(words("topic").suggests(topics(false)).executes(run((context, job) -> {
                    String name = string(context, "topic").strip();
                    if (!npcs.card(job.npc()).topics().containsKey(name)) {
                        return "Такой темы нет.";
                    }
                    npcs.update(job.npc(), card -> card.withoutTopic(name));
                    work(job.player()).topic = NpcCard.START;
                    return "Тема " + name + " удалена. Ответы, которые вели в неё, закончат разговор.";
                }))));
    }

    /** The lines of a topic, or with {@code reply} those after an answer, whose number comes first then. */
    private LiteralArgumentBuilder<CommandSourceStack> lines(String name, boolean reply) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(name);
        ArgumentBuilder<CommandSourceStack, ?> parent = reply ? index("answer") : root;
        parent.then(Commands.literal("add").then(words("text").executes(run((context, job) -> {
            Place place = place(context, job, reply);
            if (place == null) {
                return "Ответа с таким номером нет.";
            }
            if (npcs.card(job.npc()).lines(place).size() >= NpcCard.MAX_LINES) {
                return "Больше " + NpcCard.MAX_LINES + " реплик подряд нельзя.";
            }
            npcs.update(job.npc(), card -> card.editLines(place, all -> all.add(Line.of(text(context)))));
            return "Реплика " + npcs.card(job.npc()).lines(place).size() + " добавлена.";
        }))));
        parent.then(Commands.literal("walk")
                .executes(run((context, job) -> walk(context, job, reply, Route.SPEED)))
                .then(Commands.argument("speed", DoubleArgumentType.doubleArg(Route.SPEED_MIN, Route.SPEED_MAX))
                        .executes(run((context, job) -> walk(context, job, reply, DoubleArgumentType.getDouble(context, "speed"))))));
        parent.then(Commands.literal("wait").then(Commands.argument("seconds", IntegerArgumentType.integer(1, Step.SECONDS_MAX))
                .executes(run((context, job) -> step(context, job, reply, Step.pause(number(context, "seconds")))))));
        parent.then(Commands.literal("set").then(index("line").then(words("text").executes(run((context, job) -> edit(context, job, reply,
                line -> line.withText(text(context)), "Текст изменён."))))));
        parent.then(Commands.literal("emotion").then(index("line").then(Commands.argument("emotion", StringArgumentType.word())
                .suggests(emotionIds()).executes(run((context, job) -> {
                    String emotion = string(context, "emotion");
                    if (!emotion.equals(NONE) && NpcApi.emotions().stream().noneMatch(option -> option.id().equals(emotion))) {
                        return "Такой эмоции нет. Список: /onpc emotions.";
                    }
                    return change(context, job, reply, line -> line.withEmotion(emotion.equals(NONE) ? "" : emotion),
                            emotion.equals(NONE) ? "Без эмоции: он просто стоит." : "Эмоция: " + emotion + ".");
                })))));
        parent.then(Commands.literal("zoom").then(index("line").then(Commands.argument("percent",
                IntegerArgumentType.integer(NpcCard.ZOOM_MIN, NpcCard.ZOOM_MAX)).executes(run((context, job) -> edit(context, job, reply,
                line -> line.withZoom(number(context, "percent")), "Зум этой реплики: " + number(context, "percent") + "%."))))));
        parent.then(Commands.literal("player").then(index("line").then(Commands.argument("said", BoolArgumentType.bool())
                .executes(run((context, job) -> edit(context, job, reply, line -> line.withPlayer(BoolArgumentType.getBool(context, "said")),
                        BoolArgumentType.getBool(context, "said") ? "Это говорит игрок." : "Это говорит NPC."))))));
        parent.then(Commands.literal("plate").then(index("line")
                .then(Commands.literal("title").then(words("text").executes(run((context, job) -> plate(context, job, reply,
                        plate -> plate.withTitle(cut(text(context), Plate.TITLE_LENGTH)))))))
                .then(Commands.literal("text").then(words("text").executes(run((context, job) -> plate(context, job, reply,
                        plate -> plate.withText(cut(text(context).replace("\\n", "\n"), Plate.TEXT_LENGTH)))))))
                .then(Commands.literal("time").then(Commands.argument("seconds", IntegerArgumentType.integer(Plate.SECONDS_MIN, Plate.SECONDS_MAX))
                        .executes(run((context, job) -> plate(context, job, reply, plate -> plate.withSeconds(number(context, "seconds")))))))
                .then(Commands.literal("sign").then(Commands.argument("sign", StringArgumentType.word())
                        .suggests(suggest(context -> NpcApi.signs().stream().map(NpcOption::id))).executes(run((context, job) -> {
                            String sign = string(context, "sign");
                            return NpcApi.signs().stream().noneMatch(option -> option.id().equals(sign)) ? "Такого значка нет."
                                    : plate(context, job, reply, plate -> plate.withSign(sign));
                        }))))
                .then(Commands.literal("remove").executes(run((context, job) -> edit(context, job, reply, line -> line.withPlate(null),
                        "Плашки у этой реплики нет."))))));
        parent.then(Commands.literal("up").then(index("line").executes(run((context, job) -> move(context, job, reply, -1)))));
        parent.then(Commands.literal("down").then(index("line").executes(run((context, job) -> move(context, job, reply, 1)))));
        parent.then(Commands.literal("remove").then(index("line").executes(run((context, job) -> {
            Place place = place(context, job, reply);
            int index = number(context, "line") - 1;
            if (place == null || index >= npcs.card(job.npc()).lines(place).size()) {
                return "Реплики с таким номером нет.";
            }
            npcs.update(job.npc(), card -> card.editLines(place, all -> all.remove(index)));
            return "Реплика удалена.";
        }))));
        return reply ? root.then(parent) : root;
    }

    private LiteralArgumentBuilder<CommandSourceStack> answers() {
        return Commands.literal("answer")
                .then(Commands.literal("add").then(words("text").executes(run((context, job) -> {
                    int size = npcs.card(job.npc()).topic(job.topic()).answers().size();
                    if (size >= NpcCard.MAX_ANSWERS) {
                        return "Больше " + NpcCard.MAX_ANSWERS + " ответов на один вопрос нельзя.";
                    }
                    npcs.update(job.npc(), card -> card.editAnswers(job.topic(), all -> all.add(Answer.of(text(context)))));
                    return "Ответ " + (size + 1) + " добавлен. Что скажет NPC: /onpc reply " + (size + 1) + " add <текст>.";
                }))))
                .then(Commands.literal("set").then(index("answer").then(words("text").executes(run((context, job) -> answer(context, job,
                        answer -> answer.withText(text(context)), "Текст ответа изменён."))))))
                .then(Commands.literal("ask").then(index("answer").then(words("text").executes(run((context, job) -> {
                    int index = number(context, "answer") - 1;
                    NpcCard card = npcs.card(job.npc()).withQuestion(job.topic(), index, text(context));
                    if (index >= card.topic(job.topic()).answers().size()) {
                        return "Ответа с таким номером нет. Посмотреть: /onpc dialog.";
                    }
                    String topic = card.topic(job.topic()).answers().get(index).then();
                    if (card.topic(topic).answers().size() > NpcCard.MAX_ANSWERS) {
                        return "Больше " + NpcCard.MAX_ANSWERS + " ответов на один вопрос нельзя.";
                    }
                    npcs.update(job.npc(), now -> now.withQuestion(job.topic(), index, text(context)));
                    return "Вопрос добавлен в тему " + topic + ". Что скажет NPC: /onpc topic open " + topic + ", потом /onpc reply.";
                })))))
                .then(Commands.literal("then").then(index("answer").then(words("where").suggests(topics(true)).executes(run((context, job) -> {
                    String where = string(context, "where").strip();
                    if (!where.equals(NpcCard.AGAIN) && !where.equals(NpcCard.END) && !where.equals(NpcCard.BACK) && !npcs.card(job.npc()).topicNames().contains(where)) {
                        return "Такой темы нет. Создать: /onpc topic open " + where + ".";
                    }
                    return answer(context, job, answer -> answer.withThen(where), "Потом: " + where + ".");
                })))))
                .then(Commands.literal("action").then(index("answer").then(Commands.argument("action", StringArgumentType.word())
                        .suggests(suggest(context -> Stream.concat(Stream.of(NONE), NpcApi.deeds().stream().map(NpcOption::id))))
                        .executes(run((context, job) -> {
                            String action = string(context, "action");
                            if (!action.equals(NONE) && NpcApi.deeds().stream().noneMatch(option -> option.id().equals(action))) {
                                return "Такого действия нет.";
                            }
                            return answer(context, job, answer -> answer.withAction(action.equals(NONE) ? "" : action), "Действие: " + action + ".");
                        })))))
                .then(Commands.literal("remove").then(index("answer").executes(run((context, job) -> {
                    int index = number(context, "answer") - 1;
                    if (index >= npcs.card(job.npc()).topic(job.topic()).answers().size()) {
                        return "Ответа с таким номером нет.";
                    }
                    npcs.update(job.npc(), card -> card.editAnswers(job.topic(), all -> all.remove(index)));
                    return "Ответ удалён.";
                }))));
    }

    private LiteralArgumentBuilder<CommandSourceStack> emotions() {
        return Commands.literal("emotions")
                .executes(context -> withPlayer(context, player -> {
                    note(player, "Эмоции. Посмотреть: /onpc emotions <название>.");
                    NpcApi.emotions().forEach(option -> messages.send(player, "onpc-emotion", Placeholder.unparsed("id", option.id()),
                            Placeholder.unparsed("name", option.name())));
                    return null;
                }))
                .then(Commands.argument("emotion", StringArgumentType.word()).suggests(emotionIds()).executes(run((context, job) ->
                        npcs.preview(job.player(), job.npc(), string(context, "emotion")) > 0 ? null
                                : "Не получилось: такой эмоции нет, он далеко или с кем-то говорит.")));
    }

    private LiteralArgumentBuilder<CommandSourceStack> route(String name) {
        return Commands.literal(name)
                .executes(run((context, job) -> {
                    editor.route(job.player(), job.npc());
                    return null;
                }))
                .then(step("record", (context, job) -> {
                    editor.startRecording(job.player(), job.npc());
                    return null;
                }))
                .then(Commands.literal("stop").executes(context -> withPlayer(context, player -> {
                    if (npcs.recorded(player) == null) {
                        return "Ты сейчас ничего не записываешь. Начать: /npcroute record.";
                    }
                    String id = npcs.stopRecording(player);
                    if (id == null) {
                        return "Путь слишком короткий, маршрут не изменён.";
                    }
                    Route route = npcs.card(id).route();
                    return "Готово, точек: " + route.points().size() + ". Он ходит " + (route.circle() ? "по кругу." : "туда и обратно.");
                })))
                .then(Commands.literal("cancel").executes(context -> withPlayer(context, player -> {
                    npcs.cancelRecording(player);
                    return "Запись отменена, маршрут не изменён.";
                })))
                .then(step("add", (context, job) -> npcs.addPoint(job.player(), job.npc())
                        ? "Точка " + npcs.card(job.npc()).route().points().size() + " добавлена. Пустить ходить: /npcroute walk."
                        : "NPC стоит в другом мире."))
                .then(Commands.literal("remove")
                        .executes(run((context, job) -> removePoint(job, npcs.card(job.npc()).route().points().size())))
                        .then(index("point").executes(run((context, job) -> removePoint(job, number(context, "point"))))))
                .then(Commands.literal("wait").then(Commands.argument("seconds", IntegerArgumentType.integer(0, 3600))
                        .executes(run((context, job) -> stay(job, npcs.card(job.npc()).route().points().size(), number(context, "seconds"))))
                        .then(index("point").executes(run((context, job) -> stay(job, number(context, "point"), number(context, "seconds")))))))
                .then(Commands.literal("speed").then(Commands.argument("blocks", DoubleArgumentType.doubleArg(Route.SPEED_MIN, Route.SPEED_MAX))
                        .executes(run((context, job) -> change(job, route -> route.withSpeed(DoubleArgumentType.getDouble(context, "blocks")),
                                "Скорость изменена.")))))
                .then(step("circle", (context, job) -> change(job, route -> route.withCircle(true), "Ходит по кругу.")))
                .then(step("back", (context, job) -> change(job, route -> route.withCircle(false), "Ходит туда и обратно.")))
                .then(step("walk", (context, job) -> npcs.card(job.npc()).route().points().isEmpty()
                        ? "Маршрута ещё нет. Записать: /npcroute record." : change(job, route -> route.withOn(true), "Пошёл.")))
                .then(step("stand", (context, job) -> change(job, route -> route.withOn(false), "Он вернулся на своё место.")))
                .then(step("show", (context, job) -> {
                    npcs.showRoute(job.player(), job.npc());
                    return npcs.card(job.npc()).route().points().isEmpty() ? "Маршрута ещё нет." : null;
                }))
                .then(step("clear", (context, job) -> change(job, route -> route.withPoints(List.of()), "Маршрут стёрт.")));
    }

    // ── what they do ─────────────────────────────────────────────

    private @Nullable String create(CommandContext<CommandSourceStack> context, Player player) {
        String name = string(context, "name").strip();
        if (name.isEmpty() || name.length() > NpcCard.NAME_LENGTH) {
            return "Имя – от 1 до " + NpcCard.NAME_LENGTH + " букв.";
        }
        select(player, npcs.create(player.getLocation(), NpcCard.named(name)));
        return name + " на месте и выбран. Настроить: /onpc edit или присядь и нажми ПКМ по нему.";
    }

    private @Nullable String list(Player player) {
        messages.send(player, npcs.npcs().isEmpty() ? "npc-list-empty" : "onpc-list");
        for (Npc npc : npcs.npcs()) {
            Location place = npcs.place(npc.id());
            messages.send(player, "onpc-list-entry", Placeholder.unparsed("name", npcs.name(npc)), Placeholder.unparsed("id", npc.id()),
                    Placeholder.unparsed("place", place == null ? npc.world() : npc.world() + " " + place.getBlockX() + " " + place.getBlockY() + " " + place.getBlockZ()));
        }
        return null;
    }

    private String select(Player player, @Nullable Npc npc) {
        if (npc == null) {
            return "Такого NPC нет, а рядом (до " + REACH + " блоков) никого не видно.";
        }
        Work now = work(player);
        now.npc = npc.id();
        now.topic = NpcCard.START;
        return "Выбран: " + npcs.name(npc) + ".";
    }

    private @Nullable String skin(CommandContext<CommandSourceStack> context, Job job) {
        skins.find(string(context, "nick"), found -> {
            if (found.problem() != null) {
                note(job.player(), found.problem());
                return;
            }
            npcs.update(job.npc(), card -> card.withLook(found.look()));
            note(job.player(), "Скин: " + Skins.label(found.look()) + "." + (npcs.bodiesWork() ? ""
                    : " Ресурспак Oculus выключен (resource-pack.enabled), поэтому NPC виден обычным манекеном."));
        });
        return null;
    }

    private @Nullable String print(CommandContext<CommandSourceStack> context, Job job) {
        NpcCard card = npcs.card(job.npc());
        NpcCard.Topic topic = card.topic(job.topic());
        note(job.player(), "Тема " + job.topic() + (topic.lines().isEmpty() && topic.answers().isEmpty() ? " пуста. Добавить: /onpc line add <текст>." : ":"));
        printLines(job.player(), topic.lines(), "  ");
        for (int i = 0; i < topic.answers().size(); i++) {
            Answer answer = topic.answers().get(i);
            messages.send(job.player(), "onpc-answer", Placeholder.unparsed("n", Integer.toString(i + 1)), Placeholder.unparsed("text", answer.text()),
                    Placeholder.unparsed("then", answer.then() + (answer.action().isEmpty() ? "" : ", " + answer.action())
                            + (answer.terms().equals(derti.oculus.applications.npc.Terms.NONE) ? "" : " ◆")));
            printLines(job.player(), answer.reply(), "      ");
        }
        return null;
    }

    private void printLines(Player player, List<Line> lines, String margin) {
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            messages.send(player, "onpc-line", Placeholder.unparsed("margin", margin), Placeholder.unparsed("n", Integer.toString(i + 1)),
                    Placeholder.unparsed("text", line.step() != null ? step(line.step()) : (line.player() ? "Игрок: " : "") + line.text()),
                    Placeholder.unparsed("emotion", (line.when().isEmpty() ? "" : "◆ ") + (line.emotion().isEmpty() ? "" : line.emotion())
                            + (line.zoom() == NpcCard.ZOOM_USUAL ? "" : " " + line.zoom() + "%")
                            + (line.plate() == null ? "" : " ▣ " + (line.plate().title() + " " + line.plate().text()).replace('\n', ' ').strip())));
        }
    }

    private static String step(Step step) {
        NpcCard.Point to = step.to();
        return to == null ? "… ждёт " + step.seconds() + " сек." : "→ идёт в точку " + Math.round(to.x()) + " " + Math.round(to.y()) + " " + Math.round(to.z());
    }

    /** @return {@code null} when there is no such answer */
    private @Nullable Place place(CommandContext<CommandSourceStack> context, Job job, boolean reply) {
        if (!reply) {
            return new Place(job.topic(), -1);
        }
        int answer = number(context, "answer") - 1;
        return answer < npcs.card(job.npc()).topic(job.topic()).answers().size() ? new Place(job.topic(), answer) : null;
    }

    private String walk(CommandContext<CommandSourceStack> context, Job job, boolean reply, double speed) {
        NpcCard.Point to = npcs.point(job.player(), job.npc());
        return to == null ? "NPC стоит в другом мире." : step(context, job, reply, Step.walk(to, speed));
    }

    private String step(CommandContext<CommandSourceStack> context, Job job, boolean reply, Step step) {
        Place place = place(context, job, reply);
        if (place == null) {
            return "Ответа с таким номером нет.";
        }
        if (npcs.card(job.npc()).lines(place).size() >= NpcCard.MAX_LINES) {
            return "Больше " + NpcCard.MAX_LINES + " реплик подряд нельзя.";
        }
        npcs.update(job.npc(), card -> card.editLines(place, all -> all.add(Line.of(step))));
        return "Шаг " + npcs.card(job.npc()).lines(place).size() + " добавлен: "
                + (step.to() == null ? "ждёт " + step.seconds() + " сек." : "идёт сюда, и разговор продолжится здесь.");
    }

    /** Steps have neither words nor a plate. */
    private String edit(CommandContext<CommandSourceStack> context, Job job, boolean reply, UnaryOperator<Line> change, String done) {
        Place place = place(context, job, reply);
        int index = number(context, "line") - 1;
        List<Line> lines = place == null ? List.of() : npcs.card(job.npc()).lines(place);
        return index < lines.size() && lines.get(index).step() != null ? "Это шаг, а не реплика. Удали его и добавь заново."
                : change(context, job, reply, change, done);
    }

    private String change(CommandContext<CommandSourceStack> context, Job job, boolean reply, UnaryOperator<Line> change, String done) {
        Place place = place(context, job, reply);
        int index = number(context, "line") - 1;
        if (place == null || index >= npcs.card(job.npc()).lines(place).size()) {
            return "Реплики с таким номером нет. Посмотреть: /onpc dialog.";
        }
        npcs.update(job.npc(), card -> card.editLine(place, index, change));
        return done;
    }

    private String plate(CommandContext<CommandSourceStack> context, Job job, boolean reply, UnaryOperator<Plate> change) {
        String[] title = {null};
        String done = edit(context, job, reply, line -> {
            Line changed = line.withPlate(change.apply(line.plate() == null ? Plate.EMPTY : line.plate()));
            title[0] = changed.plate() == null ? null : changed.plate().title();
            return changed;
        }, "");
        return !done.isEmpty() ? done : title[0] == null ? "Сначала напиши заголовок или текст плашки."
                : "Плашка" + (title[0].isEmpty() ? "" : " «" + title[0] + "»") + " сохранена. Посмотреть: /onpc play.";
    }

    private String move(CommandContext<CommandSourceStack> context, Job job, boolean reply, int by) {
        Place place = place(context, job, reply);
        int index = number(context, "line") - 1;
        int size = place == null ? 0 : npcs.card(job.npc()).lines(place).size();
        if (index >= size || index + by < 0 || index + by >= size) {
            return "Дальше некуда.";
        }
        npcs.update(job.npc(), card -> card.editLines(place, all -> NpcCard.shift(all, index, by)));
        return "Теперь это реплика " + (index + by + 1) + ".";
    }

    private String answer(CommandContext<CommandSourceStack> context, Job job, UnaryOperator<Answer> change, String done) {
        int index = number(context, "answer") - 1;
        if (index >= npcs.card(job.npc()).topic(job.topic()).answers().size()) {
            return "Ответа с таким номером нет. Посмотреть: /onpc dialog.";
        }
        npcs.update(job.npc(), card -> card.editAnswer(job.topic(), index, change));
        return done;
    }

    private String change(Job job, UnaryOperator<Route> change, String done) {
        npcs.update(job.npc(), card -> card.withRoute(change.apply(card.route())));
        return done;
    }

    private String removePoint(Job job, int number) {
        List<NpcCard.Point> points = new ArrayList<>(npcs.card(job.npc()).route().points());
        if (number < 1 || number > points.size()) {
            return "Точки с таким номером нет.";
        }
        points.remove(number - 1);
        return change(job, route -> route.withPoints(points), "Точка " + number + " убрана.");
    }

    private String stay(Job job, int number, int seconds) {
        List<NpcCard.Point> points = new ArrayList<>(npcs.card(job.npc()).route().points());
        if (number < 1 || number > points.size()) {
            return "Точки с таким номером нет.";
        }
        points.set(number - 1, points.get(number - 1).withStay(seconds));
        return change(job, route -> route.withPoints(points), "На точке " + number + " он стоит " + seconds + " сек.");
    }

    // ── helpers ──────────────────────────────────────────────────

    private Work work(Player player) {
        return work.computeIfAbsent(player.getUniqueId(), id -> new Work());
    }

    private void note(Player player, String text) {
        messages.send(player, "npc-note", Placeholder.unparsed("text", text));
    }

    private int withPlayer(CommandContext<CommandSourceStack> context, Function<Player, @Nullable String> action) {
        if (!(context.getSource().getSender() instanceof Player player)) {
            messages.send(context.getSource().getSender(), "players-only");
            return 0;
        }
        String answer = action.apply(player);
        if (answer != null) {
            note(player, answer);
        }
        return Command.SINGLE_SUCCESS;
    }

    private Command<CommandSourceStack> run(Deed step) {
        return context -> withPlayer(context, player -> {
            Work now = work(player);
            if (now.npc == null || npcs.find(now.npc) == null) {
                Npc nearest = npcs.nearest(player.getLocation(), REACH);
                if (nearest == null) {
                    return "Рядом нет NPC. Создать: /onpc create <имя>, выбрать: /onpc select.";
                }
                select(player, nearest);
            }
            if (!npcs.card(now.npc).topicNames().contains(now.topic)) {
                now.topic = NpcCard.START;
            }
            return step.run(context, new Job(player, now.npc, now.topic));
        });
    }

    private LiteralArgumentBuilder<CommandSourceStack> step(String name, Deed step) {
        return Commands.literal(name).executes(run(step));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> words(String name) {
        return Commands.argument(name, (ArgumentType<String>) StringArgumentType.greedyString());
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> index(String name) {
        return Commands.argument(name, IntegerArgumentType.integer(1));
    }

    private SuggestionProvider<CommandSourceStack> topics(boolean places) {
        return suggest(context -> {
            Work now = context.getSource().getSender() instanceof Player player ? work(player) : null;
            Stream<String> names = now == null || now.npc == null ? Stream.empty() : npcs.card(now.npc).topicNames().stream();
            return places ? Stream.concat(Stream.of(NpcCard.AGAIN, NpcCard.BACK, NpcCard.END), names) : names;
        });
    }

    private static SuggestionProvider<CommandSourceStack> emotionIds() {
        return suggest(context -> Stream.concat(Stream.of(NONE), NpcApi.emotions().stream().map(NpcOption::id)));
    }

    private static SuggestionProvider<CommandSourceStack> suggest(Function<CommandContext<CommandSourceStack>, Stream<String>> values) {
        return (context, builder) -> {
            String typed = builder.getRemainingLowerCase();
            values.apply(context).filter(value -> value.toLowerCase(Locale.ROOT).startsWith(typed)).forEach(builder::suggest);
            return builder.buildFuture();
        };
    }

    private static String string(CommandContext<CommandSourceStack> context, String name) {
        return StringArgumentType.getString(context, name);
    }

    private static String text(CommandContext<CommandSourceStack> context) {
        return cut(string(context, "text").strip(), NpcCard.TEXT_LENGTH);
    }

    private static String cut(String text, int length) {
        return text.length() <= length ? text : text.substring(0, length);
    }

    private static int number(CommandContext<CommandSourceStack> context, String name) {
        return IntegerArgumentType.getInteger(context, name);
    }
}
