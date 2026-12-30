package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.hammer.Tempering;
import dev.spellbeasts.item.BeastItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RepairItemRecipe.class)
abstract class RepairItemRecipeMixin {
    /** Repairing in the crafting grid makes a new item, and the beasts and the tempering of both would be gone. */
    @ModifyReturnValue(method = "canCombine", at = @At("RETURN"))
    private static boolean spellbeasts$onlyIfNothingIsLost(boolean canCombine, ItemStack first, ItemStack second) {
        return canCombine && !BeastItems.hasBeasts(first) && !BeastItems.hasBeasts(second)
                && !Tempering.isTempered(first) && !Tempering.isTempered(second);
    }
}
