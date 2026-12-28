package kit;

import java.util.List;
import java.util.Map;

/**
 * Keeps a part turned the way it should be in the world, whatever carries it: a shield that faces forward on a bent arm, a head
 * that looks ahead while the back heaves. Written as {@code guard_shield hold 0:0,0,0 14:10,0,0}, with keys as for "rot", counted
 * from the way the part stands at rest. The result is an ordinary turn of the part.
 */
final class Steady {
    private Steady() { }

    /** A part and its line in the model file. */
    record Order(Model.Part part, String[] line) { }

    /** Works out the held parts of an animation in the order they were written, so one may carry the next. */
    static void solve(Model model, Anim anim, List<Order> orders) {
        Xf flip = Xf.scale(-1, -1, 1); // from the file's axes to the game's, and back
        Map<Model.Part, Xf> rest = model.transforms(Map.of());
        for (Order o : orders) {
            Model.Part part = o.part;
            Anim.Channel wish = new Anim.Channel(part.name, Anim.Kind.ROT, Anim.keys(o.line, 2, anim.length));
            int steps = (int) Math.ceil(anim.length);
            double[][] turns = new double[steps + 1][];
            double[] last = {part.rx, part.ry, part.rz};
            for (int i = 0; i <= steps; i++) {
                double[] w = Anim.sample(wish, i);
                Xf goal = flip.mul(Xf.rotZYX(Math.toRadians(w[0]), Math.toRadians(w[1]), Math.toRadians(w[2]))).mul(flip).mul(rest.get(part));
                double[] m = model.transforms(anim.poseOnce(i)).get(part.parent).inverse().mul(goal).m;
                double[] turn = {Math.atan2(m[9], m[10]), Math.asin(Math.clamp(-m[8], -1, 1)), Math.atan2(m[4], m[0])};
                // The same turn can be said in many numbers. The ones nearest to the tick before keep the game from spinning the long way.
                double[] a = near(turn[0], turn[1], turn[2], last), b = near(turn[0] + Math.PI, Math.PI - turn[1], turn[2] + Math.PI, last);
                last = far(b, last) < far(a, last) ? b : a;
                turn = last;
                turns[i] = new double[] {turn[0] - part.rx, turn[1] - part.ry, turn[2] - part.rz};
            }
            Legs.write(anim, part, turns);
        }
    }

    /** Three angles in degrees, each moved by whole turns to lie as near as it can to the last ones. */
    private static double[] near(double x, double y, double z, double[] last) {
        double[] a = {x, y, z};
        for (int k = 0; k < 3; k++) a[k] = last[k] + Math.IEEEremainder(Math.toDegrees(a[k]) - last[k], 360);
        return a;
    }

    private static double far(double[] a, double[] b) { return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]); }
}
