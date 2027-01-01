package dev.spellbeasts.extended.mixin.client;

import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.spellbeasts.client.colosseum.ColosseumSky;
import dev.spellbeasts.client.colosseum.ShaderPacks;
import dev.spellbeasts.colosseum.ColosseumModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the black hole above the colosseum for players with a shader pack. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Shadow
    private boolean shouldRenderSky() {
        throw new AssertionError();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void spellbeasts$skyAfterShaderPack(GraphicsResourceAllocator allocator, boolean outline, CameraRenderState camera, GpuBufferSlice fog, boolean consistentDepth, CallbackInfo info) {
        Minecraft client = Minecraft.getInstance();
        if (client.level != null && client.level.dimension() == ColosseumModule.DIMENSION && ShaderPacks.inUse() && shouldRenderSky()) {
            ColosseumSky.renderOver(client.gameRenderer.mainRenderTarget(), camera.viewRotationMatrix);
        }
    }
}
