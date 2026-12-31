package dev.spellbeasts.bookwild;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Something thin that hangs from a ceiling in a string of any length, or stands on the ground: wax and creepers in the caves. */
public class HangingBlock extends Block {
    public static final BooleanProperty HANGING = BlockStateProperties.HANGING;
    /** The last one of the string. */
    public static final BooleanProperty TIP = BooleanProperty.create("tip");

    public HangingBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HANGING, true).setValue(TIP, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HANGING, TIP);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction to = state.getValue(HANGING) ? Direction.UP : Direction.DOWN;
        BlockState holder = level.getBlockState(pos.relative(to));
        return holder.is(this) || holder.isFaceSturdy(level, pos.relative(to), to.getOpposite());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction from, BlockPos neighbour, BlockState other, RandomSource random) {
        if (!canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return from == (state.getValue(HANGING) ? Direction.DOWN : Direction.UP) ? state.setValue(TIP, !other.is(this)) : state;
    }
}
