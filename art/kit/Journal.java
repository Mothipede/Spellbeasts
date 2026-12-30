package kit;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;

/** Pictures for the beast journal: the open book, and a small painted head of every creature, taken from its model. */
final class Journal {
    /** The folder of its sprites, below the textures. */
    static final String FOLDER = "textures/gui/sprites/journal/";
    /** Side of a head picture. Five of them fit across a page, 24 pixels apart. */
    private static final int HEAD = 22;
    /** Each pixel of a head is the mean of this many samples each way, which gives the soft look of paint. */
    private static final int FINE = 6;
    private static final int INK = Ramp.hex("#2E2219");
    private static final Ramp PAPER = Ramp.of("#A8946F", "#C7B58F", "#D8C9A6", "#E3D7B9", "#EADFC4", "#F0E7D0");
    private static final Ramp LEATHER = Ramp.of("#1F1512", "#3B2720", "#5E3E31", "#7A5140", "#8F6350");
    private static final Ramp GOLD = Ramp.of("#75571F", "#B08D3C", "#E6C76C", "#FBE7A6");

    private Journal() { }

    /** The open book, 292 x 180. Both pages are free of drawing from 14 to 134 and from 158 to 278 across, and from 12 to 164 down. */
    static BufferedImage book(boolean gold) {
        BufferedImage img = new BufferedImage(292, 180, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 180; y++) for (int x = 0; x < 292; x++) {
            // Both halves are the same but for the stains: `out` counts from the spine, `rim` from the nearest outer edge.
            int out = x < 146 ? 145 - x : x - 146, rim = Math.min(145 - out, Math.min(y, 179 - y));
            if (145 - out + Math.min(y, 179 - y) < 2) continue;
            boolean page = out < 140 && y > 4 && y < 174;
            img.setRGB(x, y, page ? paper(x, y, out) : cover(x, y, out, rim, gold));
        }
        return img;
    }

    /** Old paper: a deep fold in the middle, brown at the edges, a few faint stains, and the sheets below showing at the side and the foot. */
    private static int paper(int x, int y, int out) {
        int side = 139 - out, foot = 173 - y;
        if (side < 3 || foot < 3) return PAPER.at(Math.min(side, foot) % 2 == 0 ? 0.2 : 0.6);
        double edge = Math.min(Math.min(side, foot) - 3, y - 5), stain = Pattern.patches(x, 0, y, 22, 61);
        return PAPER.at(0.86 - 0.62 * Math.exp(-out / 5.0) - 0.3 * Math.exp(-edge / 2.5) - (stain > 0.74 ? 0.13 : 0) - 0.09 * Pattern.hash(x / 3, y, 62));
    }

    /** Leather with a line pressed into it. Line and corners turn gold when every beast has both of its marks. */
    private static int cover(int x, int y, int out, int rim, boolean gold) {
        boolean corner = 145 - out + Math.min(y, 179 - y) < 15, spine = out < 5;
        if (rim == 0) return LEATHER.step(0);
        if (corner || rim == 2 && !spine) return gold ? GOLD.at(corner && rim == 1 ? 0.95 : 0.35 + 0.4 * Pattern.hash(x / 2, y / 2, 63)) : LEATHER.at(corner ? 0.3 : 0.12);
        return LEATHER.at((spine ? 0.4 : 0.62) + (rim == 1 ? 0.2 : 0) - 0.2 * Pattern.hash(x / 2, y, 64));
    }

    /** The head of a creature in its usual look, with an ink line round it, or null for one that has none, like a thrown stone. */
    static BufferedImage head(Creature creature, Tex tex) {
        Model.Part root = tex.model.parts.get(creature.head());
        if (root == null) return null;
        Map<Model.Part, Xf> at = tex.model.transforms(Map.of());
        List<String> hidden = creature.hidden(creature.looks().getFirst());
        List<Model.Box> boxes = tex.model.boxes.values().stream().filter(b -> inside(b.part, root) && !Creature.hides(hidden, b)).toList();
        // Seen from the head itself, so it is level whatever the neck does. First find how large it is, then draw it to fit.
        Xf level = facing(creature.headTurn()).mul(at.get(root).inverse());
        double[] lo = {1e9, 1e9}, hi = {-1e9, -1e9};
        for (Model.Box b : boxes) for (Model.Face f : Model.Face.values()) for (double[] c : Model.corners(b, f)) {
            double[] p = level.point(at.get(b.part).point(c));
            for (int i = 0; i < 2; i++) { lo[i] = Math.min(lo[i], p[i]); hi[i] = Math.max(hi[i], p[i]); }
        }
        int n = HEAD * FINE;
        double scale = (HEAD - 2) * FINE / Math.max(hi[0] - lo[0], hi[1] - lo[1]);
        double[] depth = new double[n * n];
        int[] seen = new int[n * n];
        java.util.Arrays.fill(depth, 1e9);
        for (Model.Box b : boxes) for (Model.Face f : Model.Face.values()) {
            int[] r = b.faceRect(f);
            double[][] c = new double[4][];
            for (int i = 0; i < 4; i++) c[i] = level.point(at.get(b.part).point(Model.corners(b, f)[i]));
            double k = light(c);
            int across = (int) (length(c[0], c[1]) * scale * 1.5) + 1, down = (int) (length(c[0], c[3]) * scale * 1.5) + 1;
            if (r[2] > 0 && r[3] > 0) for (int j = 0; j < down; j++) for (int i = 0; i < across; i++) {
                double s = (i + 0.5) / across, t = (j + 0.5) / down;
                int texel = (r[1] + (int) (t * r[3])) * tex.w + r[0] + (int) (s * r[2]);
                boolean lit = tex.glow[texel] >>> 24 > 25;
                int colour = lit ? tex.glow[texel] : tex.base[texel];
                if (colour >>> 24 < 26) continue;
                double[] p = new double[3];
                for (int a = 0; a < 3; a++) p[a] = c[0][a] + (c[1][a] - c[0][a]) * s + (c[3][a] - c[0][a]) * t;
                int px = (int) (n / 2.0 + (p[0] - (lo[0] + hi[0]) / 2) * scale), py = (int) (n / 2.0 + (p[1] - (lo[1] + hi[1]) / 2) * scale);
                int spot = Math.clamp(py, 0, n - 1) * n + Math.clamp(px, 0, n - 1);
                if (p[2] >= depth[spot]) continue;
                depth[spot] = p[2];
                seen[spot] = shade(colour, lit ? 1 : k);
            }
        }
        return inked(seen, n);
    }

    private static boolean inside(Model.Part part, Model.Part root) {
        return part != null && (part == root || inside(part.parent, root));
    }

    /** From the head's own space, with y down and the face at -z, to screen right, screen down and depth. */
    private static Xf facing(double[] turn) {
        return Xf.rotZYX(Math.toRadians(turn[1]), 0, 0).mul(Xf.rotZYX(0, Math.toRadians(turn[0]), 0));
    }

    private static double length(double[] a, double[] b) { return Math.hypot(Math.hypot(a[0] - b[0], a[1] - b[1]), a[2] - b[2]); }

    /** Light from above and in front: faces that look up are brightest, the far side is darkest. */
    private static double light(double[][] c) {
        double[] a = new double[3], b = new double[3];
        for (int i = 0; i < 3; i++) { a[i] = c[1][i] - c[0][i]; b[i] = c[3][i] - c[0][i]; }
        double x = a[1] * b[2] - a[2] * b[1], y = a[2] * b[0] - a[0] * b[2], z = a[0] * b[1] - a[1] * b[0], l = Math.max(1e-9, Math.sqrt(x * x + y * y + z * z));
        return 0.78 + 0.3 * Math.abs(y / l) + 0.18 * Math.abs(z / l) - 0.12 * Math.abs(x / l);
    }

    private static int shade(int colour, double k) {
        int out = 0xFF000000;
        for (int s = 0; s < 24; s += 8) out |= (int) Math.min(255, (colour >> s & 255) * k) << s;
        return out;
    }

    /** Averages the samples to the final size and draws a dark line where the head ends. */
    private static BufferedImage inked(int[] seen, int n) {
        BufferedImage img = new BufferedImage(HEAD, HEAD, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < HEAD; y++) for (int x = 0; x < HEAD; x++) {
            int count = 0, red = 0, green = 0, blue = 0;
            for (int j = 0; j < FINE; j++) for (int i = 0; i < FINE; i++) {
                int c = seen[(y * FINE + j) * n + x * FINE + i];
                if (c == 0) continue;
                count++; red += c >> 16 & 255; green += c >> 8 & 255; blue += c & 255;
            }
            if (count * 2 > FINE * FINE) img.setRGB(x, y, 0xFF000000 | red / count << 16 | green / count << 8 | blue / count);
        }
        BufferedImage out = new BufferedImage(HEAD, HEAD, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < HEAD; y++) for (int x = 0; x < HEAD; x++) {
            boolean edge = filled(img, x - 1, y) || filled(img, x + 1, y) || filled(img, x, y - 1) || filled(img, x, y + 1);
            out.setRGB(x, y, filled(img, x, y) ? img.getRGB(x, y) : edge ? INK : 0);
        }
        return out;
    }

    private static boolean filled(BufferedImage img, int x, int y) {
        return x >= 0 && y >= 0 && x < HEAD && y < HEAD && img.getRGB(x, y) != 0;
    }
}