package dev.spellbeasts.client.beast.rattlequill;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.rattlequill.RattlequillSpine;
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

/** Draws one quill: it shivers when it hits the ground, trembles when it is called, and shines whenever it can hurt or soon will. */
final class RattlequillSpineRenderer extends EntityRenderer<RattlequillSpine, RattlequillSpineRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/rattlequill_spine/rattlequill_spine.png");
    private static final Identifier GLOW = Spellbeasts.id("textures/entity/rattlequill_spine/rattlequill_spine_glow.png");
    /** How high above the ground its shaft lies in the model, in blocks. */
    private static final float SHAFT = 0.25F;
    /** How much longer the long quills of a rare beast are. */
    private static final float LONG = 1.5F;

    private final Model model;

    RattlequillSpineRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new Model(context.bakeLayer(RattlequillClientModule.SPINE_LAYER));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RattlequillSpine quill, State state, float partialTicks) {
        super.extractRenderState(quill, state, partialTicks);
        state.yRot = quill.getYRot(partialTicks);
        state.xRot = quill.getXRot(partialTicks);
        state.isLong = quill.isLong();
        state.isTrembling = quill.isTrembling();
        state.isLit = quill.isCalled() || !quill.isStanding();
        state.sticking.copyFrom(quill.sticking);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
        pose.rotateDegrees(Axis.XP, -state.xRot);
        if (state.isLong) {
            pose.scale(1, 1, LONG);
        }
        // It turns round its shaft and not round a point below it.
        pose.translate(0, -SHAFT, 0);
        // The same steps that turn the model of any mob the right way up.
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501F, 0);
        collector.submitModel(model, state, pose, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        if (state.isLit) {
            // Like the glow of the beasts, see BeastRenderer.
            collector.order(1).submitModel(model, state, pose, RenderTypes.eyes(GLOW), state.lightCoords, OverlayTexture.NO_OVERLAY,
                    state.outlineColor);
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** What the renderer needs to know about a quill in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private float xRot;
        private boolean isLong;
        private boolean isTrembling;
        private boolean isLit;
        private final AnimationState sticking = new AnimationState();
    }

    /** Its two movements. In the air it keeps still. */
    private static final class Model extends EntityModel<State> {
        private final KeyframeAnimation tremble;
        private final KeyframeAnimation stick;

        private Model(ModelPart root) {
            super(root);
            tremble = RattlequillSpineAnimations.IDLE.bake(root);
            stick = RattlequillSpineAnimations.STICK.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.isTrembling) {
                tremble.apply((long) (state.ageInTicks * 50), 1);
            } else if (!state.isLit) {
                stick.apply(state.sticking, state.ageInTicks);
            }
        }
    }
}
