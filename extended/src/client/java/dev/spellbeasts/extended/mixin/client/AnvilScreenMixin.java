package dev.spellbeasts.extended.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.spellbeasts.hammer.AnvilRules;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin {
    /** Shows the price instead of "Too Expensive!" when the menu allows it. */
    @ModifyExpressionValue(method = "extractLabels", at = @At(value = "CONSTANT", args = "intValue=40"))
    private int spellbeasts$costLimit(int limit) {
        return AnvilRules.costLimit(((AnvilScreen) (Object) this).getMenu().getSlot(0).getItem());
    }
}
