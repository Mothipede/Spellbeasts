package dev.spellbeasts.colosseum;

import net.minecraft.util.Mth;

/** Chance that depends on the place alone, so that everything here looks the same in every world. */
final class Noise {
    /** Rolling hills from -1 to 1. @param size how many blocks one hill is wide */
    static double at(double x, double y, double z, double size, int salt) {
        double sx = x / size, sy = y / size, sz = z / size;
        int x0 = Mth.floor(sx), y0 = Mth.floor(sy), z0 = Mth.floor(sz);
        double tx = smooth(sx - x0), ty = smooth(sy - y0), tz = smooth(sz - z0);
        double[] layers = new double[2];
        for (int i = 0; i < 2; i++) {
            double near = Mth.lerp(tx, corner(x0, y0 + i, z0, salt), corner(x0 + 1, y0 + i, z0, salt));
            double far = Mth.lerp(tx, corner(x0, y0 + i, z0 + 1, salt), corner(x0 + 1, y0 + i, z0 + 1, salt));
            layers[i] = Mth.lerp(tz, near, far);
        }
        return Mth.lerp(ty, layers[0], layers[1]);
    }

    /** From 0 to 1, without a kink at either end. */
    static double smooth(double part) {
        return part * part * (3 - 2 * part);
    }

    /** From 0 to 1, different for every block. */
    static double chance(int x, int y, int z, int salt) {
        return corner(x, y, z, salt) / 2 + 0.5;
    }

    private static double corner(int x, int y, int z, int salt) {
        long mix = x * 3129871L ^ z * 116129781L ^ y * 73428767L ^ salt * 912931L;
        mix = mix * mix * 42317861L + mix * 11;
        mix ^= mix >>> 29;
        return ((mix >> 16) & 0xFFFF) / 32767.5 - 1;
    }

    private Noise() {
    }
}
