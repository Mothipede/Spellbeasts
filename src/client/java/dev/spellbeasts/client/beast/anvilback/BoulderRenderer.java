package dev.spellbeasts.client.beast.anvilback;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.beast.anvilback.Boulder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws the boulder as a block that tumbles over its edges, the way vanilla draws falling blocks. */
final class BoulderRenderer extends EntityRenderer<Boulder, BoulderRenderer.State> {
    /** A little smaller than a block. */
    private static final float SIZE = 0.9F;

    BoulderRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.45F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Boulder boulder, State state, float partialTicks) {
        super.extractRenderState(boulder, state, partialTicks);
        Vec3 way = boulder.getDeltaMovement();
        state.heading = (float) Mth.atan2(way.x, way.z);
        // A quarter turn for each side that touches the ground.
        state.turned = boulder.rolled(partialTicks) / SIZE * Mth.HALF_PI;
        state.risen = boulder.risen(partialTicks);
        BlockPos pos = BlockPos.containing(boulder.getX(), boulder.getBoundingBox().maxY, boulder.getZ());
        state.block.randomSeedPos = BlockPos.ZERO;
        state.block.blockPos = pos;
        state.block.blockState = boulder.stone();
        if (boulder.level() instanceof ClientLevel level) {
            state.block.biome = level.getBiome(pos);
            state.block.cardinalLighting = level.cardinalLighting();
            state.block.lightEngine = level.getLightEngine();
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        // The middle of a cube is higher while it stands on its edge.
        float middle = SIZE / 2 * (Mth.abs(Mth.cos(state.turned)) + Mth.abs(Mth.sin(state.turned)));
        poseStack.pushPose();
        poseStack.translate(0, middle - (1 - state.risen) * SIZE, 0);
        poseStack.mulPose(Axis.YP.rotation(state.heading));
        poseStack.mulPose(Axis.XP.rotation(state.turned));
        poseStack.scale(SIZE, SIZE, SIZE);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        collector.submitMovingBlock(poseStack, state.block, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** What the renderer needs to know about a boulder in one frame. Angles in radians. */
    static final class State extends EntityRenderState {
        private final MovingBlockRenderState block = new MovingBlockRenderState();
        private float heading;
        private float turned;
        private float risen;
    }
}
