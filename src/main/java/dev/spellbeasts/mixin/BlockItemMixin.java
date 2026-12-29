package dev.spellbeasts.mixin;

import dev.spellbeasts.lair.LairKeeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Remembers what players build in a lair, so that they can take it away again although its walls hold. */
@Mixin(BlockItem.class)
abstract class BlockItemMixin {
    @Inject(method = "placeBlock", at = @At("RETURN"))
    private void spellbeasts$rememberInLair(BlockPlaceContext context, BlockState state, CallbackInfoReturnable<Boolean> placed) {
        if (placed.getReturnValueZ() && context.getLevel() instanceof ServerLevel level) {
            LairKeeper.placed(level, context.getClickedPos());
        }
    }
}
