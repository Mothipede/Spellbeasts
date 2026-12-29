package dev.spellbeasts.mixin;

import dev.spellbeasts.vanillaboss.VanillaBossModule;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WitherBoss.class)
abstract class WitherBossMixin {
    /** Its new attacks. At the end, so that a dash overrules where vanilla wants it to drift. Every return, because while it grows vanilla leaves early. */
    @Inject(method = "customServerAiStep", at = @At("RETURN"))
    private void spellbeasts$attack(ServerLevel level, CallbackInfo info) {
        VanillaBossModule.tick((WitherBoss) (Object) this, level);
    }
}
