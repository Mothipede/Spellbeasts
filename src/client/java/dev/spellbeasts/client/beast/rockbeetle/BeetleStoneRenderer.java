package dev.spellbeasts.client.beast.rockbeetle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.beast.rockbeetle.BeetleStone;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws a stone of the Gritbeetle as a small block that tumbles, or a big one that shakes and falls. Lit as a whole, like TNT. */
final class BeetleStoneRenderer extends EntityRenderer<BeetleStone, BeetleStoneRenderer.State> {
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
    private static final float SMALL = 0.45F;
    private static final float BIG = 0.9F;

    private final BlockModelResolver models;

    BeetleStoneRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.25F;
        models = context.getBlockModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BeetleStone stone, State state, float partialTicks) {
        super.extractRenderState(stone, state, partialTicks);
        Vec3 way = stone.getDeltaMovement();
        state.heading = (float) Mth.atan2(way.x, way.z);
        state.turned = stone.turned(partialTicks);
        state.size = stone.falls() ? BIG : SMALL;
        models.update(state.block, stone.stone(), CONTEXT);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0, state.size / 2, 0);
        poseStack.rotate(Axis.YP, state.heading);
        poseStack.rotate(Axis.XP, state.turned);
        poseStack.scale(state.size, state.size, state.size);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        state.block.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** What the renderer needs to know about a stone in one frame. Angles in radians. */
    static final class State extends EntityRenderState {
        private final BlockModelRenderState block = new BlockModelRenderState();
        private float heading;
        private float turned;
        private float size;
    }
}
