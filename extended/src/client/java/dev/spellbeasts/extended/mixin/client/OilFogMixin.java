package dev.spellbeasts.extended.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.bookwild.BookwildBlocks;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Black oil closes in on you like powder snow, but black. Eyes never get used to it as they do to water: three blocks is
 * always all you see, just enough for the teeth of whatever swims up to you.
 */
@Mixin(WaterFogEnvironment.class)
abstract class OilFogMixin {
    @Unique
    private static final float SIGHT = 3;
    @Unique
    private static final Vector3fc BLACK = new Vector3f(0.04F, 0.027F, 0.023F);

    @Inject(method = "setupFog", at = @At("TAIL"))
    private void spellbeasts$closeIn(FogData fog, Camera camera, ClientLevel level, float distance, DeltaTracker delta, CallbackInfo info) {
        if (spellbeasts$isInOil(level, camera)) {
            boolean isWatching = camera.entity() != null && camera.entity().isSpectator();
            fog.environmentalStart = 0;
            fog.environmentalEnd = isWatching ? distance : SIGHT;
            fog.skyEnd = fog.environmentalEnd;
            fog.cloudEnd = fog.environmentalEnd;
        }
    }

    @ModifyReturnValue(method = "getBaseColor", at = @At("RETURN"))
    private Vector3fc spellbeasts$isBlack(Vector3fc color, ClientLevel level, Camera camera, int distance, float partialTick) {
        return spellbeasts$isInOil(level, camera) ? BLACK : color;
    }

    @Unique
    private static boolean spellbeasts$isInOil(ClientLevel level, Camera camera) {
        return level.getFluidState(camera.blockPosition()).is(BookwildBlocks.INK_TAG);
    }
}
