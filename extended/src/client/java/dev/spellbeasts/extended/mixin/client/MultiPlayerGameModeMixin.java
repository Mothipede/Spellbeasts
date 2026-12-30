package dev.spellbeasts.extended.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
    /** A tool that repairs itself while it mines looks like another tool to the game, and the block would start over. */
    @WrapOperation(method = "sameDestroyTarget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean spellbeasts$ignoreRepair(ItemStack selected, ItemStack started, Operation<Boolean> original) {
        if (selected.getDamageValue() != started.getDamageValue()) {
            selected = selected.copy();
            selected.setDamageValue(started.getDamageValue());
        }
        return original.call(selected, started);
    }
}
