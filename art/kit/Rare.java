package kit;

/**
 * What marks a rare beast in every painter: light in the colour of its own attacks, on the edges and in old wounds, over a hide that is
 * darker than usual and hardly patterned. Each beast takes only one or two of these, or it would be as restless as a Christmas tree.
 */
public final class Rare {
    private Rare() { }

    /** A colour, darker. */
    public static int dim(int colour, double by) {
        return 0xFF000000 | (int) ((colour >> 16 & 255) * by) << 16 | (int) ((colour >> 8 & 255) * by) << 8 | (int) ((colour & 255) * by);
    }

    /** Lights one pixel on both layers. */
    private static void both(Tex t, String boxes, Tex.Paint how) {
        t.fill(boxes, how);
        t.light(boxes, how);
    }

    /** Lit upper edges: the first row of every upright face, and the rim of every top. */
    public static void rim(Tex t, String boxes, int colour) {
        both(t, boxes, p -> p.side() ? p.fy == 0 ? dim(colour, 0.75) : Tex.KEEP
            : p.up > 0 && (p.fx == 0 || p.fx == p.fw - 1 || p.fy == 0 || p.fy == p.fh - 1) ? colour : Tex.KEEP);
    }

    /** Few thin cracks full of light that carry on round the corners. @param size pixels from one to the next, more or less */
    public static void veins(Tex t, String boxes, double size, double width, int seed, int colour) {
        both(t, boxes, p -> {
            double off = Math.abs(Pattern.field(p.x / size, p.y / size, p.z / size, seed) - 0.5);
            return off > width ? Tex.KEEP : off < width * 0.5 ? colour : dim(colour, 0.45);
        });
    }

    /** The upper ends of blades, thorns and hair burn, and the light runs out downwards. */
    public static void tips(Tex t, String boxes, int length, int colour) {
        t.fill(boxes, p -> t.base[p.v * t.w + p.u] >>> 24 == 0 ? Tex.KEEP : up(p, length) > 0 ? dim(colour, up(p, length)) : Tex.KEEP);
        t.light(boxes, p -> t.base[p.v * t.w + p.u] >>> 24 == 0 ? Tex.KEEP : up(p, length) > 0 ? dim(colour, up(p, length)) : Tex.KEEP);
    }

    private static double up(Tex.Px p, int length) {
        return p.side() ? 1 - 0.75 * p.fy / length > 0.25 ? 1 - 0.75 * p.fy / length : 0 : p.up > 0 ? 1 : 0;
    }

    /** Three long parallel cuts on both flanks of a box, as from claws. @param light the colour of the light in them, or 0 when they have healed */
    public static void gashes(Tex t, String box, int x, int y, int length, int colour, int light) {
        t.fill(box + ":left+right", p -> isGash(p, x, y, length) ? colour : Tex.KEEP);
        if (light != 0) t.light(box + ":left+right", p -> isGash(p, x, y, length) ? light : Tex.KEEP);
    }

    private static boolean isGash(Tex.Px p, int x, int y, int length) {
        int down = p.fy - y, off = p.back - x - down / 2;
        return down >= off / 3 && down < length - off / 3 && off >= 0 && off <= 6 && off % 3 == 0;
    }
}
