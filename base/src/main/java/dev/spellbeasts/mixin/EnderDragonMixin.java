package dev.spellbeasts.mixin;

import dev.spellbeasts.vanillaboss.VanillaBossModule;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderDragon.class)
abstract class EnderDragonMixin {
    @Shadow
    public int dragonDeathTime;

    /** Its new attacks. */
    @Inject(method = "aiStep", at = @At("HEAD"))
    private void spellbeasts$attack(CallbackInfo info) {
        EnderDragon dragon = (EnderDragon) (Object) this;
        if (dragon.level() instanceof ServerLevel level) {
            VanillaBossModule.tick(dragon, level);
        }
    }

    /** Fabric's event for deaths isn't enough: a dragon that is killed in the air dies without it. */
    @Inject(method = "tickDeath", at = @At("TAIL"))
    private void spellbeasts$reward(CallbackInfo info) {
        EnderDragon dragon = (EnderDragon) (Object) this;
        // The time is saved, so this comes only once.
        if (dragonDeathTime == 1 && !dragon.level().isClientSide()) {
            VanillaBossModule.onDragonDeath(dragon);
        }
    }
}
