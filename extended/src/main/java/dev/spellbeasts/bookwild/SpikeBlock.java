package dev.spellbeasts.bookwild;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A stalactite or a stalagmite of any length, which gets thinner towards its tip. Falling on a standing one hurts, like on the game's own. */
public class SpikeBlock extends Block {
    public static final BooleanProperty HANGING = BlockStateProperties.HANGING;
    /** Blocks to the tip. From 2 on it doesn't get any thicker. */
    public static final IntegerProperty THICK = IntegerProperty.create("thick", 0, 2);
    private static final VoxelShape[] STANDING = {Block.column(5, 0, 12), Block.column(8, 0, 16), Block.column(11, 0, 16)};
    private static final VoxelShape HANGING_TIP = Block.column(5, 4, 16);

    public SpikeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HANGING, true).setValue(THICK, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HANGING, THICK);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int thick = state.getValue(THICK);
        return thick == 0 && state.getValue(HANGING) ? HANGING_TIP : STANDING[thick];
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        // Under a ceiling or on a floor, whichever the player looks at. If that doesn't hold it, the other one.
        boolean up = context.getNearestLookingVerticalDirection() == Direction.UP;
        for (boolean hanging : new boolean[]{up, !up}) {
            BlockState state = defaultBlockState().setValue(HANGING, hanging);
            if (canSurvive(state, context.getLevel(), context.getClickedPos())) {
                return state.setValue(THICK, thickness(state, context.getLevel().getBlockState(context.getClickedPos().relative(toTip(state)))));
            }
        }
        return null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction to = toTip(state).getOpposite();
        BlockState holder = level.getBlockState(pos.relative(to));
        return isSamePiece(state, holder) || holder.isFaceSturdy(level, pos.relative(to), to.getOpposite());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction from, BlockPos neighbour, BlockState other, RandomSource random) {
        if (!canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return from == toTip(state) ? state.setValue(THICK, thickness(state, other)) : state;
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double distance) {
        if (!state.getValue(HANGING) && state.getValue(THICK) == 0) {
            entity.causeFallDamage(distance + 2.5, 2.0F, level.damageSources().stalagmite());
        } else {
            super.fallOn(level, state, pos, entity, distance);
        }
    }

    private static Direction toTip(BlockState state) {
        return state.getValue(HANGING) ? Direction.DOWN : Direction.UP;
    }

    private static boolean isSamePiece(BlockState state, BlockState other) {
        return other.is(state.getBlock()) && other.getValue(HANGING) == state.getValue(HANGING);
    }

    private static int thickness(BlockState state, BlockState next) {
        return isSamePiece(state, next) ? Math.min(next.getValue(THICK) + 1, 2) : 0;
    }
}
