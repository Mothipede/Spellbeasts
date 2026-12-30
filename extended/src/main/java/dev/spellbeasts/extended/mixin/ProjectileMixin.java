package dev.spellbeasts.extended.mixin;

import dev.spellbeasts.power.PowerEvents;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Projectile.class)
abstract class ProjectileMixin {
    /** The game does this for everything that is shot or thrown, right after adding it to the world. */
    @Inject(method = "applyOnProjectileSpawned", at = @At("TAIL"))
    private void spellbeasts$onShot(CallbackInfo info) {
        if ((Object) this instanceof AbstractArrow arrow) {
            PowerEvents.onShot(arrow);
        }
    }
}
