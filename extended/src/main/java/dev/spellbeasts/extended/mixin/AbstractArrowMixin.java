package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.beast.riptail.RiptailPower;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractArrow.class)
abstract class AbstractArrowMixin {
    /** Shots from a bow with a Riptail keep their speed under water. Tridents answer for themselves, and need no help. */
    @ModifyReturnValue(method = "getWaterInertia", at = @At("RETURN"))
    private float spellbeasts$waterInertia(float inertia) {
        return RiptailPower.waterInertia((AbstractArrow) (Object) this, inertia);
    }
}
