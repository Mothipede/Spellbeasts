package dev.spellbeasts.colosseum;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.jspecify.annotations.Nullable;

/** What fell off the walls and lies below the gaps, and what is left of the columns along the road to the south gate. */
final class Rubble {
    /** A block, or a piece of a round column. @param half half of its size */
    private record Fallen(Vector3d middle, Vector3d half, Quaterniond turn, boolean isRound, Stone stone) {
        boolean holds(double x, double y, double z) {
            double reach = half.length();
            if (Math.abs(x - middle.x) > reach || Math.abs(y - middle.y) > reach || Math.abs(z - middle.z) > reach) {
                return false;
            }
            Vector3d inside = turn.transformInverse(new Vector3d(x - middle.x, y - middle.y, z - middle.z));
            return Math.abs(inside.y) < half.y && (isRound ? inside.x * inside.x + inside.z * inside.z < half.x * half.x
                : Math.abs(inside.x) < half.x && Math.abs(inside.z) < half.z);
        }
    }

    private static final double HIGHEST = 14;
    private static final List<Fallen> ALL = new ArrayList<>();

    static {
        for (int arch = 0; arch < Walls.ARCHES; arch++) {
            double gone = 1 - Walls.OUTER_RUIN[arch] / 44;
            // Never on the road.
            if (gone < 0.3 || Math.abs(arch - 18) < 2) {
                continue;
            }
            int pieces = 1 + (int) Math.round(gone * 4);
            for (int i = 0; i < pieces; i++) {
                double angle = (arch + 0.8 * (Noise.chance(arch, i, 0, 30) - 0.5)) * Mth.TWO_PI / Walls.ARCHES;
                // Between the rings and outside, but never in the arena, where there is nothing to hide behind.
                double r = i % 3 == 0 ? 48.5 : 57 + 3 * Noise.chance(arch, i, 0, 31);
                double size = 0.8 + 0.9 * Noise.chance(arch, i, 0, 32);
                boolean isRound = Noise.chance(arch, i, 0, 33) < 0.4;
                Vector3d half = isRound ? new Vector3d(1.3, 1 + size, 1.3) : new Vector3d(size * 1.4, size * 0.9, size);
                Quaterniond turn = new Quaterniond().rotateY(Noise.chance(arch, i, 0, 34) * Math.PI)
                    .rotateX(isRound ? Math.PI / 2 : 0.7 * Noise.chance(arch, i, 0, 35)).rotateZ(isRound ? 0 : 0.5 * Noise.chance(arch, i, 0, 36));
                ALL.add(new Fallen(new Vector3d(Math.sin(angle) * r, isRound ? 0.9 : size * 0.6, -Math.cos(angle) * r), half, turn, isRound,
                    isRound ? Stone.PILLAR : i % 3 == 1 ? Stone.CORE : Stone.WALL));
            }
        }
        double[] left = {9, 13, 4}, right = {13, 3, 10};
        for (int i = 0; i < 3; i++) {
            column(-8, 59 + i * 5, left[i]);
            column(8, 59 + i * 5, right[i]);
        }
        // The upper parts of the two that broke, where they fell.
        for (int side : new int[] {-1, 1}) {
            ALL.add(new Fallen(new Vector3d(side * 9.5, 0.9, side < 0 ? 66.5 : 61.5), new Vector3d(1.2, 2.6, 1.2),
                new Quaterniond().rotateY(side * 0.5).rotateX(Math.PI / 2), true, Stone.PILLAR));
        }
    }

    private static void column(double x, double z, double height) {
        Quaterniond upright = new Quaterniond();
        ALL.add(new Fallen(new Vector3d(x, 0.5, z), new Vector3d(1.5, 0.5, 1.5), upright, false, Stone.TRIM));
        ALL.add(new Fallen(new Vector3d(x, height / 2, z), new Vector3d(1.2, height / 2, 1.2), upright, true, Stone.PILLAR));
        if (height > 12) {
            ALL.add(new Fallen(new Vector3d(x, height - 0.5, z), new Vector3d(1.5, 0.5, 1.5), upright, false, Stone.TRIM));
        }
    }

    static @Nullable Stone at(double x, double y, double z) {
        if (y > HIGHEST || x * x + z * z < Walls.INNER_FACE * Walls.INNER_FACE) {
            return null;
        }
        for (Fallen fallen : ALL) {
            if (fallen.holds(x, y, z)) {
                return fallen.stone;
            }
        }
        return null;
    }

    private Rubble() {
    }
}
