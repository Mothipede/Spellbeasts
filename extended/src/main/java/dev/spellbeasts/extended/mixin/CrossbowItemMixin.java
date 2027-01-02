package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.CrossbowItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CrossbowItem.class)
abstract class CrossbowItemMixin {
    /** Quick Charge V takes no time at all, and the game divides by the time it takes. */
    @ModifyReturnValue(method = "getChargeDuration", at = @At("RETURN"))
    private static int spellbeasts$takesSomeTime(int ticks) {
        return Math.max(ticks, 1);
    }
}
