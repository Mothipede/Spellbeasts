package dev.spellbeasts.client.beast.newt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.newt.NewtTail;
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

/** Draws a tail without its newt: it thrashes on the ground, tumbles through the air, or swells up before it bursts. */
final class NewtTailRenderer extends EntityRenderer<NewtTail, NewtTailRenderer.State> {
    private static final Identifier TEXTURE = texture("newt_tail");
    private static final Identifier GLOW = texture("newt_tail_glow");
    private static final Identifier SECOND_TEXTURE = texture("newt_tail_b");
    private static final Identifier SECOND_GLOW = texture("newt_tail_b_glow");

    private final Model model;

    NewtTailRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new Model(context.bakeLayer(NewtClientModule.TAIL_LAYER));
        shadowRadius = 0.4F;
    }

    private static Identifier texture(String name) {
        return Spellbeasts.id("textures/entity/newt_tail/" + name + ".png");
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(NewtTail tail, State state, float partialTicks) {
        super.extractRenderState(tail, state, partialTicks);
        state.yRot = tail.getYRot(partialTicks);
        state.isSecond = tail.showsSecondSkin();
        state.isFlying = tail.isFlying();
        state.isSwelling = tail.isSwelling();
        state.swelling.copyFrom(tail.swelling);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
        // The same steps that turn the model of any mob the right way up.
        pose.scale(-NewtRenderer.SIZE, -NewtRenderer.SIZE, NewtRenderer.SIZE);
        pose.translate(0, -1.501F, 0);
        collector.submitModel(model, state, pose, state.isSecond ? SECOND_TEXTURE : TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        // Like the glow of the beasts, see BeastRenderer.
        collector.order(1).submitModel(model, state, pose, RenderTypes.eyes(state.isSecond ? SECOND_GLOW : GLOW), state.lightCoords, OverlayTexture.NO_OVERLAY,
                state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** What the renderer needs to know about a tail in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private boolean isSecond;
        private boolean isFlying;
        private boolean isSwelling;
        private final AnimationState swelling = new AnimationState();
    }

    /** Its three movements, one at a time. */
    private static final class Model extends EntityModel<State> {
        private final KeyframeAnimation thrash;
        private final KeyframeAnimation fly;
        private final KeyframeAnimation swell;

        private Model(ModelPart root) {
            super(root);
            thrash = NewtTailAnimations.IDLE.bake(root);
            fly = NewtTailAnimations.FLY.bake(root);
            swell = NewtTailAnimations.SWELL.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            if (state.isSwelling) {
                swell.apply(state.swelling, state.ageInTicks);
            } else {
                (state.isFlying ? fly : thrash).apply((long) (state.ageInTicks * 50), 1);
            }
        }
    }
}
