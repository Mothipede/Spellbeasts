package dev.spellbeasts.client.beast.anvilback;

import dev.spellbeasts.beast.anvilback.Boulder;
import dev.spellbeasts.client.BlockThingRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

/** Draws the boulder, which rolls over its edges. */
final class BoulderRenderer extends BlockThingRenderer<Boulder> {
    /** A little smaller than a block. */
    private static final float SIZE = 0.9F;

    BoulderRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.45F;
    }

    @Override
    public void extractRenderState(Boulder boulder, State state, float partialTicks) {
        super.extractRenderState(boulder, state, partialTicks);
        // A quarter turn for each side that touches the ground.
        float turned = boulder.rolled(partialTicks) / SIZE * Mth.HALF_PI;
        tumble(state, boulder.getDeltaMovement(), turned);
        // The middle of a cube is higher while it stands on its edge.
        float middle = SIZE / 2 * (Mth.abs(Mth.cos(turned)) + Mth.abs(Mth.sin(turned)));
        show(state, boulder.stone(), SIZE, middle - (1 - boulder.risen(partialTicks)) * SIZE);
    }
}
