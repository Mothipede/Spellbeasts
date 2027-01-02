package dev.spellbeasts.client.beast.clinger;

import dev.spellbeasts.beast.clinger.Clinger;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jspecify.annotations.Nullable;

/** Draws the Clinger. */
final class ClingerRenderer extends BeastRenderer<Clinger, BeastRenderState> {
    private static final BeastAnimations ANIMATIONS = BeastAnimations.of(ClingerAnimations.ALL, new Gait(ClingerAnimations.WALK, 24, 0.5F));

    ClingerRenderer(EntityRendererProvider.Context context) {
        super(context, ClingerModule.TYPE, new BeastModel<>(context.bakeLayer(ClingerClientModule.LAYER), ANIMATIONS, "hood"), 0.5F);
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }

    /** In the mist there is nothing of it, not even the ghost that spectators see of whoever is invisible. */
    @Override
    public boolean shouldRender(Clinger clinger, Frustum frustum, double cameraX, double cameraY, double cameraZ,
                                float partialTicks) {
        return !clinger.isGone() && super.shouldRender(clinger, frustum, cameraX, cameraY, cameraZ, partialTicks);
    }

    /** Its seams shine as they are pulled tight for the jump. */
    @Override
    protected @Nullable String flare(BeastRenderState state) {
        return "through".equals(state.attack) ? "tight" : null;
    }
}
