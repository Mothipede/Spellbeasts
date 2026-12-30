package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.spellbeasts.boss.oldcinder.LavaSwimming;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class LavaTravelMixin {
    /** Whoever carries Old Cinder moves through lava the way everyone moves through water. */
    @ModifyExpressionValue(method = "travelInFluid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;isInWater()Z"))
    private boolean spellbeasts$swimInLava(boolean isInWater) {
        // Only asked when it is in water or lava.
        return isInWater || LavaSwimming.isAtHomeInLava((LivingEntity) (Object) this);
    }
}
