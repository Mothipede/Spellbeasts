package dev.spellbeasts.client.boss.hundredhide;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.hundredhide.InkMark;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Draws a strip of ink on the flat floor of the arena. It fills from both edges to the middle, and once it is full, it
 * snaps. The layer of the lightning lines can't be used here: it only adds light, and ink on white paper is dark.
 */
final class InkMarkRenderer extends EntityRenderer<InkMark, InkMarkRenderer.State> {
    /** A plain white picture. */
    private static final RenderType INK = RenderTypes.entityTranslucent(Spellbeasts.id("textures/entity/bolt_ring.png"));

    private static final float BORDER = 0.12F;
    /** Above the ground, so that the two don't flicker. */
    private static final float LIFT = 0.02F;
    /** The filling lies on the thin wash, and the border on both. */
    private static final float FILL_LIFT = 0.03F;
    private static final float BORDER_LIFT = 0.04F;

    private static final int WASH_COLOR = 0x5014131A;
    private static final int FILL_COLOR = 0xD014131A;
    private static final int BORDER_COLOR = 0xFFB8892B;

    InkMarkRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** One strip in one frame. */
    static final class State extends EntityRenderState {
        private float length;
        private float half;
        private float filled;
        /** The direction it runs, along the ground. */
        private float alongX;
        private float alongZ;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(InkMark mark, State state, float partialTicks) {
        super.extractRenderState(mark, state, partialTicks);
        state.length = mark.length();
        state.half = mark.halfWidth();
        state.filled = mark.filled(state.ageInTicks);
        float angle = mark.getYRot(partialTicks) * Mth.DEG_TO_RAD;
        state.alongX = -Mth.sin(angle);
        state.alongZ = Mth.cos(angle);
    }

    @Override
    protected AABB getBoundingBoxForCulling(InkMark mark, float partialTicks) {
        return super.getBoundingBoxForCulling(mark, partialTicks).inflate(mark.length(), 1, mark.length());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        collector.submitCustomGeometry(poseStack, INK, (pose, buffer) -> {
            float half = state.half;
            float empty = half * (1 - state.filled);
            flat(state, pose, buffer, -half, half, LIFT, WASH_COLOR);
            flat(state, pose, buffer, -half, -empty, FILL_LIFT, FILL_COLOR);
            flat(state, pose, buffer, empty, half, FILL_LIFT, FILL_COLOR);
            flat(state, pose, buffer, -half, BORDER - half, BORDER_LIFT, BORDER_COLOR);
            flat(state, pose, buffer, half - BORDER, half, BORDER_LIFT, BORDER_COLOR);
        });
    }

    /** The whole length of the strip, from one distance to its left or right to another. */
    private static void flat(State state, PoseStack.Pose pose, VertexConsumer buffer, float left, float right, float height, int color) {
        vertex(state, pose, buffer, 0, left, height, color);
        vertex(state, pose, buffer, 0, right, height, color);
        vertex(state, pose, buffer, state.length, right, height, color);
        vertex(state, pose, buffer, state.length, left, height, color);
    }

    private static void vertex(State state, PoseStack.Pose pose, VertexConsumer buffer, float along, float side, float height, int color) {
        float x = state.alongX * along - state.alongZ * side;
        float z = state.alongZ * along + state.alongX * side;
        // Always bright, so that the gold can be seen at night as well.
        buffer.addVertex(pose, x, height, z).setColor(color).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
