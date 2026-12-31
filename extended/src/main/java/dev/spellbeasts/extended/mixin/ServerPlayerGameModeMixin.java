package dev.spellbeasts.extended.mixin;

import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.runesilver.Runesilver;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ServerPlayerGameMode.class)
abstract class ServerPlayerGameModeMixin {
    /** Works out drops as if the tool had the enchantments its beasts stand in for. The tool itself doesn't change. Runesilver first chooses between Fortune and Silk Touch. */
    @ModifyArg(method = "destroyBlock", index = 5, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;playerDestroy(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/item/ItemStack;)V"))
    private ItemStack spellbeasts$toolForDrops(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state,
                                               @Nullable BlockEntity blockEntity, ItemStack tool) {
        return PowerEvents.toolForDrops(player, Runesilver.toolForDrops(player, tool), state);
    }
}
