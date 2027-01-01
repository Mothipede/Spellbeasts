package kit;

import beasts.Founder;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * What hangs round a spell boss and tells what it is before the fight, one picture of 256 x 256 pixels for each, drawn pixel by
 * pixel like the marks. On top four pictures of 48 x 48 for the floor where it strikes, and beside them the flecks round it, 8 x 8
 * each, with four pictures in a row for its way up: eight kinds for the usual one, and one for the super rare one below. Under them four of 32 x 96 that stand on that floor. The
 * halo of a super rare one is part of its model, see {@link Halo}.
 */
public final class Auras {
    static final int SIZE = 256, FLOOR = 48, PILLAR_WIDTH = 32, PILLAR = 96, FLECK = 8, KINDS = 8;
    /** Black, golds and white, as on every super rare one. */
    private static final int BLACK = Ramp.hex("#16121A"), DEEP = Ramp.hex("#8A5208"), AMBER = Ramp.hex("#B87410"), HONEY = Ramp.hex("#D9921A"), GOLD = Ramp.hex("#F0AE2C"), PALE = Ramp.hex("#FFE28A"), WHITE = Ramp.hex("#FFFDF2");

    /** One kind of fleck: four pictures of a few rows, in the colours a, b and c. */
    private record Fleck(String[][] pictures, String a, String b, String c) { }

    /**
     * @param jagged whether a bolt stands on the floor, or a blade of light
     * @param flecks the usual ones, at most {@link #KINDS}
     */
    private record Style(String name, boolean jagged, List<Fleck> flecks) {
        private Style(String name, boolean jagged, String[][] fleck, String a, String b, String c) { this(name, jagged, List.of(new Fleck(fleck, a, b, c))); }
    }

    private static List<Style> styles() {
        List<Fleck> red = new ArrayList<>(), own = new ArrayList<>();
        for (int i = 0; i < KINDS; i++) red.add(new Fleck(rune(i), "#A81E18", "#EE4431", "#FF8A62"));
        String[][] star = {{"..c..", "..c..", "ccccc", "..c..", "..c.."}, {".b.", "bcb", ".b."}, {".b.", "bcb", ".b."}, {"b"}};
        // Its runes come out of such stars.
        for (int i = 0; i < Founder.LANDS.length; i++) {
            String[][] rune = rune(Founder.RUNES[i]);
            own.add(new Fleck(new String[][] {star[1], rune[1], rune[2], rune[3]}, Founder.LANDS[i], Founder.LANDS[i], "#FFE28A"));
        }
        for (int i = own.size(); i < KINDS; i++) own.add(new Fleck(star, "#D9921A", "#F0AE2C", "#FFFDF2"));
        return List.of(
            new Style("nine_blades", false, new String[][] {{"ab.", "bcb", ".ba"}, {".b", "ca"}, {"bc"}, {"a"}}, "#6E3A22", "#B8693A", "#FFB45A"),
            new Style("stormheron", true, new String[][] {{"..b", ".bc", "cc.", ".cb", "b.."}, {"b.", "cc", ".b"}, {".c", "b."}, {"c"}}, "#2E6A9A", "#6FC7F2", "#F2FCFF"),
            new Style("thousandshard", false, new String[][] {{".c.", "cbc", "bba", ".a."}, {"c.", "bb", ".a"}, {"c", "b"}, {"b"}}, "#4A2FA8", "#A77BFF", "#F3E9FF"),
            new Style("cinder", false, new String[][] {{".b.", "bcb", "aba", ".a."}, {"b.", "cb", ".a"}, {"c", "a"}, {"a"}}, "#8E1408", "#FF7A1C", "#FFE08A"),
            new Style("quiet_one", false, new String[][] {{"b..b", "cbbc", ".aa.", "b..b"}, {"b.b", ".a."}, {"c.", ".b"}, {"b"}}, "#423958", "#A294B8", "#F6EEDC"),
            new Style("mother_shell", false, new String[][] {{".bb", "bcb", "ab."}, {"bb", "ab"}, {".b", "a."}, {"a"}}, "#4C5A31", "#839353", "#FFC58A"),
            new Style("shapeshifter", false, red), new Style("founder", false, own));
    }

    /** One of the old runes as it rises: bright at first, then in its colour, and in the end it crumbles. */
    public static String[][] rune(int number) {
        BufferedImage img;
        try {
            img = ImageIO.read(Mods.asset("textures/particle/portal_rune_" + number + ".png").toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String[][] pictures = new String[4][FLECK];
        for (int i = 0; i < 4; i++) for (int y = 0; y < FLECK; y++) {
            StringBuilder row = new StringBuilder();
            for (int x = 0; x < FLECK; x++) row.append(img.getRGB(x, y) >>> 24 == 0 || i == 3 && Pattern.hash(x, y, number) < 0.45 ? '.' : "cbba".charAt(i));
            pictures[i][y] = row.toString();
        }
        return pictures;
    }

    static void all() {
        for (Style style : styles()) Main.save(paint(style), Mods.asset("textures/entity/aura/" + style.name + ".png"));
    }

    private static BufferedImage paint(Style s) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 4; i++) {
            for (int x = 0; x < FLOOR; x++) for (int y = 0; y < FLOOR; y++) set(img, i * FLOOR + x, y, floor(i, x + 0.5 - FLOOR / 2.0, y + 0.5 - FLOOR / 2.0));
            for (int x = 0; x < PILLAR_WIDTH; x++) for (int y = 0; y < PILLAR; y++) set(img, i * PILLAR_WIDTH + x, FLOOR + y, pillar(s, i, x, PILLAR - 1 - y));
            for (int kind = 0; kind < KINDS; kind++) {
                Fleck f = s.flecks.get(kind % s.flecks.size());
                fleck(img, f.pictures[i], 4 * FLOOR + (kind % 2 * 4 + i) * FLECK, kind / 2 * FLECK, Ramp.hex(f.a), Ramp.hex(f.b), Ramp.hex(f.c));
            }
        }
        // Deep gold that shrinks, and is almost white before it is gone. No black: that is hard on the eyes when there are many.
        int below = KINDS / 2 * FLECK;
        fleck(img, new String[] {"..a..", "..b..", "abbba", "..b..", "..a.."}, 4 * FLOOR, below, AMBER, HONEY, HONEY);
        fleck(img, new String[] {".b.", "bcb", ".b."}, 4 * FLOOR + FLECK, below, HONEY, GOLD, GOLD);
        fleck(img, new String[] {".b.", "bcb", ".b."}, 4 * FLOOR + 2 * FLECK, below, GOLD, PALE, WHITE);
        fleck(img, new String[] {"c"}, 4 * FLOOR + 3 * FLECK, below, PALE, PALE, WHITE);
        return img;
    }

    private static void set(BufferedImage img, int x, int y, int colour) {
        if (colour != 0) img.setRGB(x, y, colour);
    }

    /** In the middle of its tile. */
    private static void fleck(BufferedImage img, String[] rows, int left, int top, int a, int b, int c) {
        for (int y = 0; y < rows.length; y++) for (int x = 0; x < rows[y].length(); x++) {
            char at = rows[y].charAt(x);
            set(img, left + (FLECK - rows[y].length()) / 2 + x, top + (FLECK - rows.length) / 2 + y, at == 'a' ? a : at == 'b' ? b : at == 'c' ? c : 0);
        }
    }

    /** A star that flies apart into a ring, and cracks full of gold that go out from the middle. */
    private static int floor(int frame, double x, double y) {
        double far = Math.hypot(x, y), angle = Math.atan2(y, x) / (2 * Math.PI) + 1, crack = crack(x, y);
        boolean isCrack = crack < 0.75, isEdge = crack < 1.7;
        if (frame == 0) return far < 6 ? WHITE : far < 8 ? PALE : isCrack ? PALE : 0;
        if (frame == 1) return Math.abs(far - 17) < 1.2 ? WHITE : Math.abs(far - 17) < 2.6 ? GOLD : isCrack ? WHITE : isEdge ? BLACK : 0;
        if (frame == 2) return Math.abs(far - 22.4) < 0.9 && Pattern.hash((int) (angle * 40), 1, 2) > 0.4 ? GOLD : isCrack ? GOLD : isEdge ? BLACK : 0;
        return isCrack && far > 4 ? DEEP : isEdge ? BLACK : 0;
    }

    /** How far this place is from the nearest of eight crooked cracks. */
    private static double crack(double x, double y) {
        double nearest = 99;
        for (int arm = 0; arm < 8; arm++) {
            double fromX = 0, fromY = 0;
            for (int i = 1; i <= 3 + arm % 2; i++) {
                double turn = (arm + 0.38 * (Pattern.hash(arm, i, 9) - 0.5) * 2) * Math.PI / 4, toX = Math.cos(turn) * i * 5.2, toY = Math.sin(turn) * i * 5.2;
                double along = Math.clamp(((x - fromX) * (toX - fromX) + (y - fromY) * (toY - fromY)) / ((toX - fromX) * (toX - fromX) + (toY - fromY) * (toY - fromY)), 0, 1);
                nearest = Math.min(nearest, Math.hypot(x - fromX - along * (toX - fromX), y - fromY - along * (toY - fromY)));
                fromX = toX;
                fromY = toY;
            }
        }
        return nearest;
    }

    /** What stands on it for a moment: a bolt, or a blade of light that shoots out of the ground. @param up pixels above the floor */
    private static int pillar(Style s, int frame, int x, int up) {
        double off;
        if (s.jagged) {
            int part = up / 9;
            double from = 4 * (Pattern.hash(part, frame, 6) - 0.5) * 3, to = 4 * (Pattern.hash(part + 1, frame, 6) - 0.5) * 3;
            off = Math.abs(x + 0.5 - 16 - (from + (to - from) * (up % 9) / 9.0));
            double half = new double[] {3.5, 2.6, 1.6, 0.6}[frame];
            if (frame == 3 && Pattern.hash(part, 8, 2) > 0.5) return 0;
            return off < half - 1.4 ? WHITE : off < half ? PALE : off < half + 1.2 ? GOLD : off < half + 2.2 && frame < 3 ? BLACK : 0;
        }
        off = Math.abs(x + 0.5 - 16);
        int height = new int[] {30, 58, 50, 24}[frame];
        double half = Math.min(5.5, (height - up) * 0.45) - (frame == 3 ? 2 : 0);
        if (up >= height || off > half) return 0;
        return off > half - 1 ? BLACK : off > half - 2.2 ? GOLD : off < 1 ? WHITE : PALE;
    }
}
