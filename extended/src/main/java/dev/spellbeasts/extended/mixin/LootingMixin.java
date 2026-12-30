package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.power.PowerEvents;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.EnchantedCountIncreaseFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceWithEnchantedBonusCondition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The two places where loot tables look at Looting: how many of a thing drop, and whether a rare thing drops. */
@Mixin({EnchantedCountIncreaseFunction.class, LootItemRandomChanceWithEnchantedBonusCondition.class})
abstract class LootingMixin {
    @WrapOperation(method = {"run", "test(Lnet/minecraft/world/level/storage/loot/LootContext;)Z"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getEnchantmentLevel(Lnet/minecraft/core/Holder;Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int spellbeasts$looting(Holder<Enchantment> enchantment, LivingEntity killer, Operation<Integer> original,
                                    @Local(argsOnly = true) LootContext context) {
        int vanilla = original.call(enchantment, killer);
        return enchantment.is(Enchantments.LOOTING)
                ? PowerEvents.lootingFor(vanilla, context.getOptional(LootContextParams.DAMAGE_SOURCE)) : vanilla;
    }
}
