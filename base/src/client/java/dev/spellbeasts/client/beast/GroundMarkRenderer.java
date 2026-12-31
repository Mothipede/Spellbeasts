package dev.spellbeasts.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.beast.GroundMark;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;

/** Draws a mark that is an entity of its own. */
public final class GroundMarkRenderer extends EntityRenderer<GroundMark, GroundMarkRenderer.State> {
    public GroundMarkRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GroundMark mark, State state, float partialTicks) {
        super.extractRenderState(mark, state, partialTicks);
        state.shape.extract(mark.level(), mark.style(), state.x, state.y, state.z, mark.radius(), mark.filled(state.ageInTicks), state.ageInTicks);
    }

    @Override
    protected AABB getBoundingBoxForCulling(GroundMark mark, float partialTicks) {
        return super.getBoundingBoxForCulling(mark, partialTicks).inflate(mark.radius(), 4, mark.radius());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        state.shape.submit(pose, collector);
    }

    /** What to draw in one frame. */
    public static final class State extends EntityRenderState {
        private final GroundMarkShape shape = new GroundMarkShape();
    }
}
