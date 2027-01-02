package dev.spellbeasts.bookwild;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A bare bush of sticks and thorns on the ground, and long thorns out of logs to any side. */
public class BrambleBlock extends HarmfulPlantBlock {
    /** Where the points are. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    /** Only matters for the one that points up: thorns on a cut trunk, or else a bush on the ground. */
    public static final BooleanProperty ON_WOOD = BooleanProperty.create("on_wood");

    public BrambleBlock(BlockBehaviour.Properties properties) {
        super(Harm.THORNS, properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(ON_WOOD, false));
    }

    static BlockState outOfWood(Direction side) {
        return BookwildBlocks.BRAMBLE.defaultBlockState().setValue(FACING, side).setValue(ON_WOOD, true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ON_WOOD);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case UP -> Block.box(2, 0, 2, 14, 16, 14);
            case DOWN -> Block.box(2, 3, 2, 14, 16, 14);
            case NORTH -> Block.box(2, 2, 3, 14, 14, 16);
            case SOUTH -> Block.box(2, 2, 0, 14, 14, 13);
            case WEST -> Block.box(3, 2, 2, 16, 14, 14);
            case EAST -> Block.box(0, 2, 2, 13, 14, 14);
        };
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction side = context.getClickedFace();
        boolean isOnWood = context.getLevel().getBlockState(context.getClickedPos().relative(side.getOpposite())).is(BlockTags.LOGS);
        BlockState state = defaultBlockState().setValue(FACING, side).setValue(ON_WOOD, isOnWood);
        return canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : super.getStateForPlacement(context);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.relative(state.getValue(FACING).getOpposite())).is(BlockTags.LOGS)
            || state.getValue(FACING) == Direction.UP && super.canSurvive(state, level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction from, BlockPos neighbour, BlockState other, RandomSource random) {
        return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
    }
}
