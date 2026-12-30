package dev.spellbeasts.bookwild;

import dev.spellbeasts.beast.Fighter;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The page between two bookshelves, two blocks tall. Where it leads is up to {@link Doorways}. */
public class DoorwayBlock extends Block implements Portal {
    /** The line the two bookshelves stand on. You walk through across it. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** Pages that belong to the Bookwild stay open for good and need no shelves, so nobody can be stranded. */
    public static final BooleanProperty PERMANENT = BooleanProperty.create("permanent");

    private static final Map<Direction.Axis, VoxelShape> SHAPES = Shapes.rotateHorizontalAxis(Block.column(4.0, 16.0, 0.0, 16.0));

    public DoorwayBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(HALF, DoubleBlockHalf.LOWER).setValue(PERMANENT, false));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(AXIS));
    }

    /** An opened page falls shut when its other half goes, or when a shelf beside it is taken away. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (state.getValue(PERMANENT)) {
            return state;
        }
        boolean lower = state.getValue(HALF) == DoubleBlockHalf.LOWER;
        boolean lostHalf = direction == (lower ? Direction.UP : Direction.DOWN) && !neighbour.is(this);
        boolean lostShelf = lower && direction.getAxis() == state.getValue(AXIS) && !neighbour.is(Blocks.CHISELED_BOOKSHELF);
        return lostHalf || lostShelf ? Blocks.AIR.defaultBlockState() : state;
    }

    /** The time is up: the page closes. Its other half follows through {@link #updateShape}. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(PERMANENT)) {
            level.removeBlock(pos, false);
            level.playSound(null, pos, BookwildSounds.DOORWAY_CLOSE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    /** Like any block without collision it would otherwise be washed away by a bucket of water. */
    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        // Beasts and Binders stay on their side, also those sitting in a boat. No fight ever ends with a beast between a player's
        // shelves, or with a Catcher who is gone with yours.
        if (entity.canUsePortal(false) && entity.getSelfAndPassengers().noneMatch(Fighter.class::isInstance)
                // Whoever stands in the page goes through as soon as there is something on the other side.
                && Doorways.isReady(level, state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below())) {
            entity.setAsInsidePortal(this, pos);
        }
    }

    @Override
    public @Nullable TeleportTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
        BlockPos foot = level.getBlockState(pos.below()).is(this) ? pos.below() : pos;
        return level.dimension() == BookwildModule.DIMENSION ? Doorways.leave(level, entity, foot) : Doorways.enter(level, entity, foot);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) == 0) {
            level.addParticle(BookwildModule.PAGE_SCRAP, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(),
                pos.getZ() + random.nextDouble(), 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, HALF, PERMANENT);
    }
}
