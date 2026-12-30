package dev.spellbeasts.client.beast.mendingstag;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.mendingstag.MendingHind;
import dev.spellbeasts.beast.mendingstag.MendingStag;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

/** Draws a hind, and the line to the stag she is healing. */
final class MendingHindRenderer extends MobRenderer<MendingHind, MendingStagRenderState, MendingHindModel> {
    private static final Identifier SKIN = Spellbeasts.id("textures/entity/mending_hind/mending_hind.png");
    private static final RenderType EYES = RenderTypes.eyes(Spellbeasts.id("textures/entity/mending_hind/mending_hind_glow.png"));

    MendingHindRenderer(EntityRendererProvider.Context context) {
        super(context, new MendingHindModel(context.bakeLayer(MendingStagClientModule.HIND_LAYER)), MendingStagRenderer.SHADOW * 0.8F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    public Identifier getTextureLocation(MendingStagRenderState state) {
        return SKIN;
    }

    @Override
    public MendingStagRenderState createRenderState() {
        return new MendingStagRenderState();
    }

    @Override
    public void extractRenderState(MendingHind hind, MendingStagRenderState state, float partialTicks) {
        super.extractRenderState(hind, state, partialTicks);
        state.attack = hind.kneeling.isStarted() ? MendingHindModel.KNEEL : null;
        state.action.copyFrom(hind.kneeling);
        MendingStagRenderer.lowerHead(state, hind.grazing.getFactor(partialTicks));
        MendingStag stag = hind.healedStag();
        state.toHealed = stag == null ? null
                : stag.getPosition(partialTicks).add(0, stag.getBbHeight() * 0.6, 0).subtract(hind.getPosition(partialTicks));
    }

    @Override
    public void submit(MendingStagRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        if (state.toHealed != null) {
            HealingLine.submit(pose, collector, state.boundingBoxHeight * 0.65F, state.toHealed, state.ageInTicks);
        }
    }

    /** She may be behind you while the line crosses your view. */
    @Override
    public boolean shouldRender(MendingHind hind, Frustum view, double x, double y, double z, float partialTicks) {
        MendingStag stag = hind.healedStag();
        return super.shouldRender(hind, view, x, y, z, partialTicks)
                || stag != null && view.isVisible(hind.getBoundingBox().minmax(stag.getBoundingBox()));
    }
}
