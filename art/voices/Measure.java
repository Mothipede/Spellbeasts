package voices;

import java.awt.image.BufferedImage;

/** Numbers and pictures of a sound, for whoever can't listen to it. */
final class Measure {
    private static final int WINDOW = 1024;
    /** Bands and moments of {@link #shape}. */
    private static final int BANDS = 18, MOMENTS = 8;

    /** The loudest fifth of a second in decibels, with the ear's weights (A), 0 for a full tone at 1 kHz. */
    static double loudness(float[] s) { return loudest(s, true); }

    /** The same without the weights, so that the bass counts in full. */
    static double level(float[] s) { return loudest(s, false); }

    private static double loudest(float[] s, boolean ear) {
        double[][] power = spectra(s, 512);
        int run = Math.max(1, Sound.RATE / 5 / 512);
        double[] each = new double[power.length];
        for (int i = 0; i < power.length; i++) for (int k = 1; k < WINDOW / 2; k++) each[i] += power[i][k] * (ear ? weight(k * Sound.RATE / (double) WINDOW) : 1);
        double best = 0;
        for (int i = 0; i < each.length; i++) {
            double sum = 0;
            for (int j = i; j < Math.min(i + run, each.length); j++) sum += each[j];
            best = Math.max(best, sum / run);
        }
        return 10 * Math.log10(best + 1e-12);
    }

    private static double weight(double f) {
        double q = f * f, a = 12194.0 * 12194 * q * q / ((q + 424.36) * Math.sqrt((q + 11599.29) * (q + 544496.41)) * (q + 12194.0 * 12194)) * 1.2589;
        return a * a;
    }

    static double peak(float[] s) {
        double peak = 0;
        for (float x : s) peak = Math.max(peak, Math.abs(x));
        return peak;
    }

    /** Pitch at the loudest moment in hertz, or 0 where there is none, as in a hiss. */
    static int pitch(float[] s) {
        int size = Math.min(2560, s.length / 2), from = 0;
        double best = 0;
        for (int i = 0; i + 2 * size <= s.length; i += 256) {
            double sum = 0;
            for (int k = i; k < i + size; k++) sum += s[k] * s[k];
            if (sum > best) { best = sum; from = i; }
        }
        double[] match = new double[size];
        double top = 0;
        for (int lag = Sound.RATE / 4000; lag < size && from + size + lag <= s.length; lag++) {
            double sum = 0, a = 1e-9, b = 1e-9;
            for (int k = from; k < from + size; k++) { sum += s[k] * s[k + lag]; a += s[k] * s[k]; b += s[k + lag] * s[k + lag]; }
            match[lag] = sum / Math.sqrt(a * b);
            if (lag > Sound.RATE / 4000 + 1 && match[lag - 1] > match[lag] && match[lag - 1] >= match[lag - 2]) top = Math.max(top, match[lag - 1]);
        }
        if (top < 0.45) return 0;
        // The first peak that is nearly as good as the best: later ones are the same pitch, counted double.
        for (int lag = Sound.RATE / 4000 + 2; lag < size; lag++) {
            if (match[lag - 1] > 0.94 * top && match[lag - 1] >= match[lag] && match[lag - 1] >= match[lag - 2]) return Math.round((float) Sound.RATE / (lag - 1));
        }
        return 0;
    }

    /** How a sound is spread over low and high, from start to end, without its loudness: two of these can be compared. */
    static double[] shape(float[] s) {
        double[][] power = spectra(s, 256);
        double[] shape = new double[BANDS * MOMENTS];
        for (int i = 0; i < power.length; i++) for (int k = 2; k < WINDOW / 2; k++) {
            int band = (int) (BANDS * Math.log(k / 2.0) / Math.log(WINDOW / 4.0));
            shape[i * MOMENTS / power.length * BANDS + band] += power[i][k] / power.length;
        }
        double top = 1e-12;
        for (double x : shape) top = Math.max(top, x);
        for (int i = 0; i < shape.length; i++) shape[i] = Math.max(-40, 10 * Math.log10(shape[i] / top + 1e-9));
        return shape;
    }

    /** Decibels between two shapes, on average. */
    static double distance(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += Math.abs(a[i] - b[i]);
        return sum / a.length;
    }

    /** Time to the right, 3 pixels for 16 ms, and pitch upwards from 60 Hz to 16 kHz with a line at each 100, 1000 and 10000. */
    static BufferedImage picture(float[] s) {
        double[][] power = spectra(s, 256);
        BufferedImage image = new BufferedImage(Math.max(120, power.length * 3 / 2), 150, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < image.getWidth(); x++) for (int y = 0; y < 150; y++) {
            double hertz = 60 * Math.pow(16000 / 60.0, (149 - y) / 150.0), step = Math.pow(16000 / 60.0, 1 / 150.0), level = 0;
            int i = x * 2 / 3, low = (int) (hertz * WINDOW / Sound.RATE), high = Math.min(WINDOW / 2, (int) (hertz * step * WINDOW / Sound.RATE) + 1);
            if (i < power.length) for (int k = low; k < high; k++) level = Math.max(level, power[i][k]);
            double bright = Math.clamp((10 * Math.log10(level + 1e-12) + 85) / 65, 0, 1);
            int red = (int) (255 * Math.min(1, bright * 1.6)), green = (int) (255 * bright * bright), blue = (int) (110 * (1 - bright) * Math.min(1, bright * 4));
            for (int line = 100; line <= 10000; line *= 10) if (hertz <= line && hertz * step > line) blue = 160;
            image.setRGB(x, y, red << 16 | green << 8 | blue);
        }
        return image;
    }

    /** The power in each frequency, for one window after the other. A full tone has 1 in all. */
    private static double[][] spectra(float[] s, int hop) {
        double[][] all = new double[Math.max(1, s.length / hop)][];
        for (int i = 0; i < all.length; i++) {
            double[] re = new double[WINDOW], im = new double[WINDOW], power = new double[WINDOW / 2];
            for (int k = 0; k < WINDOW; k++) {
                int at = i * hop + k - WINDOW / 2 + hop / 2;
                if (at >= 0 && at < s.length) re[Integer.reverse(k) >>> 22] = s[at] * (0.5 - 0.5 * Math.cos(2 * Math.PI * k / WINDOW));
            }
            for (int half = 1; half < WINDOW; half *= 2) for (int k = 0; k < half; k++) {
                double c = Math.cos(Math.PI * k / half), d = -Math.sin(Math.PI * k / half);
                for (int a = k; a < WINDOW; a += 2 * half) {
                    int b = a + half;
                    double x = re[b] * c - im[b] * d, y = re[b] * d + im[b] * c;
                    re[b] = re[a] - x; im[b] = im[a] - y; re[a] += x; im[a] += y;
                }
            }
            for (int k = 0; k < WINDOW / 2; k++) power[k] = (re[k] * re[k] + im[k] * im[k]) * 16 / 1.5 / WINDOW / WINDOW;
            all[i] = power;
        }
        return all;
    }

    private Measure() {}
}