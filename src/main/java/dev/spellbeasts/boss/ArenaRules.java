package dev.spellbeasts.boss;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PlaceOnFluidBlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;

/** While a boss is awake, nobody can break or place blocks in its arena. Pulling levers is allowed: some tricks need it. */
final class ArenaRules {
    static void register() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) ->
                isProtected(level, pos) ? refuse(player) : InteractionResult.PASS);
        // Also asked for blocks that a power breaks.
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !isProtected(level, pos));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            BlockPos pos = hit.getBlockPos();
            if (!isProtected(level, pos) && !isProtected(level, pos.relative(hit.getDirection()))) {
                return InteractionResult.PASS;
            }
            boolean pullsLever = level.getBlockState(pos).getBlock() instanceof LeverBlock && !player.isSecondaryUseActive();
            return pullsLever ? InteractionResult.PASS : refuse(player);
        });
        // These look for their own place, so the game doesn't report a block for them.
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            boolean places = stack.getItem() instanceof BucketItem || stack.getItem() instanceof PlaceOnFluidBlockItem;
            return places && isProtected(level, player.blockPosition()) ? refuse(player) : InteractionResult.PASS;
        });
        // In singleplayer the next world must not know the arenas of the last one.
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ArenaLecternBlockEntity.AWAKE.clear());
    }

    private static boolean isProtected(Level level, BlockPos pos) {
        // Clients aren't told which boss is awake. The server corrects what they show.
        return !level.isClientSide() && ArenaLecternBlockEntity.AWAKE.stream()
                .anyMatch(lectern -> lectern.getLevel() == level && lectern.arena().bounds().isInside(pos));
    }

    private static InteractionResult refuse(Player player) {
        // The client has already taken the block out of the hand.
        player.containerMenu.sendAllDataToRemote();
        return InteractionResult.FAIL;
    }

    private ArenaRules() {
    }
}
