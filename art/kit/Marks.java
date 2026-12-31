package kit;

import java.awt.image.BufferedImage;

/**
 * The marks on the ground where a blow is about to come down: 128 x 128 pixels, drawn in the look of the spider's web. On top
 * four tiles of 32: the inside, the rim, the rim while it moves, the dark edge. Below them two rows of spikes, low and high, and a shadow.
 */
final class Marks {
    private static final int SIZE = 128, TILE = 32;

    private record Style(String name, Ramp ramp, int seed) { }

    private static final Style[] STYLES = {
            new Style("bolt", Ramp.of("#17324F", "#3E8FC4", "#8FD8F5", "#F2FCFF"), 11),
            new Style("lead", Ramp.of("#1E1B29", "#514A68", "#8D83AD", "#D9CDF5"), 23),
            new Style("ink", Ramp.of("#0C0D1A", "#262449", "#54479A", "#A794EE"), 37),
            new Style("frost", Ramp.of("#2A4B66", "#6FA9CC", "#B5E0F2", "#FFFFFF"), 53)};

    static void all() {
        for (Style style : STYLES) Main.save(paint(style), Mods.asset("textures/entity/marks/" + style.name + ".png"));
        Main.save(fromAbove(STYLES[0]), Mods.asset("textures/entity/marks/bolt_from_above.png"));
        Main.save(shout(), Mods.asset("textures/entity/marks/shout.png"));
    }

    private static BufferedImage paint(Style s) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < TILE; x++) for (int y = 0; y < TILE; y++) {
            int inside = inside(s, x, y);
            if (s.name.equals("lead") && (x + y) % 2 == 0) {
                // It falls from high above, so its mark lies in its shadow.
                img.setRGB(x, SIZE - TILE + y, s.ramp.step(0));
                inside = Math.max(inside, 0);
            }
            if (inside >= 0) img.setRGB(x, y, s.ramp.step(inside));
            // Clusters of two pixels, light and lighter, never loose noise.
            int rim = Pattern.hash(x / 2, y / 2, s.seed) < 0.35 ? 3 : 2;
            img.setRGB(TILE + x, y, s.ramp.step(rim));
            if ((x + y) % 8 < 5) img.setRGB(2 * TILE + x, y, s.ramp.step(rim));
            img.setRGB(3 * TILE + x, y, s.ramp.step(0));
        }
        for (int row = 0; row < 2; row++) spikes(img, s, TILE + row * TILE, row == 0 ? 9 : 20);
        return img;
    }

    /** Veins between cells, which wrap round at the end of the tile, and a second colour beside them. -1 is a hole. */
    private static int inside(Style s, int x, int y) {
        double near = 99, next = 99;
        for (int i = -1; i <= 4; i++) for (int j = -1; j <= 4; j++) {
            int a = Math.floorMod(i, 4), b = Math.floorMod(j, 4);
            double dx = i * 8 + 1 + 6 * Pattern.hash(a, b, s.seed) - x, dy = j * 8 + 1 + 6 * Pattern.hash(b, a, s.seed + 1) - y;
            // Bolts are jagged, ink is round.
            double far = s.name.equals("ink") ? Math.hypot(dx, dy) : Math.abs(dx) + Math.abs(dy);
            if (far < near) { next = near; near = far; } else if (far < next) next = far;
        }
        // Ink lies in blots with a shine on them, the others crack.
        if (s.name.equals("ink")) return near < 1.3 ? 3 : near < 3.4 ? 1 : near < 4.3 ? 0 : -1;
        return next - near < 1.1 ? 3 : next - near < 2.4 ? 1 : -1;
    }

    /** Six rings of sound, each wider than the one before and more broken, 64 x 64 pixels each. */
    private static BufferedImage shout() {
        Ramp pale = Ramp.of("#5B7182", "#A6BECC", "#F2FAFD");
        BufferedImage img = new BufferedImage(6 * 2 * TILE, 2 * TILE, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 6; i++) for (int x = 0; x < 2 * TILE; x++) for (int y = 0; y < 2 * TILE; y++) {
            double across = x + 0.5 - TILE, up = y + 0.5 - TILE, inwards = 6 + 5 * i - Math.hypot(across, up);
            boolean isGap = Pattern.hash((int) ((Math.atan2(up, across) + Math.PI) * 24 / (2 * Math.PI)), i, 5) < 0.09 * (i - 1);
            if (inwards >= 0 && inwards < 3 && !isGap) img.setRGB(i * 2 * TILE + x, y, pale.step(inwards < 1 ? 0 : inwards < 2 ? 2 : 1));
        }
        return img;
    }

    /**
     * A piece of a bolt in three stages: thick, thin, broken. 32 x 64 pixels each. It begins and ends in the middle, so that any
     * piece fits on any other.
     */
    private static BufferedImage fromAbove(Style s) {
        BufferedImage img = new BufferedImage(4 * TILE, 2 * TILE, BufferedImage.TYPE_INT_ARGB);
        int[] turns = {16, 21, 12, 19, 8, 17, 24, 16};
        int[][] branches = {{12, 1}, {37, -1}};
        for (int stage = 0; stage < 3; stage++) {
            for (int y = 0; y < 2 * TILE; y++) {
                int step = y * 7 / 64;
                double along = y * 7 / 64.0 - step;
                // Long slants with sudden kinks, in steps of whole pixels.
                bolt(img, s, stage, (int) Math.round(turns[step] + (turns[step + 1] - turns[step]) * along), y, stage == 0 ? 2 : 1);
            }
            for (int[] branch : branches) for (int i = 0; stage < 2 && i < 12; i++) {
                int step = branch[0] * 7 / 64, from = (int) Math.round(turns[step] + (turns[step + 1] - turns[step]) * (branch[0] * 7 / 64.0 - step));
                bolt(img, s, stage, from + branch[1] * (i * 2 / 3 + i / 8 * 2), branch[0] + i, 0);
            }
        }
        return img;
    }

    /** One row of a bolt: white in the middle, blue at the sides. The last stage has gaps. */
    private static void bolt(BufferedImage img, Style s, int stage, int middle, int y, int half) {
        if (stage == 2 && Pattern.hash(y / 5, 3, s.seed) < 0.5) return;
        for (int d = -half - 1; d <= half; d++) {
            int x = Math.clamp(middle + d, 0, TILE - 1);
            boolean isEdge = d == -half - 1 || d == half;
            if (half > 0 || (img.getRGB(stage * TILE + x, y) >>> 24) == 0) img.setRGB(stage * TILE + x, y, s.ramp.step(isEdge ? half == 0 ? 2 : 1 : 3));
        }
    }

    /** Tongues, each lighter towards its tip. They stand on the lowest line. */
    private static void spikes(BufferedImage img, Style s, int top, int tallest) {
        for (int i = 0; i < SIZE / 8; i++) {
            int middle = i * 8 + 2 + (int) (Pattern.hash(i, top, s.seed) * 4);
            int height = (int) (tallest * (0.45 + 0.55 * Pattern.hash(i, top + 1, s.seed)));
            for (int up = 0; up < height; up++) {
                int lean = s.name.equals("bolt") ? (up / 3) % 2 : 0;
                int half = up < height / 3 ? 1 : 0;
                for (int d = -half; d <= half; d++) {
                    img.setRGB(Math.floorMod(middle + d + lean, SIZE), top + TILE - 1 - up, s.ramp.step(up > height * 0.6 ? 3 : d == 0 ? 2 : 1));
                }
            }
        }
    }
}
