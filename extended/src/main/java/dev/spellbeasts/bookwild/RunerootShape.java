package dev.spellbeasts.bookwild;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/** The runeroot: a few strands that come out of the ceiling far apart, wind around each other in the middle, and part again over the floor. */
public final class RunerootShape {
    private static final int STRANDS = 4;
    /** The height at which the strands meet, and how far above and below it they have parted. */
    private static final int KNOT = 7;
    private static final double PARTED = 4;
    private static final double NARROW = 0.75;
    private static final double WIDE = 3.2;
    /** They go on apart past that, but no farther than this many times as wide. */
    private static final double WIDEST = 1.7;
    /** How far they wind around each other for each block upwards, in radians. */
    private static final double TWIST = 0.13;

    private RunerootShape() {
    }

    /**
     * Where its blocks are, and which way each one runs. Both ends are meant to lie in the rock.
     *
     * @param turn any angle, so that no two roots look the same
     */
    public static Map<BlockPos, Direction.Axis> blocks(BlockPos bottom, int height, double turn) {
        Map<BlockPos, Direction.Axis> blocks = new LinkedHashMap<>();
        for (int strand = 0; strand < STRANDS; strand++) {
            BlockPos last = null;
            for (int up = 0; up <= height; up++) {
                double away = Math.abs(up - KNOT) / PARTED;
                // Every second strand stays closer, so that they don't stand around in a circle.
                double far = NARROW + (strand % 2 == 0 ? WIDE : WIDE * 0.6) * Math.min(away * away, WIDEST);
                double angle = turn + strand * Math.PI * 2 / STRANDS + up * TWIST;
                BlockPos at = bottom.offset(Mth.floor(Math.cos(angle) * far + 0.5), up, Mth.floor(Math.sin(angle) * far + 0.5));
                if (last != null) {
                    sideways(blocks, last, at);
                }
                blocks.put(at, Direction.Axis.Y);
                last = at;
            }
        }
        return blocks;
    }

    /** Fills the way from the last block to the one below the next, so that no two blocks only touch at an edge. */
    private static void sideways(Map<BlockPos, Direction.Axis> blocks, BlockPos from, BlockPos to) {
        BlockPos at = from;
        while (at.getX() != to.getX() || at.getZ() != to.getZ()) {
            Direction way = at.getX() != to.getX() ? (to.getX() > at.getX() ? Direction.EAST : Direction.WEST) : to.getZ() > at.getZ() ? Direction.SOUTH : Direction.NORTH;
            at = at.relative(way);
            blocks.putIfAbsent(at, way.getAxis());
        }
    }
}
