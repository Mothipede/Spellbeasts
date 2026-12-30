package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.item.BeastItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractFurnaceBlockEntity.class)
abstract class AbstractFurnaceBlockEntityMixin {
    /** A bow or a wooden tool with a beast in it is no fuel, however it got into the furnace. */
    @ModifyReturnValue(method = "getBurnDuration", at = @At("RETURN"))
    private int spellbeasts$beastsDontBurn(int ticks, @Local(argsOnly = true) ItemStack fuel) {
        return BeastItems.hasBeasts(fuel) ? 0 : ticks;
    }
}
