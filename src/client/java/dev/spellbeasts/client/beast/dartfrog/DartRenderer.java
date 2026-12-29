package dev.spellbeasts.client.beast.dartfrog;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.dartfrog.Dart;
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

/** Draws one dart. It turns round its shaft, and its wet tip shines. A bone from the back of a rare one doesn't. */
final class DartRenderer extends EntityRenderer<Dart, DartRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/dart_frog_dart/dart_frog_dart.png");
    private static final Identifier GLOW = Spellbeasts.id("textures/entity/dart_frog_dart/dart_frog_dart_glow.png");
    private static final Identifier BONE = Spellbeasts.id("textures/entity/dart_frog_dart/dart_frog_dart_bone.png");
    /** How high above the ground its shaft lies in the model, in blocks. */
    private static final float SHAFT = 0.25F;

    private final Model model;

    DartRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new Model(context.bakeLayer(DartfrogClientModule.DART_LAYER));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Dart dart, State state, float partialTicks) {
        super.extractRenderState(dart, state, partialTicks);
        state.yRot = dart.getYRot(partialTicks);
        state.xRot = dart.getXRot(partialTicks);
        state.isBone = dart.isBone();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, 180 - state.yRot);
        pose.rotateDegrees(Axis.XP, -state.xRot);
        // It turns round its shaft and not round a point below it.
        pose.translate(0, -SHAFT, 0);
        // The same steps that turn the model of any mob the right way up.
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501F, 0);
        collector.submitModel(model, state, pose, state.isBone ? BONE : TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        if (!state.isBone) {
            // Like the glow of the beasts, see BeastRenderer.
            collector.order(1).submitModel(model, state, pose, RenderTypes.eyes(GLOW), state.lightCoords, OverlayTexture.NO_OVERLAY,
                    state.outlineColor);
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** What the renderer needs to know about a dart in one frame. */
    static final class State extends EntityRenderState {
        private float yRot;
        private float xRot;
        private boolean isBone;
    }

    /** Its only movement. */
    private static final class Model extends EntityModel<State> {
        private final KeyframeAnimation spin;

        private Model(ModelPart root) {
            super(root);
            spin = DartAnimations.IDLE.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            spin.apply((long) (state.ageInTicks * 50), 1);
        }
    }
}
