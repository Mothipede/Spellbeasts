package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.boss.quietone.Unheard;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class VibrationsMixin {
    /** Nothing that the owner of the Quiet One does makes vibrations, not only their steps. */
    @ModifyReturnValue(method = "dampensVibrations", at = @At("RETURN"))
    private boolean spellbeasts$isUnheard(boolean dampens) {
        return dampens || Unheard.makesNoVibrations((Entity) (Object) this);
    }
}
