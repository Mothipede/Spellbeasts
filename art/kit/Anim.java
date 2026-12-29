package kit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One animation. Times are ticks, rotations degrees, moves pixels with y up, scales factors.
 *
 * <p>Lines in the model file:
 * <pre>
 * anim lunge 40 marks=14,8,18                            (and "look=guard" when only that look does it, "over=walk" when it is added to another)
 *   body rot 0:0,0,0 14:10,0,0 18:-15,0,0/l 40:0,0,0     ("/l" goes to that key in a straight line, the rest is smooth)
 *   head pos 0:0,0,0 14:0,-2,3 40:0,0,0
 *   tail wave rot 0,20,0 phase=0.25 bias=10,0,0 times=2   (a sine, for loops; from=24 to=52 keeps it to those ticks,
 *                                                           added to the part's other line)
 *   leg_front_r same leg_front_l shift=10                 (the other side: copied, mirrored, later by some ticks)
 * </pre>
 */
public final class Anim {
    public enum Kind { ROT, POS, SCALE }

    public record Key(double t, double x, double y, double z, boolean linear) { }

    public record Channel(String part, Kind kind, List<Key> keys) { }

    public String name;
    public double length;
    public boolean loop;
    public int[] marks = {};
    /** The look that makes this movement, when several share a model; null for the usual one. */
    public String look;
    /** Whether it comes from another model file, whose generated Java already holds it. */
    public boolean borrowed;
    /** The movement this one is played on top of, or null. */
    public String over;
    public final List<Channel> channels = new ArrayList<>();

    void addLine(String part, String[] t) {
        int i = 1;
        if (t[1].equals("same")) {
            double shift = option(t, "shift", 0);
            boolean flip = !t[t.length - 1].equals("noflip");
            boolean found = false;
            for (Channel c : List.copyOf(channels)) if (c.part.equals(t[2])) { channels.add(copy(c, part, shift, flip)); found = true; }
            if (!found) throw new IllegalArgumentException("nothing to copy from " + t[2]);
            return;
        }
        boolean wave = t[1].equals("wave");
        if (wave) i++;
        Channel c = new Channel(part, Kind.valueOf(t[i++].toUpperCase()), new ArrayList<>());
        double from = option(t, "from", 0), to = option(t, "to", length);
        boolean late = from > 0, early = to < length;
        if (!late && !early) for (Channel other : channels) if (other.part.equals(part) && other.kind == c.kind) throw new IllegalArgumentException(part + " has two " + c.kind + " lines");
        if (wave) {
            double[] amp = vec(t[i]), bias = vec(word(t, "bias", c.kind == Kind.SCALE ? "1,1,1" : "0,0,0"));
            double phase = option(t, "phase", 0), times = option(t, "times", 1);
            double[] still = c.kind == Kind.SCALE ? new double[] {1, 1, 1} : new double[3];
            int n = (int) Math.round(8 * times);
            if (late) c.keys.add(new Key(0, still[0], still[1], still[2], false));
            for (int k = 0; k <= n; k++) {
                double s = Math.sin((k / (double) n * times + phase) * Math.PI * 2);
                boolean rest = k == 0 && late || k == n && early;
                double[] v = new double[3];
                for (int d = 0; d < 3; d++) v[d] = rest ? still[d] : bias[d] + amp[d] * s;
                c.keys.add(new Key(from + (to - from) * k / n, v[0], v[1], v[2], false));
            }
        } else {
            c.keys.addAll(keys(t, i, length));
        }
        channels.add(c);
    }

    /** Reads keys like {@code 14:10,0,0} or {@code 18:-15,0,0/l} from one word onwards. */
    static List<Key> keys(String[] t, int from, double length) {
        List<Key> keys = new ArrayList<>();
        for (int i = from; i < t.length && t[i].indexOf('=') < 0; i++) {
            boolean linear = t[i].endsWith("/l");
            String[] kv = (linear ? t[i].substring(0, t[i].length() - 2) : t[i]).split(":");
            double[] v = vec(kv[1]);
            double time = Model.num(kv[0]);
            if (!keys.isEmpty() && time <= keys.getLast().t) throw new IllegalArgumentException("keys out of order at " + kv[0]);
            if (time > length) throw new IllegalArgumentException("key after the end at " + kv[0]);
            keys.add(new Key(time, v[0], v[1], v[2], linear));
        }
        return keys;
    }

    /** The value of a {@code name=value} word, or a stand-in when it isn't given. */
    static String word(String[] t, String name, String otherwise) {
        for (String w : t) if (w.startsWith(name + "=")) return w.substring(name.length() + 1);
        return otherwise;
    }

    /** The same for a number. */
    static double option(String[] t, String name, double otherwise) { return Model.num(word(t, name, Double.toString(otherwise))); }

    /** Reads "x,y,z". */
    static double[] vec(String s) {
        String[] p = s.split(",");
        if (p.length != 3) throw new IllegalArgumentException("needs three numbers: " + s);
        return new double[] {Model.num(p[0]), Model.num(p[1]), Model.num(p[2])};
    }

    private Channel copy(Channel c, String part, double shift, boolean flip) {
        Channel r = new Channel(part, c.kind, new ArrayList<>());
        double f = flip && c.kind != Kind.SCALE ? -1 : 1;
        if (shift == 0) {
            for (Key k : c.keys) r.keys.add(mirrored(k, k.t, c.kind, f));
            return r;
        }
        List<Double> times = new ArrayList<>(List.of(0.0, length));
        for (Key k : c.keys) {
            double t = (k.t + shift) % length;
            if (t > 0.01 && t < length - 0.01) times.add(t);
        }
        times.sort(null);
        double last = -1;
        for (double t : times) {
            if (t - last < 0.01) continue;
            last = t;
            double[] v = sample(c, ((t - shift) % length + length) % length);
            r.keys.add(mirrored(new Key(t, v[0], v[1], v[2], false), t, c.kind, f));
        }
        return r;
    }

    private static Key mirrored(Key k, double t, Kind kind, double f) {
        return kind == Kind.POS ? new Key(t, k.x * f, k.y, k.z, k.linear) : new Key(t, k.x, k.y * f, k.z * f, k.linear);
    }

    /** The same arithmetic as the game's KeyframeAnimation. */
    public static double[] sample(Channel c, double time) {
        List<Key> k = c.keys;
        int i = 0;
        while (i < k.size() && time > k.get(i).t) i++;
        int a = Math.max(0, i - 1), b = Math.min(k.size() - 1, a + 1);
        Key ka = k.get(a), kb = k.get(b);
        double f = a == b ? 0 : Math.clamp((time - ka.t) / (kb.t - ka.t), 0, 1);
        if (kb.linear) return new double[] {ka.x + (kb.x - ka.x) * f, ka.y + (kb.y - ka.y) * f, ka.z + (kb.z - ka.z) * f};
        Key p = k.get(Math.max(0, a - 1)), n = k.get(Math.min(k.size() - 1, b + 1));
        return new double[] {catmull(f, p.x, ka.x, kb.x, n.x), catmull(f, p.y, ka.y, kb.y, n.y), catmull(f, p.z, ka.z, kb.z, n.z)};
    }

    private static double catmull(double f, double a, double b, double c, double d) {
        return 0.5 * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f * f + (3 * b - a - 3 * c + d) * f * f * f);
    }

    /** The pose at a time in ticks, starting again when it loops: part name to {rx, ry, rz, x, y, z, sx-1, sy-1, sz-1}. */
    public Map<String, double[]> at(double time) { return poseOnce(loop ? time % length : time); }

    /** The pose at a time from start to end, the end itself included. */
    Map<String, double[]> poseOnce(double time) {
        Map<String, double[]> pose = new HashMap<>();
        for (Channel c : channels) {
            double[] v = sample(c, time), p = pose.computeIfAbsent(c.part, n -> new double[9]);
            int o = c.kind.ordinal() * 3;
            for (int i = 0; i < 3; i++) p[o + i] += c.kind == Kind.SCALE ? v[i] - 1 : v[i];
        }
        return pose;
    }
}
