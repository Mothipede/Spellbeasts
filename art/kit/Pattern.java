package kit;

/**
 * Surface patterns. Each gives an offset from about -1 (dark) to 1 (light) for a place on a surface, to be added to the tone
 * of a pixel in a small dose. They are built from clusters and strokes, the way pixel art is drawn, never from loose noise.
 */
public final class Pattern {
    private Pattern() { }

    /** A steady random number from 0 to 1 for a cell, so that paintings come out the same every time. */
    public static double hash(int a, int b, int seed) {
        int h = a * 374761393 + b * 668265263 + seed * 974634777;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }

    /**
     * Locks of hair: light at the root, dark where the tip lifts off the coat, with bare coat between them.
     *
     * @param across place across the hair
     * @param along  place along the hair, growing towards the tips
     * @param cover  share of the coat that shows locks, 0 to 1
     */
    public static double fur(int across, int along, double cover, int seed) {
        int col = Math.floorDiv(across, 4), x = Math.floorMod(across, 4);
        int slid = along + (int) (hash(col, 7, seed) * 5), row = Math.floorDiv(slid, 5), y = Math.floorMod(slid, 5);
        if (hash(col, row, seed) > cover) return 0;
        return switch (x) {
            case 0 -> y < 2 ? 0.5 : 0;
            case 1 -> y < 3 ? 1 : y == 4 ? -1 : 0;
            case 2 -> y == 0 ? 0 : y < 3 ? 0.4 : -1;
            default -> y == 3 ? -0.6 : 0;
        };
    }

    /** Single stiff hairs of uneven length, some light and some dark: coarser and more streaky than {@link #fur}. */
    public static double bristle(int across, int along, int seed) {
        double v = hash(across, Math.floorDiv(along + (int) (hash(across, 3, seed) * 7), 5 + (across & 1) * 2), seed);
        return v > 0.72 ? 1 : v < 0.28 ? -1 : 0;
    }

    /** A pattern of hair, given places across and along it. */
    public interface Hair { double at(int across, int along); }

    /** Lays hair down and backwards on flanks, and backwards on a back or belly. */
    public static double lay(Tex.Px p, Hair hair) {
        return switch (p.face) {
            case LEFT, RIGHT -> hair.at(p.back - p.down, p.down);
            case TOP, BOTTOM -> hair.at(p.fx, p.back);
            default -> hair.at(p.fx, p.down);
        };
    }

    /** Locks of fur, laid the way it grows. */
    public static double coat(Tex.Px p, double cover, int seed) { return lay(p, (a, b) -> fur(a, b, cover, seed)); }

    /**
     * Rows of rounded feathers or scales, each overlapping the next: a light upper part, a dark hem and a corner of shadow.
     *
     * @param wide width of one, in pixels
     * @param tall height of the visible part
     */
    public static double scales(int across, int along, int wide, int tall) {
        int row = Math.floorDiv(along, tall), y = Math.floorMod(along, tall);
        int x = Math.floorMod(across + (row & 1) * (wide / 2), wide);
        boolean corner = x == 0 || x == wide - 1;
        if (y == tall - 1) return corner ? -0.4 : -1;
        if (corner && y == tall - 2) return -1;
        return y == 0 ? 0 : x == wide / 2 ? 0.9 : 0.4;
    }

    /** One plate of a shell, from 0 to 1: a dark seam below and behind it, a rubbed edge above, rings that step up to a pale middle. */
    public static double plate(int across, int down, int wide, int tall) {
        int x = Math.floorMod(across, wide), y = Math.floorMod(down, tall);
        int ring = Math.min(Math.min(x, wide - 1 - x), Math.min(y, tall - 1 - y)), middle = (Math.min(wide, tall) - 1) / 2;
        if (x == wide - 1 || y == tall - 1) return 0;
        if (ring == 0) return y == 0 ? 0.85 : 0.6;
        return ring >= middle ? 0.8 : ring % 2 == 1 ? 0.35 : 0.55;
    }

    /** Broad worn patches, for hide, stone and rust: a smooth field cut into three steps. */
    public static double patches(double x, double y, double z, double size, int seed) {
        double v = field(x / size, y / size, z / size, seed);
        return v > 0.62 ? 1 : v < 0.36 ? -1 : 0;
    }

    /** Smooth random field from 0 to 1, the base for patches that carry on round corners. */
    public static double field(double x, double y, double z, int seed) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
        double fx = ease(x - xi), fy = ease(y - yi), fz = ease(z - zi), sum = 0;
        for (int i = 0; i < 8; i++) {
            int a = i & 1, b = i >> 1 & 1, c = i >> 2;
            sum += hash(xi + a, (yi + b) * 57 + (zi + c) * 131, seed) * (a == 1 ? fx : 1 - fx) * (b == 1 ? fy : 1 - fy) * (c == 1 ? fz : 1 - fz);
        }
        return sum;
    }

    private static double ease(double t) { return t * t * (3 - 2 * t); }
}
