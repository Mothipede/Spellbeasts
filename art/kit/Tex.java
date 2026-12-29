package kit;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The canvas for one model: the base texture and, on top, the glow texture (the emissive layer).
 *
 * <p>It exists so that painters never handle raw texture coordinates. They fill and stamp boxes by name, and every pixel
 * knows where it sits on the creature, which way it faces and how deep it lies in a corner.
 */
public final class Tex {
    /** One texture pixel with its place on the model at rest. */
    public static final class Px {
        public Model.Box box;
        public Model.Face face;
        /** Texture position, and position within the face counted from its top-left corner. */
        public int u, v, fx, fy, fw, fh;
        /** Pixels from the front edge (left, right, top, bottom faces) or from the creature's right edge (front, back). */
        public int back;
        /** Pixels from the top edge on upright faces, from the front edge on top and bottom. */
        public int down;
        /** Place in pixels, y up, and how far the face looks up (1) or down (-1). */
        public double x, y, z, up;
        /** 0 in the open, towards 1 in corners and under other parts. */
        public double shade;

        /** True for the four upright faces. */
        public boolean side() { return face != Model.Face.TOP && face != Model.Face.BOTTOM; }

        /** The light a painter would give this pixel before any pattern: lit tops, dark undersides, dim corners. */
        public double tone() {
            double t = 0.56 + (up > 0 ? 0.2 : 0.3) * up - 0.55 * shade;
            return side() ? t - 0.14 * down / Math.max(1, fh) + 0.05 : t;
        }
    }

    /** Gives a pixel its colour as 0xAARRGGBB; {@link #KEEP} leaves what is there and 0 makes a hole. */
    public interface Paint { int at(Px p); }

    public static final int KEEP = 0x00FFFFFF;
    private static final Map<Character, Integer> NO_PENS = Map.of();

    public final Model model;
    public final int w, h;
    public final int[] base, glow;
    private final Map<String, List<Px>> pixels = new LinkedHashMap<>();
    private Map<Character, Integer> basePens = NO_PENS, glowPens = NO_PENS;

    /** Makes an empty canvas and works out the place and shade of every pixel. */
    public Tex(Model model) {
        this.model = model;
        w = model.texW;
        h = model.texH;
        base = new int[w * h];
        glow = new int[w * h];
        Map<Model.Part, Xf> rest = model.transforms(Map.of());
        List<Occluder> occluders = new ArrayList<>();
        for (Model.Box b : model.boxes.values()) if (!b.plane()) occluders.add(new Occluder(b, rest.get(b.part).inverse()));
        for (Model.Box b : model.boxes.values()) if (b.shares == null) pixels.put(b.name, place(b, rest.get(b.part), occluders));
    }

    /** A solid box that throws shade on its neighbours. */
    private record Occluder(Model.Box box, Xf toLocal) { }

    private static List<Px> place(Model.Box b, Xf xf, List<Occluder> occluders) {
        List<Px> list = new ArrayList<>();
        for (Model.Face f : Model.Face.values()) {
            int[] r = b.faceRect(f);
            double[][] c = Model.corners(b, f);
            double[] n = Model.normal(b, f);
            n = xf.dir(n[0], n[1], n[2]);
            for (int fy = 0; fy < r[3]; fy++) {
                for (int fx = 0; fx < r[2]; fx++) {
                    Px p = new Px();
                    p.box = b; p.face = f;
                    p.u = r[0] + fx; p.v = r[1] + fy; p.fx = fx; p.fy = fy; p.fw = r[2]; p.fh = r[3];
                    p.down = p.side() ? fy : r[3] - 1 - fy;
                    p.back = switch (f) { case LEFT, FRONT -> fx; case RIGHT, BACK -> r[2] - 1 - fx; default -> r[3] - 1 - fy; };
                    double s = (fx + 0.5) / r[2], t = (fy + 0.5) / r[3];
                    double[] at = new double[3];
                    for (int i = 0; i < 3; i++) at[i] = (c[0][i] * (1 - s) + c[1][i] * s) * (1 - t) + (c[3][i] * (1 - s) + c[2][i] * s) * t;
                    double[] world = xf.point(at);
                    p.x = -world[0] * 16; p.y = world[1] * 16; p.z = world[2] * 16;
                    p.up = n[1];
                    p.shade = b.plane() ? 0 : shade(b, world, n, occluders);
                    list.add(p);
                }
            }
        }
        return list;
    }

    /** Share of directions around a surface point that hit another box within 7 pixels. */
    private static double shade(Model.Box self, double[] at, double[] n, List<Occluder> occluders) {
        double hit = 0, all = 0;
        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) for (int k = -2; k <= 2; k++) {
            double len = Math.sqrt(i * i + j * j + k * k);
            double cos = len == 0 ? 0 : (i * n[0] + j * n[1] + k * n[2]) / len;
            if (cos < 0.2) continue;
            all += cos;
            for (Occluder o : occluders) {
                if (o.box == self) continue;
                double[] a = o.toLocal.point(at[0] + n[0] * 0.01, at[1] + n[1] * 0.01, at[2] + n[2] * 0.01);
                double reach = 7 / 16.0 / len;
                double[] e = o.toLocal.point(at[0] + i * reach, at[1] + j * reach, at[2] + k * reach);
                if (crosses(o.box, a, e)) { hit += cos; break; }
            }
        }
        return hit / all;
    }

    /** Whether the line from a to e, in the box's part space, touches the box. */
    private static boolean crosses(Model.Box b, double[] a, double[] e) {
        double[] lo = {b.lx(), b.ly(), b.lz()}, size = {b.w, b.h, b.d};
        double from = 0, to = 1;
        for (int i = 0; i < 3; i++) {
            double min = lo[i] - b.grow, max = lo[i] + size[i] + b.grow, d = e[i] - a[i];
            if (Math.abs(d) < 1e-9) { if (a[i] < min || a[i] > max) return false; continue; }
            double t0 = (min - a[i]) / d, t1 = (max - a[i]) / d;
            from = Math.max(from, Math.min(t0, t1));
            to = Math.min(to, Math.max(t0, t1));
        }
        return from <= to;
    }

    /**
     * Pixels of a selection such as {@code "body,head:front+top,leg_*:sides"}. Works on the boxes that own their texture
     * area, so naming a left leg also paints its mirrored right leg.
     */
    public List<Px> pick(String selection) {
        List<Px> out = new ArrayList<>();
        for (String one : selection.split(",")) {
            String[] s = one.split(":");
            EnumSet<Model.Face> faces = s.length == 1 ? EnumSet.allOf(Model.Face.class) : EnumSet.noneOf(Model.Face.class);
            if (s.length > 1) for (String f : s[1].split("\\+")) {
                if (f.equals("sides")) faces.addAll(EnumSet.of(Model.Face.LEFT, Model.Face.RIGHT, Model.Face.FRONT, Model.Face.BACK));
                else faces.add(Model.Face.valueOf(f.toUpperCase()));
            }
            boolean any = false;
            for (var e : pixels.entrySet()) {
                boolean match = s[0].endsWith("*") ? e.getKey().startsWith(s[0].substring(0, s[0].length() - 1)) : e.getKey().equals(s[0]);
                if (!match) continue;
                any = true;
                for (Px p : e.getValue()) if (faces.contains(p.face)) out.add(p);
            }
            if (!any) throw new IllegalArgumentException("no box matches " + s[0]);
        }
        return out;
    }

    /** Paints the base texture of a selection. */
    public void fill(String selection, Paint paint) { fill(base, selection, paint); }

    /** Paints the glow texture of a selection. */
    public void light(String selection, Paint paint) { fill(glow, selection, paint); }

    /**
     * Paints flat sheets as a fringe of hair with a ragged end, light at the tips of the long locks.
     *
     * @param down true if the hair hangs, false if it points to the back
     * @param tone brightness at the root
     */
    public void fringe(String selection, Ramp ramp, boolean down, double tone) {
        fill(selection, p -> {
            int along = down ? p.fy : p.back, length = down ? p.fh : p.fw, across = Math.floorMod(down ? p.fx : p.fy, 3);
            double end = length - (across == 1 ? 0 : across == 2 ? 1 : 2);
            return along >= Math.max(1, end) ? 0 : ramp.at(tone - 0.4 * along / length + (across == 1 ? 0.12 : 0));
        });
    }

    private void fill(int[] canvas, String selection, Paint paint) {
        for (Px p : pick(selection)) {
            int c = paint.at(p);
            if (c != KEEP) canvas[p.v * w + p.u] = c;
        }
    }

    /** Sets the letters used by stamps, as pairs: {@code "a", "#2B2320", "b", "#3D302A"}. Two colours, "#base/#glow", also light up. */
    public void pens(String... pairs) {
        basePens = new HashMap<>();
        glowPens = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            String[] c = pairs[i + 1].split("/");
            basePens.put(pairs[i].charAt(0), Ramp.hex(c[0]));
            if (c.length > 1) glowPens.put(pairs[i].charAt(0), Ramp.hex(c[1]));
        }
    }

    /** Draws rows of pen letters on one face, by position from the face's top-left corner. '.' skips and '_' makes a hole. */
    public void stamp(String box, Model.Face face, int x, int y, String... rows) {
        for (Px p : pick(box)) if (p.face == face) pen(p, p.fx - x, p.fy - y, rows);
    }

    /** Draws on both flanks of a box. Rows read from the front to the back of the creature. */
    public void flanks(String box, int x, int y, String... rows) {
        for (Px p : pick(box + ":left+right")) pen(p, p.back - x, p.fy - y, rows);
    }

    /** Two old claw marks on the left side of a box. Pale, or in the dark red of skin on a pale coat. */
    public void scar(String box, int x, int y, String color) {
        pens("s", color);
        stamp(box, Model.Face.LEFT, x, y, "s..s...", "s..ss..", ".s..s..", ".ss..s.", "..s..s.", "..s....");
    }

    private void pen(Px p, int col, int row, String[] rows) {
        if (row < 0 || row >= rows.length || col < 0 || col >= rows[row].length()) return;
        char ch = rows[row].charAt(col);
        if (ch == '.') return;
        int at = p.v * w + p.u;
        if (ch == '_') { base[at] = 0; glow[at] = 0; return; }
        if (!basePens.containsKey(ch)) throw new IllegalArgumentException("no pen " + ch);
        base[at] = basePens.get(ch);
        glow[at] = glowPens.getOrDefault(ch, 0);
    }

    /**
     * Gives flat boxes the same picture on both sides, because the game draws both and they lie on each other.
     * The painted sides are the front, the left and the top.
     */
    public void finish() {
        for (Model.Box b : model.boxes.values()) {
            if (b.shares != null || !b.plane()) continue;
            if (b.d == 0) copy(b.faceRect(Model.Face.FRONT), b.faceRect(Model.Face.BACK), true);
            if (b.w == 0) copy(b.faceRect(Model.Face.LEFT), b.faceRect(Model.Face.RIGHT), true);
            if (b.h == 0) copy(b.faceRect(Model.Face.TOP), b.faceRect(Model.Face.BOTTOM), false);
        }
    }

    private void copy(int[] from, int[] to, boolean flip) {
        for (int y = 0; y < from[3]; y++) for (int x = 0; x < from[2]; x++) {
            int a = (from[1] + y) * w + from[0] + x, b = (to[1] + y) * w + to[0] + (flip ? from[2] - 1 - x : x);
            base[b] = base[a];
            glow[b] = glow[a];
        }
    }

    /** One of the two layers as a picture, for saving. */
    public BufferedImage image(int[] layer) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, w, h, layer, 0, w);
        return img;
    }

    /** Whether anything glows, so that no empty glow texture is saved. */
    public boolean glows() {
        for (int c : glow) if (c >>> 24 != 0) return true;
        return false;
    }
}
