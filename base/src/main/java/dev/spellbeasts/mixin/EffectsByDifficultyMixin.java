package dev.spellbeasts.mixin;

import dev.spellbeasts.beast.DifficultyScale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
abstract class EffectsByDifficultyMixin {
    @ModifyVariable(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), argsOnly = true)
    private MobEffectInstance spellbeasts$shorterOnEasier(MobEffectInstance effect, MobEffectInstance sameEffect, Entity source) {
        return (Object) this instanceof ServerPlayer player ? DifficultyScale.effect(player, effect, source) : effect;
    }
}
