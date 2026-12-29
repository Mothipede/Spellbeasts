package dev.spellbeasts.client.beast.webspider;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.beast.webspider.SilkWeb;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/** Draws a ball of silk while it flies, tumbling, and the web on the ground. */
final class SilkWebRenderer extends EntityRenderer<SilkWeb, SilkWebRenderer.State> {
    /** Degrees a tick. */
    private static final float TUMBLES = 25;

    private final Silk silk;

    SilkWebRenderer(EntityRendererProvider.Context context) {
        super(context);
        silk = new Silk(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SilkWeb web, State state, float partialTicks) {
        super.extractRenderState(web, state, partialTicks);
        state.isSpread = web.isSpread();
        // Each one lies differently.
        state.turn = web.getId() * 77 % 360;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, state.turn);
        if (state.isSpread) {
            silk.submitWeb(pose, collector, state.lightCoords);
        } else {
            pose.rotateDegrees(Axis.XP, state.ageInTicks * TUMBLES);
            silk.submitKnot(pose, collector, state.lightCoords);
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** What to draw in one frame. */
    static final class State extends EntityRenderState {
        private boolean isSpread;
        private float turn;
    }
}
