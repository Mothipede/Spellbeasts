package dev.spellbeasts.bookwild;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * One, two or three poisonous mushrooms in a block, like candles. How many is up to the place and not to the player, and it is
 * only for the looks: they always drop one.
 */
public class PoisonCapBlock extends HarmfulPlantBlock {
    public static final IntegerProperty MUSHROOMS = IntegerProperty.create("mushrooms", 1, 3);

    public PoisonCapBlock(BlockBehaviour.Properties properties) {
        super(Harm.POISON, properties);
        registerDefaultState(defaultBlockState().setValue(MUSHROOMS, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MUSHROOMS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return at(context.getClickedPos());
    }

    /** As it looks at this place. Goes by the place alone, so that the client shows the right number before the server answers. */
    BlockState at(BlockPos pos) {
        return defaultBlockState().setValue(MUSHROOMS, 1 + (int) Math.floorMod(Mth.getSeed(pos) >> 8, 3L));
    }
}
