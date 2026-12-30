package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.power.PowerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ProjectileWeaponItem.class)
abstract class ProjectileWeaponItemMixin {
    /** Lets a beast save an arrow, at the same place as Infinity and after it. */
    @ModifyExpressionValue(method = "useAmmo", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;processAmmoUse(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;I)I"))
    private static int spellbeasts$savesArrow(int arrows, @Local(argsOnly = true, ordinal = 0) ItemStack weapon,
                                              @Local(argsOnly = true) LivingEntity holder) {
        return arrows > 0 && holder instanceof ServerPlayer player && PowerEvents.savesArrow(player, weapon) ? 0 : arrows;
    }
}
