package voices;

import java.util.Random;

/** A line through points such as {@code "0:120 .3:180 1:90"}: how far through the sound, and the value there. One number alone stays the same. */
final class Curve {
    private final double[] at, value;

    private Curve(double[] at, double[] value) {
        this.at = at;
        this.value = value;
    }

    static Curve of(String text) {
        String[] points = text.trim().split("\\s+");
        double[] at = new double[points.length], value = new double[points.length];
        for (int i = 0; i < points.length; i++) {
            String[] point = points[i].split(":");
            at[i] = point.length == 1 ? 0 : Double.parseDouble(point[0]);
            value[i] = Double.parseDouble(point[point.length - 1]);
        }
        return new Curve(at, value);
    }

    /** The same line, sung a little differently: every value is off by up to this share, and all of them together too. */
    Curve vary(Random random, double share) {
        double[] other = value.clone();
        double all = 1 + share * (2 * random.nextDouble() - 1);
        for (int i = 0; i < other.length; i++) other[i] *= all * (1 + share * (random.nextDouble() - 0.5));
        return new Curve(at, other);
    }

    /** @param t from 0 to 1 */
    double at(double t) {
        int i = 0;
        while (i < at.length && at[i] <= t) i++;
        if (i == 0) return value[0];
        if (i == at.length) return value[i - 1];
        double share = (t - at[i - 1]) / (at[i] - at[i - 1]), smooth = share * share * (3 - 2 * share);
        return value[i - 1] + (value[i] - value[i - 1]) * smooth;
    }
}