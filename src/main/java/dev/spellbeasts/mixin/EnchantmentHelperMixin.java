package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.beast.clinger.Grip;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantmentHelper.class)
abstract class EnchantmentHelperMixin {
    /** Armour with a Clinger stays on, by the same rule and with the same exceptions as with Curse of Binding. */
    @ModifyReturnValue(method = "has", at = @At("RETURN"))
    private static boolean spellbeasts$staysOn(boolean has, ItemStack item, DataComponentType<?> effect) {
        return has || effect == EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE && Grip.holds(item);
    }
}
