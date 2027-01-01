package dev.spellbeasts.extended.mixin;

import dev.spellbeasts.colosseum.ColosseumModule;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    /** In the colosseum no item does anything to a block. Eating, drawing a bow and raising a shield still work, because they come after this. */
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void spellbeasts$placeNothingInColosseum(UseOnContext context, CallbackInfoReturnable<InteractionResult> info) {
        if (context.getPlayer() != null && ColosseumModule.isUntouchable(context.getLevel(), context.getPlayer())) {
            info.setReturnValue(InteractionResult.PASS);
        }
    }
}
