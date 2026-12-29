package voices;

import java.util.Random;

/** Samples, and what can be done to them. All methods change this sound and return it, except where they say otherwise. */
final class Sound {
    static final int RATE = 32000;

    private final Random random;
    double[] s;

    Sound(double[] s, Random random) {
        this.s = s;
        this.random = random;
    }

    double seconds() { return s.length / (double) RATE; }

    /** Brings the strongest moment to 1, so that parts can be mixed by numbers that mean something. */
    Sound even() {
        double peak = 1e-9;
        for (double x : s) peak = Math.max(peak, Math.abs(x));
        return times(1 / peak);
    }

    Sound times(double factor) {
        for (int i = 0; i < s.length; i++) s[i] *= factor;
        return this;
    }

    /** Mixes in another sound, brought to this strength, so many seconds after the start. */
    Sound add(double at, double strength, Sound other) {
        int from = (int) (at * RATE);
        if (from + other.s.length > s.length) s = java.util.Arrays.copyOf(s, from + other.s.length);
        other.even();
        for (int i = 0; i < other.s.length; i++) s[from + i] += strength * other.s[i];
        return this;
    }

    Sound loud(String curve) {
        Curve c = Curve.of(curve);
        for (int i = 0; i < s.length; i++) s[i] *= c.at(i / (double) s.length);
        return this;
    }

    /** Swells and ebbs this often a second, for wings, purring and panting. Each time is a little different. */
    Sound pulse(double rate, double depth) {
        double phase = 0, speed = 1, strength = 1;
        for (int i = 0; i < s.length; i++) {
            phase += rate * speed / RATE;
            if (phase >= 1) {
                phase -= 1;
                speed = 1 + 0.12 * random.nextGaussian();
                strength = 1 - 0.3 * random.nextDouble();
            }
            double up = Math.sin(Math.PI * phase);
            s[i] *= 1 - depth + depth * strength * up * up;
        }
        return this;
    }

    /** Lets through what lies above, or below, this many hertz. */
    Sound high(double hertz) { return filter(hertz, true); }
    Sound low(double hertz) { return filter(hertz, false); }

    private Sound filter(double hertz, boolean high) {
        double g = Math.tan(Math.PI * hertz / RATE), k = 1.414, a = 1 / (1 + g * (g + k)), one = 0, two = 0;
        for (int i = 0; i < s.length; i++) {
            double top = (s[i] - (g + k) * one - two) * a, band = g * top + one, bottom = g * band + two;
            one = g * top + band;
            two = g * band + bottom;
            s[i] = high ? top : bottom;
        }
        return this;
    }

    /** Overdrives it, which adds harmonics: a roar that is more than the throat can take. */
    Sound drive(double amount) {
        even();
        for (int i = 0; i < s.length; i++) s[i] = Math.tanh(s[i] * amount) / Math.tanh(amount);
        return this;
    }

    /** Lets a deep sound be heard on small loudspeakers too: its own overtones between 450 and 1200 Hz, made stronger. @param amount 1 for three times the deep part */
    Sound overtones(double amount) {
        Sound middle = new Sound(s.clone(), random).drive(5).high(450).high(450).low(1200).even();
        even();
        for (int i = 0; i < s.length; i++) s[i] = 0.35 * s[i] + amount * middle.s[i];
        return this;
    }

    /** Heard through a helmet: the sound bounces between iron walls a hand apart, and little of the brightness gets out. */
    Sound mask(double amount) {
        even();
        double[] in = s.clone();
        for (double ms : new double[] {0.53, 0.87, 1.31}) {
            int delay = (int) (ms * RATE / 1000);
            double[] back = new double[s.length];
            for (int i = 0; i < s.length; i++) {
                back[i] = in[i] + (i >= delay ? 0.72 * back[i - delay] : 0);
                s[i] += amount * back[i] * 0.5;
            }
        }
        return low(5500);
    }

    /** The echo of a big chest or a wide place, dying away in this many seconds. */
    Sound echo(double seconds, double amount) {
        even();
        int tail = (int) (seconds * RATE);
        double[] in = s, wet = new double[s.length + tail];
        for (int ms : new int[] {29, 37, 43, 53}) {
            int delay = ms * RATE / 1000;
            double keep = Math.pow(0.001, ms / 1000.0 / seconds), dull = 0;
            double[] line = new double[wet.length];
            for (int i = 0; i < wet.length; i++) {
                dull += ((i >= delay ? line[i - delay] : 0) - dull) * 0.45;
                line[i] = (i < in.length ? in[i] : 0) + keep * dull;
                if (i >= delay) wet[i] += line[i - delay] * 0.35;
            }
        }
        s = java.util.Arrays.copyOf(in, wet.length);
        for (int i = 0; i < s.length; i++) s[i] += amount * wet[i];
        return this;
    }

    /** The most that may be in the bass, in decibels: a tone that small loudspeakers swallow would boom on headphones. */
    private static final double LOUDEST = -11;
    /** Silence before the sound, half a block of the encoder. A hard start would otherwise leave noise in the first sample, a click. */
    private static final int LEAD = 512;

    /** Ready to be written: this loud (see {@link Measure#loudness}) unless the bass forbids it, never above the peak, and silent at both ends. */
    float[] finish(double loudness) {
        high(60);
        int start = RATE / 500, end = Math.min(s.length / 4, RATE / 40);
        for (int i = 0; i < start; i++) s[i] *= i / (double) start;
        for (int i = 0; i < end; i++) s[s.length - 1 - i] *= i / (double) end;
        even();
        float[] out = new float[LEAD + s.length];
        // Two rounds, because the bent peaks of a loud sound take some of its loudness away.
        double gain = 1;
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < s.length; i++) out[LEAD + i] = (float) bend(s[i] * gain);
            if (round < 2) gain *= Math.pow(10, Math.min(loudness - Measure.loudness(out), LOUDEST - Measure.level(out)) / 20);
        }
        return out;
    }

    /** Leaves everything up to a half alone and bends what is louder, so that nothing passes 0.75: the coding noise comes on top and must not clip either. */
    private static double bend(double x) {
        double size = Math.abs(x);
        return size < 0.5 ? x : Math.signum(x) * (0.5 + 0.25 * Math.tanh((size - 0.5) / 0.25));
    }
}