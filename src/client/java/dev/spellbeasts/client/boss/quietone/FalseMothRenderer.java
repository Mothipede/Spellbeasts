package dev.spellbeasts.client.boss.quietone;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.quietone.FalseMoth;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/** Draws a false moth exactly like the Quiet One, only that its eyes never open. */
final class FalseMothRenderer extends EntityRenderer<FalseMoth, BeastRenderState> {
    private static final Identifier TEXTURE = Spellbeasts.id("textures/entity/the_quiet_one/the_quiet_one.png");
    /** How far the wings of the real one beat in a tick on the circle, as the game counts steps. */
    private static final float STEPS_PER_TICK = 0.63F;

    private final BeastModel<BeastRenderState> model;

    FalseMothRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new BeastModel<>(context.bakeLayer(TheQuietOneClientModule.LAYER), TheQuietOneRenderer.ANIMATIONS, null);
        shadowRadius = 0.9F;
    }

    /** Like the real one, or it would vanish earlier at the edge of the screen. */
    @Override
    protected AABB getBoundingBoxForCulling(FalseMoth moth, float partialTicks) {
        return super.getBoundingBoxForCulling(moth, partialTicks).inflate(BeastRenderer.BEYOND_ITS_BOX);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }

    @Override
    public void extractRenderState(FalseMoth moth, BeastRenderState state, float partialTicks) {
        super.extractRenderState(moth, state, partialTicks);
        state.bodyRot = moth.getYRot(partialTicks);
        state.walkAnimationSpeed = 1;
        state.walkAnimationPos = state.ageInTicks * STEPS_PER_TICK;
        state.attack = moth.isSwooping() ? "dust_line" : null;
        state.action.copyFrom(moth.swoop);
    }

    @Override
    public void submit(BeastRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        // What the game does for every mob.
        poseStack.rotateDegrees(Axis.YP, 180 - state.bodyRot);
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -1.501F, 0);
        collector.submitModel(model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
