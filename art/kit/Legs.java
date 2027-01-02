package kit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bends legs so that feet stay where they are put, whatever the body does. Without it feet slide and sink in every crouch.
 *
 * <p>In the model file a leg is named once, {@code leg front_l upper lower foot}, and an animation then says what its foot does:
 * <pre>
 * foot front_l,front_r stay                          (planted, also while "whole" or the body moves)
 * foot front_l path 0:0,0,0 14:0,0,2 18:0,6,-8 ...    (moves of the foot from its resting place, y up; keys as for parts)
 * foot front_l step stride=10 lift=3 phase=0.5 duty=0.6 at=0,0,-1   (a walking step; phase is where in the cycle
 *                                                     it starts; from, to and times as for waves)
 * foot front_l path 0:0,0,0 88:0,0,2 from=20 to=80 times=4 stride=12   (the path, but steps between two ticks)
 * </pre>
 * A leg that ends in the word {@code splay} is one of a spider, scorpion or beetle: at rest it is drawn pointing forwards and
 * turned to its side with the {@code ry} of its upper part. It swings about its hip like an oar and not like a pendulum.
 * The result is written as ordinary turns of the three parts, thinned out to the keys that matter.
 */
final class Legs {
    private Legs() { }

    /** The three parts of a leg from hip to foot. */
    record Leg(Model.Part upper, Model.Part lower, Model.Part foot, boolean splayed) { }

    /** What one foot does in one animation: the words after the leg's name. */
    record Order(Leg leg, String[] words) { }

    /** Where a foot is at a moment: offset from rest in pixels, y up, and how far the toes tip down in degrees. */
    private record Place(double x, double y, double z, double tip) { }

    /** Parts that belong to a leg, checked to hang on each other. */
    static Leg leg(Model m, String[] t) {
        Leg l = new Leg(Model.need(m.parts, t[2]), Model.need(m.parts, t[3]), Model.need(m.parts, t[4]), t.length > 5 && t[5].equals("splay"));
        if (l.lower.parent != l.upper || l.foot.parent != l.lower || l.upper.parent == null) throw new IllegalArgumentException("a leg is three parts, each inside the last");
        return l;
    }

    /** Works out all feet of an animation, once every other channel is known. */
    static void solve(Model model, Anim anim, List<Order> orders) {
        Map<Model.Part, Xf> rest = model.transforms(Map.of());
        for (Order o : orders) {
            int steps = (int) Math.ceil(anim.length);
            double[][][] turns = new double[3][steps + 1][];
            for (int i = 0; i <= steps; i++) {
                double[][] r = bend(model, rest, anim.poseOnce(i), o.leg, place(o.words, anim, i));
                for (int k = 0; k < 3; k++) turns[k][i] = r[k];
            }
            Model.Part[] parts = {o.leg.upper, o.leg.lower, o.leg.foot};
            for (int k = 0; k < 3; k++) write(anim, parts[k], turns[k]);
        }
    }

    /** Adds the turns of a part, one for each tick, to an animation: only the keys that matter, or nothing if it never turns. */
    static void write(Anim anim, Model.Part part, double[][] turns) {
        int steps = turns.length - 1;
        List<Anim.Key> keys = new ArrayList<>();
        thin(turns, 0, steps, keys);
        if (keys.size() > 1 || !same(turns[0], turns[steps])) keys.add(key(turns, steps));
        else if (same(turns[0], new double[3])) return;
        anim.channels.add(new Anim.Channel(part.name, Anim.Kind.ROT, keys));
    }

    /** Whether two turns are too close to tell apart. */
    private static boolean same(double[] a, double[] b) {
        return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]) < 0.05;
    }

    private static Anim.Key key(double[][] v, int i) { return new Anim.Key(i, v[i][0], v[i][1], v[i][2], true); }

    /** Adds the keys from one tick up to but without another, leaving out those a straight line would hit within a degree. */
    private static void thin(double[][] v, int from, int to, List<Anim.Key> keys) {
        double worst = 1;
        int at = -1;
        for (int i = from + 1; i < to; i++) {
            double f = (i - from) / (double) (to - from), off = 0;
            for (int k = 0; k < 3; k++) off = Math.max(off, Math.abs(v[from][k] + (v[to][k] - v[from][k]) * f - v[i][k]));
            if (off > worst) { worst = off; at = i; }
        }
        if (at < 0) { keys.add(key(v, from)); return; }
        thin(v, from, at, keys);
        thin(v, at, to, keys);
    }

    /** Reads an order for one moment. */
    private static Place place(String[] w, Anim anim, double t) {
        switch (w[0]) {
            case "stay": return new Place(0, 0, 0, 0);
            case "path": {
                double[] p = Anim.sample(new Anim.Channel("", Anim.Kind.POS, Anim.keys(w, 1, anim.length)), t);
                Place path = new Place(p[0], p[1], p[2], Math.clamp(p[1] * 6, 0, 35));
                return Anim.word(w, "times", null) == null ? path : step(w, anim, t, path);
            }
            case "step": return step(w, anim, t, new Place(0, 0, 0, 0));
            default: throw new IllegalArgumentException("a foot can stay, path or step, not " + w[0]);
        }
    }

    /** One moment of a walk. When the walk is only a part of the animation, it takes three ticks to leave the other place and three to get back. */
    private static Place step(String[] w, Anim anim, double t, Place other) {
        double stride = Anim.option(w, "stride", 8), lift = Anim.option(w, "lift", 3), duty = Anim.option(w, "duty", 0.6);
        double[] at = Anim.vec(Anim.word(w, "at", "0,0,0"));
        double from = Anim.option(w, "from", 0), to = Anim.option(w, "to", anim.length);
        double p = ((t - from) / (to - from) * Anim.option(w, "times", 1) + Anim.option(w, "phase", 0) + 1) % 1;
        double y = at[1], z = at[2] + stride * (p / duty - 0.5), tip = 0;
        if (p >= duty) {
            double s = (p - duty) / (1 - duty);
            y += lift * Math.sin(Math.PI * s);
            z = at[2] + stride * 0.5 * Math.cos(Math.PI * s);
            tip = 30 * Math.sin(Math.PI * Math.min(1, s * 1.3));
        }
        double f = (from > 0 ? Math.clamp((t - from) / 3, 0, 1) : 1) * (to < anim.length ? Math.clamp((to - t) / 3, 0, 1) : 1);
        return new Place(other.x + (at[0] - other.x) * f, other.y + (y - other.y) * f, other.z + (z - other.z) * f, other.tip + (tip - other.tip) * f);
    }
    /** Turns to add to the upper leg, the lower leg and the foot so that the foot's pivot gets to its place. */
    private static double[][] bend(Model model, Map<Model.Part, Xf> rest, Map<String, double[]> pose, Leg leg, Place to) {
        double[] goal = rest.get(leg.foot).point(0, 0, 0);
        goal[0] -= to.x / 16; goal[1] += to.y / 16; goal[2] += to.z / 16;
        Model.Part up = leg.upper, low = leg.lower, foot = leg.foot;
        Xf parent = model.transforms(pose).get(up.parent);
        double[] d = parent.inverse().point(goal), shift = pose.getOrDefault(up.name, new double[9]);
        d[0] -= up.ox() + shift[3]; d[1] -= up.oy() - shift[4]; d[2] -= up.oz() + shift[5];

        if (leg.splayed) return splay(d, up, low, foot);

        // Sideways first: swing the whole leg about z until the goal lies in the plane the knee bends in.
        double side = low.ox() + foot.ox(), across = Math.hypot(d[0], d[1]), y = Math.sqrt(Math.max(0, across * across - side * side)), z = d[2];
        double swing = Math.atan2(d[1], d[0]) - Math.atan2(y, side);

        double[] turns = plane(y, z, up, low, foot);
        double hip = turns[0], knee = turns[1];

        // The foot stays level, however the body is tipped.
        double[] nose = parent.dir(0, 0, -1);
        double level = Math.toRadians(up.rx + low.rx + foot.rx + to.tip) - hip - knee - Math.atan2(-nose[1], -nose[2]);
        return new double[][] {{Math.toDegrees(hip) - up.rx, 0, Math.toDegrees(swing)}, {Math.toDegrees(knee) - low.rx, 0, 0},
            {Math.toDegrees(wrap(level)) - foot.rx, 0, -Math.toDegrees(swing)}};
    }

    /** The same for a splayed leg: it turns about the upright line through its hip, and its last piece keeps its slope. */
    private static double[][] splay(double[] d, Model.Part up, Model.Part low, Model.Part foot) {
        double yaw = Math.atan2(-d[0], -d[2]);
        double[] turns = plane(d[1], -Math.hypot(d[0], d[2]), up, low, foot);
        double level = Math.toRadians(up.rx + low.rx) - turns[0] - turns[1];
        return new double[][] {{Math.toDegrees(turns[0]) - up.rx, Math.toDegrees(wrap(yaw - Math.toRadians(up.ry))), 0},
            {Math.toDegrees(turns[1]) - low.rx, 0, 0}, {Math.toDegrees(wrap(level)), 0, 0}};
    }

    /** How far hip and knee turn so that the two bones between them reach a place in their plane. */
    private static double[] plane(double y, double z, Model.Part up, Model.Part low, Model.Part foot) {
        // Of the two ways a knee can bend, the one it has at rest.
        double y1 = low.oy(), z1 = low.oz(), y2 = foot.oy(), z2 = foot.oz(), a = Math.hypot(y1, z1), b = Math.hypot(y2, z2);
        double reach = Math.clamp(Math.hypot(y, z), Math.abs(a - b) + 0.01, a + b - 0.01);
        double open = Math.acos((reach * reach - a * a - b * b) / (2 * a * b)), base = Math.atan2(z1, y1) - Math.atan2(z2, y2);
        double knee = wrap(wrap(Math.toRadians(low.rx) - base) >= 0 ? base + open : base - open);
        double ey = y1 + y2 * Math.cos(knee) - z2 * Math.sin(knee), ez = z1 + y2 * Math.sin(knee) + z2 * Math.cos(knee);
        return new double[] {wrap(Math.atan2(z, y) - Math.atan2(ez, ey)), knee};
    }

    /** Brings an angle between minus and plus half a turn. */
    private static double wrap(double a) { return Math.IEEEremainder(a, Math.PI * 2); }
}
