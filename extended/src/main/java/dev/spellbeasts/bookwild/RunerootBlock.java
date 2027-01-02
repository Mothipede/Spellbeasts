package dev.spellbeasts.bookwild;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A root that somebody has put on a wall, a floor or a ceiling. On a wall it joins the ones above and below it, and like a vine it can
 * hang on below a wall that has ended.
 */
public class RunerootBlock extends Block implements SimpleWaterloggedBlock {
    /** Away from what it lies on. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    private static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(
        Direction.UP, box(0, 0, 0, 16, 1, 16), Direction.DOWN, box(0, 15, 0, 16, 16, 16),
        Direction.SOUTH, box(0, 0, 0, 16, 16, 1), Direction.NORTH, box(0, 0, 15, 16, 16, 16),
        Direction.EAST, box(0, 0, 0, 1, 16, 16), Direction.WEST, box(15, 0, 0, 16, 16, 16)));

    public RunerootBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(UP, false).setValue(DOWN, false).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, UP, DOWN, WATERLOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Where the player clicked, or on from the root above, or else on whatever else is there, the nearest to where they look first. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        LevelReader level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = defaultBlockState().setValue(WATERLOGGED, level.getFluidState(pos).is(Fluids.WATER));
        BlockState clicked = state.setValue(FACING, context.getClickedFace()), above = level.getBlockState(pos.above());
        if (isHeld(clicked, level, pos)) {
            return joined(clicked, level, pos);
        }
        if (above.is(this) && above.getValue(FACING).getAxis().isHorizontal()) {
            return joined(state.setValue(FACING, above.getValue(FACING)), level, pos);
        }
        for (Direction to : context.getNearestLookingDirections()) {
            BlockState other = state.setValue(FACING, to.getOpposite());
            if (isHeld(other, level, pos)) {
                return joined(other, level, pos);
            }
        }
        return null;
    }

    private boolean joins(BlockState state, BlockState other) {
        return state.getValue(FACING).getAxis().isHorizontal() && other.is(this) && other.getValue(FACING) == state.getValue(FACING);
    }

    private BlockState joined(BlockState state, LevelReader level, BlockPos pos) {
        return state.setValue(UP, joins(state, level.getBlockState(pos.above()))).setValue(DOWN, joins(state, level.getBlockState(pos.below())));
    }

    private static boolean isHeld(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos behind = pos.relative(facing.getOpposite());
        return level.getBlockState(behind).isFaceSturdy(level, behind, facing);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return isHeld(state, level, pos) || joins(state, level.getBlockState(pos.above()));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return canSurvive(state, level, pos) ? joined(state, level, pos) : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.defaultFluidState() : super.getFluidState(state);
    }
}
