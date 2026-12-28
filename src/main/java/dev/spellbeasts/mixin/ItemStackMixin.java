package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.power.PowerEvents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    /** Lets beasts save durability, after Unbreaking has had its say. */
    @ModifyReturnValue(method = "processDurabilityChange", at = @At("RETURN"))
    private int spellbeasts$onDurabilityLoss(int amount) {
        return amount > 0 ? PowerEvents.onDurabilityLoss((ItemStack) (Object) this, amount) : amount;
    }
}
