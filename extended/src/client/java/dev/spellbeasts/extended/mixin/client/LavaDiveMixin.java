package dev.spellbeasts.extended.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.spellbeasts.boss.oldcinder.LavaSwimming;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
abstract class LavaDiveMixin {
    /** Sneaking sinks whoever carries Old Cinder in lava, as it does in water. */
    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;isInWater()Z"))
    private boolean spellbeasts$sinkInLava(boolean isInWater) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        return isInWater || player.isInLava() && LavaSwimming.isAtHomeInLava(player);
    }
}
