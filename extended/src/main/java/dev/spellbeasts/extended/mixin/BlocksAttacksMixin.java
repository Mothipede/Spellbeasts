package dev.spellbeasts.extended.mixin;

import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlocksAttacks.class)
abstract class BlocksAttacksMixin {
    /** An axe is about to shut a shield for a few seconds. */
    @Inject(method = "disable", at = @At("HEAD"), cancellable = true)
    private void spellbeasts$keepUp(ServerLevel level, LivingEntity user, float baseSeconds, ItemStack shield, CallbackInfo info) {
        if (AnvilbackPower.keepsShieldUp(level, user, shield)) {
            info.cancel();
        }
    }
}
