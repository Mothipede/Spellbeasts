package dev.spellbeasts.extended.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.spellbeasts.client.bookwild.RunerootWeapons;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsAndItemsRendererMixin {
    /** A runeroot crossbow moves while it is loaded, and is held straight when it is. */
    @WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z"))
    private boolean spellbeasts$alsoRuneroot(ItemStack stack, Object item, Operation<Boolean> original) {
        return original.call(stack, item) || RunerootWeapons.isKindOf(stack, item);
    }
}
