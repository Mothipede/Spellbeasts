package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.runesilver.OwnValues;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantmentHelper.class)
abstract class EnchantmentHelperMixin {
    /** Sharpness past V, on runesilver. */
    @ModifyReturnValue(method = "modifyDamage", at = @At("RETURN"))
    private static float spellbeasts$sharpness(float damage, ServerLevel level, ItemStack weapon) {
        return damage + OwnValues.sharpness(level, weapon);
    }

    /** Protection past IV, on runesilver. */
    @ModifyReturnValue(method = "getDamageProtection", at = @At("RETURN"))
    private static float spellbeasts$protection(float protection, ServerLevel level, LivingEntity wearer, DamageSource source) {
        return protection + OwnValues.protection(level, wearer, source);
    }
}
