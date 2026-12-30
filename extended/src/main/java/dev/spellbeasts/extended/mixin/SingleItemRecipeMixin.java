package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.item.BeastItems;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SingleItemRecipe.class)
abstract class SingleItemRecipeMixin {
    /** All furnaces, campfires and stonecutters make a new item, and the beasts in the old one would be gone. */
    @ModifyReturnValue(method = "matches", at = @At("RETURN"))
    private boolean spellbeasts$onlyWithoutBeasts(boolean matches, @Local(argsOnly = true) SingleRecipeInput input) {
        return matches && !BeastItems.hasBeasts(input.item());
    }
}
