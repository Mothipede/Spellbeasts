package dev.spellbeasts.mixin;

import dev.spellbeasts.curse.DeathCurse;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Player.class)
abstract class DeathCurseHungerMixin {
    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float spellbeasts$cursedHunger(float amount) {
        return (Object) this instanceof ServerPlayer player ? DeathCurse.exhaustion(player, amount) : amount;
    }
}
