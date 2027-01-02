package dev.spellbeasts.extended.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.spellbeasts.client.colosseum.ColosseumSky;
import dev.spellbeasts.client.colosseum.ShaderPacks;
import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.colosseum.ColosseumModule;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The sky above the colosseum has no sun and no moon, and stars of its own. In black oil there is no sky at all. */
@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void spellbeasts$hideSunAndMoon(ClientLevel level, float partialTicks, Camera camera, SkyRenderState state, CallbackInfo info) {
        // The game fades both out in rain, with this number.
        if (level.dimension() == ColosseumModule.DIMENSION) {
            state.rainBrightness = 0;
        }
        // Or the glow of the evening would shine through the black fog.
        if (level.getFluidState(camera.blockPosition()).is(BookwildBlocks.INK_TAG)) {
            state.skybox = DimensionType.Skybox.NONE;
        }
    }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void spellbeasts$moreStars(RenderPass pass, float brightness, PoseStack poseStack, CallbackInfo info) {
        if (Minecraft.getInstance().level.dimension() == ColosseumModule.DIMENSION) {
            // With a shader pack it is drawn later, see LevelRendererMixin.
            if (!ShaderPacks.inUse()) {
                ColosseumSky.render(pass);
            }
            info.cancel();
        }
    }
}
