package dev.spellbeasts.client.beast.mockmonkey;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.beast.mockmonkey.GhostShot;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.projectile.ArrowModel;
import net.minecraft.client.model.object.projectile.TridentModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TippableArrowRenderer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Unit;

/** Draws a ghost shot like the arrow or trident it copies, but half see-through. */
final class GhostShotRenderer extends EntityRenderer<GhostShot, GhostShotRenderer.State> {
    private static final int HALF_SEE_THROUGH = 0x80FFFFFF;

    private final ArrowModel arrow;
    private final TridentModel trident;

    GhostShotRenderer(EntityRendererProvider.Context context) {
        super(context);
        arrow = new ArrowModel(context.bakeLayer(ModelLayers.ARROW));
        trident = new TridentModel(context.bakeLayer(ModelLayers.TRIDENT));
    }

    /** An arrow's, and whether it is a trident. */
    static final class State extends ArrowRenderState {
        private boolean isTrident;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GhostShot shot, State state, float partialTicks) {
        super.extractRenderState(shot, state, partialTicks);
        state.xRot = shot.getXRot(partialTicks);
        state.yRot = shot.getYRot(partialTicks);
        state.isTrident = shot.isTrident();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, state.yRot - 90);
        // The two models point in different directions, as in the game's own renderers.
        poseStack.rotateDegrees(Axis.ZP, state.isTrident ? state.xRot + 90 : state.xRot);
        if (state.isTrident) {
            collector.submitModel(trident, Unit.INSTANCE, poseStack, RenderTypes.entityTranslucent(TridentModel.TEXTURE), state.lightCoords,
                    OverlayTexture.NO_OVERLAY, HALF_SEE_THROUGH, null, state.outlineColor);
        } else {
            collector.submitModel(arrow, state, poseStack, RenderTypes.entityTranslucent(TippableArrowRenderer.NORMAL_ARROW_LOCATION), state.lightCoords,
                    OverlayTexture.NO_OVERLAY, HALF_SEE_THROUGH, null, state.outlineColor);
        }
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
