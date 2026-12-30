package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.power.PowerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DecoratedPotBlock.class)
abstract class DecoratedPotBlockMixin {
    /** A pot decides whether it shatters before its drops are worked out, so it has to see a beast's Silk Touch here too. */
    @ModifyExpressionValue(method = "playerWillDestroy", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack spellbeasts$silkTouch(ItemStack tool, @Local(argsOnly = true) Player player, @Local(argsOnly = true) BlockState state) {
        return player instanceof ServerPlayer server ? PowerEvents.toolForDrops(server, tool, state) : tool;
    }
}
