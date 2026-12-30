package dev.spellbeasts.beast.mockmonkey;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Where a monkey can sit, and whether it can leap there. A spot is the free block above the leaves, log or ground. */
final class Perches {
    /** How high above the player a perch should be. */
    static final int LOWEST = 3;
    static final int HIGHEST = 7;
    private static final int NEAR = 8;

    /** All perches at the right height around this spot on the ground. */
    static List<BlockPos> above(Level level, BlockPos ground) {
        List<BlockPos> perches = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-NEAR, LOWEST, -NEAR), ground.offset(NEAR, HIGHEST, NEAR))) {
            if (level.isLoaded(pos) && isPerch(level, pos)) {
                perches.add(pos.immutable());
            }
        }
        return perches;
    }

    /** Whether this is a spot in a tree. */
    static boolean isPerch(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return (below.is(BlockTags.LEAVES) || below.is(BlockTags.LOGS)) && isRoom(level, pos);
    }

    /** Whether a monkey can sit here, in a tree or not. */
    static boolean isSpot(Level level, BlockPos pos) {
        return level.getBlockState(pos.below()).isCollisionShapeFullBlock(level, pos.below()) && isRoom(level, pos);
    }

    /** Two blocks high, so that it can jump. */
    private static boolean isRoom(Level level, BlockPos pos) {
        return isFree(level, pos) && isFree(level, pos.above());
    }

    static boolean isFree(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty() && !state.is(BlockTags.FIRE);
    }

    /** Where it is on a leap between two spots, from 0 at the start to 1 at the end. */
    static Vec3 onLeap(Vec3 from, Vec3 to, double progress) {
        // Steep enough at both ends to clear the edge of the block it leaves or lands on.
        double height = 1 + Math.abs(to.y - from.y) / 4;
        return from.lerp(to, progress).add(0, 4 * height * progress * (1 - progress), 0);
    }

    /** The same on a liana: over the edge, down through the middle and up again. */
    static Vec3 onVine(Vec3 from, Vec3 to, double progress) {
        double wave = Math.sin(2 * Math.PI * progress);
        return from.lerp(to, progress).add(0, 0.9 * wave * wave, 0);
    }

    /** Whether nothing but leaves is in the way of this leap. */
    static boolean canLeap(Level level, Vec3 from, Vec3 to) {
        return isClear(level, progress -> onLeap(from, to, progress), from.distanceTo(to));
    }

    /** Whether nothing but leaves is on this way, which is about this long. */
    static boolean isClear(Level level, DoubleFunction<Vec3> way, double length) {
        int steps = Mth.ceil(length * 2) + 2;
        for (int i = 1; i < steps; i++) {
            if (!isOpenAt(level, way.apply((double) i / steps))) {
                return false;
            }
        }
        return true;
    }

    /** Whether a monkey can be at this place on its way, leaves or not. */
    static boolean isOpenAt(Level level, Vec3 feet) {
        return !isInTheWay(level, BlockPos.containing(feet)) && !isInTheWay(level, BlockPos.containing(feet.add(0, 0.7, 0)));
    }

    /** Whether a liana of this length over this place would hang from something: branches, or a roof of any kind. */
    static boolean hasHold(Level level, Vec3 below, double length) {
        BlockPos from = BlockPos.containing(below.x, below.y + Math.min(4, length - 1), below.z);
        for (BlockPos pos : BlockPos.betweenClosed(from.offset(-1, 0, -1), from.offset(1, Mth.ceil(length), 1))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.LEAVES) || state.isCollisionShapeFullBlock(level, pos)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isInTheWay(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.is(BlockTags.LEAVES) && !state.getCollisionShape(level, pos).isEmpty();
    }

    private Perches() {
    }
}
