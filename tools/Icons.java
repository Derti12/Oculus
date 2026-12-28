import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/** Every 32x32 icon of the pack. The small keys on the casing and Lumi stay 16x16 in PackGenerator. */
final class Icons {

    private static final Map<String, UnaryOperator<Sketch>> ALL = new LinkedHashMap<>();

    static {
        // ── application tiles ────────────────────────────────────
        ALL.put("app/vault", s -> vault(s.frame()));
        ALL.put("app/echo", s -> s.frame()
                .poly(2, 8, 5, 19, 5, 24, 10, 24, 27, 8, 27).poly(4, 18.5, 5, 24, 10.5, 18.5, 10.5)
                .box(11, 9, 16, 10, 5).box(11, 13, 21, 14, 5).box(11, 17, 21, 18, 5).box(11, 21, 17, 22, 5)
                .disc(21.5, 22.5, 2.6, Sketch.RED));
        ALL.put("app/pulse", s -> radar(s.frame(), 10.6));
        ALL.put("app/vector", s -> compass(s.frame(), 10.6));
        ALL.put("app/nexus", s -> nodes(s.frame()));
        ALL.put("app/core", s -> chip(s.frame(), 9, 22));

        // ── menus ────────────────────────────────────────────────
        ALL.put("gui/blank", s -> s);
        ALL.put("gui/empty", s -> s.arc(15.5, 15.5, 10.5, 2.4, a -> a % 60 < 38, 4).line(11, 20, 20, 11, 2.4, 5));
        ALL.put("gui/status", s -> eye(s, 1).disc(14.2, 13.8, 1.3, 0xFFFFFF));
        ALL.put("gui/power", s -> s.arc(15.5, 17, 10.6, 3.6, a -> a < 238 || a > 302, 2).box(14, 4, 17, 16, 1));
        ALL.put("gui/back", s -> s.box(12, 9, 23, 13, 2).box(22, 10, 26, 24, 2).box(10, 21, 25, 25, 2)
                .poly(1, 3, 11.5, 13, 3, 13, 20));
        ALL.put("gui/previous", s -> s.poly(1, 5, 16, 18, 5, 18, 27).poly(3, 17, 12, 26, 5, 26, 27, 17, 20));
        ALL.put("gui/next", s -> s.poly(3, 5, 5, 14, 12, 14, 20, 5, 27).poly(1, 13, 5, 26, 16, 13, 27));

        // ── notes ────────────────────────────────────────────────
        ALL.put("note/all", s -> s.box(12, 4, 26, 20, 4).box(9, 7, 23, 23, 3).box(5, 10, 20, 27, 1)
                .box(8, 14, 17, 15, 4).box(8, 18, 17, 19, 4).box(8, 22, 14, 23, 4));
        ALL.put("note/events", s -> s.plate(4, 7, 27, 27, 1, 2).box(5, 8, 26, 12, Sketch.RED)
                .box(8, 4, 10, 10, 1).box(21, 4, 23, 10, 1)
                .box(8, 16, 10, 18, 4).box(14, 16, 16, 18, 4).box(20, 16, 22, 18, 4)
                .box(8, 21, 10, 23, 4).box(14, 21, 16, 23, Sketch.GOLD).box(20, 21, 22, 23, 4));
        ALL.put("note/lore", s -> s.poly(3, 2, 9, 15.5, 12, 30, 9, 30, 27, 15.5, 30, 2, 27)
                .poly(1, 3, 6, 9, 5, 15.4, 8, 15.4, 27, 9, 24, 3, 25).poly(2, 16, 8, 22, 5, 29, 6, 29, 25, 22, 24, 16, 27)
                .line(6, 11, 12, 12, 1.4, 4).line(6, 15, 12, 16, 1.4, 4).line(6, 19, 12, 20, 1.4, 4)
                .line(19, 12, 26, 11, 1.4, 5).line(19, 16, 26, 15, 1.4, 5).poly(Sketch.RED, 23, 4, 26, 4, 26, 12, 24.5, 10, 23, 12));
        ALL.put("note/announcements", s -> s.box(9, 18, 13, 27, 4).poly(2, 9, 10, 22, 4, 22, 25, 9, 19).plate(3, 10, 9, 19, 1, 3)
                .box(21, 3, 23, 26, 1).arc(23, 14.5, 7, 2, a -> a < 45 || a > 315, Sketch.GOLD));
        ALL.put("note/archive", s -> s.box(5, 13, 26, 27, 3).plate(3, 6, 28, 13, 1, 2).box(5, 14, 26, 14, 5)
                .plate(11, 17, 20, 21, 1, 1).box(13, 19, 18, 19, 0));
        ALL.put("note/page", Icons::page);
        ALL.put("note/chat", s -> s.poly(3, 8, 20, 17, 20, 8, 28).plate(3, 5, 28, 21, 3, 2)
                .disc(9.5, 13, 1.9, 0).disc(15.5, 13, 1.9, 0).disc(21.5, 13, 1.9, 0));
        ALL.put("note/read_all", s -> s.line(13, 21, 27, 8, 3.6, 0x2FA866).line(3, 16, 9, 22, 3.6, Sketch.GREEN)
                .line(9, 22, 21, 8, 3.6, Sketch.GREEN));

        // ── routes and radar ─────────────────────────────────────
        ALL.put("route/entry", s -> s.poly(1, 3, 8, 11.5, 5, 11.5, 24, 3, 27).poly(3, 11.5, 5, 20, 8, 20, 27, 11.5, 24)
                .poly(1, 20, 8, 28.6, 5, 28.6, 24, 20, 27).line(6, 21, 7, 21, 1.6, 5).line(10, 18, 11, 17, 1.6, 5)
                .line(14, 16, 15, 16, 1.6, 5).line(18, 15, 19, 14, 1.6, 5)
                .line(22, 9, 26, 13, 2, Sketch.RED).line(26, 9, 22, 13, 2, Sketch.RED));
        ALL.put("route/active", s -> s.poly(3, 8, 16, 23, 16, 15.5, 29).disc(15.5, 12, 8.8, 2).disc(15.5, 12, 4.4, 0)
                .disc(15.5, 12, 2.4, Sketch.GREEN));
        ALL.put("radar/status", s -> radar(s, 13.2));
        ALL.put("radar/on", s -> eye(s, 1).disc(15.5, 15.5, 2.6, Sketch.GREEN));
        ALL.put("radar/off", s -> eye(s, 4).line(6, 27, 25, 5, 3, Sketch.RED));
        ALL.put("radar/everyone", s -> person(person(person(s, 8, 10, 4), 23, 10, 4), 15.5, 13, 1));
        ALL.put("radar/friends", s -> heart(person(person(s, 8.5, 10, 3), 19.5, 10, 1), 23.5, 23, 0.52));
        ALL.put("radar/list", s -> person(s, 10, 9, 1).box(20, 9, 28, 11, 3).box(20, 15, 28, 17, 3).box(20, 21, 26, 23, 3));
        ALL.put("radar/color", Icons::palette);
        ALL.put("radar/hidden", s -> ghost(s, 1));
        ALL.put("radar/visible", s -> ghost(s, 4));
        ALL.put("radar/recharge", s -> clock(ghost(s, 5), 22, 22, 7));

        // ── CORE ─────────────────────────────────────────────────
        ALL.put("core/firmware", s -> chip(s, 7, 24));
        ALL.put("core/theme", Icons::palette);
        ALL.put("core/boot", s -> s.ring(15.5, 15.5, 13, 2.8, 3).poly(1, 11, 7.5, 24, 15.5, 11, 24));
        ALL.put("core/glitch", s -> s.box(9, 5, 22, 9, 2).box(5, 10, 18, 13, 1).box(12, 14, 26, 18, 3).box(7, 19, 20, 22, 2)
                .box(10, 23, 23, 26, 4).box(3, 10, 5, 13, Sketch.RED).box(26, 14, 28, 18, Sketch.BLUE)
                .box(22, 7, 25, 9, Sketch.BLUE).box(4, 20, 7, 22, Sketch.RED));
        ALL.put("core/info", s -> s.ring(15.5, 15.5, 12.4, 2.4, 3).box(14, 8, 17, 11, 1).box(12, 13, 17, 15, 1)
                .box(14, 15, 17, 21, 1).box(12, 21, 19, 23, 1));
        ALL.put("core/plus", s -> s.plate(4, 4, 27, 27, 2, 4).box(13, 8, 18, 23, 1).box(8, 13, 23, 18, 1).box(14, 13, 17, 18, 1));
        ALL.put("core/health", s -> heart(s, 15.5, 14.5, 1.0).line(5, 15, 11, 15, 1.7, 0xFFFFFF).line(11, 15, 14, 10, 1.7, 0xFFFFFF)
                .line(14, 10, 17, 20, 1.7, 0xFFFFFF).line(17, 20, 20, 15, 1.7, 0xFFFFFF).line(20, 15, 26, 15, 1.7, 0xFFFFFF));
        ALL.put("core/food", s -> s.line(18, 18, 26, 26, 3.6, 1).disc(27, 23.5, 2.4, 1).disc(23.5, 27, 2.4, 1)
                .disc(12.5, 12.5, 9.4, 0xC9783A).disc(17, 17, 4.6, 0xC9783A).disc(9.5, 9, 2.6, 0xE9A765));
        ALL.put("core/heat", s -> s.plate(11, 3, 20, 22, 3, 2).disc(15.5, 23, 7, 2).box(14, 6, 17, 20, 0).disc(15.5, 23, 4.4, Sketch.RED)
                .box(14, 12, 17, 21, Sketch.RED).box(22, 7, 25, 8, 3).box(22, 11, 24, 12, 3).box(22, 15, 25, 16, 3));
        ALL.put("core/integrity", s -> shield(s).line(10, 15, 14, 20, 3, 1).line(14, 20, 22, 10, 3, 1));
        ALL.put("core/virus", Icons::virus);
        ALL.put("core/dossier", s -> s.plate(3, 6, 28, 26, 1, 2).box(6, 9, 14, 23, 0).disc(10, 13.4, 2.6, 1)
                .poly(1, 6.6, 23, 7.4, 18.6, 9, 17.4, 11.6, 17.4, 13.4, 18.6, 14, 23)
                .box(17, 10, 25, 11, 4).box(17, 14, 25, 15, 4).box(17, 18, 22, 19, 4).box(17, 22, 25, 23, Sketch.CYAN));
        ALL.put("core/journal", s -> page(s).disc(22, 22, 8, 5).ring(22, 22, 6.6, 2, 1).disc(22, 22, 2.4, Sketch.CYAN));
        ALL.put("core/motto", s -> s.poly(3, 8, 20, 17, 20, 8, 28).plate(3, 5, 28, 21, 3, 2)
                .glyph(10, 9, 2, 0, "xx.xx/xx.xx/.x..x/x..x."));
        ALL.put("core/preview", s -> s.poly(5, 9, 19, 22, 19, 17.6, 27, 13.6, 27).plate(5, 3, 26, 19, 1, 2).box(8, 6, 23, 16, 0)
                .disc(11.6, 10.8, 2.4, 1).box(16, 8, 21, 9, 1).box(16, 12, 20, 13, 3).box(10, 27, 21, 29, 2)
                .box(15, 27, 16, 28, Sketch.CYAN));

        // ── contracts ────────────────────────────────────────────
        ALL.put("contract/create", s -> page(s).disc(23, 23, 7, 5).box(22, 19, 24, 27, Sketch.GREEN).box(19, 22, 27, 24, Sketch.GREEN));
        ALL.put("contract/mail", s -> s.plate(3, 7, 28, 25, 1, 2).line(4, 24, 13, 15, 1.6, 4).line(27, 24, 18, 15, 1.6, 4)
                .poly(1, 3, 7, 28.6, 7, 15.8, 18).disc(15.8, 16.5, 2.6, Sketch.RED));
        ALL.put("contract/open", s -> s.box(12, 5, 19, 7, 4).box(11, 5, 12, 10, 4).box(19, 5, 20, 10, 4)
                .plate(3, 9, 28, 26, 2, 2).box(4, 16, 27, 17, 5).plate(13, 14, 18, 20, 1, Sketch.GOLD));
        ALL.put("contract/mine", s -> person(s, 11, 9, 2).poly(1, 17, 14, 25, 14, 28.6, 18, 28.6, 29, 17, 29)
                .box(19, 19, 25, 20, 4).box(19, 23, 26, 24, 4));

        // ── repair ───────────────────────────────────────────────
        ALL.put("repair/node_0", s -> s.poly(Sketch.RED, 15.5, 4, 28, 26, 3, 26).poly(0, 15.5, 12, 21, 22, 10, 22));
        ALL.put("repair/node_1", s -> s.plate(5, 5, 26, 26, 1, Sketch.BLUE).box(11, 11, 20, 20, 0).box(14, 14, 17, 17, Sketch.BLUE));
        ALL.put("repair/node_2", s -> s.disc(15.5, 15.5, 11.6, Sketch.GREEN).disc(15.5, 15.5, 6, 0).disc(15.5, 15.5, 2.6, Sketch.GREEN));
        ALL.put("repair/node_3", s -> s.poly(Sketch.GOLD, 15.5, 2, 29, 15.5, 15.5, 29, 2, 15.5).poly(0, 15.5, 9, 22, 15.5, 15.5, 22, 9, 15.5));
        ALL.put("repair/node_4", s -> s.line(7, 7, 24, 24, 6, Sketch.VIOLET).line(24, 7, 7, 24, 6, Sketch.VIOLET));
        ALL.put("repair/node_5", s -> s.box(12, 4, 19, 27, Sketch.PINK).box(4, 12, 27, 19, Sketch.PINK).box(14, 14, 17, 17, 0));
        ALL.put("repair/hidden", s -> s.plate(4, 4, 27, 27, 2, 5).glyph(10, 7, 2, 1, ".xxx./x...x/....x/...x./..x../...../..x.."));
        ALL.put("repair/scan", s -> s.line(20, 20, 27, 27, 4, 4).ring(13, 13, 10, 3, 2).disc(13, 13, 7, 0)
                .box(7, 12, 19, 13, Sketch.GREEN).disc(10, 9, 1.2, 0xFFFFFF));

        // ── bank ─────────────────────────────────────────────────
        ALL.put("bank/deposit", s -> tray(s).box(13, 3, 18, 12, 1).poly(1, 8, 11, 23.6, 11, 15.8, 20));
        ALL.put("bank/withdraw", s -> tray(s).box(13, 10, 18, 19, 1).poly(1, 15.8, 2, 23.6, 11, 8, 11));
        ALL.put("bank/transfer", s -> s.box(4, 8, 18, 12, 1).poly(1, 17, 3, 28, 10.2, 17, 17.6)
                .box(13, 19, 27, 23, 3).poly(3, 15, 14, 15, 28.6, 4, 21.2));
        ALL.put("bank/donate", s -> coin(s, 15.5, 9.5, 7).poly(3, 3, 20, 12, 18, 21, 21, 29, 18, 29, 22, 20, 28, 9, 27, 3, 28)
                .line(12, 23, 20, 22.5, 1.6, 5));
        ALL.put("bank/history", s -> clock(s.poly(1, 6, 3, 23, 3, 23, 28, 20, 25.5, 17.3, 28, 14.5, 25.5, 11.7, 28, 9, 25.5, 6, 28)
                .box(9, 7, 19, 8, 4).box(9, 11, 16, 12, 4).box(9, 15, 14, 16, 4), 22, 20, 7.4));
        ALL.put("bank/invoice", s -> coin(page(s), 22.5, 22.5, 6.4));
        ALL.put("bank/donors", s -> s.arc(7.5, 10, 5, 2, a -> a > 60 && a < 300, 0xC99A34).arc(23.5, 10, 5, 2, a -> a < 120 || a > 240, 0xC99A34)
                .poly(Sketch.GOLD, 7, 4, 24.6, 4, 23, 14, 18, 19, 13, 19, 8, 14).box(14, 18, 17, 23, 0xC99A34)
                .plate(9, 23, 22, 27, 1, 3).box(12, 7, 13, 13, 0xFFF2C0));
        ALL.put("bank/fine", s -> s.poly(Sketch.RED, 15.5, 2, 30, 28, 1, 28).box(14, 11, 17, 19, 0xFFFFFF).box(14, 22, 17, 24, 0xFFFFFF));
        ALL.put("bank/treasury", s -> s.box(4, 25, 27, 28, 2).box(6, 14, 9, 24, 1).box(12, 14, 14, 24, 1).box(17, 14, 19, 24, 1).box(22, 14, 25, 24, 1)
                .box(4, 11, 27, 13, 3).poly(2, 15.5, 2, 29, 11, 2, 11).disc(15.5, 7.6, 1.8, Sketch.GOLD));
        ALL.put("bank/custom", s -> s.box(4, 24, 18, 27, 4).poly(2, 8, 18, 21, 5, 26, 10, 13, 23).poly(1, 21, 5, 23, 3, 28, 8, 26, 10)
                .poly(Sketch.GOLD, 8, 18, 13, 23, 6, 25));
        ALL.put("bank/balance", s -> gem(s, 15.5, 15.5));
        ALL.put("bank/ore", s -> s.poly(2, 15.5, 1.5, 29, 8.5, 15.5, 15.5, 2, 8.5).poly(4, 2, 9, 15.4, 16, 15.4, 30, 2, 23)
                .poly(5, 29.4, 9, 15.8, 16, 15.8, 30, 29.4, 23)
                .poly(Sketch.CYAN, 11, 7, 15, 5, 18, 7, 14, 9).poly(Sketch.CYAN, 18, 10, 21, 8.5, 23.5, 10, 20.5, 11.6)
                .poly(Sketch.CYAN, 4.4, 14, 8, 15.6, 8, 19.4, 4.4, 17.6).poly(Sketch.CYAN, 10, 20, 13.4, 21.6, 13.4, 25.4, 10, 23.6)
                .poly(0x3FB3C4, 18.4, 18.4, 22, 16.6, 22, 20.6, 18.4, 22.4).poly(0x3FB3C4, 23.6, 20, 26.8, 18.4, 26.8, 22, 23.6, 23.8));
        ALL.put("bank/empty", s -> s.frame().arc(15.5, 15.5, 10.5, 2.4, a -> a % 60 < 38, 4).line(11, 20, 20, 11, 2.4, 5));
        ALL.put("bank/gavel", s -> s.line(14, 14, 27, 27, 3.8, 0x9C6238).poly(1, 14, 2.5, 22, 10.5, 11, 21.5, 3, 13.5)
                .line(12.2, 3.6, 20.8, 12.2, 2.6, Sketch.RED).line(4.2, 11.6, 12.8, 20.2, 2.6, Sketch.RED).box(3, 25, 16, 28, 3).box(5, 23, 14, 25, 2));
        ALL.put("bank/up", s -> s.poly(1, 15.5, 7, 27, 22, 4, 22));
        ALL.put("bank/down", s -> s.poly(1, 4, 9, 27, 9, 15.5, 24));
        ALL.put("bank/in", s -> s.plate(4, 4, 27, 27, 2, 5).box(14, 7, 17, 16, Sketch.GREEN).poly(Sketch.GREEN, 8, 15, 23.6, 15, 15.8, 24));
        ALL.put("bank/out", s -> s.plate(4, 4, 27, 27, 2, 5).box(14, 15, 17, 24, Sketch.RED).poly(Sketch.RED, 15.8, 7, 23.6, 16, 8, 16));
    }

    private Icons() {
    }

    static Map<String, BufferedImage[]> draw() {
        Map<String, BufferedImage[]> icons = new LinkedHashMap<>();
        ALL.forEach((name, icon) -> icons.put(name, icon.apply(new Sketch()).layers()));
        return icons;
    }

    // ── shared drawings ──────────────────────────────────────────

    private static Sketch vault(Sketch s) {
        return s.box(8, 23, 11, 25, 4).box(20, 23, 23, 25, 4).plate(6, 6, 25, 23, 1, 3).box(8, 8, 23, 21, 5)
                .box(5, 10, 6, 13, 2).box(5, 17, 6, 20, 2)
                .line(15.5, 9, 15.5, 20.5, 1.8, 2).line(9.8, 14.8, 21.2, 14.8, 1.8, 2)
                .ring(15.5, 14.8, 4.9, 1.9, 1).disc(15.5, 14.8, 1.8, Sketch.GOLD);
    }

    private static Sketch radar(Sketch s, double r) {
        return s.disc(15.5, 15.5, r, 0).arc(15.5, 15.5, r - 1, r - 1, a -> a > 300 && a < 352, 4)
                .ring(15.5, 15.5, r * 0.56, 1.3, 5).ring(15.5, 15.5, r, 2, 2)
                .line(15.5, 15.5, 15.5 + r * 0.75, 15.5 - r * 0.24, 1.7, 1).disc(15.5, 15.5, 1.5, 1)
                .disc(15.5 - r * 0.42, 15.5 - r * 0.38, 1.5, Sketch.GREEN).disc(15.5 + r * 0.3, 15.5 + r * 0.45, 1.5, Sketch.RED);
    }

    private static Sketch compass(Sketch s, double r) {
        return s.ring(15.5, 15.5, r, 2, 3).box(15, 6, 16, 8, 1).box(15, 23, 16, 25, 2).box(6, 15, 8, 16, 2).box(23, 15, 25, 16, 2)
                .poly(5, 9, 22, 12.6, 12.6, 18.4, 18.4).poly(1, 22, 9, 12.6, 12.6, 18.4, 18.4).disc(15.5, 15.5, 1.5, Sketch.RED);
    }

    private static Sketch nodes(Sketch s) {
        return s.line(15.5, 9, 8.5, 21.5, 1.8, 4).line(15.5, 9, 22.5, 21.5, 1.8, 4).line(8.5, 21.5, 22.5, 21.5, 1.8, 4)
                .disc(15.5, 8.8, 3.8, 1).disc(8.8, 21.8, 3.8, 1).disc(22.2, 21.8, 3.8, 1)
                .disc(15.5, 8.8, 1.7, 0).disc(8.8, 21.8, 1.7, 0).disc(22.2, 21.8, 1.7, 0).disc(15.5, 17, 2.5, Sketch.GOLD);
    }

    private static Sketch chip(Sketch s, int from, int to) {
        for (int i = 0; i < 4; i++) {
            int at = from + 1 + i * (to - from - 3) / 3;
            s.box(at, from - 4, at + 1, to + 4, 2).box(from - 4, at, to + 4, at + 1, 2);
        }
        double c = 15.5;
        return s.plate(from, from, to, to, 1, 3).box(from + 2, from + 2, to - 2, to - 2, 0)
                .poly(1, c + 2.5, c - 6, c - 4, c + 1.4, c - 0.3, c + 1.4, c - 2.2, c + 6.4, c + 4.4, c - 1.4, c + 0.8, c - 1.4);
    }

    private static Sketch eye(Sketch s, int tone) {
        return s.part((x, y) -> Math.hypot(x - 15.5, y - 24) <= 17.4 && Math.hypot(x - 15.5, y - 7) <= 17.4, tone + 1).disc(15.5, 15.5, 6.4, 0).ring(15.5, 15.5, 6.4, 2.2, tone).disc(15.5, 15.5, 2.8, 0);
    }

    private static Sketch page(Sketch s) {
        return s.poly(1, 6, 3, 18, 3, 25, 10, 25, 29, 6, 29).poly(4, 17.5, 3, 25, 10.5, 17.5, 10.5)
                .box(9, 8, 14, 9, 4).box(9, 13, 21, 14, 4).box(9, 17, 21, 18, 4).box(9, 21, 19, 22, 4).box(9, 25, 16, 26, 4);
    }

    private static Sketch person(Sketch s, double x, double y, int tone) {
        return s.poly(tone, x - 6.5, y + 16, x - 6, y + 9, x - 3, y + 6, x + 3.6, y + 6, x + 6.6, y + 9, x + 7, y + 16)
                .disc(x, y, 4.6, tone);
    }

    private static Sketch heart(Sketch s, double x, double y, double k) {
        return s.part((px, py) -> {
            double dx = Math.abs(px - x) / k;
            double dy = (py - y) / k;
            return Math.hypot(dx - 6, dy + 4) <= 6.7 || dy > -3 && dy <= 12.6 && dx <= 12.4 - (dy + 1) * 0.92;
        }, Sketch.RED);
    }

    private static Sketch ghost(Sketch s, int tone) {
        return s.part((x, y) -> y <= 14 ? Math.hypot(x - 15.5, y - 14) <= 10.5
                : Math.abs(x - 15.5) <= 10.5 && y <= 26 + 2.2 * Math.cos((x - 15.5) * Math.PI / 3.5), tone).disc(12, 13, 2.1, 0).disc(19, 13, 2.1, 0).box(14, 18, 17, 19, 0);
    }

    private static Sketch clock(Sketch s, double x, double y, double r) {
        return s.disc(x, y, r, 2).disc(x, y, r - 2, 0).line(x, y, x, y - r + 3.4, 1.6, 1).line(x, y, x + r - 4, y, 1.6, 1);
    }

    private static Sketch coin(Sketch s, double x, double y, double r) {
        return s.disc(x, y, r, 0xE0A93A).disc(x, y, r - 1.8, Sketch.GOLD)
                .poly(0x2FB9C4, x, y - r * 0.5, x + r * 0.5, y, x, y + r * 0.55, x - r * 0.5, y);
    }

    private static Sketch gem(Sketch s, double x, double y) {
        return s.poly(Sketch.CYAN, x - 6, y - 9, x + 6.6, y - 9, x + 12.4, y - 2, x + 0.3, y + 12, x - 12, y - 2)
                .poly(0xC8F7F5, x - 5, y - 8, x + 5, y - 8, x + 0.3, y - 2).poly(0x3FB3C4, x - 11, y - 2, x + 11, y - 2, x + 0.3, y + 10)
                .poly(0x8FEFEF, x - 4, y - 2, x + 4, y - 2, x + 0.3, y + 8);
    }

    private static Sketch tray(Sketch s) {
        return s.plate(3, 19, 28, 28, 1, 3).box(6, 17, 25, 22, 0).box(3, 18, 6, 28, 3).box(25, 18, 28, 28, 3)
                .box(7, 25, 9, 26, Sketch.GREEN);
    }

    private static Sketch shield(Sketch s) {
        return s.poly(2, 15.5, 2, 28, 6, 27, 18, 15.5, 30, 4, 18, 3, 6).poly(4, 15.5, 5, 25, 8, 24, 17, 15.5, 26.5, 7, 17, 6, 8);
    }

    private static Sketch palette(Sketch s) {
        return s.disc(14.5, 15.5, 12.2, 2).disc(20.5, 21.5, 3.4, 0).disc(9, 11, 2.6, Sketch.RED).disc(15.5, 8, 2.6, Sketch.GOLD)
                .disc(8.4, 18.4, 2.6, Sketch.GREEN).disc(21.4, 12.4, 2.6, Sketch.BLUE).disc(13.6, 23, 2.4, Sketch.VIOLET);
    }

    private static Sketch virus(Sketch s) {
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i + 0.2;
            double x = 15.5 + Math.cos(a) * 12;
            double y = 15.5 + Math.sin(a) * 12;
            s.line(15.5, 15.5, x, y, 2, 0x2FA866).disc(x, y, 2, Sketch.GREEN);
        }
        return s.disc(15.5, 15.5, 8.4, 0x3CC878).disc(12.4, 13, 2.2, 0x1C6B40).disc(18.8, 17.6, 2.6, 0x1C6B40)
                .disc(17.6, 11.4, 1.4, 0x1C6B40).disc(12.6, 19.4, 1.4, Sketch.RED);
    }
}
