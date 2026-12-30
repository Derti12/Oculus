import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Every icon of the pack, 16x16 dots in coordinates of 32; Lumi is in PackGenerator. Things have their own bright colors;
 * paints 1-5, which take the color of the theme, are for navigation and for the bezels of the tiles.
 */
final class Icons {

    private static final Map<String, UnaryOperator<Sketch>> ALL = new LinkedHashMap<>();

    static {
        // ── application tiles ────────────────────────────────────
        ALL.put("app/vault", s -> vault(s.frame()));
        ALL.put("app/echo", s -> s.frame()
                .poly(Sketch.PAPER, 9, 6, 18, 6, 23, 11, 23, 25, 9, 25).poly(Sketch.INK, 18, 6, 23, 11, 18, 11)
                .box(11, 13, 20, 14, Sketch.INK).box(11, 17, 20, 18, Sketch.INK).box(11, 21, 15, 22, Sketch.INK)
                .disc(20.5, 21.5, 3, Sketch.RED));
        ALL.put("app/pulse", s -> radar(s.frame(), 10));
        ALL.put("app/vector", s -> compass(s.frame(), 10));
        ALL.put("app/nexus", s -> nodes(s.frame()));
        ALL.put("app/core", s -> chip(s.frame(), 10, 21));

        // ── menus ────────────────────────────────────────────────
        ALL.put("gui/blank", s -> s);
        ALL.put("gui/empty", s -> s.arc(15.5, 15.5, 10.5, 2.4, a -> a % 60 < 38, 4).line(11, 20, 20, 11, 2.4, 5));
        ALL.put("gui/status", s -> eye(s, 1, Sketch.CYAN).disc(13.6, 13.4, 1.3, Sketch.WHITE));
        ALL.put("gui/power", s -> s.arc(15.5, 16.5, 11, 4.4, a -> a < 236 || a > 304, 2).box(13, 3, 17, 15, Sketch.RED));
        ALL.put("gui/back", s -> s.box(11, 8, 23, 13, 1).box(22, 9, 27, 25, 1).box(10, 21, 26, 26, 1)
                .poly(1, 2.5, 11, 13, 2.4, 13, 20));
        ALL.put("gui/previous", s -> s.poly(3, 14, 16, 27, 5, 27, 27).poly(1, 4, 16, 17, 5, 17, 27));
        ALL.put("gui/next", s -> s.poly(3, 4, 5, 17, 16, 4, 27).poly(1, 14, 5, 27, 16, 14, 27));
        ALL.put("key/home", s -> s.box(8, 15, 23, 25, 2).poly(1, 15.5, 5, 27, 16.4, 4, 16.4).box(13, 19, 17, 25, 0));
        ALL.put("key/theme", s -> s.plate(5, 5, 14, 14, 1, Sketch.RED).plate(17, 5, 26, 14, 1, Sketch.GOLD)
                .plate(5, 17, 14, 26, 1, Sketch.GREEN).plate(17, 17, 26, 26, 1, Sketch.BLUE));

        // ── notes ────────────────────────────────────────────────
        ALL.put("note/all", s -> s.plate(12, 3, 27, 20, 1, Sketch.RED).plate(8, 6, 23, 23, 1, Sketch.GOLD)
                .plate(4, 9, 20, 27, 1, Sketch.PAPER)
                .box(7, 13, 17, 14, Sketch.INK).box(7, 17, 17, 18, Sketch.INK).box(7, 21, 13, 22, Sketch.INK));
        ALL.put("note/events", s -> s.plate(4, 6, 27, 27, 2, Sketch.PAPER).plate(4, 6, 27, 13, 2, Sketch.RED)
                .box(8, 3, 10, 9, Sketch.STEEL).box(21, 3, 23, 9, Sketch.STEEL)
                .box(8, 16, 10, 18, Sketch.INK).box(14, 16, 16, 18, Sketch.INK).box(20, 16, 22, 18, Sketch.INK)
                .box(8, 21, 10, 23, Sketch.INK).box(13, 20, 17, 24, Sketch.GOLD).box(20, 21, 22, 23, Sketch.INK));
        ALL.put("note/lore", s -> s.poly(Sketch.VIOLET, 1.6, 8, 15.5, 11, 30, 8, 30, 27, 15.5, 30, 1.6, 27)
                .poly(Sketch.PAPER, 3, 5, 9, 4, 15.4, 7, 15.4, 27, 9, 24, 3, 25)
                .poly(Sketch.PAPER, 16, 7, 22, 4, 29, 5, 29, 25, 22, 24, 16, 27)
                .line(6, 11, 12, 12, 1.4, Sketch.INK).line(6, 15, 12, 16, 1.4, Sketch.INK).line(6, 19, 12, 20, 1.4, Sketch.INK)
                .line(19, 14, 26, 13, 1.4, Sketch.INK).line(19, 18, 26, 17, 1.4, Sketch.INK)
                .poly(Sketch.RED, 22, 3, 26, 3, 26, 12, 24, 10, 22, 12));
        ALL.put("note/announcements", s -> s.box(8, 18, 13, 27, Sketch.IRON).poly(Sketch.RED, 9, 10, 22, 4, 22, 25, 9, 19)
                .plate(2, 9, 9, 19, 1, Sketch.PAPER).box(20, 2, 23, 26, Sketch.PAPER)
                .arc(22, 14.5, 8.6, 3, a -> a < 48 || a > 312, Sketch.GOLD));
        ALL.put("note/archive", s -> s.box(5, 13, 26, 27, Sketch.WOOD).plate(3, 5, 28, 13, 1, 0xDB9550)
                .plate(10, 17, 21, 22, 1, Sketch.GOLD).box(13, 19, 18, 20, 0));
        ALL.put("note/page", Icons::page);
        ALL.put("note/chat", s -> speech(s, Sketch.BLUE)
                .box(8, 12, 10, 14, Sketch.WHITE).box(14, 12, 16, 14, Sketch.WHITE).box(20, 12, 22, 14, Sketch.WHITE));
        ALL.put("note/read_all", s -> s.line(14, 22, 27, 8, 5, Sketch.TEAL).line(4, 16, 10, 22, 5, Sketch.GREEN)
                .line(10, 22, 22, 8, 5, Sketch.GREEN));

        // ── routes and radar ─────────────────────────────────────
        ALL.put("route/entry", s -> s.poly(Sketch.PAPER, 3, 8, 11.5, 5, 11.5, 24, 3, 27).poly(0xE3C48C, 11.5, 5, 20, 8, 20, 27, 11.5, 24)
                .poly(Sketch.PAPER, 20, 8, 28.6, 5, 28.6, 24, 20, 27).box(4, 20, 7, 23, Sketch.GREEN).box(10, 18, 11, 19, Sketch.WOOD)
                .box(14, 18, 15, 19, Sketch.WOOD).box(18, 16, 19, 17, Sketch.WOOD)
                .glyph(22, 10, 2, Sketch.RED, "x.x/.x./x.x"));
        ALL.put("route/active", s -> s.poly(Sketch.RED, 7, 15, 24, 15, 15.5, 29).disc(15.5, 12, 9.2, Sketch.RED)
                .disc(15.5, 11.5, 4, Sketch.WHITE));
        ALL.put("radar/status", s -> radar(s, 13));
        ALL.put("radar/on", s -> eye(s, Sketch.PAPER, Sketch.GREEN));
        ALL.put("radar/off", s -> eye(s, Sketch.IRON, Sketch.STEEL).line(6, 26, 25, 5, 4.4, Sketch.RED));
        ALL.put("radar/everyone", s -> person(person(person(s, 8, 9, Sketch.BLUE), 23, 9, Sketch.GREEN), 15.5, 12, Sketch.RED));
        ALL.put("radar/friends", s -> heart(person(person(s, 8.5, 9, Sketch.VIOLET), 19.5, 9, Sketch.BLUE), 22.5, 22, 0.62));
        ALL.put("radar/list", s -> person(s, 9, 9, Sketch.BLUE).plate(19, 6, 29, 10, 1, Sketch.GREEN)
                .plate(19, 14, 29, 18, 1, Sketch.GOLD).plate(19, 22, 29, 26, 1, Sketch.RED));
        ALL.put("radar/color", Icons::palette);
        ALL.put("radar/hidden", s -> ghost(s, 0xD6E6FF));
        ALL.put("radar/visible", s -> ghost(s, Sketch.STEEL));
        ALL.put("radar/recharge", s -> clock(ghost(s, Sketch.IRON), 22.5, 22.5, 7.4));

        // ── CORE ─────────────────────────────────────────────────
        ALL.put("core/firmware", s -> chip(s, 7, 24));
        ALL.put("core/theme", Icons::palette);
        ALL.put("core/boot", s -> s.disc(15.5, 15.5, 13, Sketch.GREEN).poly(Sketch.WHITE, 11, 7.5, 24, 15.5, 11, 24));
        ALL.put("core/glitch", s -> s.box(9, 4, 22, 8, Sketch.STEEL).box(5, 9, 18, 13, Sketch.CYAN).box(12, 14, 26, 18, Sketch.VIOLET)
                .box(7, 19, 20, 22, Sketch.STEEL).box(10, 23, 23, 26, Sketch.IRON).box(2, 9, 5, 13, Sketch.RED)
                .box(26, 14, 29, 18, Sketch.BLUE).box(22, 4, 26, 8, Sketch.BLUE).box(3, 19, 7, 22, Sketch.RED));
        ALL.put("core/info", s -> s.disc(15.5, 15.5, 13, Sketch.BLUE).box(14, 7, 17, 10, Sketch.WHITE).box(12, 13, 17, 15, Sketch.WHITE)
                .box(14, 14, 17, 21, Sketch.WHITE).box(12, 21, 19, 23, Sketch.WHITE));
        ALL.put("core/plus", s -> s.box(12, 4, 19, 27, Sketch.GREEN).box(4, 12, 27, 19, Sketch.GREEN).box(13, 14, 18, 17, Sketch.GREEN));
        ALL.put("core/health", s -> heart(s, 15.5, 14, 1.0).line(5, 15, 11, 15, 1.7, Sketch.WHITE).line(11, 15, 14, 10, 1.7, Sketch.WHITE)
                .line(14, 10, 17, 20, 1.7, Sketch.WHITE).line(17, 20, 20, 15, 1.7, Sketch.WHITE).line(20, 15, 26, 15, 1.7, Sketch.WHITE));
        ALL.put("core/food", s -> s.line(16, 16, 25, 24, 5, Sketch.PAPER).disc(27, 22.5, 2.6, Sketch.PAPER).disc(23.5, 26, 2.6, Sketch.PAPER)
                .part((x, y) -> Math.hypot(x - 12.5, y - 12) <= 9.6 || Math.hypot(x - 17, y - 16.5) <= 5, 0xE07B32));
        ALL.put("core/heat", s -> s.part((x, y) -> Math.abs(x - 13.5) <= 4.5 && y >= 3 && y <= 22 || Math.hypot(x - 13.5, y - 21.5) <= 7.4, Sketch.WHITE)
                .box(12, 6, 15, 20, 0).disc(13.5, 21.5, 4.6, Sketch.RED).box(12, 11, 15, 21, Sketch.RED)
                .box(21, 6, 26, 8, Sketch.GOLD).box(21, 11, 24, 13, Sketch.GOLD).box(22, 16, 26, 18, Sketch.GOLD));
        ALL.put("core/integrity", s -> shield(s).line(10, 14, 14, 19, 3.6, Sketch.WHITE).line(14, 19, 22, 9, 3.6, Sketch.WHITE));
        ALL.put("core/virus", Icons::virus);
        ALL.put("core/dossier", s -> s.plate(3, 5, 28, 26, 2, Sketch.STEEL).box(6, 9, 14, 22, 0x2C4C8F).disc(10, 13, 2.8, Sketch.SKIN)
                .poly(Sketch.RED, 6, 22.6, 7, 18.6, 9, 17, 11.6, 17, 13.4, 18.6, 14.4, 22.6)
                .box(17, 9, 25, 11, Sketch.IRON).box(17, 14, 25, 15, Sketch.IRON).box(17, 19, 24, 22, Sketch.GREEN));
        ALL.put("core/journal", s -> page(s).disc(21.5, 21, 8, Sketch.STEEL).disc(21.5, 21, 5.6, Sketch.WHITE).disc(21.5, 21, 3, Sketch.BLUE)
                .disc(21.5, 21, 1.2, 0));
        ALL.put("core/motto", s -> speech(s, Sketch.PINK).glyph(10, 8, 2, Sketch.WHITE, "xx.xx/xx.xx/.x..x/x..x."));
        ALL.put("core/preview", s -> s.poly(Sketch.IRON, 12, 19, 19, 19, 21, 27, 10, 27).box(8, 25, 23, 28, Sketch.STEEL)
                .plate(3, 3, 28, 21, 2, Sketch.STEEL).box(6, 6, 25, 18, 0)
                .disc(11.5, 12, 3, Sketch.GREEN).box(17, 8, 23, 9, Sketch.GREEN).box(17, 12, 22, 13, Sketch.GREEN).box(17, 15, 23, 16, Sketch.GREEN));

        // ── contracts ────────────────────────────────────────────
        ALL.put("contract/create", s -> page(s).box(20, 14, 24, 28, Sketch.GREEN).box(15, 19, 29, 23, Sketch.GREEN).box(21, 20, 23, 22, Sketch.GREEN));
        ALL.put("contract/mail", s -> s.plate(2, 6, 29, 26, 2, Sketch.PAPER).line(4, 24, 13, 15, 1.8, Sketch.INK).line(27, 24, 18, 15, 1.8, Sketch.INK)
                .poly(0xF6D79A, 3, 6, 28.6, 6, 15.8, 18).disc(15.8, 16, 3.4, Sketch.RED));
        ALL.put("contract/open", s -> s.box(11, 4, 20, 7, Sketch.IRON).box(10, 4, 12, 10, Sketch.IRON).box(19, 4, 21, 10, Sketch.IRON)
                .plate(3, 9, 28, 26, 2, Sketch.WOOD).box(4, 16, 27, 17, 0x6E3B22).plate(12, 13, 19, 20, 1, Sketch.GOLD));
        ALL.put("contract/mine", s -> person(s, 10.5, 9, Sketch.BLUE).poly(Sketch.PAPER, 16, 12, 25, 12, 29, 16, 29, 28, 16, 28)
                .box(18, 18, 26, 19, Sketch.INK).box(18, 22, 26, 23, Sketch.INK));

        // ── repair ───────────────────────────────────────────────
        ALL.put("repair/node_0", s -> s.poly(Sketch.RED, 15.5, 4, 28, 26, 3, 26).poly(0, 15.5, 12, 21, 22, 10, 22));
        ALL.put("repair/node_1", s -> s.plate(5, 5, 26, 26, 1, Sketch.BLUE).box(11, 11, 20, 20, 0).box(14, 14, 17, 17, Sketch.BLUE));
        ALL.put("repair/node_2", s -> s.disc(15.5, 15.5, 11.6, Sketch.GREEN).disc(15.5, 15.5, 6, 0).disc(15.5, 15.5, 2.6, Sketch.GREEN));
        ALL.put("repair/node_3", s -> s.poly(Sketch.GOLD, 15.5, 2, 29, 15.5, 15.5, 29, 2, 15.5).poly(0, 15.5, 9, 22, 15.5, 15.5, 22, 9, 15.5));
        ALL.put("repair/node_4", s -> s.part((x, y) -> cross(x, y), Sketch.VIOLET));
        ALL.put("repair/node_5", s -> s.part((x, y) -> x >= 12 && x <= 19 && y >= 4 && y <= 27 || y >= 12 && y <= 19 && x >= 4 && x <= 27, Sketch.PINK)
                .box(14, 14, 17, 17, 0));
        ALL.put("repair/hidden", s -> s.plate(3, 3, 28, 27, 2, Sketch.IRON).glyph(10, 6, 2, Sketch.WHITE, "xxxxx/xx.xx/...xx/..xx./..xx./-/..xx./..xx."));
        ALL.put("repair/scan", s -> s.line(19, 19, 26, 25.5, 6, Sketch.WOOD).disc(12.5, 12.5, 10.6, Sketch.GOLD).disc(12.5, 12.5, 7.4, Sketch.TEAL)
                .line(8.6, 11, 11, 8.6, 1.8, Sketch.WHITE));

        // ── bank ─────────────────────────────────────────────────
        ALL.put("bank/deposit", s -> arrowDown(tray(s), Sketch.GREEN));
        ALL.put("bank/withdraw", s -> arrowUp(tray(s), Sketch.ORANGE));
        ALL.put("bank/transfer", s -> s.part((x, y) -> x >= 3 && x <= 18 && y >= 7 && y <= 12 || inside(x, y, 17, 2, 29, 9.6, 17, 17), Sketch.GREEN)
                .part((x, y) -> x >= 13 && x <= 28 && y >= 19 && y <= 24 || inside(x, y, 15, 14, 15, 29, 2.6, 21.6), Sketch.BLUE));
        ALL.put("bank/donate", s -> coin(s, 15.5, 9, 7.4).poly(Sketch.SKIN, 3, 20, 12, 18, 21, 21, 29, 18, 29, 22, 20, 28, 9, 27, 3, 28)
                .box(1, 18, 5, 28, Sketch.BLUE));
        ALL.put("bank/history", s -> clock(s.poly(Sketch.PAPER, 5, 3, 23, 3, 23, 28, 20, 25.5, 17, 28, 14, 25.5, 11, 28, 8, 25.5, 5, 28)
                .box(8, 7, 19, 8, Sketch.INK).box(8, 11, 15, 12, Sketch.INK).box(8, 15, 13, 16, Sketch.INK), 20.5, 20.5, 9.4));
        ALL.put("bank/invoice", s -> coin(page(s), 21.5, 21, 7.4));
        ALL.put("bank/donors", s -> s.arc(7.5, 10, 5.4, 2.8, a -> a > 60 && a < 300, Sketch.ORANGE).arc(23.5, 10, 5.4, 2.8, a -> a < 120 || a > 240, Sketch.ORANGE)
                .box(13, 17, 18, 23, Sketch.ORANGE).poly(Sketch.GOLD, 6, 3, 25.6, 3, 24, 14, 19, 19.6, 12.6, 19.6, 7.4, 14)
                .plate(8, 23, 23, 27, 1, Sketch.WOOD).disc(15.5, 10, 3, Sketch.WHITE));
        ALL.put("bank/fine", s -> s.poly(Sketch.RED, 15.5, 2, 30, 28, 1, 28).box(14, 10, 17, 19, Sketch.WHITE).box(14, 22, 17, 24, Sketch.WHITE));
        ALL.put("bank/treasury", s -> s.box(3, 24, 28, 28, Sketch.STEEL).box(5, 14, 8, 23, Sketch.PAPER).box(11, 14, 14, 23, Sketch.PAPER)
                .box(17, 14, 20, 23, Sketch.PAPER).box(23, 14, 26, 23, Sketch.PAPER)
                .box(4, 11, 27, 13, Sketch.STEEL).poly(Sketch.BLUE, 15.5, 1.4, 30, 11, 1, 11).disc(15.5, 7.4, 2.2, Sketch.GOLD));
        ALL.put("bank/custom", s -> s.poly(Sketch.GOLD, 7, 18, 20, 5, 26, 11, 13, 24).poly(Sketch.PINK, 20, 5, 23, 2, 29, 8, 26, 11)
                .poly(Sketch.PAPER, 7, 18, 13, 24, 4, 27).poly(0, 5, 24, 7.6, 26.4, 3, 28));
        ALL.put("bank/balance", s -> gem(s, 15.5, 15.5));
        ALL.put("bank/ore", s -> s.poly(0x7E86A0, 15.5, 1.5, 29, 8.5, 15.5, 15.5, 2, 8.5).poly(0x636A86, 2, 9, 15.4, 16, 15.4, 30, 2, 23)
                .poly(0x4C526C, 29.4, 9, 15.8, 16, 15.8, 30, 29.4, 23)
                .poly(Sketch.CYAN, 11, 7, 15, 5, 18, 7, 14, 9).poly(Sketch.CYAN, 18, 10, 21, 8.5, 23.5, 10, 20.5, 11.6)
                .poly(Sketch.CYAN, 4, 13.6, 8.6, 15.8, 8.6, 20.2, 4, 18).poly(Sketch.CYAN, 9.6, 20, 13.8, 22, 13.8, 26, 9.6, 24)
                .poly(0x35B9D6, 18, 18.4, 22.4, 16.4, 22.4, 21, 18, 23).poly(0x35B9D6, 23.6, 20, 27.4, 18, 27.4, 22, 23.6, 24));
        ALL.put("bank/empty", s -> s.arc(15.5, 15.5, 11.5, 3, a -> a % 60 < 40, Sketch.STEEL).line(11, 20, 20, 11, 3.2, Sketch.STEEL));
        ALL.put("bank/gavel", s -> s.line(14, 14, 27, 26, 4.4, Sketch.WOOD).poly(0xDB8A48, 14, 2, 22.4, 10.4, 11, 21.8, 2.6, 13.4)
                .line(12.6, 3.4, 21, 11.8, 3.2, Sketch.GOLD).line(3.8, 12.2, 12.2, 20.6, 3.2, Sketch.GOLD)
                .box(5, 23, 14, 25, Sketch.WOOD).box(3, 25, 16, 28, 0xDB8A48));
        ALL.put("bank/up", s -> s.poly(1, 15.5, 5, 28, 23, 3, 23));
        ALL.put("bank/down", s -> s.poly(1, 3, 8, 28, 8, 15.5, 26));
        ALL.put("bank/in", s -> arrowDown(s.plate(3, 3, 28, 27, 2, 0x1F7A5C), 0x9BEF4E));
        ALL.put("bank/out", s -> arrowUp(s.plate(3, 3, 28, 27, 2, 0x8E1F3C), 0xFF7A6B));

        // ── mycelium ─────────────────────────────────────────────
        ALL.put("mycel/mushroom", s -> shroom(s, 15.5, 16, 1.0, Sketch.BLUE).disc(7, 27, 1.3, Sketch.CYAN).disc(25, 25, 1.3, Sketch.CYAN));
        ALL.put("mycel/tincture", s -> s.box(12, 2, 19, 7, Sketch.WOOD).box(13, 7, 18, 13, 0xBFE3F2).disc(15.5, 20, 9.6, 0xBFE3F2)
                .part((x, y) -> Math.hypot(x - 15.5, y - 20) <= 7.6 && y >= 16, Sketch.GOLD).disc(12, 21, 1.3, Sketch.WHITE).disc(19, 23, 1.3, Sketch.ORANGE));
        ALL.put("mycel/status", s -> shroom(shroom(shroom(s, 7, 21, 0.5, Sketch.VIOLET), 25, 22, 0.45, Sketch.CYAN), 15.5, 15, 0.95, Sketch.BLUE));
        ALL.put("mycel/sense", s -> threads(s).disc(15.5, 15.5, 5, Sketch.BLUE).disc(15.5, 15.5, 2.4, Sketch.WHITE)
                .disc(5, 6, 3, Sketch.CYAN).disc(27, 8, 3, Sketch.CYAN).disc(25, 26, 3, Sketch.CYAN).disc(5, 24, 3, Sketch.CYAN));
        ALL.put("mycel/whisper", s -> speech(s, 0x5B6CF0).disc(9, 13, 2.2, Sketch.CYAN).disc(15.5, 13, 2.2, Sketch.CYAN).disc(22, 13, 2.2, Sketch.CYAN));
        ALL.put("mycel/mark", s -> mark(s, Sketch.BLUE));
        ALL.put("mycel/mark_own", s -> mark(s, Sketch.GOLD));
        ALL.put("mycel/cough", s -> s.line(6, 26, 13, 19, 4, Sketch.PAPER).disc(5, 24, 2.6, Sketch.PAPER).disc(8, 27, 2.6, Sketch.PAPER)
                .part((x, y) -> Math.hypot((x - 17) / 9.5, (y - 14) / 8.5) <= 1, 0xD9703A)
                .disc(15, 11, 1.3, Sketch.CYAN).disc(21, 15, 1.3, Sketch.CYAN).disc(15, 17, 1.3, Sketch.CYAN)
                .disc(27, 5, 2.4, Sketch.BLUE).disc(27, 25, 2.4, Sketch.BLUE).disc(5, 7, 2.4, Sketch.BLUE));
        ALL.put("mycel/memory", s -> s.plate(4, 4, 25, 27, 1, 0x3553B8).box(7, 4, 26, 25, Sketch.PAPER).box(4, 4, 8, 27, 0x3553B8)
                .plate(4, 24, 26, 27, 1, 0x3553B8).disc(17, 13, 5.4, Sketch.BLUE).box(16, 14, 18, 20, Sketch.BLUE).disc(15, 11, 1.3, Sketch.WHITE));
        ALL.put("mycel/network", s -> shroom(shroom(shroom(s.line(6, 27, 26, 27, 2.4, Sketch.CYAN), 7, 17, 0.52, Sketch.VIOLET), 25, 17, 0.52, Sketch.TEAL),
                15.5, 12, 0.72, Sketch.BLUE));
        ALL.put("mycel/close", s -> s.line(7, 7, 24, 24, 5, 0x7C8FD6).line(24, 7, 7, 24, 5, 0x7C8FD6));
        ALL.put("mycel/death", s -> s.part((x, y) -> Math.hypot(x - 15.5, y - 13) <= 10.6 || Math.abs(x - 15.5) <= 6 && y > 13 && y <= 26, 0xBFD0F2)
                .box(9, 11, 13, 16, 0).box(18, 11, 22, 16, 0).box(15, 19, 16, 20, 0).box(12, 24, 13, 27, 0).box(18, 24, 19, 27, 0));
        ALL.put("mycel/joined", s -> s.poly(0x3B4C86, 3, 28, 7, 22, 24, 22, 28.6, 28).line(15.5, 23, 15.5, 12, 3, 0xDDEBFF)
                .part((x, y) -> y <= 12 && Math.hypot((x - 15.5) / 7, (y - 12) / 8) <= 1, Sketch.CYAN).disc(25, 7, 1.3, Sketch.GOLD).disc(5, 11, 1.3, Sketch.GOLD));
        ALL.put("mycel/away", s -> shroom(s, 15.5, 17, 0.9, Sketch.IRON));
        ALL.put("mycel/empty", s -> s.arc(15.5, 15.5, 10.5, 3, a -> a % 60 < 34, 0x50629A).disc(15.5, 15.5, 2.4, 0x7F9FD0));
    }

    private Icons() {
    }

    static Map<String, BufferedImage[]> draw() {
        Map<String, BufferedImage[]> icons = new LinkedHashMap<>();
        ALL.forEach((name, icon) -> icons.put(name, icon.apply(new Sketch()).layers()));
        return icons;
    }

    // ── shared drawings ──────────────────────────────────────────

    private static boolean inside(double x, double y, double... points) {
        return Sketch.inside(points, x, y);
    }

    private static boolean cross(double x, double y) {
        double a = Math.abs(x - 15.5 - (y - 15.5)) / Math.sqrt(2);
        double b = Math.abs(x - 15.5 + (y - 15.5)) / Math.sqrt(2);
        return Math.min(a, b) <= 3.6 && Math.max(a, b) <= 14;
    }

    private static Sketch arrowDown(Sketch s, int paint) {
        return s.part((x, y) -> x >= 13 && x <= 18 && y >= 4 && y <= 14 || inside(x, y, 7, 13.6, 24.6, 13.6, 15.8, 23), paint);
    }

    private static Sketch arrowUp(Sketch s, int paint) {
        return s.part((x, y) -> x >= 13 && x <= 18 && y >= 12 && y <= 22 || inside(x, y, 15.8, 3, 24.6, 12.6, 7, 12.6), paint);
    }

    private static Sketch vault(Sketch s) {
        return s.box(9, 22, 12, 25, Sketch.IRON).box(19, 22, 22, 25, Sketch.IRON).plate(6, 6, 25, 23, 1, Sketch.STEEL)
                .disc(15.5, 14.5, 7, Sketch.IRON).line(15.5, 8, 15.5, 21, 2.2, Sketch.GOLD).line(9, 14.5, 22, 14.5, 2.2, Sketch.GOLD)
                .disc(15.5, 14.5, 4, Sketch.GOLD).disc(15.5, 14.5, 1.4, Sketch.RED);
    }

    private static Sketch radar(Sketch s, double r) {
        return s.disc(15.5, 15.5, r, Sketch.STEEL).disc(15.5, 15.5, r - 2.4, 0x14503A)
                .arc(15.5, 15.5, r - 2.4, r - 2.4, a -> a > 270, 0x3FBF52)
                .line(16.5, 14.5, 16.5 + r * 0.42, 14.5 - r * 0.42, 1.8, 0xB8FF7A)
                .disc(15.5 - r * 0.34, 15.5 - r * 0.2, 1.6, Sketch.GOLD).disc(15.5 + r * 0.26, 15.5 + r * 0.42, 1.6, Sketch.RED);
    }

    private static Sketch compass(Sketch s, double r) {
        return s.disc(15.5, 15.5, r, Sketch.GOLD).disc(15.5, 15.5, r - 2.4, Sketch.PAPER)
                .line(14.5, 16.5, 10.5, 20.5, 3, Sketch.BLUE).line(16.5, 14.5, 20.5, 10.5, 3, Sketch.RED);
    }

    private static Sketch nodes(Sketch s) {
        return s.line(15.5, 10, 9.5, 20.5, 2.2, Sketch.STEEL).line(15.5, 10, 21.5, 20.5, 2.2, Sketch.STEEL)
                .line(9.5, 20.5, 21.5, 20.5, 2.2, Sketch.STEEL)
                .disc(15.5, 9.8, 3.9, Sketch.GOLD).disc(9.8, 20.8, 3.9, Sketch.BLUE).disc(21.2, 20.8, 3.9, Sketch.RED);
    }

    private static Sketch chip(Sketch s, int from, int to) {
        for (int i = 0; i < 4; i++) {
            int at = from + 1 + i * (to - from - 3) / 3;
            s.box(at, from - 4, at + 1, to + 4, Sketch.GOLD).box(from - 4, at, to + 4, at + 1, Sketch.GOLD);
        }
        return s.plate(from, from, to, to, 1, Sketch.VIOLET).glyph(12, 10, 2, Sketch.WHITE, "..xx/.xx./xxxx/.xx./xx..");
    }

    private static Sketch eye(Sketch s, int white, int iris) {
        return s.part((x, y) -> Math.hypot(x - 15.5, y - 24) <= 18 && Math.hypot(x - 15.5, y - 7) <= 18, white)
                .disc(15.5, 15.5, 6.6, iris).disc(15.5, 15.5, 2.9, 0);
    }

    private static Sketch page(Sketch s) {
        return s.poly(Sketch.PAPER, 5, 3, 18, 3, 25, 10, 25, 28, 5, 28).poly(Sketch.INK, 17.5, 3, 25, 10.5, 17.5, 10.5)
                .box(8, 8, 14, 9, Sketch.RED).box(8, 13, 21, 14, Sketch.INK).box(8, 17, 21, 18, Sketch.INK).box(8, 21, 18, 22, Sketch.INK);
    }

    private static Sketch speech(Sketch s, int paint) {
        return s.part((x, y) -> x >= 3 && x <= 28 && y >= 4 && y <= 21 && Math.min(x - 3, 28 - x) + Math.min(y - 4, 21 - y) >= 3
                || inside(x, y, 8, 20, 17, 20, 8, 28), paint);
    }

    /** @param shirt color of the clothes */
    private static Sketch person(Sketch s, double x, double y, int shirt) {
        return s.poly(shirt, x - 7, y + 16, x - 6.5, y + 9, x - 3.4, y + 5.6, x + 4, y + 5.6, x + 7, y + 9, x + 7.4, y + 16)
                .disc(x, y, 5, Sketch.SKIN);
    }

    private static Sketch heart(Sketch s, double x, double y, double k) {
        return s.part((px, py) -> {
            double dx = Math.abs(px - x) / k;
            double dy = (py - y) / k;
            return Math.hypot(dx - 6, dy + 4) <= 6.7 || dy > -3 && dy <= 12.6 && dx <= 12.4 - (dy + 1) * 0.92;
        }, Sketch.RED);
    }

    private static Sketch ghost(Sketch s, int paint) {
        return s.part((x, y) -> y <= 14 ? Math.hypot(x - 15.5, y - 14) <= 11
                : Math.abs(x - 15.5) <= 11 && y <= 25.5 + 2.2 * Math.cos((x - 15.5) * Math.PI / 3.5), paint)
                .box(10, 11, 13, 15, 0).box(18, 11, 21, 15, 0).box(14, 18, 17, 19, 0);
    }

    private static Sketch clock(Sketch s, double x, double y, double r) {
        return s.disc(x, y, r, Sketch.RED).disc(x, y, r - 2, Sketch.WHITE).line(x, y, x, y - r + 3.6, 1.8, 0).line(x, y, x + 2, y, 1.8, 0);
    }

    private static Sketch coin(Sketch s, double x, double y, double r) {
        return s.disc(x, y, r, Sketch.ORANGE).disc(x, y, r - 1.6, Sketch.GOLD)
                .poly(Sketch.CYAN, x, y - r * 0.56, x + r * 0.56, y, x, y + r * 0.6, x - r * 0.56, y);
    }

    private static Sketch gem(Sketch s, double x, double y) {
        return s.poly(Sketch.CYAN, x - 6, y - 9, x + 6.6, y - 9, x + 12.4, y - 2, x + 0.3, y + 12, x - 12, y - 2)
                .poly(0xC8F7F5, x - 5, y - 8, x + 5, y - 8, x + 0.3, y - 2).poly(0x2FA8D8, x - 11, y - 2, x + 11, y - 2, x + 0.3, y + 10)
                .poly(0x8FEFEF, x - 4, y - 2, x + 4, y - 2, x + 0.3, y + 8);
    }

    private static Sketch tray(Sketch s) {
        return s.plate(2, 18, 29, 28, 1, Sketch.STEEL).box(5, 17, 26, 22, 0);
    }

    private static Sketch shield(Sketch s) {
        return s.poly(Sketch.STEEL, 15.5, 1.4, 29, 5, 28, 18, 15.5, 29, 3, 18, 2, 5).poly(Sketch.BLUE, 15.5, 5, 25, 7.6, 24, 16.4, 15.5, 25, 7, 16.4, 6, 7.6);
    }

    private static Sketch palette(Sketch s) {
        return s.disc(14.5, 15, 12.8, 0xD98C4E).disc(20.5, 21, 3.4, 0).disc(8.6, 10.4, 3, Sketch.RED).disc(15.5, 7.4, 3, Sketch.GOLD)
                .disc(8, 18, 3, Sketch.GREEN).disc(21.6, 12, 3, Sketch.BLUE).disc(13.4, 22.8, 2.8, Sketch.VIOLET);
    }

    private static Sketch virus(Sketch s) {
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i + 0.2;
            double x = 15.5 + Math.cos(a) * 11.6;
            double y = 15 + Math.sin(a) * 11.6;
            s.line(15.5, 15, x, y, 2.4, Sketch.TEAL).disc(x, y, 2.3, Sketch.RED);
        }
        return s.disc(15.5, 15, 8.8, Sketch.GREEN).disc(12, 12.4, 2.4, 0x2B9E3A).disc(18.8, 17.4, 2.8, 0x2B9E3A)
                .disc(18, 10.6, 1.5, 0x2B9E3A).disc(12.4, 19, 1.5, 0x2B9E3A);
    }

    /** @param y where the cap ends; it is 24 wide and 13 high when {@code k} is 1 */
    private static Sketch shroom(Sketch s, double x, double y, double k, int cap) {
        s.part((px, py) -> Math.abs(px - x) <= 3.4 * k + (py - y) * 0.12 && py >= y - 1 && py <= y + 12.5 * k, 0xDDEBFF)
                .part((px, py) -> py <= y && Math.hypot((px - x) / (12.4 * k), (py - y) / (13 * k)) <= 1, cap);
        if (k > 0.6) {
            s.disc(x - 5 * k, y - 5 * k, 2.3 * k, 0xBFF2FF).disc(x + 3 * k, y - 8 * k, 2.3 * k, 0xBFF2FF).disc(x + 7 * k, y - 3 * k, 1.8, 0xBFF2FF);
        }
        return s;
    }

    private static Sketch threads(Sketch s) {
        return s.line(15.5, 15.5, 5, 6, 2.2, 0x4C7FE0).line(15.5, 15.5, 27, 8, 2.2, 0x4C7FE0).line(15.5, 15.5, 25, 26, 2.2, 0x4C7FE0)
                .line(15.5, 15.5, 5, 24, 2.2, 0x4C7FE0);
    }

    /** The pin of a map with a mushroom in it. */
    private static Sketch mark(Sketch s, int paint) {
        return s.poly(paint, 7, 15, 24, 15, 15.5, 29).disc(15.5, 12, 9.6, paint).disc(15.5, 12, 6.4, 0x14204F)
                .part((x, y) -> y <= 12 && Math.hypot((x - 15.5) / 5, (y - 12) / 5) <= 1, Sketch.CYAN).box(14, 13, 17, 16, 0xDDEBFF);
    }
}
