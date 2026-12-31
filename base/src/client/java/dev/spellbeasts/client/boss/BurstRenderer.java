package dev.spellbeasts.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.boss.Burst;
import dev.spellbeasts.client.beast.Aura;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/** Draws the cracks in the ground, and the bolt or the blade of light that stands on them. */
final class BurstRenderer extends EntityRenderer<Burst, BurstRenderer.State> {
    BurstRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** One burst in one frame. */
    static final class State extends EntityRenderState {
        private Identifier owner;
        private float radius;
        private float yaw;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Burst burst, State state, float partialTicks) {
        super.extractRenderState(burst, state, partialTicks);
        state.owner = burst.owner();
        state.radius = burst.radius();
        state.yaw = burst.getYRot();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Burst burst, float partialTicks) {
        return super.getBoundingBoxForCulling(burst, partialTicks).inflate(burst.radius(), 6, burst.radius());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        Aura.burst(state.owner, state.radius, state.yaw, state.ageInTicks, pose, collector);
    }
}
