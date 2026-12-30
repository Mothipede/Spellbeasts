package dev.spellbeasts.boss.hundredhide;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ink an ankle deep in the floor of Hundredhide's arena. A block and not the fluid, which would run out when the arena is
 * built, could be taken away with a bucket, and would have to be swum in.
 */
final class InkPoolBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);

    InkPoolBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** So that light reaches the sides of the floor around it. */
    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }
}
