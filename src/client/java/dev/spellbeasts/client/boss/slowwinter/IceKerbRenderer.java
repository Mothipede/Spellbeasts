package dev.spellbeasts.client.boss.slowwinter;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.boss.slowwinter.IceKerb;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;

/** Draws a piece of the kerb as a block of ice that shoots up out of the floor. */
final class IceKerbRenderer extends EntityRenderer<IceKerb, IceKerbRenderer.State> {
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
    private static final float RISES_IN = 3;

    private final BlockModelResolver models;

    IceKerbRenderer(EntityRendererProvider.Context context) {
        super(context);
        models = context.getBlockModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(IceKerb kerb, State state, float partialTicks) {
        super.extractRenderState(kerb, state, partialTicks);
        // The pieces of a slanting kerb overlap. At the same size their faces would flicker.
        state.size = 1 - 0.015F * Math.floorMod(kerb.getId(), 5);
        models.update(state.block, Blocks.PACKED_ICE.defaultBlockState(), CONTEXT);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float risen = Math.min(1, state.ageInTicks / RISES_IN);
        poseStack.pushPose();
        poseStack.translate(-state.size / 2, (risen - 1) * state.size, -state.size / 2);
        poseStack.scale(state.size, state.size, state.size);
        state.block.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** What the renderer needs to know about one piece in one frame. */
    static final class State extends EntityRenderState {
        private final BlockModelRenderState block = new BlockModelRenderState();
        private float size;
    }
}
