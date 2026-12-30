package dev.spellbeasts.client.binder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.binder.BinderShot;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws a shot that has a model of its own, with its front in the direction of its flight. */
final class ShotRenderer<T extends BinderShot> extends EntityRenderer<T, ShotRenderer.State> {
    /** Half its hitbox. */
    private static final float CENTRE = 0.25F;
    /** The art kit builds every model on the ground, and these with their middle this many blocks below its origin. */
    private static final float MODEL_CENTRE = 20 / 16F;

    private final Model model;
    private final Identifier skin;
    private final Identifier glow;

    /** @param layer has the name of the textures */
    ShotRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, AnimationDefinition flight) {
        super(context);
        model = new Model(context.bakeLayer(layer), flight);
        skin = layer.model().withPath(name -> "textures/entity/" + name + "/" + name + ".png");
        glow = layer.model().withPath(name -> "textures/entity/" + name + "/" + name + "_glow.png");
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T shot, State state, float partialTicks) {
        super.extractRenderState(shot, state, partialTicks);
        Vec3 flight = shot.getDeltaMovement();
        state.yaw = (float) Mth.atan2(flight.x, flight.z) * Mth.RAD_TO_DEG;
        state.pitch = (float) Mth.atan2(flight.y, flight.horizontalDistance()) * Mth.RAD_TO_DEG;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0, CENTRE, 0);
        poseStack.rotateDegrees(Axis.YP, state.yaw);
        // Half a turn more, because models are upside down and look to minus z.
        poseStack.rotateDegrees(Axis.XP, 180 - state.pitch);
        poseStack.translate(0, -MODEL_CENTRE, 0);
        collector.submitModel(model, state, poseStack, RenderTypes.entityCutout(skin),
                state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        collector.order(1).submitModel(model, state, poseStack, RenderTypes.eyes(glow),
                state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** What to draw in one frame. */
    static final class State extends EntityRenderState {
        private float yaw;
        private float pitch;
    }

    private static final class Model extends EntityModel<State> {
        private final KeyframeAnimation flight;

        private Model(ModelPart root, AnimationDefinition flight) {
            super(root);
            this.flight = flight.bake(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            flight.apply((long) (state.ageInTicks * 50), 1);
        }
    }
}
