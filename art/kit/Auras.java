package kit;

import java.awt.image.BufferedImage;

/**
 * What hangs round a spell boss and tells what it is before the fight, one picture of 256 x 256 pixels for each, drawn pixel by
 * pixel like the marks. On top four pictures of 48 x 48 for the floor where it strikes, and beside them the flecks round it, 8 x 8
 * each: four for the usual one, and four for the super rare one below. Under them four of 32 x 96 that stand on that floor. The
 * halo of a super rare one is part of its model, see {@link Halo}.
 */
final class Auras {
    static final int SIZE = 256, FLOOR = 48, PILLAR_WIDTH = 32, PILLAR = 96, FLECK = 8;
    /** Black, golds and white, as on every super rare one. */
    private static final int BLACK = Ramp.hex("#16121A"), DEEP = Ramp.hex("#8A5208"), AMBER = Ramp.hex("#B87410"), HONEY = Ramp.hex("#D9921A"), GOLD = Ramp.hex("#F0AE2C"), PALE = Ramp.hex("#FFE28A"), WHITE = Ramp.hex("#FFFDF2");

    /**
     * @param jagged whether a bolt stands on the floor, or a blade of light
     * @param flecks the usual ones, four pictures of a few rows, in the colours a, b and c
     */
    private record Style(String name, boolean jagged, String[][] flecks, String a, String b, String c) { }

    private static final String[][] STARS = {{".b.", "bcb", ".b."}, {"b.", "cb"}, {"cb"}, {"a"}};

    private static final Style[] STYLES = {
        new Style("nine_blades", false, new String[][] {{"ab.", "bcb", ".ba"}, {".b", "ca"}, {"bc"}, {"a"}}, "#6E3A22", "#B8693A", "#FFB45A"),
        new Style("stormheron", true, new String[][] {{"..b", ".bc", "cc.", ".cb", "b.."}, {"b.", "cc", ".b"}, {".c", "b."}, {"c"}}, "#2E6A9A", "#6FC7F2", "#F2FCFF"),
        new Style("thousandshard", false, new String[][] {{".c.", "cbc", "bba", ".a."}, {"c.", "bb", ".a"}, {"c", "b"}, {"b"}}, "#4A2FA8", "#A77BFF", "#F3E9FF"),
        new Style("cinder", false, new String[][] {{".b.", "bcb", "aba", ".a."}, {"b.", "cb", ".a"}, {"c", "a"}, {"a"}}, "#8E1408", "#FF7A1C", "#FFE08A"),
        new Style("quiet_one", false, new String[][] {{"b..b", "cbbc", ".aa.", "b..b"}, {"b.b", ".a."}, {"c.", ".b"}, {"b"}}, "#423958", "#A294B8", "#F6EEDC"),
        new Style("mother_shell", false, new String[][] {{".bb", "bcb", "ab."}, {"bb", "ab"}, {".b", "a."}, {"a"}}, "#4C5A31", "#839353", "#FFC58A"),
        new Style("shapeshifter", false, STARS, "#8A5208", "#F0AE2C", "#FFFDF2"),
        new Style("founder", false, STARS, "#8A5208", "#F0AE2C", "#FFFDF2")};

    static void all() {
        for (Style style : STYLES) Main.save(paint(style), Mods.asset("textures/entity/aura/" + style.name + ".png"));
    }

    private static BufferedImage paint(Style s) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 4; i++) {
            for (int x = 0; x < FLOOR; x++) for (int y = 0; y < FLOOR; y++) set(img, i * FLOOR + x, y, floor(i, x + 0.5 - FLOOR / 2.0, y + 0.5 - FLOOR / 2.0));
            for (int x = 0; x < PILLAR_WIDTH; x++) for (int y = 0; y < PILLAR; y++) set(img, i * PILLAR_WIDTH + x, FLOOR + y, pillar(s, i, x, PILLAR - 1 - y));
            fleck(img, s.flecks[i], 4 * FLOOR + i * FLECK, 0, Ramp.hex(s.a), Ramp.hex(s.b), Ramp.hex(s.c));
        }
        // Deep gold that shrinks, and is almost white before it is gone. No black: that is hard on the eyes when there are many.
        fleck(img, new String[] {"..a..", "..b..", "abbba", "..b..", "..a.."}, 4 * FLOOR, FLECK, AMBER, HONEY, HONEY);
        fleck(img, new String[] {".b.", "bcb", ".b."}, 4 * FLOOR + FLECK, FLECK, HONEY, GOLD, GOLD);
        fleck(img, new String[] {".b.", "bcb", ".b."}, 4 * FLOOR + 2 * FLECK, FLECK, GOLD, PALE, WHITE);
        fleck(img, new String[] {"c"}, 4 * FLOOR + 3 * FLECK, FLECK, PALE, PALE, WHITE);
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
