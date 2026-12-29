package dev.spellbeasts.client.boss.hundredhide;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.hundredhide.Quill;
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

/** Draws a quill of the heron. Twice as large as its model once it stands, because players have to find it in the fight. */
final class QuillRenderer extends EntityRenderer<Quill, QuillRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/quill/quill.png");
    private static final Identifier GLOW = Spellbeasts.id("textures/entity/quill/quill_glow.png");
    private static final float SCALE = 2;
    /** How high the middle of the shaft is in the model, in blocks. */
    private static final float MIDDLE = 0.25F;
    /** From the middle to the tip. */
    private static final float TIP = 0.4F;

    private final Model model;

    QuillRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new Model(context.bakeLayer(HundredhideClientModule.QUILL));
    }

    /** One quill in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private float xRot;
        private final AnimationState stuck = new AnimationState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Quill quill, State state, float partialTicks) {
        super.extractRenderState(quill, state, partialTicks);
        state.yRot = quill.getYRot();
        state.xRot = quill.getXRot();
        state.stuck.copyFrom(quill.stuck);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
        pose.rotateDegrees(Axis.XP, -state.xRot);
        if (state.stuck.isStarted()) {
            // Its tip is in the floor, where the quill itself is.
            pose.translate(0, 0, TIP * SCALE);
        }
        // The same steps that turn the model of any mob the right way up.
        pose.scale(-SCALE, -SCALE, SCALE);
        pose.translate(0, MIDDLE - 1.501F, 0);
        collector.submitModel(model, state, pose, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        // Like the glow of the beasts, see BeastRenderer.
        collector.order(1).submitModel(model, state, pose, RenderTypes.eyes(GLOW), state.lightCoords, OverlayTexture.NO_OVERLAY,
                state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** It turns while it flies, shivers when it hits the floor, and then only its feather moves. */
    private static final class Model extends EntityModel<State> {
        private final KeyframeAnimation fly;
        private final KeyframeAnimation stick;
        private final KeyframeAnimation idle;

        private Model(ModelPart root) {
            super(root);
            fly = QuillAnimations.FLY.bake(root);
            stick = QuillAnimations.STICK.bake(root);
            idle = QuillAnimations.IDLE.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.stuck.isStarted()) {
                stick.apply(state.stuck, state.ageInTicks);
                idle.apply(state.stuck, state.ageInTicks);
            } else {
                fly.apply((long) (state.ageInTicks * 50), 1);
            }
        }
    }
}
