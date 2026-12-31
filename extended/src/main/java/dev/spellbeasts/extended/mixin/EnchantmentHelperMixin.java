package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.beast.clinger.Grip;
import dev.spellbeasts.beast.quarrymole.QuarrymolePower;
import dev.spellbeasts.runesilver.OwnValues;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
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

    /** A crossbow with a Quarrymole loads faster. */
    @ModifyReturnValue(method = "modifyCrossbowChargingTime", at = @At("RETURN"))
    private static float spellbeasts$chargeTime(float seconds, ItemStack crossbow) {
        return QuarrymolePower.chargeTime(crossbow, seconds);
    }

    /** Armour with a Clinger stays on, by the same rule and with the same exceptions as with Curse of Binding. */
    @ModifyReturnValue(method = "has", at = @At("RETURN"))
    private static boolean spellbeasts$staysOn(boolean has, ItemStack item, DataComponentType<?> effect) {
        return has || effect == EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE && Grip.holds(item);
    }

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
