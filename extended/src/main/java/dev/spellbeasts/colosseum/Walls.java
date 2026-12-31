package dev.spellbeasts.colosseum;

import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The walls as an exact shape: two rings of arches, one inside the other, and nothing to sit on. The outer one still stands at its
 * full height in the north, and breaks down in steps on both sides, so that whoever comes in by the south gate sees all of it.
 *
 * <p>Everything counts from the middle of the arena, with the floor at height 0.
 */
final class Walls {
    /** Arches in each ring. They stand on the same lines, so one looks straight through both. */
    static final int ARCHES = 36;
    static final double INNER_FACE = 42;
    static final double OUTER_FACE = 55.5;

    private static final double INNER_START = 43, INNER_END = 46;
    private static final double OUTER_START = 51, OUTER_END = 54;
    private static final double[] INNER_STOREYS = {0, 12, 22};
    private static final double[] OUTER_STOREYS = {0, 12, 24, 35};
    private static final double ATTIC_TOP = 44;
    /** Half as wide as an arch is. The gates are wider. */
    private static final double INNER_WIDTH = 2.5, OUTER_WIDTH = 2.9, GATE_WIDTH = 3.6;

    /** Heights of the outer ring at every pillar, starting in the north and going round by the east. */
    static final double[] OUTER_RUIN = {
        44, 44, 44, 44, 42, 44, 35, 33, 24, 21, 12, 9, 4, 3, 2, 5, 12, 17,
        17, 13, 6, 2, 3, 11, 12, 12, 21, 24, 24, 33, 35, 41, 44, 44, 44, 44};
    private static final double[] INNER_RUIN = {
        22, 22, 22, 22, 22, 22, 22, 20, 12, 12, 7, 3, 2, 8, 12, 12, 17, 22,
        22, 21, 12, 12, 12, 12, 18, 22, 22, 22, 14, 12, 12, 20, 22, 22, 22, 22};

    /** What is at this point, or null for nothing. */
    static @Nullable Stone at(double x, double y, double z) {
        double r = Math.sqrt(x * x + z * z);
        if (y < 0 || r < INNER_FACE - 1 || r > OUTER_FACE + 1) {
            return null;
        }
        // One for each arch, with the middle of an arch at every whole number. 0 is in the north and 9 in the east.
        double turn = Mth.positiveModulo(Math.atan2(x, -z) / Mth.TWO_PI * ARCHES, ARCHES);
        int arch = (int) Math.round(turn) % ARCHES;
        double aside = Math.IEEEremainder(turn, 1);
        boolean isGate = arch % 18 == 0;
        Stone stone = r < (INNER_END + OUTER_START) / 2 ? inner(r, aside, y, isGate) : outer(r, aside, y, isGate, arch);
        if (stone == null) {
            stone = gallery(r, y, turn);
            return stone;
        }
        boolean isInner = r < (INNER_END + OUTER_START) / 2;
        double top = ruin(isInner ? INNER_RUIN : OUTER_RUIN, turn, x, y, z);
        if (y > top) {
            return null;
        }
        double start = isInner ? INNER_START : OUTER_START, end = isInner ? INNER_END : OUTER_END;
        boolean isInside = r > start + 0.7 && r < end - 0.7;
        double whole = isInner ? INNER_STOREYS[2] : ATTIC_TOP;
        if (isInside && y > top - 1.6 && top < whole - 0.5) {
            return Stone.CORE;
        }
        return y < 1 && stone != Stone.TRIM ? Stone.FOOT : stone;
    }

    /** How high the wall still is here. It breaks in steps as wide as a few blocks, not in a smooth slope. */
    private static double ruin(double[] heights, double turn, double x, double y, double z) {
        int left = Mth.floor(turn);
        double part = turn - left;
        double height = Mth.lerp(Noise.smooth(part), heights[left % ARCHES], heights[(left + 1) % ARCHES]);
        double whole = heights == INNER_RUIN ? INNER_STOREYS[2] : ATTIC_TOP;
        if (height > whole - 0.5) {
            return whole;
        }
        return height + 2.5 * Noise.at(x, 0, z, 4, 1);
    }

    /** The gates are taller than the arches beside them, and the storey above them lower. */
    private static double floor(double[] storeys, int storey, boolean isGate) {
        return isGate && storey == 1 ? 15 : storeys[storey];
    }

    private static @Nullable Stone inner(double r, double aside, double y, boolean isGate) {
        double s = Math.abs(aside) * Mth.TWO_PI * 44.5 / ARCHES;
        double pillar = Mth.TWO_PI * 44.5 / ARCHES / 2 - s;
        for (int storey = 0; storey < 2; storey++) {
            double foot = floor(INNER_STOREYS, storey, isGate), top = floor(INNER_STOREYS, storey + 1, isGate);
            if (y < foot || y >= top) {
                continue;
            }
            // The ledge on top of each storey.
            if (y >= top - 1) {
                double out = y >= top - 0.5 ? 1 : 0.5;
                return r > INNER_START - out && r < INNER_END + (y >= top - 0.5 ? 0.5 : 0) ? Stone.TRIM : null;
            }
            boolean isWide = isGate && storey == 0;
            Stone wall = arcade(s, y - foot, isWide ? GATE_WIDTH - 0.4 : INNER_WIDTH - 0.3 * storey, isWide ? 9 : isGate ? 3.5 : 6 - storey * 0.5);
            if (r >= INNER_START && r < INNER_END) {
                return wall;
            }
            // Flat pillars towards the arena.
            return r >= INNER_START - 1 && r < INNER_START && pillar < (isWide ? 0.4 : 0.9) ? pillar(y - foot, top - foot - 1) : null;
        }
        return null;
    }

    private static @Nullable Stone outer(double r, double aside, double y, boolean isGate, int arch) {
        double width = Mth.TWO_PI * 52.5 / ARCHES;
        double s = Math.abs(aside) * width;
        double pillar = width / 2 - s;
        for (int storey = 0; storey < 3; storey++) {
            double foot = floor(OUTER_STOREYS, storey, isGate), top = floor(OUTER_STOREYS, storey + 1, isGate);
            if (y < foot || y >= top) {
                continue;
            }
            if (y >= top - 1) {
                boolean isUpper = y >= top - 0.5;
                return r > OUTER_START - (isUpper ? 1 : 0.5) && r < OUTER_END + (isUpper ? 2 : 1.5) ? Stone.TRIM : null;
            }
            boolean isWide = isGate && storey == 0;
            Stone wall = arcade(s, y - foot, isWide ? GATE_WIDTH : OUTER_WIDTH - 0.2 * storey, isWide ? 9.5 : isGate && storey == 1 ? 3.5 : 6.5 - storey * 0.5);
            if (r >= OUTER_START && r < OUTER_END) {
                return wall;
            }
            if (r >= OUTER_END) {
                // Half pillars, thicker at the foot and under the ledge.
                double height = y - foot, end = top - foot - 1;
                double thick = height < 1 || height >= end - 1 ? 1.4 : 0.9;
                return pillar < thick && r < OUTER_END + (thick > 1 ? 1.5 : 1) ? pillar(height, end) : null;
            }
            return r >= OUTER_START - 1 && pillar < 0.9 ? pillar(y - foot, top - foot - 1) : null;
        }
        double height = y - OUTER_STOREYS[3];
        if (height >= ATTIC_TOP - OUTER_STOREYS[3]) {
            return null;
        }
        // The attic: closed, with a small window and a dark shield by turns, and a ledge that casts a shadow on it.
        if (height >= 8) {
            return r > OUTER_START - 0.5 && r < OUTER_END + (height >= 8.5 ? 2 : 1.5) ? Stone.TRIM : null;
        }
        if (r >= OUTER_START && r < OUTER_END) {
            if (arch % 2 == 0) {
                boolean isShield = s * s + (height - 4.5) * (height - 4.5) < 5 && (r > OUTER_END - 1 || r < OUTER_START + 1);
                return isShield ? Stone.METAL : Stone.WALL;
            }
            boolean isWindow = s < 1 && height >= 3 && height < 6;
            boolean isFrame = s < 2 && height >= 2 && height < 7;
            return isWindow ? null : isFrame ? Stone.TRIM : Stone.WALL;
        }
        return r >= OUTER_END && r < OUTER_END + 1 && pillar < 0.9 ? pillar(height, 8) : null;
    }

    /** One storey of a wall with an arch in it. @param s how far from the middle of the arch @param spring where it begins to bend */
    private static @Nullable Stone arcade(double s, double y, double width, double spring) {
        double out = y < spring ? s : Math.sqrt(s * s + (y - spring) * (y - spring));
        if (out < width) {
            return null;
        }
        // What the arch rests on.
        if (y >= spring - 1 && y < spring) {
            return Stone.TRIM;
        }
        return y < spring ? Stone.PILLAR : Stone.WALL;
    }

    private static Stone pillar(double height, double end) {
        return height >= end - 1 ? Stone.TRIM : Stone.PILLAR;
    }

    /** The vaulted walk between the rings. Only where the outer ring still stands high, and with holes in it. */
    private static @Nullable Stone gallery(double r, double y, double turn) {
        if (r < INNER_END || r > OUTER_START || y > 12 || y < 7) {
            return null;
        }
        double middle = (INNER_END + OUTER_START) / 2, half = (OUTER_START - INNER_END) / 2;
        double fromMiddle = r - middle;
        double vault = 8.5 + Math.sqrt(Math.max(0, half * half - fromMiddle * fromMiddle));
        if (y < vault) {
            return null;
        }
        double fromNorth = Math.abs(Math.IEEEremainder(turn, ARCHES));
        double angle = turn * Mth.TWO_PI / ARCHES;
        double worn = 7.6 + 1.2 * Noise.at(Math.sin(angle) * 48, 0, Math.cos(angle) * 48, 6, 3) + 0.5 * Noise.at(Math.sin(angle) * r, 0, Math.cos(angle) * r, 2, 4);
        return fromNorth < worn ? y >= 11.5 ? Stone.PILLAR : Stone.WALL : null;
    }

    private Walls() {
    }
}
