package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.beast.rimehare.RimeharePower;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class FrozenSolidMixin {
    /** What a Rimehare has frozen neither moves nor attacks. Slowness alone would let it go on biting and shooting. */
    @ModifyReturnValue(method = "isImmobile", at = @At("RETURN"))
    private boolean spellbeasts$isFrozenSolid(boolean immobile) {
        return immobile || RimeharePower.isFrozenSolid((LivingEntity) (Object) this);
    }
}
