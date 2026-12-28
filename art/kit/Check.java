package kit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Finds faces that would flicker in the game: two faces in the same plane, facing the same way, lying over each other. */
public final class Check {
    private Check() { }

    private record Quad(Model.Box box, Model.Face face, double[][] w, double[] n) { }

    /** Lists every flickering pair in the rest pose, one line each, leaving out hidden boxes. */
    public static List<String> flicker(Model m, List<String> hidden) {
        List<String> out = new ArrayList<>();
        List<Quad> quads = new ArrayList<>();
        Map<Model.Part, Xf> at = m.transforms(Map.of());
        for (Model.Box b : m.boxes.values()) for (Model.Face f : Model.Face.values()) {
            if (Creature.hides(hidden, b)) continue;
            int[] r = b.faceRect(f);
            if (r[2] == 0 || r[3] == 0) continue;
            double[][] c = Model.corners(b, f), w = new double[4][];
            for (int i = 0; i < 4; i++) w[i] = at.get(b.part).point(c[i]);
            double[] n = Model.normal(b, f);
            quads.add(new Quad(b, f, w, at.get(b.part).dir(n[0], n[1], n[2])));
        }
        for (int i = 0; i < quads.size(); i++) for (int j = i + 1; j < quads.size(); j++) {
            Quad a = quads.get(i), b = quads.get(j);
            if (a.box == b.box || dot(a.n, b.n) < 0.9999) continue;
            double[] d = {b.w[0][0] - a.w[0][0], b.w[0][1] - a.w[0][1], b.w[0][2] - a.w[0][2]};
            if (Math.abs(dot(d, a.n)) > 0.03 / 16) continue;
            double[] mid = overlap(a, b);
            if (mid != null && !buried(m, at, mid, a)) out.add(m.id + ": " + a.box.name + " and " + b.box.name + " share a " + a.face.name().toLowerCase() + " plane");
        }
        return out;
    }

    private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }

    /** Middle of the shared area of two faces in one plane, or null if it is smaller than a tenth of a pixel each way. */
    private static double[] overlap(Quad a, Quad b) {
        List<double[]> poly = new ArrayList<>(List.of(a.w));
        double[] mid = {(b.w[0][0] + b.w[2][0]) / 2, (b.w[0][1] + b.w[2][1]) / 2, (b.w[0][2] + b.w[2][2]) / 2};
        for (int i = 0; i < 4; i++) {
            double[] p = b.w[i], q = b.w[(i + 1) % 4], e = {q[0] - p[0], q[1] - p[1], q[2] - p[2]};
            double[] in = {b.n[1] * e[2] - b.n[2] * e[1], b.n[2] * e[0] - b.n[0] * e[2], b.n[0] * e[1] - b.n[1] * e[0]};
            double len = Math.sqrt(dot(in, in)), sign = in[0] * (mid[0] - p[0]) + in[1] * (mid[1] - p[1]) + in[2] * (mid[2] - p[2]) < 0 ? -1 : 1;
            List<double[]> next = new ArrayList<>();
            for (int k = 0; k < poly.size(); k++) {
                double[] s = poly.get(k), t = poly.get((k + 1) % poly.size());
                double ds = side(s, p, in) * sign / len - 0.05 / 16, dt = side(t, p, in) * sign / len - 0.05 / 16;
                if (ds >= 0) next.add(s);
                if (ds >= 0 != dt >= 0) {
                    double f = ds / (ds - dt);
                    next.add(new double[] {s[0] + (t[0] - s[0]) * f, s[1] + (t[1] - s[1]) * f, s[2] + (t[2] - s[2]) * f});
                }
            }
            poly = next;
            if (poly.size() < 3) return null;
        }
        double[] c = new double[3];
        for (double[] p : poly) for (int i = 0; i < 3; i++) c[i] += p[i] / poly.size();
        return c;
    }

    private static double side(double[] p, double[] origin, double[] n) {
        return (p[0] - origin[0]) * n[0] + (p[1] - origin[1]) * n[1] + (p[2] - origin[2]) * n[2];
    }

    /** Whether a spot just above the shared area is inside some box, so that nobody can see it. */
    private static boolean buried(Model m, Map<Model.Part, Xf> at, double[] p, Quad q) {
        for (Model.Box b : m.boxes.values()) {
            if (b.plane()) continue;
            double[] l = at.get(b.part).inverse().point(p[0] + q.n[0] * 0.005, p[1] + q.n[1] * 0.005, p[2] + q.n[2] * 0.005);
            if (l[0] > b.lx() - b.grow && l[0] < b.lx() + b.w + b.grow && l[1] > b.ly() - b.grow && l[1] < b.ly() + b.h + b.grow
                && l[2] > b.lz() - b.grow && l[2] < b.lz() + b.d + b.grow) return true;
        }
        return false;
    }
}
