package kit;

import java.awt.image.BufferedImage;

/**
 * What fills the room in the fights of Quiet One and Nine Swords, in one picture of 256 x 128 pixels: an eye that opens in five
 * pictures of 48 x 32, one row for each look of Quiet One. Below them for each look a wing of 8 x 8 for the small moths and one
 * block of a beam, 16 x 16. In the last row three crescents of 48 x 16, of steel, of gold and of wind.
 */
final class Shows {
    private static final int EYE_WIDTH = 48, EYE_HEIGHT = 32, FRAMES = 5;

    /** From dark to light: the lid, the ring of the eye, what is round it, and the white. */
    private static final int[][] LOOKS = {
        {Ramp.hex("#1E1730"), Ramp.hex("#7A34CC"), Ramp.hex("#C08AFA"), Ramp.hex("#FAF3FF")},
        {Ramp.hex("#1C120C"), Ramp.hex("#E03C5C"), Ramp.hex("#FF9A9C"), Ramp.hex("#FFF0E2")},
        {Ramp.hex("#16121A"), Ramp.hex("#F0AE2C"), Ramp.hex("#FFE28A"), Ramp.hex("#FFFDF2")}};

    private Shows() { }

    static void all() {
        BufferedImage img = new BufferedImage(256, 128, BufferedImage.TYPE_INT_ARGB);
        for (int look = 0; look < LOOKS.length; look++) {
            for (int frame = 0; frame < FRAMES; frame++) {
                for (int x = 0; x < EYE_WIDTH; x++) for (int y = 0; y < EYE_HEIGHT; y++) set(img, frame * EYE_WIDTH + x, look * EYE_HEIGHT + y, eye(LOOKS[look], frame, x + 0.5 - EYE_WIDTH / 2.0, y + 0.5 - EYE_HEIGHT / 2.0));
            }
            for (int x = 0; x < 8; x++) for (int y = 0; y < 8; y++) set(img, 144 + look * 8 + x, 96 + y, wing(LOOKS[look], x, y));
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) set(img, 176 + look * 16 + x, 96 + y, beam(LOOKS[look], x, y));
        }
        int[] steel = {Ramp.hex("#2A201C"), Ramp.hex("#B4552E"), Ramp.hex("#A9B0B4"), Ramp.hex("#F4F6F4")};
        int[] wind = {Ramp.hex("#8FA3B0"), Ramp.hex("#C3D2DA"), Ramp.hex("#E4EDF1"), Ramp.hex("#FFFFFF")};
        for (int x = 0; x < 48; x++) for (int y = 0; y < 16; y++) {
            set(img, x, 112 + y, crescent(steel, x + 0.5 - 24, y + 0.5));
            set(img, 48 + x, 112 + y, crescent(LOOKS[2], x + 0.5 - 24, y + 0.5));
            set(img, 96 + x, 112 + y, crescent(wind, x + 0.5 - 24, y + 0.5));
        }
        Main.save(img, Mods.asset("textures/entity/show.png"));
    }

    private static void set(BufferedImage img, int x, int y, int colour) {
        if (colour != 0) img.setRGB(x, y, colour);
    }

    /** Two lids that draw apart, with lashes on the upper one, and a slit that gets narrower the wider it is open. */
    private static int eye(int[] c, int frame, double x, double y) {
        double open = new double[] {0.8, 3, 6.5, 10, 12}[frame], side = 1 - Math.pow(Math.abs(x) / 21, 2);
        if (side <= 0) return 0;
        double lid = open * side, far = Math.abs(y) - lid;
        boolean isLash = y < 0 && Math.floorMod((int) Math.floor(x), 6) == 2 && far < 2.6 + open / 5;
        if (far > 1.8 && !isLash) return 0;
        if (far > 0) return c[0];
        double middle = Math.hypot(x, y), slit = (3.6 - frame * 0.5) * (1 - Math.pow(y / 10.5, 2));
        if (middle < 9.6) return Math.abs(x) < slit ? x < -0.4 && y < -4 && y > -7 ? c[3] : c[0] : middle < 6 ? c[2] : middle < 8.4 ? c[1] : c[0];
        return far > -1.4 ? c[2] : c[3];
    }

    /** Thick in the middle and pointed at both ends, with a bright edge in front. */
    private static int crescent(int[] c, double x, double y) {
        double front = 1 + 13 * Math.pow(x / 24, 2), thick = 6.5 * (1 - Math.pow(x / 24, 2));
        return y < front || y > front + thick ? 0 : y < front + 1.3 ? c[3] : y < front + thick * 0.55 ? c[2] : Pattern.hash((int) x + 30, (int) y, 4) > 0.45 ? c[1] : 0;
    }

    private static int wing(int[] c, int x, int y) {
        return x + (y > 4 ? 2 * (y - 4) : 3 - y) > 7 ? 0 : (x == 2 || x == 3) && (y == 3 || y == 4) ? c[1] : x == 0 || y == 0 ? c[0] : (x + y) % 5 == 0 ? c[2] : c[3];
    }

    /** White in the middle, with an edge that crackles. */
    private static int beam(int[] c, int x, int y) {
        int out = x < 8 ? 7 - x : x - 8;
        if (out < 3) return c[3];
        if (out < 5) return Pattern.hash(x, y / 2, 3) > 0.7 ? c[3] : c[2];
        return out < 7 || Pattern.hash(x, y / 2, 6) > 0.6 ? c[1] : 0;
    }
}
