package dev.spellbeasts.gate;

import dev.spellbeasts.shapeshifter.Lands;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One of the stands around the altar. Each takes a piece of any shapeshifter, but no two of the same. The pieces stay for good, and
 * with the last one the way to the colosseum opens.
 */
public final class AltarStandBlock extends Block {
    /** Whose piece lies on it: its place in {@link Lands}, from 1. An empty stand has 0. Saved with the world, so new lands go to the end. */
    static final IntegerProperty PIECE = IntegerProperty.create("piece", 0, Lands.values().length);
    /** Wide enough to reach from any stand to all the others and to the middle. */
    static final int REACH = 16;

    private static final VoxelShape SHAPE = Block.column(14, 0, 14);

    AltarStandBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PIECE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PIECE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Also called with an empty hand. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player user,
                                          InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(PIECE) != 0) {
            return InteractionResult.PASS;
        }
        if (!(world instanceof ServerLevel level) || !(user instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        int number = numberOf(stack);
        List<Integer> there = pieces(level, pos);
        if (number == 0) {
            player.sendOverlayMessage(Component.translatable("message.spellbeasts.altar.needs"));
        } else if (there.contains(number)) {
            player.sendOverlayMessage(Component.translatable("message.spellbeasts.altar.twice"));
        } else {
            stack.consume(1, player);
            level.setBlockAndUpdate(pos, state.setValue(PIECE, number));
            level.playSound(null, pos, GateModule.PIECE_SET, SoundSource.BLOCKS, 1, 1);
            long left = Lands.values().length - there.stream().filter(piece -> piece != 0).count() - 1;
            if (left > 0) {
                player.sendOverlayMessage(Component.translatable("message.spellbeasts.altar.left", left));
            } else {
                ColosseumWay.openAltar(level, pos);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static int numberOf(ItemStack stack) {
        for (Lands lands : Lands.values()) {
            if (stack.is(lands.piece())) {
                return lands.ordinal() + 1;
            }
        }
        return 0;
    }

    private static List<Integer> pieces(ServerLevel level, BlockPos stand) {
        return BlockPos.betweenClosedStream(stand.offset(-REACH, 0, -REACH), stand.offset(REACH, 0, REACH)).map(level::getBlockState)
            .filter(state -> state.is(GateModule.ALTAR_STAND)).map(state -> state.getValue(PIECE)).toList();
    }
}
