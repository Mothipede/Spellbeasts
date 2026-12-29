package dev.spellbeasts.client.boss.nineswords;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.nineswords.OldBlade;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Draws a blade in the ground, or on its way through the room. */
final class OldBladeRenderer extends EntityRenderer<OldBlade, OldBladeRenderer.State> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/old_blade/old_blade.png");
    /** The middle of the blade, in blocks above its point. While it flies point first, that is at the height of the entity. */
    private static final float MIDDLE = 9 / 16F;

    private final Model model;

    OldBladeRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new Model(context.bakeLayer(NineSwordsClientModule.BLADE_LAYER));
        shadowRadius = 0.25F;
    }

    /** One blade in one frame. */
    static final class State extends EntityRenderState {
        private OldBlade.Pose pose = OldBlade.Pose.STUCK;
        private float yaw;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(OldBlade blade, State state, float partialTicks) {
        super.extractRenderState(blade, state, partialTicks);
        state.pose = blade.pose();
        state.yaw = blade.getYRot(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        if (state.pose == OldBlade.Pose.FLYING) {
            poseStack.translate(0, -MIDDLE, 0);
        }
        // What the game does for every mob.
        poseStack.rotateDegrees(Axis.YP, 180 - state.yaw);
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -1.501F, 0);
        collector.submitModel(model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static final class Model extends EntityModel<State> {
        private final Map<OldBlade.Pose, KeyframeAnimation> poses = new EnumMap<>(OldBlade.Pose.class);

        private Model(ModelPart root) {
            super(root);
            poses.put(OldBlade.Pose.SPINNING, OldBladeAnimations.SPIN.bake(root));
            poses.put(OldBlade.Pose.STUCK, OldBladeAnimations.IDLE.bake(root));
            poses.put(OldBlade.Pose.SHAKING, OldBladeAnimations.SHAKE.bake(root));
            poses.put(OldBlade.Pose.FLYING, OldBladeAnimations.FLY.bake(root));
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            poses.get(state.pose).apply((long) (state.ageInTicks * 50), 1);
        }
    }
}