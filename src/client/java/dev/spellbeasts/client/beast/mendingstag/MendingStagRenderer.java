package dev.spellbeasts.client.beast.mendingstag;

import dev.spellbeasts.beast.mendingstag.MendingStag;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the stag's shape, animations and textures together. */
final class MendingStagRenderer extends BeastRenderer<MendingStag, MendingStagRenderState> {
    static final float SHADOW = 0.7F;

    MendingStagRenderer(EntityRendererProvider.Context context) {
        super(context, MendingStagModule.TYPE, new MendingStagModel(context.bakeLayer(MendingStagClientModule.LAYER), Map.of(
                "antler_toss", MendingStagAnimations.ANTLER_TOSS,
                "vault_kick", MendingStagAnimations.VAULT_KICK,
                "tilt", MendingStagAnimations.TILT)), SHADOW);
    }

    @Override
    public MendingStagRenderState createRenderState() {
        return new MendingStagRenderState();
    }

    @Override
    public void extractRenderState(MendingStag stag, MendingStagRenderState state, float partialTicks) {
        super.extractRenderState(stag, state, partialTicks);
        state.leaves = stag.leaves();
        lowerHead(state, stag.grazing.getFactor(partialTicks));
    }

    /** A head in the grass doesn't also turn to look at something. */
    static void lowerHead(MendingStagRenderState state, float grazing) {
        state.grazing = grazing;
        state.xRot *= 1 - grazing;
        state.yRot *= 1 - grazing;
    }
}