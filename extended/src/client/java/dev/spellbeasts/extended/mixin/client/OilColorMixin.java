package dev.spellbeasts.extended.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.spellbeasts.bookwild.BookwildBlocks;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FogRenderer.class)
abstract class OilColorMixin {
    /** The longer you are in water, the brighter its fog gets. That would turn the black of the oil into orange. */
    @ModifyExpressionValue(method = "computeFogColor", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getWaterVision()F"))
    private float spellbeasts$staysBlack(float vision, @Local(argsOnly = true) Camera camera, @Local(argsOnly = true) ClientLevel level) {
        return level.getFluidState(camera.blockPosition()).is(BookwildBlocks.INK_TAG) ? 0 : vision;
    }
}
