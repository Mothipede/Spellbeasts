package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.runesilver.AnvilRules;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GrindstoneMenu.class)
abstract class GrindstoneMenuMixin {
    /** Takes a result away if making it would destroy beasts. */
    @ModifyReturnValue(method = "computeResult", at = @At("RETURN"))
    private ItemStack spellbeasts$keepBeasts(ItemStack result, ItemStack input, ItemStack additional) {
        return AnvilRules.wouldLoseBeasts(input, additional) ? ItemStack.EMPTY : result;
    }
}
