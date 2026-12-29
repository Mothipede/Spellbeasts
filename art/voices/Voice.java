package voices;

import java.util.Random;

/**
 * A throat: folds that open and close, breath that rushes past them, and a mouth that colours both. The mouth is a row of
 * resonances (formants). A big body has long ones, which sit lower: that, more than the pitch, is what sounds big.
 */
final class Voice {
    /** The first four resonances of a human mouth for some vowels. "m" is a closed mouth, "r" a snarl, "A" a wide open one. */
    private static final String VOWELS = "aAeioumr";
    private static final double[][] FORMANTS = {
        {730, 1090, 2440, 3400}, {660, 1720, 2410, 3500}, {530, 1840, 2480, 3500}, {270, 2290, 3010, 3700},
        {500, 870, 2400, 3300}, {300, 870, 2240, 3200}, {250, 700, 1900, 2900}, {490, 1350, 1690, 2900}
    };
    /** The folds are drawn this many times finer than the sound, so that their sharp edge doesn't fold back into false tones. */
    private static final int FINER = 4;
    /** Above the vowels the resonances follow each other evenly, up to here. Without them a big throat would have no brightness at all. */
    private static final double HIGHEST = 11000, FIFTH = 4500, SPACING = 1050;

    private final Random random;
    private final double seconds;
    private Curve pitch = Curve.of("120"), loud = Curve.of("0:0 .1:1 .7:.8 1:0"), breath = Curve.of(".1");
    private double unsteady = 0.02, growl, tense = 0.5, size = 1;
    private String vowels = "a";

    Voice(Random random, double seconds) {
        this.random = random;
        this.seconds = seconds * (1 + 0.1 * (2 * random.nextDouble() - 1));
    }

    /** Hertz. Below about 40 single beats can be heard, a croak. */
    Voice pitch(String curve) { pitch = Curve.of(curve).vary(random, 0.06); return this; }
    Voice loud(String curve) { loud = Curve.of(curve); return this; }
    /** Rushing air beside the tone, 1 for as strong as the tone. */
    Voice breath(String curve) { breath = Curve.of(curve).vary(random, 0.1); return this; }
    /** How much the pitch wanders and each beat differs from the last. 0.02 is a healthy animal, 0.1 a broken voice. */
    Voice unsteady(double share) { unsteady = share; return this; }
    /** 0 to 1: every second beat is weaker, and the whole flutters. That makes a tone rough. */
    Voice growl(double amount) { growl = amount; return this; }
    /** 0 is a soft hum, 1 a pressed buzz. */
    Voice tense(double amount) { tense = amount; return this; }
    /** @param size length of the throat, 1 for a human; @param vowels what the mouth does from start to end, as letters */
    Voice mouth(double size, String vowels) { this.size = size; this.vowels = vowels; return this; }

    Sound sound() {
        int n = (int) (seconds * Sound.RATE);
        double[] out = new double[n];
        double phase = 0, beat = 1, period = 1, tilt = 0, wander = 0, wanderTo = 0;
        boolean odd = false;
        double soften = 1 - Math.exp(-2 * Math.PI * (500 + 6000 * tense * tense) / (Sound.RATE * FINER)), open = 0.8 - 0.4 * tense;
        int count = 5 + (int) Math.max(0, (HIGHEST * size - FIFTH) / SPACING);
        double[] last = new double[count], before = new double[count];
        double[][] filter = new double[count][3];
        for (int i = 0; i < n; i++) {
            double t = i / (double) n;
            // The slow wandering of a living voice: a new aim eight times a second.
            if (i % (Sound.RATE / 8) == 0) wanderTo = random.nextGaussian() * unsteady;
            wander += (wanderTo - wander) * 0.001;
            double step = pitch.at(t) * (1 + wander) / (Sound.RATE * FINER), tone = 0;
            for (int k = 0; k < FINER; k++) {
                phase += step * period;
                if (phase >= 1) {
                    phase -= 1;
                    odd = !odd;
                    period = 1 + unsteady * 0.5 * random.nextGaussian();
                    beat = Math.max(0, (odd ? 1 : 1 - 0.7 * growl) * (1 + (unsteady * 2 + growl * 0.25) * random.nextGaussian()));
                }
                // The folds push air, and shut with a snap.
                double x = phase / open, flow = x < 1 ? x * (2 - 3 * x) : 0;
                tilt += (flow * beat - tilt) * soften;
                tone += tilt / FINER;
            }
            double flutter = 1 - growl * 0.35 * (1 + Math.sin(2 * Math.PI * 27 * (1 + 4 * wander) * i / Sound.RATE));
            double air = random.nextGaussian() * 0.25 * breath.at(t) * (phase < open ? 1 : 0.5);
            double s = tone * flutter + air;
            if (i % 32 == 0) tune(filter, t);
            for (int f = 0; f < count; f++) {
                double y = filter[f][0] * s + filter[f][1] * last[f] + filter[f][2] * before[f];
                before[f] = last[f];
                last[f] = s = y;
            }
            out[i] = s * loud.at(t);
        }
        return new Sound(out, random).high(40);
    }

    /** Sets the resonances for this moment: between two letters the mouth is between their shapes. */
    private void tune(double[][] filter, double t) {
        double place = t * (vowels.length() - 1);
        int i = Math.min((int) place, Math.max(0, vowels.length() - 2));
        double[] from = FORMANTS[VOWELS.indexOf(vowels.charAt(i))], to = FORMANTS[VOWELS.indexOf(vowels.charAt(Math.min(i + 1, vowels.length() - 1)))];
        for (int f = 0; f < filter.length; f++) {
            double hertz = (f < 4 ? from[f] + (to[f] - from[f]) * (place - i) : FIFTH + (f - 4) * SPACING) / size;
            hertz = Math.min(hertz, 14500);
            double wide = 60 + 0.07 * hertz, r = Math.exp(-Math.PI * wide / Sound.RATE);
            filter[f][2] = -r * r;
            filter[f][1] = 2 * r * Math.cos(2 * Math.PI * hertz / Sound.RATE);
            filter[f][0] = 1 - filter[f][1] - filter[f][2];
        }
    }
}