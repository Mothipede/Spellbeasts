package dev.spellbeasts.client.beast.icebear;

import dev.spellbeasts.beast.icebear.IceBear;
import dev.spellbeasts.beast.icebear.IceBearModule;
import dev.spellbeasts.client.beast.BeastRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Puts the Icemaul's shape, animations and textures together. */
final class IceBearRenderer extends BeastRenderer<IceBear, IceBearRenderState> {
    IceBearRenderer(EntityRendererProvider.Context context) {
        super(context, IceBearModule.TYPE, new IceBearModel(context.bakeLayer(IceBearClientModule.LAYER)), 1.1F);
    }

    @Override
    public IceBearRenderState createRenderState() {
        return new IceBearRenderState();
    }

    @Override
    public void extractRenderState(IceBear bear, IceBearRenderState state, float partialTicks) {
        super.extractRenderState(bear, state, partialTicks);
        // Its ice also falls off when it dies, and it is never open with its coat on.
        state.isBare = bear.isBare() || state.isOpen || bear.deathTime > 0;
    }
}
