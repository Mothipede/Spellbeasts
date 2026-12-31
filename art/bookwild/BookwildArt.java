package bookwild;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import kit.Ramp;

/**
 * Paints every texture of the Bookwild. Run it with {@code gradlew paint -Part=bookwild.BookwildArt}; it also writes
 * {@code build/art/bookwild_sheet.png}, where all blocks and items can be looked at together.
 */
public final class BookwildArt {
    private static final Path TEXTURES = Path.of("extended/src/main/resources/assets/spellbeasts/textures");

    private static final Ramp PAPER = Ramp.of("#A89D86", "#C6BCA6", "#DCD4C1", "#EAE4D5", "#F4F0E5", "#FBF9F2");
    private static final Ramp WOOD = Ramp.of("#24150F", "#372219", "#4A2E20", "#5B3A28", "#6C4731", "#7E563B");
    private static final Ramp SILVER = Ramp.of("#2A2E47", "#4A5278", "#7680A6", "#A3AECB", "#CBD5E6", "#F1F6FC");
    /** Worn runesilver: as dark as ink, with the bare metal only at the edges. The raised parts are in {@code beasts.RunesilverArmor}. */
    private static final Ramp STEEL = Ramp.of("#0D0E18", "#181A29", "#252940", "#363C58", "#50597C", "#BFCADF");
    private static final Ramp GOLD = Ramp.of("#7A5524", "#B0853A", "#D9B95C", "#F3DE93");
    private static final int INK = Ramp.hex("#14131A");
    private static final int INK_SOFT = Ramp.hex("#3B3844");
    private static final int RUNE = Ramp.hex("#74E6D8");
    private static final int RUNE_DIM = Ramp.hex("#3E9C9C");

    /** Five cover colours, dark to light. The names are the block names. */
    private static final Map<String, Ramp> COVERS = Map.of(
        "crimson", Ramp.of("#2F0C10", "#4E1418", "#6E1D20", "#8A2A29", "#A53B35"),
        "navy", Ramp.of("#0E1428", "#18233F", "#233357", "#30456F", "#425B88"),
        "moss", Ramp.of("#121E12", "#1E311C", "#2C4527", "#3C5933", "#527043"),
        "ochre", Ramp.of("#3B230C", "#5E3A13", "#83531B", "#A56D26", "#C28A3A"),
        "plum", Ramp.of("#1F0F24", "#33193A", "#482651", "#5E3567", "#784A80"));

    private BookwildArt() {
    }

    public static void main(String[] args) throws IOException {
        COVERS.forEach(BookwildArt::book);
        blocks();
        plants();
        moving();
        items();
        armour();
        Sheet.saveAll();
    }

    // ---------- books ----------

    private static void book(String colour, Ramp ramp) {
        cover(new Sheet("block/" + colour + "_book_cover"), ramp);
        for (String part : new String[] {"single", "bottom", "middle", "title", "top"}) {
            Sheet s = new Sheet("block/" + colour + "_book_" + part);
            boolean top = part.equals("top") || part.equals("single");
            boolean bottom = part.equals("bottom") || part.equals("single");
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    s.set(x, y, spineTone(ramp, x, y, s.noise(x / 2, y, 3)));
                }
            }
            if (top) {
                // The spine ends a little below the shelf, with a pale headband showing.
                s.row(0, 1, 14, INK);
                s.row(1, 2, 13, PAPER.step(1));
                band(s, 3, ramp);
            }
            if (bottom) {
                band(s, 12, ramp);
                s.row(15, 1, 14, ramp.step(0));
            }
            if (part.equals("middle")) {
                raisedBand(s, 1, ramp);
                raisedBand(s, 13, ramp);
                ornament(s, 7);
            }
            if (part.equals("bottom")) {
                raisedBand(s, 1, ramp);
                ornament(s, 6);
            }
            if (part.equals("title") || part.equals("single")) {
                label(s, part.equals("single") ? 5 : 3, part.equals("single") ? 6 : 10, ramp);
            }
        }
    }

    /** Round spine: bright left of the middle, dark at both edges so neighbouring books read as separate. */
    private static int spineTone(Ramp ramp, int x, int y, double noise) {
        if (x == 0 || x == 15) {
            return ramp.step(0);
        }
        double round = Math.cos((x - 6.0) / 9.0 * Math.PI / 2 * 1.15);
        return ramp.at(0.12 + 0.68 * Math.max(0, round) + (noise - 0.5) * 0.16);
    }

    private static void band(Sheet s, int y, Ramp ramp) {
        for (int x = 1; x < 15; x++) {
            double round = Math.cos((x - 6.0) / 9.0 * Math.PI / 2 * 1.15);
            s.set(x, y, GOLD.at(0.1 + 0.85 * Math.max(0, round)));
            s.set(x, y + 1, ramp.step(x > 11 || x < 2 ? 0 : 1));
        }
    }

    private static void raisedBand(Sheet s, int y, Ramp ramp) {
        for (int x = 1; x < 15; x++) {
            s.set(x, y, ramp.step(x > 2 && x < 10 ? 4 : 3));
            s.set(x, y + 1, ramp.step(x > 11 ? 0 : 1));
        }
    }

    /** A small gilt lozenge. */
    private static void ornament(Sheet s, int y) {
        s.stamp(5, y - 2, Map.of('g', GOLD.step(2), 'h', GOLD.step(3), 'd', GOLD.step(1)), "..hg..", ".h..g.", "g.hg.d", ".g..d.", "..dd..");
    }

    /** A title panel with a line of runes nobody can read. */
    private static void label(Sheet s, int y, int height, Ramp ramp) {
        s.rect(3, y, 9, height, ramp.step(0));
        s.frame(3, y, 9, height, GOLD.step(1));
        s.row(y, 3, 9, GOLD.step(2));
        String[] runes = height > 6
            ? new String[] {"g.g.gg", "gg..g.", ".g.ggg", "......", "gg.g.g", ".gg.g."}
            : new String[] {"g.g.gg", "gg.gg."};
        s.stamp(5, y + 2, Map.of('g', GOLD.step(2)), runes);
    }

    private static void cover(Sheet s, Ramp ramp) {
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                // Smooth leather with a few worn specks. More contrast looks like camouflage, because this tiles over whole fallen books.
                boolean worn = s.smooth(x, y, 8, 1) + (s.noise(x, y, 2) - 0.5) * 0.5 > 0.78;
                s.set(x, y, worn ? mix(ramp.step(2), ramp.step(3), 0.55) : s.noise(x, y, 3) > 0.94 ? mix(ramp.step(2), ramp.step(1), 0.4) : ramp.step(2));
            }
        }
    }

    /** A colour between two others; 0 gives the first. */
    private static int mix(int a, int b, double share) {
        int mixed = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            mixed = mixed << 8 | (int) Math.round((a >> shift & 0xFF) * (1 - share) + (b >> shift & 0xFF) * share);
        }
        return mixed;
    }

    // ---------- full blocks ----------

    private static void blocks() {
        planks(new Sheet("block/shelf_planks"));

        // The top edge of the pages, as seen from above between two covers.
        Sheet pages = new Sheet("block/book_pages");
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean cover = x == 0 || x == 15 || y == 0;
                pages.set(x, y, cover ? INK_SOFT : PAPER.at(0.35 + 0.35 * pages.noise(x, 0, 5) + 0.08 * pages.noise(x, y, 6) + (y == 1 ? -0.2 : 0)));
            }
        }

        Sheet side = new Sheet("block/page_block_side");
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                // Sheets lie in packs of three or four with a soft shadow under each pack.
                boolean gap = y % 4 == 3;
                side.set(x, y, gap ? PAPER.at(0.36 + 0.14 * side.noise(x / 4, y, 1)) : PAPER.at(0.72 + 0.16 * side.noise(x / 5, y, 2) - (y % 4) * 0.05));
            }
        }
        Sheet blank = new Sheet("block/page_block_top");
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                // Almost nothing: the Blank Page has to look blank, but not like a hole in the world.
                blank.set(x, y, blank.smooth(x, y, 8, 1) + blank.noise(x, y, 2) * 0.25 > 0.78 ? Ramp.hex("#F1EDE2") : PAPER.step(4));
            }
        }

        Sheet pressed = new Sheet("block/pressed_paper");
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int wave = (int) Math.round(Math.sin(x * Math.PI / 8) * 1.2);
                double layer = pressed.noise(0, Math.floorMod(y + wave, 16) / 2, 3);
                pressed.set(x, y, PAPER.at(0.12 + 0.36 * layer + 0.12 * pressed.noise(x, y, 4)));
            }
        }
        pressed.stamp(2, 3, Map.of('i', INK_SOFT, 'l', PAPER.step(3)), "ii.i", "....", "..........ll", "..........i", "", "", "...i.ii");

        soil(new Sheet("block/paper_soil"));
        Sheet turfTop = new Sheet("block/paper_turf_top");
        crumpled(turfTop);
        Sheet turfSide = new Sheet("block/paper_turf_side");
        soil(turfSide);
        int[] hang = {4, 4, 3, 3, 5, 5, 4, 3, 3, 4, 6, 5, 4, 3, 4, 5};
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < hang[x]; y++) {
                turfSide.set(x, y, y == hang[x] - 1 ? PAPER.step(2) : turfTop.get(x, y));
            }
            turfSide.set(x, hang[x], PAPER.step(0));
        }

        Sheet bark = new Sheet("block/paper_log_side");
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                // The loose edge of the sheet winds round the trunk.
                int edge = Math.floorMod(x - y / 2 - 3, 16);
                double t = edge == 0 ? 0.2 : edge == 1 ? 0.95 : 0.62 + 0.16 * bark.noise(x / 2, y / 6, 4) - (edge > 12 ? 0.12 : 0);
                bark.set(x, y, PAPER.at(t));
            }
        }
        // Faded lines of writing.
        for (int y = 2; y < 16; y += 4) {
            for (int x = 0; x < 16; x++) {
                int edge = Math.floorMod(x - y / 2 - 3, 16);
                if (edge > 3 && edge < 13 && bark.noise(x, y, 9) > 0.35) {
                    bark.set(x, y, PAPER.step(1));
                }
            }
        }
        Sheet rings = new Sheet("block/paper_log_top");
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = x - 7.5, dy = y - 7.5;
                double radius = Math.max(Math.abs(dx), Math.abs(dy)) * 0.55 + Math.hypot(dx, dy) * 0.45;
                // A rolled sheet, so a spiral and not rings.
                double turn = (radius + Math.atan2(dy, dx) / Math.PI) % 2;
                rings.set(x, y, radius < 1.2 ? INK_SOFT : PAPER.at(turn < 0.75 ? 0.3 : 0.85));
            }
        }

        Sheet leaves = new Sheet("block/page_leaves");
        leaves(leaves);

        Sheet ore = new Sheet("block/runesilver_ore");
        planks(ore);
        Map<Character, Integer> metal = Map.of('d', SILVER.step(0), 'm', SILVER.step(2), 'l', SILVER.step(4), 'w', SILVER.step(5), 'r', RUNE, 'k', WOOD.step(0));
        ore.stamp(0, 0, metal,
            "................",
            ".....kk.........",
            "....kmlk....kk..",
            "...kmwlrk..klmk.",
            "...kdmrmk..kmdk.",
            "....kdmk....kk..",
            ".....kk.........",
            "................",
            ".kk.......kkk...",
            "klmk.....kmwlk..",
            "kmrlk...kmlrlk..",
            ".kdmk...kdrmk...",
            "..kk.....kdk....",
            "..........k.....",
            ".....klk........",
            "......k.........");

        Sheet block = new Sheet("block/runesilver_block");
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                block.set(x, y, SILVER.at(0.72 - (x + y) * 0.012 + (block.noise(x / 3, y, 5) - 0.5) * 0.1));
            }
        }
        block.frame(0, 0, 16, 16, SILVER.step(1));
        block.row(0, 0, 16, SILVER.step(5));
        block.frame(2, 2, 12, 12, SILVER.step(2));
        block.stamp(5, 4, Map.of('r', RUNE, 'd', RUNE_DIM), "..rr..", ".r..r.", "r.rr.r", "..rd..", "r.dd.d", ".d..d.", "..dd..", "..d...");
    }

    private static void planks(Sheet s) {
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int board = y / 8;
                int inBoard = y % 8;
                // Long streaks of grain, shifted between the two boards.
                double grain = s.noise((x + board * 5) / 5, y, 7) * 0.5 + s.noise((x + board * 3) / 3, y, 8) * 0.3;
                double t = 0.3 + grain * 0.5 + (inBoard == 0 ? 0.16 : inBoard == 7 ? -1 : 0);
                s.set(x, y, WOOD.at(t));
            }
        }
        // No joints between board ends: once per block they'd make it look like brick. A few knots instead.
        s.set(6, 2, WOOD.step(1));
        s.set(2, 5, WOOD.step(1));
        s.set(10, 10, WOOD.step(1));
        s.set(14, 13, WOOD.step(1));
    }

    /** Damp shreds of paper, with a few letters still on them. */
    private static void soil(Sheet s) {
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                s.set(x, y, PAPER.at(0.1 + 0.42 * s.smooth(x, y, 3, 11) + 0.1 * s.noise(x, y, 12)));
            }
        }
        for (int i = 0; i < 14; i++) {
            int x = (int) (s.noise(i, 0, 13) * 16);
            int y = (int) (s.noise(i, 1, 13) * 16);
            boolean flat = s.noise(i, 2, 13) > 0.4;
            for (int k = 0; k < 3; k++) {
                s.set(x + (flat ? k : 0), y + (flat ? 0 : k), i % 5 == 0 ? INK_SOFT : PAPER.step(k == 0 ? 4 : 3));
            }
        }
    }

    /** White sheets lying over each other: large pale facets, with a thin shadow along each edge. */
    private static void crumpled(Sheet s) {
        double[][] sheets = {{2, 3}, {9, 1}, {14, 6}, {5, 9}, {11, 11}, {1, 14}};
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double best = 99, second = 99;
                int owner = 0;
                for (int i = 0; i < sheets.length; i++) {
                    double dx = Math.abs(x - sheets[i][0]), dy = Math.abs(y - sheets[i][1]);
                    // Measured round the edge, so the texture tiles.
                    double d = Math.min(dx, 16 - dx) * 1.1 + Math.min(dy, 16 - dy);
                    if (d < best) {
                        second = best;
                        best = d;
                        owner = i;
                    } else {
                        second = Math.min(second, d);
                    }
                }
                boolean crease = second - best < 0.9;
                s.set(x, y, crease ? PAPER.step(3) : owner % 3 == 0 ? PAPER.step(5) : PAPER.step(4));
            }
        }
        // A few strokes of lost writing.
        s.stamp(6, 4, Map.of('i', PAPER.step(2)), "ii.iii", "", "i.ii");
    }

    /** Loose pages with writing on them, and holes between them. */
    private static void leaves(Sheet s) {
        int[][] pages = {{0, 0, 7, 5}, {8, 1, 7, 6}, {3, 5, 6, 6}, {10, 8, 6, 5}, {0, 11, 7, 5}, {8, 13, 6, 4}};
        for (int i = 0; i < pages.length; i++) {
            int[] p = pages[i];
            for (int y = 0; y < p[3]; y++) {
                for (int x = 0; x < p[2]; x++) {
                    boolean corner = (x == 0 || x == p[2] - 1) && (y == 0 || y == p[3] - 1);
                    if (corner && (i + x + y) % 2 == 0) {
                        continue;
                    }
                    int c = y == p[3] - 1 ? PAPER.step(1) : x == p[2] - 1 ? PAPER.step(2) : PAPER.step(i % 2 == 0 ? 4 : 5);
                    if (y % 2 == 1 && y < p[3] - 1 && x > 0 && x < p[2] - 2 && s.noise(x, y + i * 7, 4) > 0.25) {
                        c = PAPER.step(1);
                    }
                    s.set(p[0] + x, p[1] + y, c);
                }
            }
        }
    }

    // ---------- plants ----------

    private static void plants() {
        Map<Character, Integer> paper = Map.of('a', PAPER.step(0), 'b', PAPER.step(1), 'c', PAPER.step(2), 'd', PAPER.step(3), 'e', PAPER.step(4), 'f', PAPER.step(5), 'i', INK_SOFT);
        new Sheet("block/page_grass").stamp(0, 0, paper,
            "................", "................", "................",
            "...e............",
            "..ef.......fe...",
            "..e........de...",
            "..de...ee...e...",
            "...e..efd..de...",
            "...d..e....e..f.",
            "e..de.d...de.fe.",
            "fe..d.de..d..e..",
            ".de.c..d.dc.de..",
            "..d.cd.c.c..d...",
            "..cd.c.cbc.dc...",
            "...cbbcbbbcc....",
            "....bab.aab.....");
        new Sheet("block/paper_sapling").stamp(0, 0, paper,
            "................",
            "......ee........",
            ".....efff.......",
            ".eee.eiied......",
            "eiifeeefed.eee..",
            "efffe.edd.eiife.",
            ".eed...d..effed.",
            "...dee.c.eeed...",
            "....eife.d......",
            ".....eedcc......",
            ".......cb.......",
            ".......cb.......",
            ".......db.......",
            ".......cb.......",
            "......ccba......",
            ".....cb.ab......");
        // A flower of sealing wax on a paper stalk.
        Map<Character, Integer> wax = Map.of('0', Ramp.hex("#5E1015"), '1', Ramp.hex("#8E1C1F"), '2', Ramp.hex("#BC2F2C"), '3', Ramp.hex("#E2604F"), 'c', PAPER.step(2), 'b', PAPER.step(1), 'e', PAPER.step(4));
        new Sheet("block/wax_bloom").stamp(0, 0, wax,
            "................", "................", "................",
            "......122.......",
            "....1223321.....",
            "....2321122.....",
            "...12312.212....",
            "...1221.1221....",
            "....2212221.....",
            "....0122210.....",
            "......0c0.......",
            "..ee...c........",
            "...eec.cb.ee....",
            ".....bccbee.....",
            ".......cb.......",
            ".......cb.......");
        Map<Character, Integer> cap = Map.of('k', INK, 's', Ramp.hex("#262433"), 'l', Ramp.hex("#45415E"), 'v', Ramp.hex("#A98BFF"), 'w', Ramp.hex("#DCCBFF"), 'p', PAPER.step(1), 'q', PAPER.step(2));
        new Sheet("block/inkcap").stamp(0, 0, cap,
            "................", "................", "................", "................",
            "......lls.......",
            ".....lsvsk......",
            "....lwsssvk.....",
            "....lsssssk.....",
            "...lsvsswssk....",
            "...sskpqksvk....",
            "...v.kpqk.k.ll..",
            "...v..pq..vlsvk.",
            "......pq...sskk.",
            "......pq...vpq..",
            "......pq....pq..",
            ".....ppqq...pq..");
        Map<Character, Integer> feather = new HashMap<>(paper);
        feather.put('k', INK);
        new Sheet("block/quill_reed_bottom").stamp(0, 0, feather,
            ".......cb..d....",
            "......dcb.dc....",
            ".d....dcbdc.....",
            ".dd...dcbd......",
            "..cd...cb.......",
            "..ccd..cb....d..",
            "...ccd.cb...dd..",
            "....cc.cb..dc...",
            ".....c.cb.dc....",
            ".......cb.cc....",
            ".......cbbc.....",
            ".......cb.......",
            ".......cb.......",
            ".......bb.......",
            "......kbak......",
            ".....kkkkk......");
        new Sheet("block/quill_reed_top").stamp(0, 0, feather,
            "................",
            "..........ee....",
            ".........efe....",
            "........effe....",
            ".......eefce....",
            "......efece.....",
            "......eecee.....",
            ".....eefcee.....",
            ".....efece......",
            "....eeecee......",
            "....deecee......",
            ".....ddcd.......",
            "....ddecdd......",
            ".....d.cb.......",
            ".......cb.......",
            ".......cb.......");
    }

    // ---------- ink and the doorway ----------

    private static void moving() {
        int frames = 24;
        Sheet still = new Sheet("block/ink_still", 16, 16 * frames);
        for (int f = 0; f < frames; f++) {
            double time = f * 2 * Math.PI / frames;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    double u = x * Math.PI / 8, v = y * Math.PI / 8;
                    // Slow oily swirls that repeat in space and time.
                    double wave = Math.sin(u + Math.sin(v + time) * 1.3) + Math.sin(v * 2 - time + Math.cos(u + time));
                    still.set(x, y + f * 16, inkTone(wave));
                }
            }
        }
        still.animate("{\"animation\":{\"frametime\":3,\"interpolate\":true}}");

        Sheet flow = new Sheet("block/ink_flow", 32, 32 * 16);
        for (int f = 0; f < 16; f++) {
            for (int y = 0; y < 32; y++) {
                for (int x = 0; x < 32; x++) {
                    double u = x * Math.PI / 8, v = (y - f * 2) * Math.PI / 16;
                    flow.set(x, y + f * 32, inkTone(Math.sin(u + Math.sin(v * 2) * 0.8) + Math.sin(v * 4 + Math.sin(u))));
                }
            }
        }
        flow.animate("{\"animation\":{\"frametime\":2}}");

        int pageFrames = 16;
        Sheet lower = new Sheet("block/doorway_lower", 16, 16 * pageFrames);
        Sheet upper = new Sheet("block/doorway_upper", 16, 16 * pageFrames);
        for (int f = 0; f < pageFrames; f++) {
            double time = f * 2 * Math.PI / pageFrames;
            for (int y = 0; y < 32; y++) {
                for (int x = 0; x < 16; x++) {
                    // One sheet two blocks tall that ripples as if someone breathed on it.
                    double ripple = Math.sin(y * 0.45 + time + Math.sin(x * 0.4) * 0.8);
                    boolean margin = x < 2 || x > 13 || y < 3 || y > 28;
                    int line = (y + (int) Math.round(ripple * 0.6)) % 3;
                    boolean writing = !margin && line == 0 && lower.noise(x + y * 3, y / 3, 6) > 0.28;
                    int colour = writing ? Ramp.hex("#7C7396") : PAPER.at(0.72 + ripple * 0.17);
                    // Light bleeds in along the edges.
                    if (x == 0 || x == 15 || y == 0) {
                        colour = Ramp.hex("#FFF6D8");
                    }
                    int alpha = margin ? 0xF0 : writing ? 0xF4 : 0xDC;
                    (y < 16 ? upper : lower).set(x, y % 16 + f * 16, colour & 0xFFFFFF | alpha << 24);
                }
            }
        }
        for (Sheet s : new Sheet[] {lower, upper}) {
            s.animate("{\"animation\":{\"frametime\":3,\"interpolate\":true}}");
        }

        for (int i = 0; i < 4; i++) {
            Sheet scrap = new Sheet("particle/page_scrap_" + i, 8, 8);
            String[][] shapes = {
                {"", ".eff", ".efff", "..efe", "..de"}, {"", "..ee", ".effe", "effd", ".dd"},
                {"", "", ".eeee", "..dddd"}, {"", "...f", "..fe", "..fe", ".fe", ".d"}};
            scrap.stamp(1, 1, Map.of('d', PAPER.step(2), 'e', PAPER.step(4), 'f', PAPER.step(5)), shapes[i]);
        }
    }

    /** Only faint glints, or a whole lake shows the grid of its blocks. */
    private static int inkTone(double wave) {
        return Ramp.hex(wave > 1.45 ? "#25213A" : wave > 1.0 ? "#1B1826" : wave > 0 ? "#16141D" : "#121018");
    }

    // ---------- items ----------

    private static void items() {
        Map<Character, Integer> m = new HashMap<>(Map.of('0', SILVER.step(0), '1', SILVER.step(1), '2', SILVER.step(2), '3', SILVER.step(3),
            '4', SILVER.step(4), '5', SILVER.step(5), 'r', RUNE, 'n', WOOD.step(1), 'o', WOOD.step(3), 'p', WOOD.step(5)));
        m.put('g', GOLD.step(2));
        item("raw_runesilver", m,
            "", "", "",
            "......000.......",
            "....003430......",
            "...03453r20.....",
            "..0345322100....",
            "..034r3211340...",
            "..0233211234r0..",
            "...012r10232100.",
            "..0321110121r10.",
            "..02321001r2110.",
            "...012100011100.",
            "....0000..000...");
        item("runesilver_ingot", m,
            "", "", "", "",
            "........0000....",
            "......0034550...",
            "....003455430...",
            "..0034554r3210..",
            ".034554r332110..",
            ".02334332211110.",
            ".0122r222111100.",
            "..01122211100...",
            "...011110000....",
            "....0000........");
        item("runesilver_sword", m,
            ".............000",
            "............0450",
            "...........04530",
            "..........04530.",
            ".........04r30..",
            "........04530...",
            ".......04530....",
            "......04r30.....",
            ".00..04530......",
            ".0300453.0......",
            "..0232r0........",
            "...02320........",
            "..0po0230.......",
            ".0po0.000.......",
            "0go0............",
            "000.............");
        item("runesilver_pickaxe", m,
            "................",
            "....000000......",
            "...0455443000...",
            "....0001r33po0..",
            ".......0002op30.",
            ".........0op0320",
            "........0op00430",
            ".......0op0.0r30",
            "......0op0..0430",
            ".....0op0...0420",
            "....0op0....0310",
            "...0op0......00.",
            "..0op0..........",
            ".0op0...........",
            "0oo0............",
            ".00.............");
        item("runesilver_axe", m,
            "................",
            ".......000......",
            "......0454000...",
            ".....0454r3po0..",
            "....045433op30..",
            "....0r434op3430.",
            "....04330op0r320",
            ".....000op00320.",
            ".......op0..00..",
            "......0op0......",
            ".....0op0.......",
            "....0op0........",
            "...0op0.........",
            "..0op0..........",
            ".0oo0...........",
            "..00............");
        item("runesilver_shovel", m,
            "................",
            "...........000..",
            "..........04540.",
            ".........045r430",
            "........0454r320",
            "........0344320.",
            ".........03p20..",
            ".........0op0...",
            "........0op0....",
            ".......0op0.....",
            "......0op0......",
            ".....0op0.......",
            "....0op0........",
            "..00op0.........",
            ".0poo0..........",
            ".0000...........");
        item("runesilver_hoe", m,
            "................",
            ".......0000.....",
            "......0455400...",
            ".......00r3po0..",
            ".........02op0..",
            ".........0op30..",
            "........0op0420.",
            ".......0op0.0r0.",
            "......0op0...00.",
            ".....0op0.......",
            "....0op0........",
            "...0op0.........",
            "..0op0..........",
            ".0op0...........",
            "0oo0............",
            ".00.............");
        item("runesilver_spear", m,
            "............0000",
            "..........004540",
            ".........0455r30",
            ".........045r320",
            "..........03320.",
            ".........0po00..",
            "........0po0....",
            ".......0po0.....",
            "......0po0......",
            ".....0po0.......",
            "....0po0........",
            "...0po0.........",
            "..0po0..........",
            ".0po0...........",
            "0go0............",
            ".00.............");
        spearInHand(m);
        Map<Character, Integer> worn = new HashMap<>(Map.of('0', STEEL.step(0), '1', STEEL.step(1), '2', STEEL.step(2), '3', STEEL.step(3), '4', STEEL.step(4),
            '5', STEEL.step(5), 'r', RUNE, 'w', Ramp.hex("#E8FFFB")));
        item("runesilver_helmet", worn,
            "",
            ".5............5.",
            ".55..........55.",
            "0550...55...0550",
            "0454.005500.4540",
            ".04400455400440.",
            "..004444444400..",
            "...0555555550...",
            "...0333333330...",
            "...0rw0000wr0...",
            "...0011001100...",
            "...0530440350...",
            "....03044030....",
            "....02033020....",
            ".....002200.....",
            "......0000......");
        item("runesilver_chestplate", worn,
            "",
            ".5............5.",
            "050..........050",
            "0550000..0000550",
            "0444440550444440",
            "0rr3334444333rr0",
            ".00333r44r33300.",
            "...033r44r330...",
            "...0343rr3430...",
            "...0533003350...",
            "...0252rr2520...",
            "...0225225220...",
            "...0152222510...",
            "....01522510....",
            ".....011110.....",
            "......0000......");
        item("runesilver_leggings", worn,
            "",
            "...0000000000...",
            "...0455555430...",
            "...0r44rr43r0...",
            "...0454334320...",
            "...0453003420...",
            "...0430..0420...",
            "...0430..0420...",
            "...0r30..0r20...",
            "...0430..0320...",
            "...0430..0320...",
            "...0320..0320...",
            "...0210..0210...",
            "...0000..0000...");
        item("runesilver_boots", worn,
            "", "", "", "",
            "..00000..00000..",
            "..04530..04530..",
            "..04r20..04r20..",
            "..04320..04320..",
            "..04320..04320..",
            "0004320..0432000",
            "0454320..0343430",
            "0343210..0123320",
            "0000000..0000000");
        Map<Character, Integer> bucket = new HashMap<>(Map.of('0', Ramp.hex("#2B2B31"), '1', Ramp.hex("#54545E"), '2', Ramp.hex("#85858F"), '3', Ramp.hex("#B9B9C2"), '4', Ramp.hex("#E3E3E8"), 'k', INK, 'v', Ramp.hex("#34304C")));
        item("ink_bucket", bucket,
            "", "",
            ".....000000.....",
            "...00kkvvkk00...",
            "..04kkvkkkkk30..",
            "..0400kkkk0030..",
            "..043200002210..",
            "..042333322210..",
            "...0432222110...",
            "...0423222110...",
            "...0432222110...",
            "....04322210....",
            "....04322110....",
            ".....000000.....");
        Map<Character, Integer> paper = Map.of('a', PAPER.step(0), 'b', PAPER.step(1), 'c', PAPER.step(2), 'e', PAPER.step(4), 'f', PAPER.step(5), 'i', INK_SOFT, 'o', WOOD.step(3), 'n', WOOD.step(1));
        item("page_glider", paper,
            "", "",
            ".............aa.",
            "..........aaefa.",
            ".......aaeffeba.",
            "....aaeffiecba..",
            ".aaeffiiefbca...",
            "aeffieefecbca...",
            ".aaaeffebccba...",
            "....aaebcccba...",
            "......abccba....",
            "......nacbba....",
            ".....no.aba.....",
            "....no...a......",
            "...no...........",
            "...n............");
        Sheet open = new Sheet("item/page_glider_open", 16, 16);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                // Pointed at the front, straight at the back, folded along the middle.
                int half = x < 8 ? 7 - x : x - 8;
                if (half > y * 0.75 + 1) {
                    continue;
                }
                boolean edge = half + 1 > y * 0.75 + 1 || y == 15;
                boolean writing = y % 3 == 1 && half > 1 && open.noise(x, y, 2) > 0.3;
                open.set(x, y, edge ? PAPER.step(1) : half == 0 ? PAPER.step(2) : writing ? PAPER.step(1) : PAPER.step(x < 8 ? 5 : 4));
            }
        }
    }

    /** The spear at the size it is held: a 32-pixel picture, as the held spear model expects. */
    private static void spearInHand(Map<Character, Integer> pens) {
        Sheet s = new Sheet("item/runesilver_spear_in_hand", 32, 32);
        for (int i = 2; i < 25; i++) {
            s.set(i, 31 - i, pens.get('p'));
            s.set(i + 1, 31 - i, pens.get('o'));
            s.set(i, 32 - i, pens.get('n'));
        }
        s.stamp(22, 1, pens,
            "......000",
            "....00450",
            "...045530",
            "..0455r30",
            "..045r320",
            ".0353320.",
            ".0gr320..",
            "..0g00...",
            "...0.....");
    }

    private static void item(String name, Map<Character, Integer> pens, String... rows) {
        new Sheet("item/" + name).stamp(0, 0, pens, rows);
    }

    // ---------- worn armour ----------

    private static void armour() {
        Map<Character, Integer> pens = Map.of('0', STEEL.step(0), '1', STEEL.step(1), '3', STEEL.step(3), '4', STEEL.step(4), 's', SILVER.step(2), '5', STEEL.step(5), 'r', RUNE, 'd', RUNE_DIM);
        Sheet outer = new Sheet("entity/equipment/humanoid/runesilver", 64, 32);
        plate(outer, 0, 0, 8, 8, 8);
        plate(outer, 16, 16, 8, 12, 4);
        plate(outer, 40, 16, 4, 12, 4);
        plate(outer, 0, 16, 4, 12, 4);
        // Behind the mask it is black, so that only the eyes show.
        outer.rect(8, 11, 8, 5, STEEL.step(0));
        // Ribs that run round from the spine, below the breastplate.
        outer.stamp(20, 27, pens, "ss0000ss", "00000000", "ss0000ss", "00000000");
        outer.stamp(32, 21, pens, "5..00..5", ".5.00.5.", "..s00s..", "r..00..r", "d..00..d", "..s00s..", ".s.00.s.", "s..00..s", "..s00s..", ".s.00.s.");
        // The hands stay free and boots start below the knee, so the pieces don't hide each other.
        outer.rect(40, 30, 16, 2, 0);
        outer.rect(48, 16, 4, 4, 0);
        outer.rect(40, 26, 16, 1, STEEL.step(5));
        outer.rect(0, 16, 16, 9, 0);
        outer.rect(0, 25, 16, 1, STEEL.step(5));

        Sheet legs = new Sheet("entity/equipment/humanoid_leggings/runesilver", 64, 32);
        plate(legs, 16, 16, 8, 12, 4);
        plate(legs, 0, 16, 4, 12, 4);
        legs.rect(16, 16, 24, 10, 0);
        legs.rect(8, 16, 4, 4, 0);
        legs.rect(0, 29, 16, 3, 0);
        legs.stamp(4, 22, pens, "0000", "ssss", "0000", "ssss", "0000");

        // Baby mobs wear the same metal on their own, smaller layout.
        Sheet baby = new Sheet("entity/equipment/humanoid_baby/runesilver", 64, 64);
        plate(baby, 0, 0, 9, 8, 8);
        baby.rect(9, 12, 7, 4, 0);
        baby.stamp(12, 9, Map.of('r', RUNE), "r", "r");
        plate(baby, 0, 17, 6, 5, 3);
        plate(baby, 30, 17, 2, 5, 3);
        plate(baby, 30, 25, 2, 5, 3);
        plate(baby, 18, 17, 3, 4, 3);
        plate(baby, 18, 24, 3, 4, 3);
        plate(baby, 0, 25, 3, 1, 3);
        plate(baby, 0, 29, 3, 1, 3);
        plate(baby, 0, 36, 6, 2, 3);
    }

    /** Fills the unfolded faces of one box with plate: lit from above, with a rim and a seam. */
    private static void plate(Sheet s, int u, int v, int w, int h, int d) {
        for (int x = d; x < d + 2 * w; x++) {
            for (int y = 0; y < d; y++) {
                s.set(u + x, v + y, STEEL.at(x < d + w ? 0.78 : 0.25));
            }
        }
        int[] starts = {0, d, d + w, 2 * d + w};
        int[] widths = {d, w, d, w};
        for (int face = 0; face < 4; face++) {
            for (int x = 0; x < widths[face]; x++) {
                for (int y = 0; y < h; y++) {
                    double t = 0.74 - 0.38 * y / h - (face % 2 == 0 ? 0.1 : 0) + (s.noise(x / 2, y / 2, face) - 0.5) * 0.12;
                    if (y == 0) {
                        t = 1;
                    } else if (y == h - 1 || widths[face] > 3 && (x == 0 || x == widths[face] - 1)) {
                        t -= 0.22;
                    } else if (h > 6 && y == h / 2) {
                        t -= 0.16;
                    }
                    s.set(u + starts[face] + x, v + d + y, STEEL.at(t));
                }
            }
        }
    }

    // ---------- canvas ----------

    /** One picture. Coordinates wrap round, so anything drawn over an edge still tiles. */
    private static final class Sheet {
        private static final Map<String, Sheet> ALL = new java.util.TreeMap<>();
        private final int width, height;
        private final int[] pixels;
        private String animation;

        Sheet(String name) {
            this(name, 16, 16);
        }

        Sheet(String name, int width, int height) {
            this.width = width;
            this.height = height;
            pixels = new int[width * height];
            ALL.put(name, this);
        }

        void set(int x, int y, int colour) {
            pixels[Math.floorMod(y, height) * width + Math.floorMod(x, width)] = colour;
        }

        int get(int x, int y) {
            return pixels[y * width + x];
        }

        void row(int y, int x, int length, int colour) {
            rect(x, y, length, 1, colour);
        }

        void rect(int x, int y, int w, int h, int colour) {
            for (int i = 0; i < w * h; i++) {
                set(x + i % w, y + i / w, colour);
            }
        }

        void frame(int x, int y, int w, int h, int colour) {
            row(y, x, w, colour);
            row(y + h - 1, x, w, colour);
            rect(x, y, 1, h, colour);
            rect(x + w - 1, y, 1, h, colour);
        }

        /** Draws rows of letters. A letter without a pen leaves the pixel alone. */
        void stamp(int x, int y, Map<Character, Integer> pens, String... rows) {
            for (int j = 0; j < rows.length; j++) {
                for (int i = 0; i < rows[j].length(); i++) {
                    Integer colour = pens.get(rows[j].charAt(i));
                    if (colour != null) {
                        set(x + i, y + j, colour);
                    }
                }
            }
        }

        /** The same random number from 0 to 1 every time for the same place, so repainting changes nothing. */
        double noise(int x, int y, int seed) {
            int h = x * 374761393 + y * 668265263 + seed * 1274126177;
            h = (h ^ h >>> 13) * 1274126177;
            return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
        }

        /** Soft blotches about {@code size} pixels wide that wrap round the edges. */
        double smooth(int x, int y, int size, int seed) {
            int cells = Math.max(1, 16 / size);
            double fx = (double) x / size, fy = (double) y / size;
            int x0 = (int) fx, y0 = (int) fy;
            double tx = fx - x0, ty = fy - y0;
            double top = noise(x0 % cells, y0 % cells, seed) * (1 - tx) + noise((x0 + 1) % cells, y0 % cells, seed) * tx;
            double low = noise(x0 % cells, (y0 + 1) % cells, seed) * (1 - tx) + noise((x0 + 1) % cells, (y0 + 1) % cells, seed) * tx;
            return top * (1 - ty) + low * ty;
        }

        /** Marks this as an animated texture with the given settings. */
        void animate(String settings) {
            animation = settings;
        }

        static void saveAll() throws IOException {
            BufferedImage all = new BufferedImage(1240, 1120, BufferedImage.TYPE_INT_ARGB);
            var g = all.createGraphics();
            g.setColor(new java.awt.Color(0x6E7F72));
            g.fillRect(0, 0, all.getWidth(), all.getHeight());
            int at = 0;
            for (var entry : ALL.entrySet()) {
                Sheet s = entry.getValue();
                BufferedImage image = new BufferedImage(s.width, s.height, BufferedImage.TYPE_INT_ARGB);
                image.setRGB(0, 0, s.width, s.height, s.pixels, 0, s.width);
                Path file = TEXTURES.resolve(entry.getKey() + ".png");
                Files.createDirectories(file.getParent());
                ImageIO.write(image, "png", file.toFile());
                if (s.animation != null) {
                    Files.writeString(Path.of(file + ".mcmeta"), s.animation);
                }
                // The overview shows the first frame of animations, each picture 128 pixels wide.
                int shown = s.animation != null ? s.width : s.height;
                int x = 6 + at % 9 * 136, y = 6 + at / 9 * 136;
                g.drawImage(image, x, y, x + 128, y + 128 * shown / s.width, 0, 0, s.width, shown, null);
                at++;
            }
            g.dispose();
            Files.createDirectories(Path.of("build/art"));
            ImageIO.write(all, "png", Path.of("build/art/bookwild_sheet.png").toFile());
        }
    }
}