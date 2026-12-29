package dev.spellbeasts.boss.fatherfathom;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.boss.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The four basins of one fight: which are clear, and how long the others stay black. The blocks show it. */
final class Basins {
    private static final int COUNT = FatherFathomArena.BASINS.size();

    private final ServerLevel level;
    private final Arena arena;
    /** For each basin, how many ticks it stays black; 0 when it is clear. */
    private final int[] black = new int[COUNT];

    Basins(ServerLevel level, Arena arena) {
        this.level = level;
        this.arena = arena;
    }

    void tick() {
        for (int i = 0; i < COUNT; i++) {
            if (black[i] > 0 && --black[i] == 0) {
                clear(i);
            }
        }
    }

    /** The middle of its surface, level with the floor. */
    Vec3 middle(int basin) {
        BlockPos plan = FatherFathomArena.BASINS.get(basin);
        return arena.standAt(plan.getX(), 1, plan.getZ());
    }

    int nearest(Vec3 to) {
        int nearest = 0;
        for (int i = 1; i < COUNT; i++) {
            if (middle(i).distanceToSqr(to) < middle(nearest).distanceToSqr(to)) {
                nearest = i;
            }
        }
        return nearest;
    }

    boolean isBlack(int basin) {
        return black[basin] > 0;
    }

    /** Ink flies or falls from one point to the other. Every basin below its way turns black for this many ticks. */
    void foul(Vec3 from, Vec3 to, int ticks) {
        for (int i = 0; i < COUNT; i++) {
            Vec3 middle = middle(i);
            double half = FatherFathomArena.BASIN_HALF + 0.5;
            // High enough for any way that ink takes over the floor.
            AABB above = new AABB(middle.x - half, middle.y - 1, middle.z - half, middle.x + half, middle.y + 8, middle.z + half);
            if (above.contains(from) || above.clip(from, to).isPresent()) {
                if (black[i] == 0) {
                    fill(i, BookwildBlocks.INK.defaultBlockState());
                    level.playSound(null, BlockPos.containing(middle), FatherFathomModule.FOULED, SoundSource.BLOCKS, 2, 1);
                }
                level.sendParticles(ParticleTypes.SQUID_INK, middle.x, middle.y + 0.1, middle.z, 6, 0.8, 0.1, 0.8, 0.02);
                black[i] = ticks;
            }
        }
    }

    void clear(int basin) {
        black[basin] = 0;
        fill(basin, Blocks.WATER.defaultBlockState());
        level.playSound(null, BlockPos.containing(middle(basin)), FatherFathomModule.CLEARED, SoundSource.BLOCKS, 1.5F, 1);
    }

    /** Clears those that are still black, after a fight. */
    void reset() {
        for (int i = 0; i < COUNT; i++) {
            if (isBlack(i)) {
                clear(i);
            }
        }
    }

    private void fill(int basin, BlockState fluid) {
        BlockPos middle = BlockPos.containing(middle(basin)).below();
        int half = FatherFathomArena.BASIN_HALF;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-half, 0, -half), middle.offset(half, 0, half))) {
            // What is unloaded is mended before the next fight. Loading it here could hold up the server.
            if (level.isLoaded(pos)) {
                level.setBlock(pos, fluid, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }
}
