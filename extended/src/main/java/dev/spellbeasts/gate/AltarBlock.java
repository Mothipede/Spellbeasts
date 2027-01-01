package dev.spellbeasts.gate;

import dev.spellbeasts.shapeshifter.Lands;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The altar on top of the temple: a stone desk of three by three blocks, on which the tablets of all six shapeshifters lie. With
 * the last one they become whole, and that takes everyone beside the altar to the colosseum. Whoever dies there comes back with a
 * touch. A win uses the tablets up.
 *
 * <p>The block in the middle draws the whole desk and knows what lies on it, see {@link AltarBlockEntity}. The others only give it
 * its shape and pass on what is done to them.
 */
public final class AltarBlock extends Block implements EntityBlock {
    /** How far the top slants towards whoever reads it, in degrees. Also in {@code gate.py}, which makes the model. */
    public static final int SLANT = 15;
    /** The side one reads it from. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Row by row, from the left block in front to the right one at the back. */
    static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);
    /** Whether the tablets have become whole. Only in the middle. */
    static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final int MIDDLE = 4;
    private static final VoxelShape[] ROWS = {Block.column(16, 0, 11), Block.column(16, 0, 15), Block.column(16, 0, 20)};

    AltarBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH).setValue(PART, MIDDLE).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, LIT);
    }

    /** Hands out all nine blocks of an altar. */
    public static void build(BlockPos middle, Direction facing, BiConsumer<BlockPos, BlockState> put) {
        for (int part = 0; part < 9; part++) {
            put.accept(middle.subtract(fromMiddle(facing, part)), GateModule.ALTAR.defaultBlockState().setValue(FACING, facing).setValue(PART, part));
        }
    }

    /** From a part to the middle. */
    private static BlockPos fromMiddle(Direction facing, int part) {
        return BlockPos.ZERO.relative(facing, part / 3 - 1).relative(facing.getClockWise(), part % 3 - 1);
    }

    static BlockPos middle(BlockState state, BlockPos pos) {
        return pos.offset(fromMiddle(state.getValue(FACING), state.getValue(PART)));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == MIDDLE ? new AltarBlockEntity(pos, state) : null;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(PART) == MIDDLE ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ROWS[state.getValue(PART) / 3];
    }

    /** Also called with an empty hand. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player user,
                                          InteractionHand hand, BlockHitResult hit) {
        if (hand == InteractionHand.OFF_HAND) {
            return InteractionResult.PASS;
        }
        if (!(world instanceof ServerLevel level) || !(user instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(middle(state, pos)) instanceof AltarBlockEntity altar) {
            use(level, altar, player, stack);
        }
        return InteractionResult.SUCCESS;
    }

    private static void use(ServerLevel level, AltarBlockEntity altar, ServerPlayer player, ItemStack stack) {
        if (altar.isWhole()) {
            altar.begin(level);
            return;
        }
        Lands lands = Lands.ofPiece(stack);
        if (lands == null) {
            player.sendOverlayMessage(Component.translatable("message.spellbeasts.altar.needs"));
        } else if (altar.has(lands)) {
            player.sendOverlayMessage(Component.translatable("message.spellbeasts.altar.twice"));
        } else {
            stack.consume(1, player);
            altar.lay(lands);
            level.playSound(null, altar.getBlockPos(), GateModule.TABLET_LAID, SoundSource.BLOCKS, 1, 1);
            if (altar.isWhole()) {
                altar.begin(level);
            } else {
                player.sendOverlayMessage(Component.translatable("message.spellbeasts.altar.left", altar.missing()));
            }
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof AltarBlockEntity altar) {
            altar.next(level);
        }
    }
}
