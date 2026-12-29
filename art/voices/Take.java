package voices;

import java.util.Random;

/** One take of a sound, and the things that can make a noise in it. The same take always comes out the same. */
final class Take {
    /** Counts from 0, so that a recipe can do something else in each take. */
    final int number;
    private final Random random;

    Take(String name, int number) {
        this.number = number;
        // Mixed well, because seeds that follow each other start with nearly the same number.
        random = new Random((name.hashCode() * 31L + number) * 0x9E3779B97F4A7C15L);
    }

    /** One of these, by the number of the take. */
    String pick(String... choices) { return choices[number % choices.length]; }

    double pick(double... choices) { return choices[number % choices.length]; }

    /** This, up to a tenth more or less. */
    double about(double value) { return value * (0.9 + 0.2 * random.nextDouble()); }

    /** A throat, about this long. */
    Voice voice(double seconds) { return new Voice(random, seconds); }

    Sound silence(double seconds) { return new Sound(new double[(int) (seconds * Sound.RATE)], random); }

    /** Rushing air, grit or water. @param centre hertz over time; @param narrow 1 for a wide rush, 10 for almost a whistle */
    Sound noise(double seconds, String centre, double narrow, String loud) {
        double[] s = new double[(int) (seconds * Sound.RATE)];
        Curve hertz = Curve.of(centre).vary(random, 0.08);
        double one = 0, two = 0;
        for (int i = 0; i < s.length; i++) {
            double g = Math.tan(Math.PI * Math.min(hertz.at(i / (double) s.length), 14000) / Sound.RATE), k = 1 / narrow;
            double top = (random.nextGaussian() - (g + k) * one - two) / (1 + g * (g + k)), band = g * top + one, bottom = g * band + two;
            one = g * top + band;
            two = g * band + bottom;
            s[i] = band;
        }
        return new Sound(s, random).loud(loud);
    }

    /** Struck metal, bone or glass: tones that don't fit together, the high ones gone first. @param tones as multiples of the first */
    Sound ring(double seconds, double hertz, String tones) {
        double[] s = new double[(int) (seconds * Sound.RATE)];
        for (String word : tones.split(" ")) {
            double tone = Double.parseDouble(word), f = hertz * tone * (1 + 0.01 * random.nextGaussian()), start = random.nextDouble() * 6.28;
            if (f > 14000) continue;
            for (int i = 0; i < s.length; i++) {
                double t = i / (double) Sound.RATE;
                s[i] += Math.sin(start + 2 * Math.PI * f * t) * Math.exp(-5 * t / seconds * Math.sqrt(tone)) / Math.sqrt(tone);
            }
        }
        return new Sound(s, random);
    }

    /** Something heavy lands: a tone that drops at once, and dull grit on top. */
    Sound thud(double seconds, double hertz) {
        double[] s = new double[(int) (seconds * Sound.RATE)];
        double phase = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) Sound.RATE;
            phase += hertz * (1 + 1.5 * Math.exp(-t * 30)) / Sound.RATE;
            s[i] = Math.sin(2 * Math.PI * phase) * Math.exp(-5 * t / seconds);
        }
        return new Sound(s, random).add(0, 0.5, noise(seconds * 0.5, "0:900 1:200", 0.7, "0:1 .2:.4 1:0").low(2500));
    }

    /** Single snaps at random moments: fire, joints, teeth, claws. @param rate snaps in a second */
    Sound snaps(double seconds, double rate, double hertz, String loud) {
        Sound all = silence(seconds + 0.05);
        for (double at = 0; at < seconds; at -= Math.log(1 - random.nextDouble()) / rate) {
            all.add(at, 0.3 + 0.7 * random.nextDouble(), noise(0.012 + 0.02 * random.nextDouble(), "" + about(hertz), 2.5, "0:1 .3:.3 1:0"));
        }
        return all.loud(loud);
    }
}