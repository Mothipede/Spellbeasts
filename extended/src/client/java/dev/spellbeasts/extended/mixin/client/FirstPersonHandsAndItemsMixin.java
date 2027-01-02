package dev.spellbeasts.extended.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.spellbeasts.client.bookwild.RunerootWeapons;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FirstPersonHandsAndItems.class)
abstract class FirstPersonHandsAndItemsMixin {
    /** The other hand is hidden while one draws a runeroot bow or aims a runeroot crossbow. */
    @WrapOperation(method = {"evaluateWhichHandsToRender", "isChargedCrossbow"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z"))
    private static boolean spellbeasts$alsoRuneroot(ItemStack stack, Object item, Operation<Boolean> original) {
        return original.call(stack, item) || RunerootWeapons.isKindOf(stack, item);
    }
}
