package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.item.BeastItems;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({ShapedRecipe.class, ShapelessRecipe.class})
abstract class CraftingRecipeMixin {
    /**
     * These recipes use up what goes in, a bow in a dispenser for example, and its beasts would be gone.
     * Dyeing and decorating a shield are other classes: they keep the item with all that is in it.
     */
    @ModifyReturnValue(method = "matches", at = @At("RETURN"))
    private boolean spellbeasts$onlyWithoutBeasts(boolean matches, @Local(argsOnly = true) CraftingInput input) {
        return matches && input.items().stream().noneMatch(BeastItems::hasBeasts);
    }
}
