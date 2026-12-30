package dev.spellbeasts.mixin;

import dev.spellbeasts.curse.DeathCurse;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class DeathCurseMixin {
    /** The last moment at which a dead player still has their things and the game still says who did it. */
    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void spellbeasts$curseTheDead(ServerLevel level, DamageSource source, CallbackInfo info) {
        if ((Object) this instanceof ServerPlayer player) {
            DeathCurse.onDeath(player, source);
        }
    }
}
