package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.beast.clinger.Grip;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({Slot.class, ShulkerBoxSlot.class})
abstract class SlotMixin {
    /** An item with a Clinger can't be left in a chest. Workbenches and the like are fine: they give everything back. */
    @ModifyReturnValue(method = "mayPlace", at = @At("RETURN"))
    private boolean spellbeasts$staysWithPlayer(boolean mayPlace, ItemStack stack) {
        return mayPlace && !(((Slot) (Object) this).getSection() == Slot.Section.CONTAINER && Grip.holds(stack));
    }
}
