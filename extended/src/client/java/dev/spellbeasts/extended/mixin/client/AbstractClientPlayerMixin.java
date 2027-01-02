package dev.spellbeasts.extended.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.spellbeasts.client.bookwild.RunerootWeapons;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin {
    /** The view narrows while a runeroot bow is drawn. */
    @WrapOperation(method = "getFieldOfViewModifier", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z"))
    private boolean spellbeasts$alsoRuneroot(ItemStack stack, Object item, Operation<Boolean> original) {
        return original.call(stack, item) || RunerootWeapons.isKindOf(stack, item);
    }
}
