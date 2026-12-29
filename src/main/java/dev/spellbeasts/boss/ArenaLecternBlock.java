package dev.spellbeasts.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * The lectern in the middle of an arena: takes the key and starts the fight. It faces the door. Each boss has its own, so a
 * placed one always knows whose it is. Only looks and turns like the vanilla one; it holds no book.
 */
final class ArenaLecternBlock extends LecternBlock {
    ArenaLecternBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArenaLecternBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ArenaLecternBlockEntity.TYPE, ArenaLecternBlockEntity::serverTick);
    }

    /** Also called with an empty hand, so there is nothing to do in {@code useWithoutItem}. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer reader && level.getBlockEntity(pos) instanceof ArenaLecternBlockEntity lectern) {
            lectern.use(reader, stack);
        }
        return InteractionResult.SUCCESS;
    }
}
