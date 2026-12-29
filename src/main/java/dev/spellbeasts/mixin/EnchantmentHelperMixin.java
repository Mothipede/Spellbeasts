package dev.spellbeasts.mixin;

import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnchantmentHelper.class)
abstract class EnchantmentHelperMixin {
    /**
     * Turns off the enchantments of worn and held items that are worn out, such as Protection and Thorns. The method of the
     * same name without a slot stays as it is, because Mending goes through it.
     */
    @Inject(method = "runIterationOnItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentInSlotVisitor;)V",
            at = @At("HEAD"), cancellable = true)
    private static void spellbeasts$wornOutHasNoEnchantments(ItemStack item, EquipmentSlot slot, LivingEntity owner,
                                                             @Coerce Object visitor, CallbackInfo info) {
        if (AnvilbackPower.isWornOut(item)) {
            info.cancel();
        }
    }
}
