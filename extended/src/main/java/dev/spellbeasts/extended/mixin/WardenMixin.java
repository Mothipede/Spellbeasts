package dev.spellbeasts.extended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.boss.quietone.Unheard;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Warden.class)
abstract class WardenMixin {
    /** Everything it hears, smells and is angry at goes through here. */
    @ModifyReturnValue(method = "canTargetEntity", at = @At("RETURN"))
    private boolean spellbeasts$notices(boolean canTarget, Entity entity) {
        return canTarget && !Unheard.isUnknownTo((Warden) (Object) this, entity);
    }
}
