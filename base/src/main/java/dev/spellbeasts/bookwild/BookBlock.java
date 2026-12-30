package dev.spellbeasts.bookwild;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A piece of a giant book. Pieces stacked on each other join into one tall spine. {@link #FACING} is where the spine looks;
 * up or down means the book lies flat and shows its cover.
 */
public class BookBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    /** A loose book hides a room. Touch it and it falls to scraps, together with the loose books joined to it. */
    public static final BooleanProperty LOOSE = BooleanProperty.create("loose");

    /** The most books one touch can bring down. Rooms use three, so this only stops silly stacks. */
    private static final int MAX_LOOSE = 16;

    public BookBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.SINGLE).setValue(LOOSE, false));
    }

    /** The state for piece {@code index}, counted from the bottom, of a standing book {@code height} pieces tall. */
    public static BlockState piece(Block book, Direction facing, int index, int height) {
        Part part = height == 1 ? Part.SINGLE
            : index == 0 ? Part.BOTTOM
            : index == height - 1 ? Part.TOP
            : index == height - 2 ? Part.TITLE
            : Part.MIDDLE;
        return book.defaultBlockState().setValue(FACING, facing).setValue(PART, part);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
        return joined(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return direction.getAxis() == Direction.Axis.Y ? joined(state, level, pos) : state;
    }

    /** Works out which part of the spine this piece is, from the pieces above and below it. */
    private static BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getValue(FACING).getAxis() == Direction.Axis.Y) {
            return state.setValue(PART, Part.SINGLE);
        }
        BlockState above = level.getBlockState(pos.above());
        boolean up = joins(state, above);
        boolean down = joins(state, level.getBlockState(pos.below()));
        // The title sits just under the top, however tall the book is.
        Part part = up && down ? above.getValue(PART) == Part.TOP ? Part.TITLE : Part.MIDDLE
            : up ? Part.BOTTOM
            : down ? Part.TOP
            : Part.SINGLE;
        return state.setValue(PART, part);
    }

    private static boolean joins(BlockState state, BlockState other) {
        return other.is(state.getBlock()) && other.getValue(FACING) == state.getValue(FACING);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(LOOSE)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            crumble(level, pos, player);
        }
        return InteractionResult.SUCCESS;
    }

    /** Breaks this loose book and every loose book that touches it. They fall to scraps, so nothing drops. */
    private static void crumble(Level level, BlockPos start, Player player) {
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        open.add(start);
        seen.add(start);
        while (!open.isEmpty()) {
            BlockPos pos = open.remove();
            level.destroyBlock(pos, false, player);
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                BlockState state = level.getBlockState(next);
                if (seen.size() < MAX_LOOSE && state.getBlock() instanceof BookBlock && state.getValue(LOOSE) && seen.add(next)) {
                    open.add(next);
                }
            }
        }
        level.playSound(null, start, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.7F, 1.3F);
    }

    /** Runes leak out of loose books: the one hint that something is behind them. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LOOSE) && random.nextInt(6) == 0) {
            Direction out = state.getValue(FACING);
            level.addParticle(ParticleTypes.ENCHANT,
                pos.getX() + 0.5 + out.getStepX() * 0.7 + (random.nextDouble() - 0.5) * 0.8,
                pos.getY() + random.nextDouble(),
                pos.getZ() + 0.5 + out.getStepZ() * 0.7 + (random.nextDouble() - 0.5) * 0.8,
                out.getStepX() * 0.3, 0.2, out.getStepZ() * 0.3);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, LOOSE);
    }

    /** Which bit of a spine a piece shows. */
    public enum Part implements StringRepresentable {
        SINGLE("single"), BOTTOM("bottom"), MIDDLE("middle"), TITLE("title"), TOP("top");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
