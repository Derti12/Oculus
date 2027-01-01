import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Amélie Rocher from the communications department of Spark Industries: the body of an ordinary player with slim arms and
 * the same joints, and on it a badge and a talking box on her left shoulder.
 *
 * <p>Her skin is the pattern for every human drawn from now on: muted earthy colors whose shadows turn to violet and lights
 * to yellow, three to five shades of a cloth, folds as uneven stripes across a limb, hair in broad strands, small
 * eyes low in a face without a nose and a mouth, and an upper layer with a torn lower edge, so that clothes are thick.
 *
 * <p>Every string is a row of pixels, every letter a color of {@link #COLORS}, a dot is a hole.
 */
final class Amelie {

    private static final String SKIN = "amelie";
    private static final String GEAR = "amelie_gear";
    private static final String LONG = "amelie_hair";

    private static final String TILT = ", \"rotation\": { \"origin\": [8, 18, 5.75], \"x\": 15, \"y\": 0, \"z\": 0 }";

    private static final Map<Character, Integer> COLORS = Map.ofEntries(
            // face and arms from light to dark, a cheek, a lash, the white of an eye, the end of a lash, the eye: nothing else of her is green
            e('1', 0xEBD5C2), e('2', 0xDFC2AC), e('3', 0xC7A08D), e('4', 0xA87E70), e('5', 0xD9AE9E),
            e('8', 0x2E1A15), e('9', 0xE8E5E0), e('0', 0x80523F), e('7', 0x4F7058),
            // hair from dark to light: a warm chestnut whose shadows turn to red
            e('a', 0x472822), e('b', 0x5F382D), e('c', 0x774A3A), e('d', 0x8C5E4B), e('e', 0xA0725B), e('f', 0xB3886D),
            // the thin golden frame of her glasses, only below the eyes
            e('F', 0xC08A4E),
            // shirt
            e('s', 0x9A8173), e('r', 0xC2AC8E), e('q', 0xDACAA9), e('p', 0xEBDFC3),
            // waistcoat
            e('g', 0x35161F), e('h', 0x481C28), e('i', 0x5D2532), e('j', 0x70303B), e('k', 0x834046),
            // trousers
            e('l', 0x1D2131), e('m', 0x272D42), e('n', 0x333B54), e('o', 0x424B65),
            // leather
            e('t', 0x35221C), e('u', 0x4D3226), e('v', 0x684633), e('w', 0x825B40),
            // copper and steel
            e('C', 0xC07E49), e('D', 0x8C5434), e('E', 0xE0A868), e('M', 0xC3C4BE), e('N', 0x8D9193));

    // ── the skin, in the order of the sides of a box: her right, front, her left, back ──

    /** The lower layer of the hair: all of it, darker, with the parting, and her ears. */
    private static final String[][] HEAD = {
            {"cddcdcdd", "ccdccdcd", "bcdcbcdc", "bccab3bc", "abcb24ab", "bcbb23ba", "abcab4ba", "aabaaaba"},
            {"ddcdaddc", "dccbbcdd", "cc4334cc", "b332433b", "b082380b", "39713793", "51222215", "32222223"},
            {"ddcdcddc", "dcdccdcc", "cdcbcdcb", "cb3baccb", "ba42bcba", "ab32bbcb", "ab4bacba", "abaaabaa"},
            {"dcddcdcd", "cdcdcddc", "cdccbdcc", "bcdcbccb", "bccbabcb", "abcbabca", "abbaabba", "aabaabaa"}};
    private static final String[] HEAD_TOP = {"deedeefd", "eebeeeee", "eebcbbed", "dccbeede", "eeecbcee", "efedbbce", "eeecbeee", "dceebeed"};
    /** The upper one: a fringe that falls to both sides of the parting, waves that stand off below the temples and leave the
     * ears free, and the ends of them. Her glasses are in this layer, too. Above it is open, so that the two layers are seen one over the other. */
    private static final String[][] HAIR = {
            {"........", ".d....de", "ded..dee", "eedd..ed", "fede..ee", "deed.FFF", "cdedc.dd", "bcddc.cd"},
            {"........", "dee..eed", "eeed.dfe", "fe....ee", "d......d", "F..FF..F", "dFF..FFd", "c......c"},
            {"........", "ed....d.", "eed..ded", "de..ddee", "ee..edef", "FFF.deed", "dd.cdedc", "dc.cddcb"},
            {"........", "..d...d.", ".ded.dde", "deeddeed", "efedceef", "deecdeed", "cdedcded", "bcdcbdcb"}};
    /** What falls from the head over the clothes, in two layers as well: down the back, and a lock on each side of her chest. */
    private static final String[] BACK = {"bcbccbcb", "cdcbcdcb", "cdccbddc", "bdcdbcdc", "bcddcbdc", "acdcdbcb", ".bdcccb.", ".bcbccb.", "..cb.ba.", "..b..b.."};
    private static final String[] BACK_OVER = {"cdedcded", "deedceed", "dfed.eed", "ceec.ded", ".eed.dec", ".ded..d.", ".de...d.", "..d....."};
    private static final String[] LOCK = {"cd", "dc", "cd", "bd", "cb", "b."};
    private static final String[] LOCK_OVER = {"ed", "ee", "fe", ".e", "de", ".."};

    /*
     * Shirt and trousers are shaded as in the picture the user has chosen for that: patches that run down the cloth and
     * hang together, each only one tone away from its neighbours. Light lies on the shoulders, the outer front and the
     * thighs; under the arms, between the legs and right above a hem it is darkest.
     */
    private static final String[][] SHIRT = {
            {"qqqp", "rqqp", "rrqq", "rrqq", "srrq", "srrq", "ssrr", "ssrr", "sssr", "ssss", "tuut", "lmml"},
            {"pp3223pp", "qpp43ppq", "qqpnnppq", "rqpmnqpq", "rqqnmqqr", "rqqppqqr", "srqpqqrr", "srqqqqrs", "srrqqrrs", "ssrrrrss", "tuuCEuut", "lmnllnml"},
            {"pqqq", "pqqr", "qqrr", "qqrr", "qrrs", "qrrs", "rrss", "rrss", "rsss", "ssss", "tuut", "lmml"},
            {"qqppppqq", "qpppqppq", "qqppqpqq", "rqpqqpqr", "rqqqqpqr", "rrqqrqqr", "srqqrqrr", "srrqrrrs", "ssrrrrss", "ssssssss", "tuvuuvut", "lmnmmnml"}};
    private static final String[] SHOULDERS = {"qqppppqq", "qpprrppq", "qpp33ppq", "pp3223pp"};
    private static final String[] HIPS = {"lmmllmml", "lmlllmml", "mmllllmm", "lmllllml"};
    private static final String[][] WAISTCOAT = {
            {"kj.j", "j..j", "i..i", "ji.j", "ijji", "iijj", "hiii", "jjih", "iijj", "hiii", "hhih", "h.gh"},
            {"kj....jk", "jji..ijj", "jkj..jkj", "ijjhhjji", "ijjhijji", "iijhijii", "hhiCiihh", "jiihijij", "ijiCiiji", "iihhiiih", "hiih.iih", "gh....hg"},
            {"j.jk", "j..j", "i..i", "j.ij", "ijji", "jjii", "iiih", "hijj", "jjii", "iiih", "hihh", "hg.h"},
            {"jkjjjjkj", "ijkjjkji", "jjiiCCjj", "ijiCCiji", "jiCCCDij", "ijiCDiji", "hiCDiiih", "iiDiijji", "ijjiijii", "uuvuuvuu", "hiihhiih", "h.gh.hg."}};
    private static final String[] YOKE = {"kjjjjjjk", "jj....jj", "kj....jk", "kj....jk"};

    /** Sleeves are rolled up to the elbow, the hem is in the upper layer. Slim arms: 4, 3, 4, 3 pixels. */
    private static final String[][] RIGHT_ARM = {
            {"qqpp", "rqqp", "rrqp", "srrr", "ssrr", "3223", "3213", "2223", "3222", "3212", "4322", "4332"},
            {"pqq", "ppq", "qpq", "rrs", "rrs", "323", "221", "212", "321", "221", "322", "433"},
            {"qrrr", "rrsr", "rssr", "ssss", "ssss", "4334", "3323", "3233", "4332", "3233", "4333", "4434"},
            {"rqq", "rrq", "srq", "ssr", "sss", "433", "322", "323", "232", "323", "333", "443"}};
    private static final String[][] LEFT_ARM = {
            {"rrrq", "rsrr", "rssr", "ssss", "ssss", "4334", "3233", "3323", "2334", "3323", "3334", "4344"},
            {"qqp", "qpp", "qpq", "srr", "srr", "323", "122", "212", "123", "122", "223", "334"},
            {"ppqq", "pqqr", "pqrr", "rrrs", "rrss", "3223", "3123", "3222", "2223", "2123", "2234", "2334"},
            {"qqr", "qrr", "qrs", "rss", "sss", "334", "223", "323", "232", "323", "333", "344"}};
    private static final String[] SHOULDER = {"qqr", "ppq", "ppq", "qpp"};
    private static final String[] PALM = {"343", "434", "343", "444"};
    private static final String[][] RIGHT_SLEEVE = {
            {"....", "....", "....", "....", "qppp", "rqqr", "....", "....", "....", "....", "....", "...."},
            {"...", "...", "...", "...", "ppq", "qqr", "...", "...", "...", "...", "...", "..."},
            {"....", "....", "....", "....", "qqrq", "rrsr", "....", "....", "....", "....", "....", "...."},
            {"...", "...", "...", "...", "qqp", "rrq", "...", "...", "...", "...", "...", "..."}};
    /** With the strap of the box and a watch. */
    private static final String[][] LEFT_SLEEVE = {
            {"....", "mnnm", "....", "....", "qrqq", "rsrr", "....", "....", "....", "tuvt", "....", "...."},
            {"...", "nEn", "...", "...", "qpp", "rqq", "...", "...", "...", "vuv", "...", "..."},
            {"....", "nmnn", "....", "....", "pppq", "rqqr", "....", "....", ".MM.", "uMpv", ".NM.", "...."},
            {"...", "mnm", "...", "...", "pqq", "qrr", "...", "...", "...", "uvt", "...", "..."}};

    private static final String[][] RIGHT_LEG = {
            {"mmmm", "mmnn", "lmnn", "lmnm", "lmmm", "llml", "llll", "llll", "uvvu", "vvwv", "uvvu", "tuut"},
            {"mnml", "nnml", "nonl", "noom", "mnom", "lmnl", "llml", "llll", "uvwv", "vwvu", "uvvv", "tuut"},
            {"llll", "lmll", "lmml", "mmll", "lmll", "llll", "llll", "llll", "tuvu", "uvuu", "uuvt", "ttut"},
            {"lmmm", "lmnm", "lnnm", "mnnm", "lnmm", "llmm", "llll", "llll", "uvuu", "uvvu", "vuuv", "tutt"}};
    private static final String[][] LEFT_LEG = {
            {"llll", "llml", "lmml", "llmm", "llml", "llll", "llll", "llll", "uvut", "uuvu", "tvuu", "tutt"},
            {"lmnm", "lmnn", "mnon", "lnon", "lnom", "lmnl", "lmll", "llll", "vwvu", "uvwv", "vvvu", "tuut"},
            {"mnmm", "nnmm", "nmml", "mnml", "mmml", "lmll", "llll", "llll", "uvvu", "vwvv", "uvvu", "tuut"},
            {"mmml", "mnml", "mnnl", "mnmm", "mmnl", "mmll", "llll", "llll", "uuvu", "uvvu", "vuuv", "ttut"}};
    private static final String[] THIGH = {"mmnm", "mnnm", "mnnm", "mmmm"};
    private static final String[] SOLE = {"tttt", "tutt", "tttt", "ttut"};
    /** Where the trousers bulge over the boots, and the edge of the boots. */
    private static final String[][] RIGHT_FOLDS = {
            {"....", "....", "....", "....", "....", "....", "mnnn", "lmnm", "wv.w", "vwvv", "....", "uvvu"},
            {"....", "....", "....", "....", "....", "....", "nnom", "mnml", "wvwv", ".wv.", "....", "vwvu"},
            {"....", "....", "....", "....", "....", "....", "mmll", "lmll", "v.uv", "uvu.", "....", "uuvu"},
            {"....", "....", "....", "....", "....", "....", "lmnm", "lmml", "vwv.", "v.vu", "....", "uvuu"}};
    private static final String[][] LEFT_FOLDS = {
            {"....", "....", "....", "....", "....", "....", "llmm", "llml", "vu.v", ".uvu", "....", "uvuu"},
            {"....", "....", "....", "....", "....", "....", "mnon", "lmnm", "vwvw", ".vw.", "....", "uvwv"},
            {"....", "....", "....", "....", "....", "....", "nnnm", "mnml", "w.vw", "vvwv", "....", "uvvu"},
            {"....", "....", "....", "....", "....", "....", "mnml", "lmml", ".vwv", "uv.v", "....", "uuvu"}};

    private Amelie() {
    }

    private static Map.Entry<Character, Integer> e(char letter, int color) {
        return Map.entry(letter, color);
    }

    static void write() throws IOException {
        PackGenerator.image("assets/oculus/textures/item/npc/" + SKIN + ".png", skin());
        PackGenerator.image("assets/oculus/textures/item/npc/" + LONG + ".png", hair());
        PackGenerator.image("assets/oculus/textures/item/npc/" + GEAR + ".png", gear());
        save("head", Npc.box(4, 8, 4, 8, 8, 8, 0, 0, 0), Npc.box(4, 8, 4, 8, 8, 8, 32, 0, 0.5), List.of());
        faces();
        save("body", Npc.box(4, 8, 6, 8, 12, 4, 16, 16, 0), Npc.box(4, 8, 6, 8, 12, 4, 16, 32, 0.25), torso());
        arm("right", 7, 40, 16, 40, 32, List.of(), "right_arm");
        arm("left", 6, 32, 48, 48, 48, box(false), "left_arm");
        save("left_arm_live", Npc.limb(6, 4, 3, 6, 32, 48, 0, 0), Npc.limb(6, 4, 3, 6, 48, 48, 0, 0.27), box(true));
        marks();
        leg("right", 0, 16, 0, 32, 0.22);
        leg("left", 16, 48, 0, 48, 0.21);
    }

    /** How she looks while she talks and when she blinks, see Mimic.java: the same face with a few other dots, her glasses are over it. */
    private static void faces() throws IOException {
        BufferedImage skin = skin();
        for (String eyes : new String[] {"look", "blink", "brow", "wry", "wide", "smile", "cross", "left", "right"}) {
            for (String mouth : new String[] {"shut", "small", "half", "wide", "open"}) {
                if (eyes.equals("look") && mouth.equals("shut")) {
                    continue; // that is the head itself
                }
                BufferedImage face = Npc.face(skin);
                eyes(face, eyes);
                Npc.mouth(face, mouth, 0xFF5E332E, 0xFF8E524C);
                String picture = "face/amelie_" + eyes + "_" + mouth;
                PackGenerator.image("assets/oculus/textures/item/npc/" + picture + ".png", face);
                write("face_" + eyes + "_" + mouth, "\"face\": \"oculus:item/npc/" + picture + "\", ",
                        Npc.faced(Npc.box(4, 8, 4, 8, 8, 8, 0, 0, 0)) + ",\n" + Npc.box(4, 8, 4, 8, 8, 8, 32, 0, 0.5));
            }
        }
    }

    /** Her lashes are her brows as well, as on most skins; above them there is one row of skin below the fringe. Left and right are her own. */
    private static void eyes(BufferedImage face, String eyes) {
        int dark = 0xFF2E1A15;
        int lash = 0xFF80523F;
        int shut = 0xFF4A2F28;
        int green = 0xFF4F7058;
        int white = 0xFFE8E5E0;
        int lid = 0xFFD3B09A;
        switch (eyes) {
            case "blink" -> {
                Npc.dots(face, lid, 1, 4, 2, 4, 5, 4, 6, 4);
                Npc.dots(face, shut, 1, 5, 2, 5, 5, 5, 6, 5);
            }
            case "brow" -> {
                Npc.dots(face, lid, 1, 4, 2, 4, 5, 4, 6, 4);
                Npc.dots(face, dark, 2, 3, 5, 3);
            }
            case "wry" -> { // only one of them
                Npc.dots(face, lid, 5, 4, 6, 4);
                Npc.dots(face, dark, 5, 3);
            }
            case "wide" -> {
                Npc.dots(face, white, 1, 4, 6, 4);
                Npc.dots(face, green, 2, 4, 5, 4);
                Npc.dots(face, dark, 2, 3, 5, 3);
            }
            case "smile" -> {
                Npc.dots(face, lid, 1, 4, 2, 4, 5, 4, 6, 4); // shut, with the brows up: that is no blink
                Npc.dots(face, shut, 1, 5, 2, 5, 5, 5, 6, 5);
                Npc.dots(face, dark, 2, 3, 5, 3);
            }
            case "cross" -> { // only their inner ends come down; if they met, they would be one brow
                Npc.dots(face, lid, 1, 4, 6, 4);
                Npc.dots(face, lash, 1, 3, 6, 3);
                Npc.dots(face, 0xFFC9B8AC, 1, 5, 6, 5); // and the eyes are narrow
            }
            case "left" -> {
                Npc.dots(face, white, 1, 5, 5, 5);
                Npc.dots(face, green, 2, 5, 6, 5);
            }
            case "right" -> {
                Npc.dots(face, green, 1, 5, 5, 5);
                Npc.dots(face, white, 2, 5, 6, 5);
            }
            default -> { }
        }
    }

    private static void arm(String side, double x, int u, int v, int u2, int v2, List<String> more, String name) throws IOException {
        save(name, Npc.limb(x, 4, 3, 6, u, v, 0, 0), Npc.limb(x, 4, 3, 6, u2, v2, 0, 0.27), more);
        save(side + "_forearm", Npc.limb(x, 2, 3, 8, u, v, 4, 0), open(Npc.limb(x, 2, 3, 8, u2, v2, 4, 0.27), u2, v2 + 4 + 6), List.of());
    }

    /** The upper layer of a lower half without its upper side: that would stand out of the cloth like a plate. @param v a row without pixels */
    private static Npc.Cube open(Npc.Cube half, int u, int v) {
        int[][] faces = half.faces().clone();
        faces[4] = new int[] {u + 4, v, u + 4 + half.w(), v + 1};
        return new Npc.Cube(half.x(), half.y(), half.z(), half.w(), half.h(), half.d(), half.grow(), faces);
    }

    private static void leg(String side, int u, int v, int u2, int v2, double grow) throws IOException {
        save(side + "_leg", Npc.limb(6, 2, 4, 6, u, v, 0, 0), Npc.limb(6, 2, 4, 6, u2, v2, 0, grow), List.of());
        save(side + "_shin", Npc.limb(6, 2, 4, 8, u, v, 4, 0), open(Npc.limb(6, 2, 4, 8, u2, v2, 4, grow), u2, v2 + 4 + 4), List.of());
    }

    // ── what flies out of the box ────────────────────────────────

    /** Two notes and two signals, as simple as the notes of the game: 10x10, thick, one color and its shadow. */
    private static void marks() throws IOException {
        mark("note", 0xE8B545, 0xB07A28, "..........", "....00....", "....000...", "....0000..", "....00.0..", "....00....", ".00000....", "000000....", "000001....", ".1111.....");
        mark("notes", 0xE88BA2, 0xB04F70, "..........", "..0000000.", "..0000000.", "..00...00.", "..00...00.", "..00...00.", "0000.0000.", "0000.0000.", "1111.1111.", "..........");
        mark("signal", 0x62D2BC, 0x2F8F8C, "..........", ".00000000.", "0011111100", "01......10", "...0000...", "..001100..", "..1....1..", "....00....", "....11....", "..........");
        mark("pulse", 0xE8402E, 0xA01A1A, "..........", "...00.....", "...00.....", "..0000....", "..0.00..0.", "000.00.000", "111..0001.", ".....000..", ".....11...", "..........");
    }

    /** @param rows 0 is the color, 1 the shadow */
    private static void mark(String name, int color, int shadow, String... rows) throws IOException {
        int size = rows.length;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (rows[y].charAt(x) != '.') {
                    image.setRGB(x, y, 0xFF000000 | (rows[y].charAt(x) == '0' ? color : shadow));
                }
            }
        }
        PackGenerator.image("assets/oculus/textures/item/npc/mark_" + name + ".png", image);
        PackGenerator.write("assets/oculus/models/item/npc/amelie/" + name + ".json", """
                {
                  "textures": { "mark": "oculus:item/npc/mark_%s", "particle": "oculus:item/npc/mark_%s" },
                  "elements": [
                    { "from": [0, 0, 8], "to": [16, 16, 8], "light_emission": 15, "shade": false, "faces": {
                      "north": { "uv": [0, 0, 16, 16], "texture": "#mark" },
                      "south": { "uv": [0, 0, 16, 16], "texture": "#mark" } } }
                  ]
                }
                """.formatted(name, name));
        PackGenerator.write("assets/oculus/items/npc/amelie/" + name + ".json", """
                {
                  "model": { "type": "minecraft:model", "model": "oculus:item/npc/amelie/%s" }
                }
                """.formatted(name));
    }

    // ── what is more than a skin ─────────────────────────────────

    /** What lies on her chest and her back: the badge, the spark and the long hair. */
    private static List<String> torso() {
        List<String> all = chest();
        // Down the back; it begins under the hair of the head, which is wider.
        strand(all, 4.1, 10.3, 10.2, 11.9, 20.3, 10.75, 0, 0, 8, 10, false, "");
        strand(all, 3.85, 12.5, 10.7, 12.15, 20.5, 11.2, 8, 0, 8, 8, false, "");
        // The locks lie on the chest. The one on her left is the same in a mirror.
        for (boolean left : new boolean[] {false, true}) {
            double x = left ? 3.5 : 10.5;
            strand(all, x, 18, 5.2, x + 2, 20.1, 5.7, 16, 0, 2, 2, left, "");
            strand(all, x - 0.1, 18, 4.85, x + 2.1, 20.3, 5.2, 18, 0, 2, 2, left, "");
            strand(all, x, 13.7, 5.2, x + 2, 18, 5.72, 16, 2, 2, 4, left, TILT);
            strand(all, x - 0.1, 14.9, 4.85, x + 2.1, 18, 5.2, 18, 2, 2, 3, left, TILT);
        }
        return all;
    }

    /** A flat piece of long hair; its edges have the color of the pixels beside them. @param u,v,w,h on the picture of the long hair */
    private static void strand(List<String> to, double x0, double y0, double z0, double x1, double y1, double z1, int u, int v, int w, int h,
                               boolean mirrored, String turn) {
        int first = mirrored ? u + w : u;
        int step = mirrored ? -1 : 1;
        to.add(String.format(Locale.ROOT, """
                    { "from": [%s, %s, %s], "to": [%s, %s, %s]%s, "faces": {
                      "north": %s,
                      "south": %s,
                      "east": %s,
                      "west": %s,
                      "up": %s
                    } }""", x0, y0, z0, x1, y1, z1, turn, uv("hair", first, v, step * w, h, 32), uv("hair", first + step * w, v, -step * w, h, 32),
                uv("hair", first, v, step, h, 32), uv("hair", first + step * (w - 1), v, step, h, 32), uv("hair", first, v, step * w, 1, 32)));
    }

    /** A little forward at its lower edge; the same rows of the skin as below it, so nothing breaks off. */
    private static List<String> chest() {
        List<String> all = new ArrayList<>();
        front(all, 4.05, 14, 6, 11.95, 18, 8, 20, 22, 32, TILT);
        front(all, 3.8, 13.85, 5.75, 12.2, 18, 7.8, 20, 38, 48, TILT);
        // The badge with her name on her right, the spark of the company on her left.
        gear(all, 8.35, 14.9, 5.5, 10.35, 16.4, 5.8, new double[] {16, 0, 6, 4}, new double[] {16, 0, 1, 1}, TILT, 0);
        gear(all, 5.65, 15, 5.55, 7.35, 16.7, 5.8, new double[] {16, 5, 4, 4}, new double[] {16, 5, 1, 1}, TILT, 0);
        return all;
    }

    /** Part of the front of the body as a box of its own. @param u,v where it is on the skin @param under row of the shadow below it */
    private static void front(List<String> to, double x0, double y0, double z0, double x1, double y1, double z1, int u, int v, int under, String tilt) {
        to.add(String.format(Locale.ROOT, """
                    { "from": [%s, %s, %s], "to": [%s, %s, %s]%s, "faces": {
                      "north": %s,
                      "east": %s,
                      "west": %s,
                      "down": %s
                    } }""", x0, y0, z0, x1, y1, z1, tilt, uv("skin", u, v, 8, 4, 64), uv("skin", u, v, 1, 4, 64), uv("skin", u + 7, v, 1, 4, 64),
                uv("skin", u, under - 4, 8, 1, 64)));
    }

    /**
     * The box that talks when it wants to: on the outer side of the left shoulder, so that her head can turn.
     *
     * @param live it does
     */
    private static List<String> box(boolean live) {
        List<String> all = new ArrayList<>();
        double[] side = {live ? 6 : 0, 0, 5, 6};
        double[] front = {live ? 6 : 0, 7, 3, 6};
        double[] top = {0, 14, 3, 5};
        // west is the outer side; seen from there the front of it is on the right.
        all.add(String.format(Locale.ROOT, """
                    { "from": [2.7, 4.4, 5.5], "to": [5.7, 10.4, 10.5], "faces": {
                      "west": %s,
                      "east": %s,
                      "north": %s,
                      "south": %s,
                      "up": %s,
                      "down": %s
                    } }""", uv(side), uv(new double[] {12, 7, 1, 1}), uv(front), uv(new double[] {3, 14, 3, 6}), uv(top), uv(new double[] {0, 20, 3, 5})));
        // Lamps: power, and a second one that is only alight while something comes in.
        gear(all, 2.45, 5.55, 5.9, 2.7, 6.25, 6.6, new double[] {live ? 20 : 18, 10, 1, 1}, null, "", live ? 15 : 10);
        gear(all, 2.45, 5.55, 7.1, 2.7, 6.25, 7.8, new double[] {live ? 21 : 19, 10, 1, 1}, null, "", live ? 15 : 0);
        gear(all, 3.8, 5.5, 5.25, 4.6, 6.3, 5.5, new double[] {live ? 20 : 18, 10, 1, 1}, null, "", live ? 15 : 10);
        // The knob she turns, and the antenna.
        gear(all, 2.2, 5.4, 9, 2.7, 6.4, 10, new double[] {16, 10, 1, 1}, null, "", 0);
        String lean = ", \"rotation\": { \"origin\": [4.2, 10.4, 9.6], \"x\": -7, \"y\": 0, \"z\": -5 }";
        gear(all, 3.7, 10.4, 9.1, 4.7, 11.3, 10.1, new double[] {16, 10, 1, 1}, null, lean, 0);
        gear(all, 3.95, 11.3, 9.35, 4.45, 16.5, 9.85, new double[] {23, 0, 1, 5}, new double[] {23, 0, 1, 1}, lean, 0);
        gear(all, 3.75, 16.5, 9.15, 4.65, 17.4, 10.05, new double[] {live ? 20 : 17, 10, 1, 1}, null, lean, live ? 15 : 0);
        return all;
    }

    /** @param face u, v, width and height of its sides @param end of its upper and lower side; {@code null}: the same */
    private static void gear(List<String> to, double x0, double y0, double z0, double x1, double y1, double z1, double[] face, double[] end, String turn, int light) {
        StringBuilder json = new StringBuilder(String.format(Locale.ROOT, "    { \"from\": [%.2f, %.2f, %.2f], \"to\": [%.2f, %.2f, %.2f]%s%s, \"faces\": {",
                x0, y0, z0, x1, y1, z1, turn, light > 0 ? ", \"light_emission\": " + light : ""));
        for (String side : new String[] {"north", "south", "east", "west", "up", "down"}) {
            boolean cap = end != null && !side.equals("north") && (side.equals("up") || side.equals("down") || face[2] > 1);
            json.append(side.equals("north") ? "" : ",").append(" \"").append(side).append("\": ").append(uv(cap ? end : face));
        }
        to.add(json.append(" } }").toString());
    }

    private static String uv(double[] f) {
        return uv("gear", f[0], f[1], f[2], f[3], 32);
    }

    private static String uv(String texture, double u, double v, double w, double h, int size) {
        double k = 16.0 / size;
        return String.format(Locale.ROOT, "{ \"uv\": [%s, %s, %s, %s], \"texture\": \"#%s\" }", u * k, v * k, (u + w) * k, (v + h) * k, texture);
    }

    // ── pictures ─────────────────────────────────────────────────

    private static BufferedImage skin() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        part(image, 0, 0, 8, HEAD, HEAD_TOP, HEAD_TOP);
        rows(image, 16, 0, new String[] {"aabaabaa", "abaabaab", "b433334b", "a433334a", "44333344", "43333334", "43333334", "44333344"});
        part(image, 32, 0, 8, HAIR, null, null);
        part(image, 16, 16, 4, SHIRT, SHOULDERS, HIPS);
        part(image, 16, 32, 4, WAISTCOAT, YOKE, null);
        part(image, 40, 16, 4, RIGHT_ARM, SHOULDER, PALM);
        part(image, 40, 32, 4, RIGHT_SLEEVE, null, null);
        part(image, 32, 48, 4, LEFT_ARM, SHOULDER, PALM);
        part(image, 48, 48, 4, LEFT_SLEEVE, null, null);
        part(image, 0, 16, 4, RIGHT_LEG, THIGH, SOLE);
        part(image, 0, 32, 4, RIGHT_FOLDS, null, SOLE);
        part(image, 16, 48, 4, LEFT_LEG, THIGH, SOLE);
        part(image, 0, 48, 4, LEFT_FOLDS, null, SOLE);
        return image;
    }

    /** What is longer than the head: 32x32. */
    private static BufferedImage hair() {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        rows(image, 0, 0, BACK);
        rows(image, 8, 0, BACK_OVER);
        rows(image, 16, 0, LOCK);
        rows(image, 18, 0, LOCK_OVER);
        return image;
    }

    /** One box as it is unfolded on a skin. @param deep how high its upper side is there */
    private static void part(BufferedImage image, int u, int v, int deep, String[][] sides, String[] top, String[] bottom) {
        int at = u;
        for (String[] side : sides) {
            rows(image, at, v + deep, side);
            at += side[0].length();
        }
        int wide = sides[1][0].length();
        if (top != null) {
            rows(image, u + deep, v, top);
        }
        if (bottom != null) {
            rows(image, u + deep + wide, v, bottom);
        }
    }

    private static void rows(BufferedImage image, int u, int v, String[] rows) {
        for (int y = 0; y < rows.length; y++) {
            if (rows[y].length() != rows[0].length()) {
                throw new IllegalStateException("uneven row " + y + ": " + String.join("/", rows));
            }
            for (int x = 0; x < rows[y].length(); x++) {
                char letter = rows[y].charAt(x);
                if (letter != '.') {
                    image.setRGB(u + x, v + y, 0xFF000000 | COLORS.get(letter));
                }
            }
        }
    }

    /** The box, the badge and the sign of the company: 32x32. */
    private static BufferedImage gear() {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        rows(image, 0, 0, new String[] {"CqppC", "qlolp", "qolop", "rlolq", "rqqqq", "DrrrD"});
        rows(image, 6, 0, new String[] {"CqppC", "qoEop", "qEoEp", "roEoq", "rqqqq", "DrrrD"});
        rows(image, 0, 7, new String[] {"CpC", "qlp", "qop", "rlq", "rqq", "DrD"});
        rows(image, 6, 7, new String[] {"CpC", "qop", "qEp", "roq", "rqq", "DrD"});
        rows(image, 12, 7, new String[] {"m"});
        rows(image, 0, 14, new String[] {"CpC", "pqp", "qmq", "qmq", "CqC"}); // with a handle
        rows(image, 3, 14, new String[] {"CqC", "rqq", "rmr", "rmr", "srr", "DrD"});
        rows(image, 0, 20, new String[] {"DrD", "rsr", "rsr", "rsr", "DrD"});
        rows(image, 16, 0, new String[] {"iiiiii", "MMMMMM", "MmNmmM", "NNNNNN"});
        rows(image, 16, 5, new String[] {".EEC", "EEC.", ".CEE", "CE.."});
        rows(image, 23, 0, new String[] {"M", "N", "M", "N", "D"});
        rows(image, 16, 10, new String[] {"CD"});
        int[] lamps = {0x7FC08A, 0x4A2A2A, 0xFF6A4A, 0xFFC25A}; // works, dark; something comes in
        for (int i = 0; i < lamps.length; i++) {
            image.setRGB(18 + i, 10, 0xFF000000 | lamps[i]);
        }
        return image;
    }

    private static void save(String name, Npc.Cube inner, Npc.Cube outer, List<String> more) throws IOException {
        StringBuilder elements = new StringBuilder(inner + ",\n" + outer);
        more.forEach(each -> elements.append(",\n").append(each));
        write(name, "", elements.toString());
    }

    /** @param face another texture, or nothing */
    private static void write(String name, String face, String elements) throws IOException {
        PackGenerator.write("assets/oculus/models/item/npc/amelie/" + name + ".json", """
                {
                  "texture_size": [64, 64],
                  "textures": { %s"skin": "oculus:item/npc/%s", "gear": "oculus:item/npc/%s", "hair": "oculus:item/npc/%s", "particle": "oculus:item/npc/%s" },
                  "elements": [
                %s
                  ]
                }
                """.formatted(face, SKIN, GEAR, LONG, SKIN, elements));
        PackGenerator.write("assets/oculus/items/npc/amelie/" + name + ".json", """
                {
                  "model": { "type": "minecraft:model", "model": "oculus:item/npc/amelie/%s" }
                }
                """.formatted(name));
    }
}
