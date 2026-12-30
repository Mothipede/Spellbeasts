package dev.spellbeasts.extended.mixin.client;

import dev.spellbeasts.boss.oldcinder.LavaSwimming;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LavaFogEnvironment.class)
abstract class LavaFogMixin {
    /** Whoever carries Old Cinder sees through lava. */
    @Inject(method = "setupFog", at = @At("TAIL"))
    private void spellbeasts$seeThroughLava(FogData fog, Camera camera, ClientLevel level, float renderDistance,
                                            DeltaTracker deltaTracker, CallbackInfo info) {
        if (!camera.entity().isSpectator() && LavaSwimming.isAtHomeInLava(camera.entity())) {
            fog.environmentalStart = 0;
            fog.environmentalEnd = LavaSwimming.SIGHT;
            fog.skyEnd = LavaSwimming.SIGHT;
            fog.cloudEnd = LavaSwimming.SIGHT;
        }
    }
}
