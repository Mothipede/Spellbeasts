package dev.spellbeasts.colosseum;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** Puts the part of the {@link ColosseumPlan} into the world that lies in one chunk. Everywhere else its dimension is empty. */
record ColosseumFeature() implements Feature {
    static final MapCodec<ColosseumFeature> CODEC = MapCodec.unit(new ColosseumFeature());

    @Override
    public MapCodec<ColosseumFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (origin.closerThan(BlockPos.ZERO.atY(origin.getY()), 160)) {
            placeIslands(level, origin);
        }
        if (Math.abs(origin.getX()) > ColosseumPlan.REACH + 16 || Math.abs(origin.getZ()) > ColosseumPlan.REACH + 16) {
            return false;
        }
        ColosseumPlan plan = ColosseumPlan.get();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = origin.getX(); x < origin.getX() + 16; x++) {
            for (int z = origin.getZ(); z < origin.getZ() + 16; z++) {
                if (!ColosseumPlan.isInside(x, z)) {
                    continue;
                }
                for (int y = ColosseumPlan.LOWEST; y < ColosseumPlan.HIGHEST; y++) {
                    BlockState state = plan.at(x, y, z);
                    if (state != null) {
                        level.setBlock(pos.set(x, ColosseumModule.FLOOR + y, z), state, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        return true;
    }

    private static void placeIslands(WorldGenLevel level, BlockPos origin) {
        for (Island island : Island.values()) {
            island.blocks().forEach((pos, state) -> {
                if (pos.getX() >> 4 == origin.getX() >> 4 && pos.getZ() >> 4 == origin.getZ() >> 4) {
                    level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            });
        }
    }
}
