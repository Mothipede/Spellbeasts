package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CombatRules.class)
abstract class CombatRulesMixin {
    /** Lets a power weaken armour, at the same place as the Breach enchantment. */
    @ModifyExpressionValue(method = "getDamageAfterAbsorb", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;modifyArmorEffectiveness(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private static float spellbeasts$pierceArmour(float armour, @Local(argsOnly = true) LivingEntity victim,
                                                  @Local(argsOnly = true) DamageSource source) {
        return AnvilbackPower.armourAgainst(source, victim, armour);
    }
}
