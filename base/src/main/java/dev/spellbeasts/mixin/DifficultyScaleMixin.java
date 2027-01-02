package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.beast.DifficultyScale;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
abstract class DifficultyScaleMixin {
    @ModifyExpressionValue(method = "hurtServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/damagesource/DamageSource;scalesWithDifficulty()Z"))
    private boolean spellbeasts$notByTheGame(boolean scales, @Local(argsOnly = true) DamageSource source) {
        return scales && !DifficultyScale.appliesTo(source);
    }

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float spellbeasts$byDifficulty(float damage, ServerLevel level, DamageSource source) {
        return DifficultyScale.damage((Player) (Object) this, source, damage);
    }
}
