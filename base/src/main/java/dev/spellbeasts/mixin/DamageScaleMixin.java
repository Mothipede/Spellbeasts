package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.beast.DamageScale;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
abstract class DamageScaleMixin {
    @ModifyExpressionValue(method = "hurtServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/damagesource/DamageSource;scalesWithDifficulty()Z"))
    private boolean spellbeasts$notByTheGame(boolean scales, @Local(argsOnly = true) DamageSource source) {
        return scales && !DamageScale.appliesTo(source);
    }

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float spellbeasts$byDifficulty(float damage, ServerLevel level, DamageSource source) {
        return DamageScale.appliesTo(source) ? damage * DamageScale.of(level.getDifficulty()) : damage;
    }
}
