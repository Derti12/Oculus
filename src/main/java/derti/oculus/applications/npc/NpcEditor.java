package derti.oculus.applications.npc;

import derti.oculus.Permissions;
import derti.oculus.api.NpcOption;
import derti.oculus.applications.npc.NpcCard.Answer;
import derti.oculus.applications.npc.NpcCard.Line;
import derti.oculus.applications.npc.NpcCard.Place;
import derti.oculus.applications.npc.NpcCard.Plate;
import derti.oculus.applications.npc.NpcCard.Point;
import derti.oculus.applications.npc.NpcCard.Route;
import derti.oculus.applications.npc.NpcCard.Step;
import derti.oculus.applications.npc.NpcCard.Topic;
import derti.oculus.applications.npc.Terms.Condition;
import derti.oculus.applications.npc.Terms.Goods;
import derti.oculus.applications.npc.Terms.Kind;
import derti.oculus.applications.bank.BankManager;
import derti.oculus.config.Messages;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

/**
 * The settings of an NPC as windows of the game itself: there is room for long texts and they can be typed in place.
 * Every button of a window with fields saves them first, so nothing that was typed is lost.
 */
public final class NpcEditor {

    private static final int WIDE = 310;
    private static final int HALF = 150;
    private static final int THIRD = 118;
    private static final int LABEL = 44;
    private static final int LINK_LENGTH = 400;
    private static final Duration LIFETIME = Duration.ofHours(1);

    private static final String TEXT = "text";
    private static final String WHO = "who";
    private static final String ZOOM = "zoom";
    private static final String NAME = "name";
    private static final String SKIN = "skin";
    private static final String SPEED = "speed";
    private static final String STAY = "stay";
    private static final String SIGN = "sign";
    private static final String STYLE = "style";
    private static final String STANCE = "stance";
    private static final String TEMPER = "temper";
    private static final String HELD = "held";
    private static final String FORWARD = "forward";
    private static final String UP = "up";
    private static final String AMOUNT = "amount";
    private static final String MONEY = "money";
    private static final String MARK = "mark";
    private static final String FORGET = "forget";
    private static final String EVERY = "every";
    private static final String REPLY = "reply";
    private static final String THEN = "then";
    /** Instead of a place an answer leads to: questions of its own. */
    private static final String MORE = "more";

    private final JavaPlugin plugin;
    private final NpcManager npcs;
    private final Skins skins;
    private final Messages messages;
    /** Who works on the map of a dialogue: windows that are opened from there lead back to it. */
    private final Map<Player, View> views = new WeakHashMap<>();

    /** @param root the topic on the left @param line a line was opened from the map itself, not from the list of an answer */
    private record View(String root, boolean line) {
    }

    public NpcEditor(JavaPlugin plugin, NpcManager npcs, Skins skins, Messages messages) {
        this.plugin = plugin;
        this.npcs = npcs;
        this.skins = skins;
        this.messages = messages;
    }

    // ── window ───────────────────────────────────────────────────

    /** One window while it is put together. */
    private final class Window {

        private final Player player;
        private final TextColor accent;
        private final Component title;
        private final List<DialogBody> body = new ArrayList<>();
        private final List<DialogInput> inputs = new ArrayList<>();
        private final List<ActionButton> buttons = new ArrayList<>();
        /** Keeps what was typed, before any button does its work. */
        private Consumer<DialogResponseView> save = view -> { };

        private Window(Player player, String title) {
            this.player = player;
            accent = npcs.theme(player).primary();
            this.title = Component.text(title, NamedTextColor.WHITE);
        }

        private Window text(String text) {
            return text(Component.text(text, NamedTextColor.GRAY));
        }

        private Window text(Component text) {
            body.add(DialogBody.plainMessage(text, WIDE));
            return this;
        }

        /** The map: it is wider than other texts, and its width must not change. */
        private Window map(Component map) {
            body.add(DialogBody.plainMessage(map, DialogMap.WIDTH + 10));
            return this;
        }

        private Window input(DialogInput input) {
            inputs.add(input);
            return this;
        }

        private Window field(String key, String label, String value, int length) {
            return input(DialogInput.text(key, Component.text(label, NamedTextColor.GRAY)).width(WIDE).maxLength(length)
                    .initial(cut(value, length)).build());
        }

        private Window area(String key, String label, String value, int length) {
            return input(DialogInput.text(key, Component.text(label, NamedTextColor.GRAY)).width(WIDE).maxLength(length)
                    .initial(cut(value, length)).multiline(TextDialogInput.MultilineOptions.create(8, 70)).build());
        }

        private Window range(String key, String label, float from, float to, float step, float value) {
            return input(DialogInput.numberRange(key, Component.text(label), from, to).width(WIDE).step(step)
                    .initial(Math.clamp(value, from, to)).build());
        }

        private Window button(Component label, String tip, int width, Consumer<Player> action) {
            buttons.add(make(label, tip, width, action));
            return this;
        }

        private Window button(String label, String tip, int width, Consumer<Player> action) {
            return button(Component.text(label, NamedTextColor.WHITE), tip, width, action);
        }

        private Window accent(String label, String tip, int width, Consumer<Player> action) {
            return button(Component.text(label, accent), tip, width, action);
        }

        private Window danger(String label, String tip, int width, Consumer<Player> action) {
            return button(Component.text(label, NamedTextColor.RED), tip, width, action);
        }

        private ActionButton make(Component label, String tip, int width, Consumer<Player> action) {
            Consumer<DialogResponseView> keep = view -> save.accept(view);
            return ActionButton.builder(label).tooltip(tip.isEmpty() ? null : Component.text(tip, NamedTextColor.GRAY)).width(width)
                    .action(DialogAction.customClick((view, audience) -> clicked(player, view, keep, action),
                            ClickCallback.Options.builder().uses(ClickCallback.UNLIMITED_USES).lifetime(LIFETIME).build())).build();
        }

        /** @param exit what the button at the bottom does; Escape only closes the window */
        private void open(int columns, String exit, Consumer<Player> back) {
            ActionButton last = make(Component.text(exit, NamedTextColor.GRAY), "", HALF, back);
            Dialog dialog = Dialog.create(factory -> factory.empty()
                    .base(DialogBase.builder(title).canCloseWithEscape(true).pause(false)
                            .afterAction(DialogBase.DialogAfterAction.WAIT_FOR_RESPONSE).body(body).inputs(inputs).build())
                    .type(buttons.isEmpty() ? DialogType.notice(last) : DialogType.multiAction(buttons, last, columns)));
            player.showDialog(dialog);
        }
    }

    /** The client waits for another window or for the end of this one, whatever happens. */
    private void clicked(Player player, Consumer<Player> action) {
        clicked(player, null, view -> { }, action);
    }

    private void clicked(Player player, @Nullable DialogResponseView view, Consumer<DialogResponseView> save, Consumer<Player> action) {
        if (!plugin.getServer().isPrimaryThread()) {
            plugin.getServer().getScheduler().runTask(plugin, () -> clicked(player, view, save, action));
            return;
        }
        if (!player.isOnline()) {
            return;
        }
        if (!player.hasPermission(Permissions.NPC_ADMIN)) {
            player.closeDialog();
            messages.send(player, "no-permission");
            return;
        }
        save.accept(view);
        action.accept(player);
    }

    private static String cut(String text, int length) {
        return text.length() <= length ? text : text.substring(0, length);
    }

    private static String label(String text, int length) {
        return text.length() <= length ? text : text.substring(0, length - 1).stripTrailing() + "…";
    }

    private void note(Player player, String text) {
        messages.send(player, "npc-note", Placeholder.unparsed("text", text));
    }

    /** @return {@code false} when somebody removed him meanwhile; then the list is open */
    private boolean gone(Player player, String id) {
        if (npcs.find(id) != null) {
            return false;
        }
        list(player);
        return true;
    }

    private String name(String id) {
        Npc npc = npcs.find(id);
        return npc == null ? id : npcs.name(npc);
    }

    // ── NPCs ─────────────────────────────────────────────────────

    public void list(Player player) {
        views.remove(player);
        Window window = new Window(player, "NPC");
        window.text(npcs.npcs().isEmpty() ? "NPC пока нет. Встань туда, где он должен стоять, и создай первого."
                : "Выбери, кого настроить. То же самое: присядь и нажми ПКМ по NPC.");
        for (Npc npc : npcs.npcs()) {
            NpcCard card = npcs.card(npc.id());
            Location place = npcs.place(npc.id());
            String far = place != null && place.getWorld().equals(player.getWorld())
                    ? " · " + Math.round(place.distance(player.getLocation())) + " м" : " · " + npc.world();
            window.button(npcs.name(npc) + far, (card.mechanic() ? "Механик: ставит импланты" : "Свой NPC") + "\n" + npc.id(), WIDE,
                    p -> open(p, npc.id()));
        }
        window.accent("+ Создать NPC здесь", "Он встанет на твоё место и будет смотреть туда же", WIDE, this::create);
        window.open(1, "Закрыть", Player::closeDialog);
    }

    private void create(Player player) {
        Window window = new Window(player, "Новый NPC");
        window.text("Он появится там, где ты стоишь, и будет смотреть туда же.");
        window.field(NAME, "Имя", "", NpcCard.NAME_LENGTH);
        window.input(styles(TalkStyle.OCULUS));
        window.text("«Окулус» – голограммы в цветах темы игрока, «Бумага» – старые листы, будто импланта нет. Потом меняется во «Внешности».");
        String[] name = {""};
        TalkStyle[] style = {TalkStyle.OCULUS};
        window.save = view -> {
            name[0] = text(view, NAME, "");
            style[0] = TalkStyle.of(text(view, STYLE, ""));
        };
        window.accent("Создать", "", HALF, p -> {
            if (name[0].isBlank()) {
                create(p);
            } else {
                String id = npcs.create(p.getLocation(), NpcCard.named(name[0].strip())).id();
                npcs.update(id, card -> card.withStyle(style[0]));
                open(p, id);
            }
        });
        window.open(1, "Назад", this::list);
    }

    private static DialogInput styles(TalkStyle now) {
        return DialogInput.singleOption(STYLE, Component.text("Плашки диалога"), TalkStyle.OPTIONS.stream().map(style ->
                SingleOptionDialogInput.OptionEntry.create(style.id(), Component.text(style.name()), style.id().equals(now.id()))).toList())
                .width(WIDE).build();
    }

    public void open(Player player, String id) {
        views.remove(player);
        if (gone(player, id)) {
            return;
        }
        NpcCard card = npcs.card(id);
        Window window = new Window(player, name(id));
        if (card.mechanic()) {
            window.text(card.speaks() ? "Это механик со своим диалогом: вместо обычного разговора он говорит то, что ты написал."
                    : "Это механик: пока диалог пуст, он говорит как обычно и ставит импланты.");
        }
        int lines = card.topics().values().stream().mapToInt(topic -> topic.lines().size()).sum();
        int answers = card.topics().values().stream().mapToInt(topic -> topic.answers().size()).sum();
        window.text("Реплик: " + lines + " · ответов: " + answers + " · тем: " + card.topicNames().size() + "\nМаршрут: "
                + (card.route().points().isEmpty() ? "нет" : card.route().points().size() + " точек, " + (card.route().on() ? "ходит" : "стоит"))
                + "\nПоза: " + card.manner().stance().label() + holds(card) + "\nСкин: " + label(Skins.label(card.look()), LABEL) + " · зум камеры: " + card.zoom() + "%\nПлашки диалога: " + card.style().label());
        window.accent("Карта диалога", "Все ветки сразу: реплики, ответы и куда они ведут. Всё меняется прямо там", HALF, p -> map(p, id, NpcCard.START));
        window.accent("Диалог списком", "То же самое по одной теме, без картинок", HALF, p -> {
            views.remove(p);
            topic(p, id, NpcCard.START);
        });
        window.accent("Маршрут", "Где он ходит", HALF, p -> route(p, id));
        window.button("Внешность", "Имя, скин, поза, плашки диалога, камера", HALF, p -> look(p, id));
        window.button("▶ Поговорить", "Как увидит игрок. Подойди к нему ближе 6 блоков", HALF, p -> rehearse(p, id, null, q -> open(q, id)));
        window.button("Забыть меня", "Он снова видит тебя впервые: чтобы проверить диалог ещё раз. Других игроков это не касается", HALF, p -> {
            npcs.forget(p, id);
            note(p, "Он тебя забыл. Метки, которые оставлял его диалог, стёрты.");
            open(p, id);
        });
        window.button("Поставить сюда", "Новое место – там, где ты стоишь", HALF, p -> {
            if (!npcs.settle(id, p.getLocation())) {
                note(p, "Сейчас не получится: он с кем-то говорит.");
            }
            open(p, id);
        });
        window.button("Перейти к нему", "", HALF, p -> {
            p.closeDialog();
            Location place = npcs.place(id);
            if (place != null) {
                p.teleportAsync(place.add(0, 0.1, 0));
            }
        });
        window.danger("Удалить", "", HALF, p -> delete(p, id));
        window.button("Все NPC", "", HALF, this::list);
        window.open(2, "Закрыть", Player::closeDialog);
    }

    private void delete(Player player, String id) {
        Window window = new Window(player, "Удалить: " + name(id) + "?");
        window.text("Вместе с ним пропадут диалог и маршрут. Вернуть их можно только из резервной копии.");
        window.danger("Удалить", "", HALF, p -> {
            Npc npc = npcs.find(id);
            if (npc != null) {
                npcs.remove(npc);
            }
            list(p);
        });
        window.open(1, "Назад", p -> open(p, id));
    }

    private void look(Player player, String id) {
        if (gone(player, id)) {
            return;
        }
        NpcCard card = npcs.card(id);
        String skin = Skins.label(card.look());
        Window window = new Window(player, "Внешность");
        window.field(NAME, "Имя", name(id), NpcCard.NAME_LENGTH);
        window.field(SKIN, "Скин: ник, ссылка на PNG, «" + Skins.MECHANIC + "», «" + Skins.USUAL + "», «" + Skins.MERCHANT + "», «" + Skins.STUMP + "», «" + Skins.AMELIE + "» или «" + Skins.BROKER + "»", skin, LINK_LENGTH);
        window.input(styles(card.style()));
        window.range(ZOOM, "Зум камеры, %", NpcCard.ZOOM_MIN, NpcCard.ZOOM_MAX, 10, card.zoom());
        window.text("Плашки: «Окулус» – голограммы в цветах темы игрока, «Бумага» – старые листы, будто импланта нет.\nЗум: больше 100 – камера ближе к NPC, меньше – дальше. Ракурсы плагин выбирает сам.");
        window.text(npcs.bodiesWork() ? "Скин меняется сразу, ресурспак заново не грузится."
                : "Ресурспак Oculus сейчас выключен (resource-pack.enabled), поэтому все NPC видны обычными манекенами.");
        String[] wanted = {skin};
        window.save = view -> {
            String name = text(view, NAME, "").strip();
            int zoom = number(view, ZOOM, card.zoom());
            npcs.update(id, now -> (name.isEmpty() || name.equals(name(id)) ? now : now.withName(name)).withZoom(zoom)
                    .withStyle(TalkStyle.of(text(view, STYLE, now.style().id()))));
            wanted[0] = text(view, SKIN, skin).strip();
        };
        BiConsumer<Player, Consumer<Player>> dress = (p, next) -> {
            if (wanted[0].equals(skin)) {
                next.accept(p);
                return;
            }
            skins.find(wanted[0], found -> {
                if (found.problem() == null) {
                    npcs.update(id, now -> now.withLook(found.look()));
                } else {
                    note(p, found.problem());
                }
                if (p.isOnline()) {
                    next.accept(p);
                }
            });
        };
        window.button("Поза: " + card.manner().stance().label(), "Сидит, стоит у стены, караулит… и какой у него характер", WIDE, p -> dress.accept(p, q -> pose(q, id)));
        window.accent("Сохранить", "", HALF, p -> dress.accept(p, q -> open(q, id)));
        window.open(1, "Назад", p -> open(p, id));
    }

    /** How he spends his time while nobody talks to him. */
    private void pose(Player player, String id) {
        if (gone(player, id)) {
            return;
        }
        NpcCard card = npcs.card(id);
        Stance.Manner now = card.manner();
        Window window = new Window(player, "Поза");
        if (card.look() != null && card.look().merchant()) {
            window.text("У торговца своя стойка, поза на него не действует.");
        }
        Stance lost = npcs.misplaced(id);
        if (lost != null) {
            window.text(Component.text(lost == Stance.WALL ? "Сзади него нет стены ближе полутора блоков. Поставь его к ней спиной."
                    : "Перед ним нет края, с которого можно свесить ноги. Поставь его на блок лицом к краю.", NamedTextColor.GOLD));
        }
        window.input(choice(STANCE, "Поза", Stance.OPTIONS, now.stance().id()));
        window.input(choice(TEMPER, "Характер движений", Stance.Temper.OPTIONS, now.temper().id()));
        window.input(choice(HELD, "В руках", now.held().options(), now.held().kind().id()));
        int most = Stance.Manner.SHIFT_MAX;
        window.range(FORWARD, "Сдвиг вперёд, см", -most, most, 5, now.forward());
        window.range(UP, "Сдвиг вверх, см", -most, most, 5, now.up());
        window.text("Стену за спиной и край блока он находит сам, сдвиг нужен только для поправки. В блоке 100 см.\nПеред разговором он встаёт и убирает предмет (кроме фонаря), потом возвращается в позу.");
        window.save = view -> npcs.update(id, old -> old.withManner(new Stance.Manner(Stance.of(text(view, STANCE, now.stance().id())),
                Stance.Temper.of(text(view, TEMPER, now.temper().id())), number(view, FORWARD, now.forward()), number(view, UP, now.up()),
                old.manner().held().with(Held.Kind.of(text(view, HELD, now.held().kind().id()))))));
        window.accent("Применить", "Окно останется открытым", HALF, p -> pose(p, id));
        window.accent("Применить и посмотреть", "Окно закроется", HALF, p -> {
            p.closeDialog();
            Stance missing = npcs.misplaced(id);
            if (missing != null) {
                note(p, missing == Stance.WALL ? "Сзади него нет стены: поставь его к ней спиной." : "Перед ним нет края: поставь его на блок лицом к краю.");
            }
        });
        window.button("Взять из моей руки", "NPC получит копию предмета, который ты держишь. Твой останется у тебя", HALF, p -> {
            String problem = npcs.give(id, p);
            if (problem != null) {
                note(p, problem);
            }
            pose(p, id);
        });
        window.open(2, "Назад", p -> look(p, id));
    }

    private static String holds(NpcCard card) {
        Held.Kind kind = card.manner().held().kind();
        return kind == Held.Kind.NONE ? "" : " · в руках: " + kind.label().toLowerCase(Locale.ROOT);
    }

    private static DialogInput choice(String key, String label, List<NpcOption> options, String now) {
        return DialogInput.singleOption(key, Component.text(label), options.stream().map(option ->
                SingleOptionDialogInput.OptionEntry.create(option.id(), Component.text(option.name()), option.id().equals(now))).toList())
                .width(WIDE).build();
    }

    // ── dialogue ─────────────────────────────────────────────────

    static String topicLabel(String topic) {
        return topic.equals(NpcCard.START) ? "Начало" : topic;
    }

    static String then(NpcCard card, Answer answer) {
        return switch (answer.then()) {
            case NpcCard.AGAIN -> "снова этот вопрос";
            case NpcCard.BACK -> "назад, к прошлым вопросам";
            case NpcCard.END -> "конец разговора";
            default -> "тема «" + topicLabel(answer.then()) + "»" + (card.topicNames().contains(answer.then()) ? "" : " (её нет!)");
        };
    }

    static String step(Step step) {
        Point to = step.to();
        return to == null ? "Ждёт " + step.seconds() + " сек." : "Идёт в точку " + Math.round(to.x()) + " " + Math.round(to.y()) + " " + Math.round(to.z());
    }

    private Component line(Window window, int number, Line line) {
        if (line.step() != null) {
            Component step = Component.text(number + ". ", NamedTextColor.DARK_GRAY)
                    .append(Component.text((line.walks() ? "→ " : "… ") + step(line.step()), window.accent));
            step = line.when().isEmpty() ? step : step.append(Component.text("  ◆", window.accent));
            return line.emotion().isEmpty() || line.walks() ? step : step.append(Component.text("  ☺", window.accent));
        }
        Component text = Component.text(number + ". ", NamedTextColor.DARK_GRAY)
                .append(Component.text((line.player() ? "Игрок: " : "") + label(line.text(), LABEL), NamedTextColor.WHITE));
        text = line.emotion().isEmpty() ? text : text.append(Component.text("  ☺", window.accent));
        text = line.when().isEmpty() ? text : text.append(Component.text("  ◆", window.accent));
        return line.plate() == null ? text : text.append(Component.text("  ▣ " + label(plate(line.plate()), 16), window.accent));
    }

    static String tip(Line line) {
        if (line.step() != null) {
            return line.walks() ? "Разговор прервётся и продолжится, когда он дойдёт" : "Молчит" + (line.emotion().isEmpty() ? "" : ": " + Catalog.emotion(line.emotion())) + when(line.when());
        }
        return line.text() + "\n\nЭмоция: " + (line.emotion().isEmpty() ? "нет, просто стоит" : Catalog.emotion(line.emotion()))
                + (line.zoom() == NpcCard.ZOOM_USUAL ? "" : "\nЗум: " + line.zoom() + "%")
                + (line.plate() == null ? "" : "\nПлашка: " + plate(line.plate())) + when(line.when());
    }

    static String plate(Plate plate) {
        return plate.title().isBlank() ? oneLine(plate.text()) : plate.title();
    }

    // ── map ──────────────────────────────────────────────────────

    /** All branches at once. @param root the topic on the left; what follows it is to the right */
    public void map(Player player, String id, String root) {
        map(player, id, root, null);
    }

    /** @param moving a card that is taken: the next click puts it somewhere */
    private void map(Player player, String id, String root, @Nullable Place moving) {
        if (gone(player, id)) {
            return;
        }
        if (!npcs.sees(player)) {
            views.remove(player);
            note(player, "Карту рисует ресурспак Oculus, а у тебя он не загружен. Диалог открыт списком.");
            topic(player, id, root);
            return;
        }
        NpcCard card = npcs.card(id);
        String start = card.topicNames().contains(root) || card.parent(root) != null ? root : NpcCard.START;
        views.put(player, new View(start, false));
        DialogMap map = new DialogMap(card, start, moving);
        List<String> lost = DialogMap.lost(card);
        Window window = new Window(player, name(id) + " · карта");
        window.text(moving == null ? "Нажми на то, что хочешь изменить. Наведи, чтобы прочитать целиком."
                : "Куда поставить карточку «" + label(title(card, moving), LABEL) + "»? Нажми на место: туда встанет её верх.");
        window.map(map.draw(npcs.theme(player), target -> ClickEvent.callback(audience -> clicked(player, p -> pick(p, id, target)),
                ClickCallback.Options.builder().uses(ClickCallback.UNLIMITED_USES).lifetime(LIFETIME).build())));
        if (moving != null) {
            window.open(1, "Не двигать", p -> map(p, id, start));
            return;
        }
        if (map.cut) {
            window.text("Поместилось не всё: у ответов со стрелкой ветка открывается отдельно.");
        }
        if (!lost.isEmpty()) {
            window.text("Сюда не ведёт ни один ответ: " + label(String.join(", ", lost), 120) + ". Они в «Темах».");
        }
        if (!start.equals(NpcCard.START)) {
            Place parent = card.parent(start);
            window.accent("К началу", "Весь диалог", THIRD, p -> map(p, id, NpcCard.START));
            if (parent != null) {
                window.accent("На шаг назад", "К вопросам, после которых игрок попал сюда", THIRD, p -> map(p, id, parent.topic()));
            }
        }
        window.button("Темы (" + card.topicNames().size() + ")", "Части диалога по именам: открыть, создать, удалить", THIRD, p -> topics(p, id));
        if (card.arranged(start)) {
            window.button("Разложить заново", "Плагин снова сам разложит карточки. Как ты их поставил, забудется", THIRD, p -> {
                npcs.update(id, now -> now.withSpots(start, Map.of()));
                map(p, id, start);
            });
        }
        window.button("▶ Проверить", "Разговор с начала. Подойди к нему ближе 6 блоков", THIRD, p -> rehearse(p, id, null, q -> map(q, id, start)));
        window.open(3, "Назад", p -> open(p, id));
    }

    private static String title(NpcCard card, Place place) {
        List<Answer> answers = card.topic(place.topic()).answers();
        return place.answer() < 0 || place.answer() >= answers.size() ? topicLabel(place.topic()) : answers.get(place.answer()).text();
    }

    /** Something on the map was clicked. */
    private void pick(Player player, String id, DialogMap.Target target) {
        View view = views.get(player);
        String root = view == null ? NpcCard.START : view.root();
        switch (target.kind()) {
            case SHOW -> map(player, id, target.topic());
            case GRAB -> map(player, id, root, target.place());
            case DROP -> {
                npcs.update(id, card -> {
                    Map<Place, NpcCard.Spot> spots = new DialogMap(card, root).moved(target.place(), target.line() / DialogMap.MAX_ROWS,
                            target.line() % DialogMap.MAX_ROWS);
                    return spots.isEmpty() ? card : card.withSpots(root, spots);
                });
                map(player, id, root);
            }
            case TOPIC -> topic(player, id, target.topic());
            case ANSWER -> answer(player, id, target.topic(), target.answer());
            case AFTER -> after(player, id, target.topic(), target.answer(), p -> map(p, id, root));
            case LINE -> {
                views.put(player, new View(root, true));
                line(player, id, target.place(), target.line());
            }
            case NEW_LINE -> {
                views.put(player, new View(root, true));
                newLine(player, id, target.place());
            }
            case NEW_ANSWER -> newAnswer(player, id, target.topic(), -1, 0);
            case ASK -> newAnswer(player, id, target.topic(), target.answer(), 0);
        }
    }

    /** To where somebody came from: the map or the list of a topic. */
    private void up(Player player, String id, String topic) {
        View view = views.get(player);
        if (view == null) {
            topic(player, id, topic);
        } else {
            map(player, id, view.root());
        }
    }

    /** In a window that has a list of lines, they belong to that list again. */
    private void listed(Player player) {
        views.computeIfPresent(player, (p, view) -> new View(view.root(), false));
    }

    /**
     * An answer with what he says to it, all in one window.
     *
     * @param under not -1: the answer of the topic that the new one asks about @param made how many were made before without leaving
     */
    private void newAnswer(Player player, String id, String topic, int under, int made) {
        if (gone(player, id)) {
            return;
        }
        NpcCard card = npcs.card(id);
        List<Answer> answers = card.topic(topic).answers();
        if (under >= answers.size() || under < 0 && answers.size() >= NpcCard.MAX_ANSWERS) {
            up(player, id, topic);
            return;
        }
        Window window = new Window(player, under < 0 ? "Новый ответ" : "Новый вопрос");
        window.text((made == 0 ? "" : "Сохранено: " + made + ". ") + (under < 0 ? "Для «" + topicLabel(topic) + "»."
                : "После ответа «" + label(answers.get(under).text(), LABEL) + "»."));
        window.field(TEXT, "Что скажет игрок, до " + NpcCard.ANSWER_LENGTH + " букв", "", 60);
        window.area(REPLY, "Что ответит NPC. Каждая строка – отдельная реплика", "", 4 * NpcCard.TEXT_LENGTH);
        List<SingleOptionDialogInput.OptionEntry> ways = new ArrayList<>();
        ways.add(SingleOptionDialogInput.OptionEntry.create(NpcCard.AGAIN, Component.text("снова эти вопросы"), true));
        ways.add(SingleOptionDialogInput.OptionEntry.create(MORE, Component.text("новые вопросы об этом"), false));
        if (under >= 0 || !topic.equals(NpcCard.START)) {
            ways.add(SingleOptionDialogInput.OptionEntry.create(NpcCard.BACK, Component.text("назад, к прошлым"), false));
        }
        ways.add(SingleOptionDialogInput.OptionEntry.create(NpcCard.END, Component.text("конец разговора"), false));
        window.input(DialogInput.singleOption(THEN, Component.text("Потом"), ways).width(WIDE).build());
        window.text("Эмоции, плашки и шаги добавишь потом: нажми на реплику на карте.");
        String[] typed = {"", "", NpcCard.AGAIN};
        window.save = view -> {
            typed[0] = oneLine(text(view, TEXT, ""));
            typed[1] = text(view, REPLY, "");
            typed[2] = text(view, THEN, NpcCard.AGAIN);
        };
        // The topic with the questions is made together with the first one, so nothing is left when somebody changes his mind.
        Function<Player, String> keep = p -> {
            if (typed[0].isEmpty() && typed[1].isBlank()) {
                return null;
            }
            String[] into = {topic};
            npcs.update(id, now -> {
                NpcCard ready = under < 0 ? now : now.withQuestions(topic, under);
                if (under >= 0) {
                    if (under >= ready.topic(topic).answers().size()) {
                        return now;
                    }
                    into[0] = ready.topic(topic).answers().get(under).then();
                }
                return ready.topic(into[0]).answers().size() >= NpcCard.MAX_ANSWERS ? now
                        : ready.withAnswer(into[0], typed[0], typed[1], typed[2].equals(MORE) ? NpcCard.AGAIN : typed[2], typed[2].equals(MORE));
            });
            return into[0];
        };
        window.accent("Сохранить", "", WIDE, p -> {
            keep.apply(p);
            up(p, id, topic);
        });
        window.accent("Сохранить и ещё один", "Следующий ответ к тому же вопросу", WIDE, p -> {
            String into = keep.apply(p);
            if (into == null) {
                newAnswer(p, id, topic, under, made);
            } else {
                newAnswer(p, id, into, -1, made + 1);
            }
        });
        window.open(1, "Не сохранять", p -> up(p, id, topic));
    }

    public void topic(Player player, String id, String topic) {
        if (gone(player, id)) {
            return;
        }
        listed(player);
        NpcCard card = npcs.card(id);
        Topic now = card.topic(topic);
        Window window = new Window(player, name(id) + " · " + topicLabel(topic));
        Place parent = card.parent(topic);
        if (parent != null) {
            window.text("Сюда ведёт ответ «" + label(card.topic(parent.topic()).answers().get(parent.answer()).text(), LABEL) + "».");
        }
        if (now.empty()) {
            window.text("Здесь пусто. Добавь первую реплику.");
        } else if (now.answers().isEmpty()) {
            window.text("Ответов нет: после реплик разговор закончится.");
        }
        lines(window, id, new Place(topic, -1), now.lines());
        for (int i = 0; i < now.answers().size(); i++) {
            int index = i;
            question(window, card, now.answers().get(i), p -> answer(p, id, topic, index));
        }
        if (now.answers().size() < NpcCard.MAX_ANSWERS) {
            window.button("+ Ответ игрока", "Что игрок сможет выбрать. Не больше " + NpcCard.MAX_ANSWERS, WIDE, p -> {
                npcs.update(id, each -> each.editAnswers(topic, answers -> answers.add(Answer.of(""))));
                answer(p, id, topic, now.answers().size());
            });
        }
        window.accent("Карта веток", "Всё, что идёт отсюда, картинкой", WIDE, p -> map(p, id, topic));
        window.button("Темы (" + card.topicNames().size() + ")", "Части диалога, между которыми ведут ответы", WIDE, p -> topics(p, id));
        window.button("▶ Проверить с начала", "Подойди к нему ближе 6 блоков", WIDE, p -> rehearse(p, id, null, q -> topic(q, id, topic)));
        if (views.containsKey(player)) {
            window.open(1, "К карте", p -> up(p, id, topic));
        } else if (parent == null) {
            window.open(1, "Назад", p -> open(p, id));
        } else {
            window.open(1, "Назад", p -> answer(p, id, parent.topic(), parent.answer()));
        }
    }

    private static void question(Window window, NpcCard card, Answer answer, Consumer<Player> open) {
        int more = NpcCard.leads(answer) ? card.topic(answer.then()).answers().size() : 0;
        window.button(Component.text("› " + label(answer.text(), LABEL - 6) + (more == 0 ? "" : "  ⇒ " + more) + (answer.terms().equals(Terms.NONE) ? "" : "  ◆"), window.accent),
                "Ответ игрока. Реплик после него: " + answer.reply().size() + "\nПотом: " + then(card, answer) + terms(answer), WIDE, open);
    }

    /** Buttons of the lines and the ones for more. */
    private void lines(Window window, String id, Place place, List<Line> lines) {
        for (int i = 0; i < lines.size(); i++) {
            int index = i;
            window.button(line(window, i + 1, lines.get(i)), tip(lines.get(i)), WIDE, p -> line(p, id, place, index));
        }
        if (lines.size() < NpcCard.MAX_LINES) {
            window.button("+ Реплика", place.answer() < 0 ? "Что он скажет" : "Что он скажет на этот ответ", WIDE,
                    p -> newLine(p, id, place));
            window.button("+ Шаг: пойти или подождать", "NPC уйдёт в другое место, и разговор продолжится там. Или просто помолчит", WIDE,
                    p -> steps(p, id, place, lines.size()));
        }
    }

    private void newLine(Player player, String id, Place place) {
        if (gone(player, id)) {
            return;
        }
        if (npcs.card(id).lines(place).size() >= NpcCard.MAX_LINES) {
            parent(player, id, place);
            return;
        }
        npcs.update(id, card -> card.editLines(place, all -> all.add(Line.of(""))));
        line(player, id, place, npcs.card(id).lines(place).size() - 1);
    }

    private void parent(Player player, String id, Place place) {
        // A line without words and without a plate was only begun.
        npcs.update(id, card -> card.editLines(place, all -> all.removeIf(Line::empty)));
        View view = views.get(player);
        if (view != null && view.line()) {
            map(player, id, view.root());
        } else if (place.answer() < 0) {
            topic(player, id, place.topic());
        } else {
            answer(player, id, place.topic(), place.answer());
        }
    }

    public void line(Player player, String id, Place place, int index) {
        if (gone(player, id)) {
            return;
        }
        List<Line> lines = npcs.card(id).lines(place);
        if (index < 0 || index >= lines.size()) {
            parent(player, id, place);
            return;
        }
        Line line = lines.get(index);
        if (line.step() != null) {
            step(player, id, place, index, line);
            return;
        }
        Window window = new Window(player, "Реплика " + (index + 1));
        window.area(TEXT, "Текст", line.text(), NpcCard.TEXT_LENGTH);
        window.input(DialogInput.singleOption(WHO, Component.text("Говорит"), List.of(
                SingleOptionDialogInput.OptionEntry.create("npc", Component.text(label(name(id), 20)), !line.player()),
                SingleOptionDialogInput.OptionEntry.create("player", Component.text("Игрок"), line.player()))).width(WIDE).build());
        window.range(ZOOM, "Зум камеры, %", NpcCard.ZOOM_MIN, NpcCard.ZOOM_MAX, 10, line.zoom());
        window.save = view -> npcs.update(id, card -> card.editLine(place, index, now -> now.withText(oneLine(text(view, TEXT, now.text())))
                .withPlayer("player".equals(text(view, WHO, now.player() ? "player" : "npc"))).withZoom(number(view, ZOOM, now.zoom()))));
        window.accent("Эмоция: " + (line.emotion().isEmpty() ? "нет" : Catalog.emotion(line.emotion())),
                "Без эмоции он просто стоит", WIDE, p -> emotions(p, id, place, index));
        window.accent("Плашка: " + (line.plate() == null ? "нет" : label(plate(line.plate()), LABEL - 10)),
                "Сообщение слева на экране, пока идёт реплика. С ней текст можно не писать", WIDE, p -> plate(p, id, place, index));
        conditions(window, id, new Owner(place, index), line.when());
        window.button("▶ Показать", "Эту реплику вместе с эмоцией и камерой. Подойди к нему ближе 6 блоков", WIDE, p -> {
            List<Line> now = npcs.card(id).lines(place);
            rehearse(p, id, index < now.size() ? List.of(now.get(index)) : List.of(), q -> line(q, id, place, index));
        });
        window.accent("+ Следующая реплика", "Сохранить эту и написать ещё одну", WIDE, p -> {
            if (npcs.card(id).lines(place).size() >= NpcCard.MAX_LINES) {
                parent(p, id, place);
                return;
            }
            npcs.update(id, card -> card.editLines(place, all -> all.add(Math.min(index + 1, all.size()), Line.of(""))));
            line(p, id, place, index + 1);
        });
        window.button("+ Шаг после неё", "Пойти в другое место или подождать", WIDE, p -> steps(p, id, place, index + 1));
        rest(window, id, place, index);
        order(window, id, place, index, lines.size());
        window.danger("Удалить реплику", "", WIDE, p -> delete(p, id, place, index));
        window.open(1, "Готово", p -> parent(p, id, place));
    }

    private void delete(Player player, String id, Place place, int index) {
        npcs.update(id, card -> card.editLines(place, all -> {
            if (index < all.size()) {
                all.remove(index);
            }
        }));
        parent(player, id, place);
    }

    /** Shows this and everything after it. */
    private void rest(Window window, String id, Place place, int index) {
        window.button("▶ Показать отсюда", "Это и всё, что после, вместе с шагами. Подойди к нему ближе 6 блоков", WIDE, p -> {
            List<Line> now = npcs.card(id).lines(place);
            rehearse(p, id, now.subList(Math.min(index, now.size()), now.size()), q -> line(q, id, place, index));
        });
    }

    private void order(Window window, String id, Place place, int index, int size) {
        if (index > 0) {
            window.button("↑ Выше", "", WIDE, p -> {
                npcs.update(id, card -> card.editLines(place, all -> NpcCard.shift(all, index, -1)));
                line(p, id, place, index - 1);
            });
        }
        if (index < size - 1) {
            window.button("↓ Ниже", "", WIDE, p -> {
                npcs.update(id, card -> card.editLines(place, all -> NpcCard.shift(all, index, 1)));
                line(p, id, place, index + 1);
            });
        }
    }

    // ── steps ────────────────────────────────────────────────────

    /** What he can do between two lines. @param at where it is put */
    private void steps(Player player, String id, Place place, int at) {
        if (gone(player, id)) {
            return;
        }
        Window window = new Window(player, "Новый шаг");
        window.text("Пойти: встань там, куда он должен прийти, и нажми кнопку. Игрок выйдет из разговора, а когда NPC дойдёт и игрок будет рядом, "
                + "разговор продолжится с этого места.\nИдёт он по прямой: на каждом повороте добавь ещё одну точку.");
        window.accent("→ Пойти сюда, где я стою", "", WIDE, p -> {
            Point to = npcs.point(p, id);
            if (to == null) {
                note(p, "NPC стоит в другом мире.");
                steps(p, id, place, at);
            } else {
                add(p, id, place, at, Step.walk(to, Route.SPEED));
            }
        });
        window.accent("… Подождать", "Молчит несколько секунд. Можно выбрать эмоцию", WIDE, p -> add(p, id, place, at, Step.pause(2)));
        window.open(1, "Назад", p -> parent(p, id, place));
    }

    private void add(Player player, String id, Place place, int at, Step step) {
        if (npcs.card(id).lines(place).size() >= NpcCard.MAX_LINES) {
            parent(player, id, place);
            return;
        }
        npcs.update(id, card -> card.editLines(place, all -> all.add(Math.min(at, all.size()), Line.of(step))));
        line(player, id, place, Math.min(at, npcs.card(id).lines(place).size() - 1));
    }

    private void step(Player player, String id, Place place, int index, Line line) {
        Step step = line.step();
        boolean walk = line.walks();
        Window window = new Window(player, walk ? "Шаг: пойти" : "Шаг: подождать");
        window.text(step(step) + (walk ? "\nРазговор прервётся и продолжится, когда он дойдёт, а игрок подойдёт к нему." : ""));
        if (walk) {
            window.range(SPEED, "Скорость, блоков в секунду", (float) Route.SPEED_MIN, (float) Route.SPEED_MAX, 0.1f, (float) step.speed());
        } else {
            window.range(STAY, "Сколько секунд", 1, Step.SECONDS_MAX, 1, step.seconds());
        }
        window.save = view -> npcs.update(id, card -> card.editLine(place, index, now -> now.step() == null ? now : now.withStep(now.walks()
                ? Step.walk(now.step().to(), Math.round(decimal(view, SPEED, (float) now.step().speed()) * 10) / 10.0)
                : Step.pause(number(view, STAY, now.step().seconds())))));
        if (walk) {
            window.button("Перенести точку сюда", "Туда, где ты стоишь", WIDE, p -> {
                Point to = npcs.point(p, id);
                if (to != null) {
                    npcs.update(id, card -> card.editLine(place, index, now -> now.walks() ? now.withStep(Step.walk(to, now.step().speed())) : now));
                }
                line(p, id, place, index);
            });
        } else {
            window.accent("Эмоция: " + (line.emotion().isEmpty() ? "нет" : Catalog.emotion(line.emotion())), "Что он делает, пока молчит", WIDE,
                    p -> emotions(p, id, place, index));
        }
        conditions(window, id, new Owner(place, index), line.when());
        window.button("+ Ещё шаг после него", walk ? "Следующий поворот или пауза" : "", WIDE, p -> steps(p, id, place, index + 1));
        rest(window, id, place, index);
        order(window, id, place, index, npcs.card(id).lines(place).size());
        window.danger("Удалить шаг", "", WIDE, p -> delete(p, id, place, index));
        window.open(1, "Готово", p -> parent(p, id, place));
    }

    /** What appears on the left when the line begins. */
    private void plate(Player player, String id, Place place, int index) {
        List<Line> lines = npcs.card(id).lines(place);
        if (gone(player, id) || index >= lines.size()) {
            return;
        }
        Plate now = lines.get(index).plate() == null ? Plate.EMPTY : lines.get(index).plate();
        Window window = new Window(player, "Плашка");
        window.text("Появится слева, когда начнётся реплика. Работает <player>, перенос строки сохранится. Помещается около 17 букв "
                + "заголовка и " + TalkText.PLATE_ROWS + " коротких строк. Чтобы убрать плашку, сотри и заголовок, и текст.");
        window.field(NAME, "Заголовок", now.title(), Plate.TITLE_LENGTH);
        window.area(TEXT, "Текст", now.text(), Plate.TEXT_LENGTH);
        window.input(DialogInput.singleOption(SIGN, Component.text("Значок"), Catalog.SIGNS.stream().map(sign ->
                SingleOptionDialogInput.OptionEntry.create(sign.id(), Component.text(sign.name()), Catalog.SIGNS.indexOf(sign) == Catalog.sign(now.sign())))
                .toList()).width(WIDE).build());
        window.range(STAY, "Сколько секунд видна", Plate.SECONDS_MIN, Plate.SECONDS_MAX, 1, now.seconds());
        window.save = view -> npcs.update(id, card -> card.editLine(place, index, line -> line.withPlate(new Plate(
                oneLine(text(view, NAME, now.title())), text(view, TEXT, now.text()).replace("\r", "").strip(),
                number(view, STAY, now.seconds()), text(view, SIGN, now.sign())))));
        window.button("▶ Показать", "Вместе с репликой. Подойди к нему ближе 6 блоков", WIDE, p -> {
            List<Line> all = npcs.card(id).lines(place);
            rehearse(p, id, index < all.size() ? List.of(all.get(index)) : List.of(), q -> plate(q, id, place, index));
        });
        window.danger("Убрать плашку", "", WIDE, p -> {
            npcs.update(id, card -> card.editLine(place, index, line -> line.withPlate(null)));
            line(p, id, place, index);
        });
        window.open(1, "Готово", p -> line(p, id, place, index));
    }

    private void emotions(Player player, String id, Place place, int index) {
        List<Line> lines = npcs.card(id).lines(place);
        if (gone(player, id) || index >= lines.size()) {
            return;
        }
        String now = lines.get(index).emotion();
        Window window = new Window(player, "Эмоция");
        window.text("«" + label(lines.get(index).text(), 120) + "»");
        BiConsumer<Player, String> pick = (p, emotion) -> {
            npcs.update(id, card -> card.editLine(place, index, line -> line.withEmotion(emotion)));
            line(p, id, place, index);
        };
        window.button(Component.text("Без эмоции", now.isEmpty() ? window.accent : NamedTextColor.WHITE), "Просто стоит", THIRD, p -> pick.accept(p, ""));
        for (NpcOption option : Catalog.GESTURE_OPTIONS) {
            if (!option.id().equals("stand")) { // the same as none
                window.button(Component.text(option.name(), option.id().equals(now) ? window.accent : NamedTextColor.WHITE), option.id(), THIRD,
                        p -> pick.accept(p, option.id()));
            }
        }
        window.open(3, "Назад", p -> line(p, id, place, index));
    }

    public void answer(Player player, String id, String topic, int index) {
        if (gone(player, id)) {
            return;
        }
        NpcCard card = npcs.card(id);
        List<Answer> answers = card.topic(topic).answers();
        if (index < 0 || index >= answers.size()) {
            up(player, id, topic);
            return;
        }
        listed(player);
        Answer answer = answers.get(index);
        Window window = new Window(player, "Ответ игрока " + (index + 1));
        window.field(TEXT, "Текст ответа, до " + NpcCard.ANSWER_LENGTH + " букв", answer.text(), 60);
        window.save = view -> npcs.update(id, each -> each.editAnswer(topic, index, now -> now.withText(oneLine(text(view, TEXT, now.text())))));
        window.text("Игрок скажет это вслух, а NPC ответит:");
        lines(window, id, new Place(topic, index), answer.reply());
        questions(window, id, topic, index);
        window.accent("Потом: " + then(card, answer), "Куда ведёт этот ответ", WIDE, p -> after(p, id, topic, index, q -> answer(q, id, topic, index)));
        window.button("Действие: " + action(answer.action()), "Что NPC сделает после своих слов", WIDE, p -> actions(p, id, topic, index));
        conditions(window, id, new Owner(new Place(topic, index), -1), answer.terms().when());
        window.button(deal(answer.terms()), "Что игрок отдаёт и что получает, когда выбирает этот ответ", WIDE, p -> deal(p, id, topic, index));
        window.button("Память: " + memory(answer.terms()), "Сколько раз можно выбрать этот ответ и что NPC запомнят об игроке", WIDE, p -> memory(p, id, topic, index));
        if (index > 0) {
            window.button("↑ Выше", "", WIDE, p -> {
                npcs.update(id, each -> each.editAnswers(topic, all -> NpcCard.shift(all, index, -1)));
                answer(p, id, topic, index - 1);
            });
        }
        window.danger("Удалить ответ", "", WIDE, p -> {
            npcs.update(id, each -> each.editAnswers(topic, all -> {
                if (index < all.size()) {
                    all.remove(index);
                }
            }));
            up(p, id, topic);
        });
        window.open(1, "Готово", p -> {
            npcs.update(id, each -> each.editAnswers(topic, all -> all.removeIf(one -> one.text().isBlank() && one.reply().isEmpty())));
            up(p, id, topic);
        });
    }

    /** What the player can ask about the reply: the questions of the topic that belongs to this answer. */
    private void questions(Window window, String id, String topic, int index) {
        NpcCard card = npcs.card(id);
        Answer answer = card.topic(topic).answers().get(index);
        String then = answer.then();
        boolean own = NpcCard.leads(answer) && card.topics().containsKey(then);
        if (own && !new Place(topic, index).equals(card.parent(then))) {
            return; // it goes to a part of the dialogue that belongs to something else
        }
        List<Answer> asked = own ? card.topic(then).answers() : List.of();
        for (int i = 0; i < asked.size(); i++) {
            int number = i;
            question(window, card, asked.get(i), p -> answer(p, id, then, number));
        }
        if (asked.size() < NpcCard.MAX_ANSWERS) {
            window.button("+ Уточняющий вопрос", "После этих слов игрок сможет расспросить подробнее. Вопросы можно вкладывать друг в друга", WIDE, p -> {
                npcs.update(id, each -> each.withQuestion(topic, index, ""));
                String made = npcs.card(id).topic(topic).answers().get(index).then();
                List<Answer> now = npcs.card(id).topic(made).answers();
                int at = 0;
                while (at < now.size() - 1 && !now.get(at).text().isEmpty()) {
                    at++;
                }
                answer(p, id, made, at);
            });
        }
    }

    static String action(String action) {
        return Catalog.ACTION_OPTIONS.stream().filter(option -> option.id().equals(action)).map(NpcOption::name).findFirst().orElse("нет");
    }

    private void actions(Player player, String id, String topic, int index) {
        Window window = new Window(player, "Действие");
        window.text("Если сделать это нельзя (имплант уже стоит, не хватает денег), NPC откажет словами механика.");
        Consumer<String> set = action -> npcs.update(id, card -> card.editAnswer(topic, index, answer -> answer.withAction(action)));
        window.button("Ничего", "", WIDE, p -> {
            set.accept("");
            answer(p, id, topic, index);
        });
        for (NpcOption option : Catalog.ACTION_OPTIONS) {
            window.button(option.name(), "", WIDE, p -> {
                set.accept(option.id());
                answer(p, id, topic, index);
            });
        }
        window.open(1, "Назад", p -> answer(p, id, topic, index));
    }

    /** @param back to where a choice leads */
    private void after(Player player, String id, String topic, int index, Consumer<Player> back) {
        NpcCard card = npcs.card(id);
        Window window = new Window(player, "Что потом?");
        BiConsumer<Player, String> pick = (p, then) -> {
            npcs.update(id, each -> each.editAnswer(topic, index, answer -> answer.withThen(then)));
            back.accept(p);
        };
        window.button("Снова этот вопрос", "Игрок опять увидит все ответы", WIDE, p -> pick.accept(p, NpcCard.AGAIN));
        window.button("Назад, к прошлым вопросам", "К тем, после которых игрок попал сюда. Реплики перед ними не повторятся", WIDE,
                p -> pick.accept(p, NpcCard.BACK));
        window.button("Конец разговора", "", WIDE, p -> pick.accept(p, NpcCard.END));
        for (String each : card.topicNames()) {
            window.button("Тема «" + topicLabel(each) + "»", "", WIDE, p -> pick.accept(p, each));
        }
        newTopic(window, id, (p, name) -> {
            npcs.update(id, each -> each.editAnswer(topic, index, answer -> answer.withThen(name)));
            topic(p, id, name);
        }, p -> after(p, id, topic, index, back));
        window.open(1, "Назад", back);
    }

    /** A field for a name and the button that makes it a topic. */
    private void newTopic(Window window, String id, BiConsumer<Player, String> then, Consumer<Player> wrong) {
        window.field(NAME, "Название новой темы", "", NpcCard.NAME_LENGTH);
        String[] typed = {""};
        window.save = view -> typed[0] = text(view, NAME, "");
        window.accent("+ Новая тема", "Сначала впиши название в поле", WIDE, p -> {
            String name = NpcCard.topicName(typed[0]);
            if (name == null) {
                wrong.accept(p);
                return;
            }
            npcs.update(id, card -> card.topics().containsKey(name) ? card : card.withTopic(name, card.topic(name)));
            then.accept(p, name);
        });
    }

    private void topics(Player player, String id) {
        if (gone(player, id)) {
            return;
        }
        NpcCard card = npcs.card(id);
        Window window = new Window(player, name(id) + " · темы");
        window.text("Разговор начинается с «Начала». В другие темы ведут ответы игрока.");
        for (String each : card.topicNames()) {
            window.button(topicLabel(each), "Реплик: " + card.topic(each).lines().size() + ", ответов: " + card.topic(each).answers().size(), WIDE,
                    p -> topic(p, id, each));
        }
        newTopic(window, id, (p, name) -> topic(p, id, name), p -> topics(p, id));
        for (String each : card.topicNames()) {
            if (!each.equals(NpcCard.START)) {
                window.danger("Удалить «" + each + "»", "Ответы, которые вели сюда, закончат разговор", WIDE, p -> {
                    npcs.update(id, now -> now.withoutTopic(each));
                    topics(p, id);
                });
            }
        }
        window.open(1, "Назад", p -> up(p, id, NpcCard.START));
    }

    /** Closes the window, shows it, and opens the window again. */
    private void rehearse(Player player, String id, @Nullable List<Line> lines, Consumer<Player> back) {
        player.closeDialog();
        List<Line> said = lines == null ? null : lines.stream().filter(line -> !line.empty()).toList();
        if (!npcs.rehearse(player, id, said, () -> back.accept(player))) {
            note(player, "Не получилось показать. Подойди к NPC ближе 6 блоков, встань на землю и проверь, что текст не пустой.");
        }
    }

    // ── conditions, exchange, memory ─────────────────────────────

    /** Whose conditions they are. @param line -1: of the answer itself */
    private record Owner(Place place, int line) {
    }

    private List<Condition> when(String id, Owner owner) {
        NpcCard card = npcs.card(id);
        if (owner.line() < 0) {
            List<Answer> answers = card.topic(owner.place().topic()).answers();
            return owner.place().answer() < answers.size() ? answers.get(owner.place().answer()).terms().when() : List.of();
        }
        List<Line> lines = card.lines(owner.place());
        return owner.line() < lines.size() ? lines.get(owner.line()).when() : List.of();
    }

    private void when(String id, Owner owner, Consumer<List<Condition>> edit) {
        List<Condition> now = new ArrayList<>(when(id, owner));
        edit.accept(now);
        npcs.update(id, card -> owner.line() >= 0 ? card.editLine(owner.place(), owner.line(), line -> line.withWhen(now))
                : card.editAnswer(owner.place().topic(), owner.place().answer(), answer -> answer.withTerms(answer.terms().withWhen(now))));
    }

    /** Back to the window of the answer or the line. */
    private void owner(Player player, String id, Owner owner) {
        if (owner.line() < 0) {
            answer(player, id, owner.place().topic(), owner.place().answer());
        } else {
            line(player, id, owner.place(), owner.line());
        }
    }

    private void conditions(Window window, String id, Owner owner, List<Condition> when) {
        window.button("Условия: " + (when.isEmpty() ? "нет, для всех" : when.size()), owner.line() < 0 ? "Кому виден этот ответ" : "Кому он это скажет",
                WIDE, p -> conditions(p, id, owner));
    }

    private void conditions(Player player, String id, Owner owner) {
        if (gone(player, id)) {
            return;
        }
        when(id, owner, all -> all.removeIf(each -> !each.whole())); // those that were only begun
        List<Condition> when = when(id, owner);
        Window window = new Window(player, "Условия");
        String what = owner.line() < 0 ? "Ответ виден" : "Реплика звучит";
        window.text(when.isEmpty() ? what + " всегда." : what + ", только если верно всё это сразу. Нажми, чтобы изменить или убрать.");
        for (int i = 0; i < when.size(); i++) {
            int index = i;
            window.button(describe(when.get(i)).color(window.accent), "Изменить или убрать", 2 * HALF + 10, p -> condition(p, id, owner, index));
        }
        if (when.size() < Terms.MAX_CONDITIONS) {
            window.accent("+ Условие", "", 2 * HALF + 10, p -> newCondition(p, id, owner));
        }
        window.open(1, "Готово", p -> owner(p, id, owner));
    }

    private void newCondition(Player player, String id, Owner owner) {
        Window window = new Window(player, "Новое условие");
        window.text("Для предмета возьми его в руку, сколько нужно штук.\nМетка – то, что NPC запомнил после другого ответа: см. «Память» у ответа. Метки общие для всех NPC.");
        for (Kind kind : Kind.values()) {
            for (boolean not : new boolean[] {false, true}) {
                window.button(kind(kind, not), "", HALF, p -> {
                    String value = "";
                    int amount = 1;
                    if (kind == Kind.ITEM) {
                        ItemStack item = p.getInventory().getItemInMainHand();
                        String copy = copy(p, item);
                        if (copy == null) {
                            newCondition(p, id, owner);
                            return;
                        }
                        value = copy;
                        amount = item.getAmount();
                    }
                    Condition made = new Condition(kind, not, value, amount);
                    when(id, owner, all -> all.add(made));
                    if (kind == Kind.MET || kind == Kind.IMPLANT || kind == Kind.MYCELIUM) {
                        conditions(p, id, owner);
                    } else {
                        condition(p, id, owner, when(id, owner).size() - 1);
                    }
                });
            }
        }
        window.open(2, "Назад", p -> conditions(p, id, owner));
    }

    private void condition(Player player, String id, Owner owner, int index) {
        List<Condition> when = when(id, owner);
        if (gone(player, id) || index < 0 || index >= when.size()) {
            return;
        }
        Condition now = when.get(index);
        Window window = new Window(player, "Условие");
        window.text(now.whole() ? describe(now).color(NamedTextColor.WHITE) : Component.text(kind(now.kind(), now.not()), NamedTextColor.WHITE));
        switch (now.kind()) {
            case ITEM, MONEY -> window.field(AMOUNT, now.kind() == Kind.ITEM ? "Сколько штук" : "Сколько АР на счёте", Integer.toString(now.amount()), 7);
            case MARK -> {
                window.field(MARK, "Метка", now.value(), Terms.MARK_LENGTH);
                known(window);
            }
            case TALKED -> {
                List<NpcOption> others = npcs.npcs().stream().filter(npc -> !npc.id().equals(id)).map(npc -> new NpcOption(npc.id(), label(name(npc.id()), 24) + " (" + npc.id() + ")")).toList();
                if (others.isEmpty()) {
                    window.text("Других NPC ещё нет.");
                } else {
                    String chosen = others.stream().anyMatch(option -> option.id().equals(now.value())) ? now.value() : others.getFirst().id();
                    window.input(choice(WHO, "С кем", others, chosen));
                }
            }
            default -> { }
        }
        window.save = view -> when(id, owner, all -> {
            if (index < all.size()) {
                Condition old = all.get(index);
                all.set(index, new Condition(old.kind(), old.not(), switch (old.kind()) {
                    case MARK -> text(view, MARK, old.value());
                    case TALKED -> text(view, WHO, old.value());
                    default -> old.value();
                }, typed(view, AMOUNT, old.amount())));
            }
        });
        window.button("Наоборот: " + kind(now.kind(), !now.not()).toLowerCase(Locale.ROOT), "", WIDE, p -> {
            when(id, owner, all -> {
                Condition old = all.get(index);
                all.set(index, new Condition(old.kind(), !old.not(), old.value(), old.amount()));
            });
            condition(p, id, owner, index);
        });
        window.danger("Убрать условие", "", WIDE, p -> {
            when(id, owner, all -> all.remove(index));
            conditions(p, id, owner);
        });
        window.open(1, "Готово", p -> conditions(p, id, owner));
    }

    private void known(Window window) {
        java.util.SortedSet<String> marks = npcs.marks();
        window.text(marks.isEmpty() ? "Меток ещё нет." : "Уже есть: " + label(String.join(", ", marks), 240));
    }

    /** What the player has in the hand, as it is kept; tells them why it cannot be. */
    private @Nullable String copy(Player player, ItemStack item) {
        String copy = item.isEmpty() ? null : Memory.copy(item);
        if (copy == null) {
            note(player, item.isEmpty() ? "Возьми в руку нужный предмет и нажми ещё раз." : "В этом предмете слишком много данных. Возьми такой же, но пустой.");
        }
        return copy;
    }

    static String kind(Kind kind, boolean not) {
        return switch (kind) {
            case MET -> not ? "Видятся впервые" : "Уже знакомы";
            case TALKED -> not ? "Не говорил с другим NPC" : "Говорил с другим NPC";
            case MARK -> not ? "Нет метки" : "Есть метка";
            case ITEM -> not ? "Нет предмета" : "Есть предмет";
            case MONEY -> not ? "Мало денег" : "Есть деньги";
            case IMPLANT -> not ? "Импланта нет" : "Имплант стоит";
            case MYCELIUM -> not ? "Мицелия мало или нет" : "Зарос мицелием";
        };
    }

    private Component describe(Condition condition) {
        Component kind = Component.text(kind(condition.kind(), condition.not()));
        return switch (condition.kind()) {
            case MET, IMPLANT, MYCELIUM -> kind;
            case TALKED -> Component.text((condition.not() ? "Не говорил с: " : "Говорил с: ")
                    + (npcs.find(condition.value()) == null ? "NPC, которого уже нет" : label(name(condition.value()), 30)));
            case MARK -> kind.append(Component.text(" «" + condition.value() + "»"));
            case ITEM -> kind.append(Component.text(": ")).append(Memory.name(condition.value(), condition.amount()));
            case MONEY -> Component.text((condition.not() ? "На счёте меньше " : "На счёте есть ") + BankManager.format(condition.amount()));
        };
    }

    static String when(List<Condition> when) {
        return when.isEmpty() ? "" : "\nУсловия: " + String.join(", ", when.stream().map(each -> kind(each.kind(), each.not()).toLowerCase(Locale.ROOT)
                + (each.kind() == Kind.MARK ? " «" + each.value() + "»" : "")).toList());
    }

    /** For the tips of an answer. */
    static String terms(Answer answer) {
        Terms terms = answer.terms();
        return when(terms.when()) + (terms.trades() ? "\nОбмен: " + String.join(" и ", java.util.stream.Stream.of(
                terms.takes().nothing() ? "" : "забирает", terms.gives().nothing() ? "" : "даёт").filter(word -> !word.isEmpty()).toList()) : "")
                + (terms.every() == 0 && terms.mark().isEmpty() && terms.forget().isEmpty() ? "" : "\nПамять: " + memory(terms));
    }

    private static Component deal(Terms terms) {
        Component text = Component.text("Обмен: ", NamedTextColor.WHITE);
        if (!terms.trades()) {
            return text.append(Component.text("нет"));
        }
        text = terms.takes().nothing() ? text : text.append(Component.text("− ")).append(Memory.name(terms.takes()));
        return terms.gives().nothing() ? text : text.append(Component.text(terms.takes().nothing() ? "+ " : "  + ")).append(Memory.name(terms.gives()));
    }

    private void deal(Player player, String id, String topic, int index) {
        List<Answer> answers = npcs.card(id).topic(topic).answers();
        if (gone(player, id) || index >= answers.size()) {
            return;
        }
        Terms now = answers.get(index).terms();
        Window window = new Window(player, "Обмен");
        window.text("Всё происходит разом, когда игрок выбрал ответ, до слов NPC. Если у игрока чего-то нет или ему некуда положить, NPC откажет и ничего не заберёт.");
        window.text(goods("Игрок отдаёт: ", now.takes()));
        window.text(goods("Игрок получает: ", now.gives()));
        window.field(MONEY, "Сколько АР забрать (уходят в казну)", Integer.toString(now.takes().money()), 7);
        window.field(AMOUNT, "Сколько АР дать (из казны: если там пусто, NPC откажет)", Integer.toString(now.gives().money()), 7);
        BiConsumer<Boolean, Function<Goods, Goods>> change = (takes, edit) -> npcs.update(id, card -> card.editAnswer(topic, index, answer ->
                answer.withTerms(takes ? answer.terms().withTakes(edit.apply(answer.terms().takes())) : answer.terms().withGives(edit.apply(answer.terms().gives())))));
        window.save = view -> {
            change.accept(true, old -> new Goods(old.item(), old.amount(), typed(view, MONEY, old.money())));
            change.accept(false, old -> new Goods(old.item(), old.amount(), typed(view, AMOUNT, old.money())));
        };
        for (boolean takes : new boolean[] {true, false}) {
            window.accent(takes ? "Забрать то, что в руке" : "Дать то, что в руке", "Возьми в руку предмет, сколько нужно штук. Твой останется у тебя", HALF, p -> {
                ItemStack item = p.getInventory().getItemInMainHand();
                String copy = copy(p, item);
                if (copy != null) {
                    change.accept(takes, old -> new Goods(copy, item.getAmount(), old.money()));
                }
                deal(p, id, topic, index);
            });
            window.button(takes ? "Не забирать предмет" : "Не давать предмет", "", HALF, p -> {
                change.accept(takes, old -> new Goods("", 0, old.money()));
                deal(p, id, topic, index);
            });
        }
        window.open(2, "Готово", p -> answer(p, id, topic, index));
    }

    private static Component goods(String what, Goods goods) {
        return Component.text(what, NamedTextColor.GRAY).append((goods.nothing() ? Component.text("ничего") : Memory.name(goods)).colorIfAbsent(NamedTextColor.WHITE));
    }

    static String memory(Terms terms) {
        List<String> parts = new ArrayList<>();
        if (terms.every() != 0) {
            parts.add(terms.every() == Terms.ONCE ? "один раз" : terms.every() == Terms.DAY ? "раз в сутки" : "раз в " + terms.every() + " ч");
        }
        if (!terms.mark().isEmpty()) {
            parts.add("запомнит «" + terms.mark() + "»");
        }
        if (!terms.forget().isEmpty()) {
            parts.add("забудет «" + terms.forget() + "»");
        }
        return parts.isEmpty() ? "нет" : String.join(", ", parts);
    }

    private void memory(Player player, String id, String topic, int index) {
        List<Answer> answers = npcs.card(id).topic(topic).answers();
        if (gone(player, id) || index >= answers.size()) {
            return;
        }
        Terms now = answers.get(index).terms();
        Window window = new Window(player, "Память");
        window.text("Метка – короткая пометка об игроке, например «принёс деталь». Её видят все NPC: условие «Есть метка» открывает другой ответ или реплику.");
        List<NpcOption> times = new ArrayList<>(List.of(new NpcOption("0", "сколько угодно"), new NpcOption(Integer.toString(Terms.ONCE), "один раз"),
                new NpcOption(Integer.toString(Terms.DAY), "раз в сутки")));
        String every = Integer.toString(now.every());
        if (times.stream().noneMatch(option -> option.id().equals(every))) { // written into the file by hand
            times.add(new NpcOption(every, "раз в " + every + " ч"));
        }
        window.input(choice(EVERY, "Выбрать можно", times, every));
        window.field(MARK, "Запомнить метку", now.mark(), Terms.MARK_LENGTH);
        window.field(FORGET, "Стереть метку", now.forget(), Terms.MARK_LENGTH);
        known(window);
        window.save = view -> npcs.update(id, card -> card.editAnswer(topic, index, answer -> answer.withTerms(answer.terms().withMemory(
                Integer.parseInt(text(view, EVERY, every)), text(view, MARK, now.mark()), text(view, FORGET, now.forget())))));
        window.open(1, "Готово", p -> answer(p, id, topic, index));
    }

    /** A whole number in a text field; what is no number changes nothing. */
    private static int typed(DialogResponseView view, String key, int otherwise) {
        String digits = text(view, key, "").replaceAll("\\s", "");
        return digits.matches("\\d{1,7}") ? Integer.parseInt(digits) : otherwise;
    }


    // ── route ────────────────────────────────────────────────────

    public void route(Player player, String id) {
        if (gone(player, id)) {
            return;
        }
        Route route = npcs.card(id).route();
        int size = route.points().size();
        Window window = new Window(player, name(id) + " · маршрут");
        window.text(size == 0 ? "Маршрута нет. Проще всего записать: нажми кнопку, пройди путь сам и введи /npcroute stop."
                : "Точек: " + size + (route.on() ? ". Он ходит." : ". Он стоит."));
        window.range(SPEED, "Скорость, блоков в секунду", (float) Route.SPEED_MIN, (float) Route.SPEED_MAX, 0.1f, (float) route.speed());
        if (size > 0) {
            window.range(STAY, "Ждать на последней точке, секунд", 0, 60, 1, route.points().getLast().stay());
        }
        window.save = view -> npcs.update(id, card -> {
            Route now = card.route();
            double speed = Math.round(decimal(view, SPEED, (float) now.speed()) * 10) / 10.0;
            now = now.withSpeed(speed);
            if (now.points().size() == size && size > 0) {
                List<NpcCard.Point> points = new ArrayList<>(now.points());
                int stay = number(view, STAY, points.getLast().stay());
                if (Math.min(60, points.getLast().stay()) != stay) { // a longer one that was typed stays
                    points.set(size - 1, points.getLast().withStay(stay));
                    now = now.withPoints(points);
                }
            }
            return card.withRoute(now);
        });
        window.accent("● Записать, пройдя самому", "Где постоишь дольше двух секунд, там постоит и он", HALF, p -> {
            p.closeDialog();
            startRecording(p, id);
        });
        window.button("+ Точка здесь", "Добавить в конец место, где ты стоишь", HALF, p -> {
            npcs.addPoint(p, id);
            route(p, id);
        });
        if (size > 0) {
            window.button(route.on() ? "Остановить" : "Пустить ходить", route.on() ? "Он вернётся на своё место" : "", HALF, p -> {
                npcs.update(id, card -> card.withRoute(card.route().withOn(!card.route().on())));
                route(p, id);
            });
            window.button(route.circle() ? "Порядок: по кругу" : "Порядок: туда и обратно", "", HALF, p -> {
                npcs.update(id, card -> card.withRoute(card.route().withCircle(!card.route().circle())));
                route(p, id);
            });
            window.button("Показать путь", "Точки в воздухе на 20 секунд, видишь только ты", HALF, p -> {
                p.closeDialog();
                npcs.showRoute(p, id);
            });
            window.button("Убрать последнюю", "", HALF, p -> {
                npcs.update(id, card -> card.withRoute(card.route().withPoints(card.route().points().subList(0, Math.max(0, card.route().points().size() - 1)))));
                route(p, id);
            });
            window.danger("Стереть маршрут", "", HALF, p -> {
                npcs.update(id, card -> card.withRoute(card.route().withPoints(List.of())));
                route(p, id);
            });
        }
        window.open(2, "Назад", p -> open(p, id));
    }

    public void startRecording(Player player, String id) {
        note(player, !npcs.record(player, id) ? "NPC стоит в другом мире." : "Запись пошла: иди тем путём, каким должен ходить NPC. Закончить: /npcroute stop, отменить: /npcroute cancel.");
    }

    // ── answers of the client ────────────────────────────────────

    private static String oneLine(String text) {
        return text.replaceAll("\\s+", " ").strip();
    }

    private static String text(DialogResponseView view, String key, String otherwise) {
        String text = view.getText(key);
        return text == null ? otherwise : text;
    }

    private static float decimal(DialogResponseView view, String key, float otherwise) {
        Float value = view.getFloat(key);
        return value == null || !Float.isFinite(value) ? otherwise : value;
    }

    private static int number(DialogResponseView view, String key, int otherwise) {
        return Math.round(decimal(view, key, otherwise));
    }

    static String speed(double speed) {
        return String.format(Locale.ROOT, "%.1f", speed);
    }
}
