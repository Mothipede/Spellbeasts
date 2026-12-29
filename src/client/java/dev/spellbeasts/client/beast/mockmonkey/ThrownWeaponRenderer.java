package dev.spellbeasts.client.beast.mockmonkey;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.spellbeasts.beast.mockmonkey.ThrownWeapon;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

/** Draws a thrown weapon as a disc: lying flat and turning fast. */
final class ThrownWeaponRenderer extends EntityRenderer<ThrownWeapon, ThrownItemRenderState> {
    /** Degrees a tick. Slow enough for the eye to follow. */
    private static final float SPIN = 40;

    private final ItemModelResolver items;

    ThrownWeaponRenderer(EntityRendererProvider.Context context) {
        super(context);
        items = context.getItemModelResolver();
    }

    @Override
    public ThrownItemRenderState createRenderState() {
        return new ThrownItemRenderState();
    }

    @Override
    public void extractRenderState(ThrownWeapon weapon, ThrownItemRenderState state, float partialTicks) {
        super.extractRenderState(weapon, state, partialTicks);
        items.updateForNonLiving(state.item, weapon.item(), ItemDisplayContext.FIXED, weapon);
    }

    @Override
    public void submit(ThrownItemRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, -state.ageInTicks * SPIN);
        // Tilted a little, so that it isn't a mere line to someone who stands level with it.
        poseStack.rotateDegrees(Axis.XP, 70);
        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
