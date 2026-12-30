package dev.spellbeasts.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a thing that is a block, such as a boulder. It is lit as a whole, like TNT. Drawn like a falling block, its underside
 * would take its light from inside the ground, and come up black.
 */
public abstract class BlockThingRenderer<T extends Entity> extends EntityRenderer<T, BlockThingRenderer.State> {
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();

    private final BlockModelResolver models;

    protected BlockThingRenderer(EntityRendererProvider.Context context) {
        super(context);
        models = context.getBlockModelResolver();
    }

    @Override
    public final State createRenderState() {
        return new State();
    }

    /** Shows it as this block, of this size, with its middle this high over its place. */
    protected final void show(State state, BlockState block, float size, float middle) {
        models.update(state.block, block, CONTEXT);
        state.size = size;
        state.middle = middle;
    }

    /** Lets it tumble over its edges the way it goes, by this angle in radians. */
    protected final void tumble(State state, Vec3 way, float turned) {
        state.heading = (float) Mth.atan2(way.x, way.z);
        state.turned = turned;
    }

    @Override
    public final void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0, state.middle, 0);
        pose.rotate(Axis.YP, state.heading);
        pose.rotate(Axis.XP, state.turned);
        pose.scale(state.size, state.size, state.size);
        pose.translate(-0.5F, -0.5F, -0.5F);
        state.block.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** What the renderer needs to know about it in one frame. Angles in radians. */
    public static final class State extends EntityRenderState {
        private final BlockModelRenderState block = new BlockModelRenderState();
        private float size;
        private float middle;
        private float heading;
        private float turned;
    }
}
