package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.hammer.GrindstoneMove;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The two input slots of a grindstone, which are nameless classes. */
@Mixin(targets = {"net.minecraft.world.inventory.GrindstoneMenu$2", "net.minecraft.world.inventory.GrindstoneMenu$3"})
abstract class GrindstoneInputSlotMixin {
    /** Lets in the books that an improved grindstone can fill. */
    @ModifyReturnValue(method = "mayPlace", at = @At("RETURN"))
    private boolean spellbeasts$allowEmptyBooks(boolean allowed, ItemStack stack) {
        return allowed || GrindstoneMove.isEmptyBook(stack);
    }
}
