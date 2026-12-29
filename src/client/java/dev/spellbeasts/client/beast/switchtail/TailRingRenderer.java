package dev.spellbeasts.client.beast.switchtail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.switchtail.TailRing;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;

/** Draws one ring: it draws together, glimmers, creeps round and shines once it is lit, and snaps shut. */
final class TailRingRenderer extends EntityRenderer<TailRing, TailRingRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/tail_ring/tail_ring.png");
    private static final Identifier GLIMMER = Spellbeasts.id("textures/entity/tail_ring/tail_ring_glow.png");
    private static final Identifier LIT = Spellbeasts.id("textures/entity/tail_ring/tail_ring_lit_glow.png");

    private final Model model;

    TailRingRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new Model(context.bakeLayer(SwitchtailClientModule.RING_LAYER));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TailRing ring, State state, float partialTicks) {
        super.extractRenderState(ring, state, partialTicks);
        state.yRot = ring.getYRot();
        state.isLit = ring.isLit() && !ring.isSnapped();
        state.snapping.copyFrom(ring.snapping);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        // The same steps that turn the model of any mob the right way up.
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501F, 0);
        collector.submitModel(model, state, pose, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        if (!state.snapping.isStarted()) {
            // Like the glow of the beasts, see BeastRenderer.
            collector.order(1).submitModel(model, state, pose, RenderTypes.eyes(state.isLit ? LIT : GLIMMER), state.lightCoords, OverlayTexture.NO_OVERLAY,
                    state.outlineColor);
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** What the renderer needs to know about a ring in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private boolean isLit;
        private final AnimationState snapping = new AnimationState();
    }

    /** Its three movements, one at a time. */
    private static final class Model extends EntityModel<State> {
        private static final int CLOSES_IN = (int) (TailRingAnimations.CLOSE.lengthInSeconds() * 20);

        private final KeyframeAnimation close;
        private final KeyframeAnimation creep;
        private final KeyframeAnimation snap;

        private Model(ModelPart root) {
            super(root);
            close = TailRingAnimations.CLOSE.bake(root);
            creep = TailRingAnimations.IDLE.bake(root);
            snap = TailRingAnimations.SNAP.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.snapping.isStarted()) {
                snap.apply(state.snapping, state.ageInTicks);
            } else if (state.ageInTicks < CLOSES_IN) {
                close.apply((long) (state.ageInTicks * 50), 1);
            } else if (state.isLit) {
                creep.apply((long) (state.ageInTicks * 50), 1);
            }
        }
    }
}
