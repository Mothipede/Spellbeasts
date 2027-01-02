package kit;

/** A short row of colours from dark to light. Every surface is painted from one, which keeps palettes small and shadows clean. */
public record Ramp(int[] colors) {
    /** Colours as "#RRGGBB", dark first. */
    public static Ramp of(String... hex) {
        int[] c = new int[hex.length];
        for (int i = 0; i < c.length; i++) c[i] = hex(hex[i]);
        return new Ramp(c);
    }

    /** A row of so many colours that runs evenly through the named ones, dark first. For calm surfaces of one colour. */
    public static Ramp blend(int steps, String... hex) {
        int[] c = new int[steps];
        for (int i = 0; i < steps; i++) {
            double at = i * (hex.length - 1) / (double) (steps - 1);
            int from = Math.min((int) at, hex.length - 2), a = hex(hex[from]), b = hex(hex[from + 1]);
            for (int shift = 0; shift <= 16; shift += 8) c[i] |= (int) Math.round((a >> shift & 255) * (1 - at + from) + (b >> shift & 255) * (at - from)) << shift;
            c[i] |= 0xFF000000;
        }
        return new Ramp(c);
    }

    /** "#RRGGBB" as a solid colour. */
    public static int hex(String s) { return 0xFF000000 | Integer.parseInt(s.substring(1), 16); }

    /** The colour for a brightness from 0 to 1; values outside are held at the ends. */
    public int at(double tone) { return colors[(int) Math.clamp(Math.floor(tone * colors.length), 0, colors.length - 1)]; }

    /** A step of the ramp by number, 0 being the darkest. */
    public int step(int i) { return colors[Math.clamp(i, 0, colors.length - 1)]; }
}
