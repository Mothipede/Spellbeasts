package dev.spellbeasts.boss.grandmothershell;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One block of a bronze plate. While the plate rests it is sunk a little, so that players see which ones are ready. */
final class PlateBlock extends Block {
    static final BooleanProperty SUNK = BooleanProperty.create("sunk");
    private static final VoxelShape SUNK_SHAPE = Block.column(16, 0, 14);

    PlateBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SUNK, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SUNK);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(SUNK) ? SUNK_SHAPE : super.getShape(state, level, pos, context);
    }
}
